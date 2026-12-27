package hermes.architecture

import org.jetbrains.kotlin.K1Deprecation
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtConstantExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtLiteralStringTemplateEntry
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtPsiUtil
import org.jetbrains.kotlin.psi.KtStringTemplateEntryWithExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType
import java.io.File

@OptIn(K1Deprecation::class, CompilerConfiguration.Internals::class)
internal fun <T> withKotlinParser(block: (KtPsiFactory) -> T): T {
    val disposable = Disposer.newDisposable()
    try {
        val environment =
            KotlinCoreEnvironment.createForProduction(
                disposable,
                CompilerConfiguration(),
                EnvironmentConfigFiles.JVM_CONFIG_FILES,
            )
        return block(KtPsiFactory(environment.project, false))
    } finally {
        Disposer.dispose(disposable)
    }
}

internal fun uiViolations(root: File): List<String> =
    withKotlinParser { parser ->
        val files = root.walkTopDown().filter { it.extension == "kt" }.toList()
        require(files.isNotEmpty()) { "No Kotlin sources for UI policy" }
        val errors =
            files.flatMap { file ->
                val path = file.relativeTo(root).invariantSeparatorsPath
                checkUi(path, parser.createFile(file.name, file.readText()))
            }
        if (errors.isEmpty()) println("Hermes UI policy passed for ${files.size} Kotlin files")
        errors.sorted()
    }

private val tags = setOf("testTag", "onNodeWithTag", "onAllNodesWithTag", "hasTestTag")
private val copyArguments = setOf("text", "contentDescription", "label", "title", "placeholder")
private val categories = setOf("categoryId", "categoryColorId", "colorId")
private val themeValues = setOf("blend", "luminanceThreshold", "blendAmount", "alpha")
private val properties = setOf("colorScheme", "typography", "shapes")

private fun KtExpression?.number(): Boolean {
    val literal = KtPsiUtil.deparenthesize(this) as? KtConstantExpression ?: return false
    return literal.text.first().isDigit() || literal.text.startsWith(".")
}

private fun KtExpression.hasLiteralText(): Boolean =
    when (val value = KtPsiUtil.deparenthesize(this)) {
        is KtStringTemplateExpression -> true
        is KtBinaryExpression ->
            value.operationToken == KtTokens.PLUS &&
                (value.left?.hasLiteralText() == true || value.right?.hasLiteralText() == true)
        else -> false
    }

private fun KtExpression.hasLiteralTag(): Boolean {
    if (this !is KtStringTemplateExpression) return hasLiteralText()
    return entries.firstOrNull() !is KtStringTemplateEntryWithExpression ||
        entries.filterIsInstance<KtLiteralStringTemplateEntry>().any { !it.text.all(Char::isDigit) }
}

private fun literalRule(
    name: String?,
    value: KtExpression?,
    theme: Boolean,
): String? =
    when {
        name in categories && (value.number() || value is KtStringTemplateExpression) -> "Use CategoryDefaults"
        name in themeValues && value.number() && !theme -> "Use ThemeConstants"
        else -> null
    }

internal fun checkUi(
    path: String,
    file: KtFile,
): List<String> = UiPolicy(path, file).check()

private class UiPolicy(
    private val path: String,
    private val file: KtFile,
) {
    private val imports = file.importDirectives
    private val aliases = imports.filter { it.aliasName != null }.associate { it.aliasName to it.importedFqName?.shortName()?.asString() }

    private val production = !path.startsWith("androidTest/") && !path.startsWith("test/")
    private val ui =
        "/ui/" in path || "/presentation/" in path ||
            imports.any {
                it.importPath?.pathStr?.startsWith("androidx.compose.") == true
            }
    private val theme = path.endsWith("/core/ui/theme/ThemeConstants.kt")
    private val errors = mutableListOf<String>()

    fun check(): List<String> {
        checkReferences()
        checkCalls()
        if (production && ui) checkLiterals()
        return errors
    }

    private fun symbol(text: String): String = aliases[text] ?: text

    private fun report(
        element: PsiElement,
        message: String,
    ) {
        val line = file.viewProvider.document!!.getLineNumber(element.textOffset) + 1
        errors += "error app/src/$path:$line $message"
    }

    private fun checkReferences() {
        for (directive in imports) {
            if (directive.isAllUnder && directive.importedFqName?.shortName()?.asString() in setOf("Dimens", "MaterialTheme")) {
                report(directive, "Import individual dimensions and theme properties")
            }
        }
        for (dot in file.collectDescendantsOfType<KtDotQualifiedExpression>()) {
            if (dot.getParentOfType<KtImportDirective>(true) != null) continue
            val receiver = symbol(dot.receiverExpression.text.substringAfterLast('.'))
            val member = symbol(dot.selectorExpression?.text ?: continue)
            when {
                receiver == "Dimens" -> report(dot, "Import the dimension directly")
                receiver == "MaterialTheme" && member in properties -> report(dot, "Import the MaterialTheme property directly")
                member == "dp" && dot.receiverExpression.number() && !path.endsWith("/core/ui/theme/Dimens.kt") ->
                    report(dot, "Move literal dp to Dimens")
            }
        }
    }

    private fun checkCalls() {
        for (call in file.collectDescendantsOfType<KtCallExpression>()) {
            val fn = symbol(call.calleeExpression?.text ?: continue)
            for ((index, arg) in call.valueArguments.withIndex()) {
                val name = arg.getArgumentName()?.asName?.asString()
                val value = arg.getArgumentExpression() ?: continue
                val tag = name == "testTag" || (fn in tags && (name == "tag" || (name == null && index == 0)))
                if (tag && value.hasLiteralTag()) {
                    report(value, "Use a named test tag")
                }
                if (!ui || !production) continue
                literalRule(name, value, theme)?.let { report(value, it) }
                if (fn == "lerp" && (name == "fraction" || index == 2 && name == null) && value.number() && !theme) {
                    report(value, "Use ThemeConstants for blend values")
                }
                if (value.hasLiteralText() &&
                    (name in copyArguments || (fn in setOf("Text", "BasicText") && index == 0 && name == null))
                ) {
                    report(value, "Use a localized string resource")
                }
            }
        }
    }

    private fun checkLiterals() {
        for (token in file.collectDescendantsOfType<KtStringTemplateExpression>()) {
            if (token.text !in setOf("\"\"", "\"\\n\"")) continue
            val property = token.getParentOfType<KtProperty>(true)
            if (property?.hasModifier(KtTokens.CONST_KEYWORD) != true) report(token, "Use a named string constant")
        }
        for (binary in file.collectDescendantsOfType<KtBinaryExpression>()) {
            val left = binary.left ?: continue
            val right = binary.right ?: continue
            if (binary.operationReference.text in setOf("=", "==", "!=")) {
                literalRule(left.text.substringAfterLast('.'), right, theme)?.let { report(binary, it) }
                literalRule(right.text.substringAfterLast('.'), left, theme)?.let { report(binary, it) }
            }
            if (!theme && (
                    (left.text.endsWith(".luminance()") && right.number()) ||
                        (right.text.endsWith(".luminance()") && left.number())
                )
            ) {
                report(binary, "Use ThemeConstants for luminance thresholds")
            }
        }
        for (property in file.collectDescendantsOfType<KtProperty>()) {
            literalRule(property.name, property.initializer, theme)?.let { report(property, it) }
        }
    }
}
