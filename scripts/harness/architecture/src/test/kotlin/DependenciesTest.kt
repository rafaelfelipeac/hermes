package hermes.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldNode
import org.objectweb.asm.tree.MethodNode

private const val TEST_ROOT = "com/rafaelfelipeac/hermes/"
private const val UI = "${TEST_ROOT}features/sample/presentation/"
private const val HOLDER = "${UI}StateHolder"
private const val REPOSITORY = "${TEST_ROOT}features/sample/ItemsRepository"
private const val DAO = "${TEST_ROOT}features/sample/ItemsDao"

class DependenciesTest {
    private fun node(
        symbol: String,
        vararg dependencies: String,
    ) = ClassNode().apply {
        name = symbol
        sourceFile = symbol.substringAfterLast('/') + ".kt"
        dependencies.forEachIndexed { index, target ->
            fields.add(FieldNode(0, "field$index", "L$target;", null, null))
        }
    }

    private fun errors(vararg nodes: ClassNode) = dependencyViolations(nodes.associateBy { it.name }, setOf(HOLDER))

    @Test
    fun uiMayReachRepositoryOnlyThroughViewModel() {
        val screen = node("${UI}Screen", "shared/Adapter")
        val holder = node(HOLDER, REPOSITORY)
        val repository = node(REPOSITORY, DAO)
        assertTrue(errors(screen, node("shared/Adapter", HOLDER), holder, repository).isEmpty())
        val bypass = node("shared/Adapter", screen.name, REPOSITORY)
        assertTrue(errors(screen, bypass, holder, repository).single().contains("shared.Adapter ->"))
    }

    @Test
    fun persistenceRequiresRepository() {
        for (target in listOf(DAO, "androidx/room/Room", "androidx/datastore/core/DataStore")) {
            assertTrue(errors(node(HOLDER, REPOSITORY), node(REPOSITORY, target)).isEmpty())
            assertTrue(errors(node(HOLDER, "shared/Helper"), node("shared/Helper", target)).single().contains("repository"))
            assertTrue(errors(node("${UI}Screen", target)).single().contains("ViewModel"))
        }
    }

    @Test
    fun onlySettingsCanUseDemoSeeder() {
        val settings = "${TEST_ROOT}features/settings/presentation/SettingsViewModel"
        val seeder = node("${TEST_ROOT}core/debug/DemoDataSeeder", DAO)
        val graph = listOf(node(settings, seeder.name), node(HOLDER, seeder.name), seeder)
        val failure = dependencyViolations(graph.associateBy { it.name }, setOf(settings, HOLDER)).single()
        assertTrue(failure.contains("StateHolder"))
    }

    @Test
    fun domainCannotHidePlatformBehindHelpers() {
        val domain = node("${TEST_ROOT}features/sample/domain/Rule", "shared/Helper")
        assertTrue(errors(domain, node("shared/Helper", "java/time/Instant")).isEmpty())
        for (target in listOf("android/content/Context", "androidx/compose/ui/Modifier")) {
            assertTrue(errors(domain, node("shared/Helper", target)).single().contains("domain code"))
        }
    }

    @Test
    fun pureRulesFollowHelpersAcrossCycles() {
        val rule = node("${UI}EditorRulesKt", "shared/Helper").apply { sourceFile = "EditorRules.kt" }
        val helper = node("shared/Helper", rule.name, "shared/Adapter")
        assertTrue(errors(rule, helper, node("shared/Adapter", "java/time/Instant")).isEmpty())
        val failure = errors(rule, helper, node("shared/Adapter", "android/content/Context")).single()
        assertTrue(failure.contains("shared.Helper -> shared.Adapter -> android.content.Context"))
    }

    @Test
    fun onlyCalledOverloadAndInitializerAffectPureRules() {
        val rule = node("${UI}EditorRulesKt").apply { sourceFile = "EditorRules.kt" }
        val file = node("shared/CalendarKt")

        fun function(
            name: String,
            descriptor: String,
            target: String,
        ) = MethodNode(Opcodes.ACC_STATIC, name, descriptor, null, null).apply {
            visitMethodInsn(Opcodes.INVOKESTATIC, target, "read", "()V", false)
            visitInsn(Opcodes.RETURN)
        }
        rule.methods.add(function("evaluate", "()V", file.name))
        file.methods.add(function("read", "(I)V", "androidx/compose/ui/Modifier"))
        file.methods.add(function("read", "()V", "shared/HelperKt"))
        val helper = node("shared/HelperKt")
        helper.methods.add(function("read", "()V", "sample/Pure"))
        assertTrue(errors(rule, file, helper).isEmpty())
        helper.methods.add(function("<clinit>", "()V", "android/os/Build"))
        assertTrue(errors(rule, file, helper).single().contains("android.os.Build"))
        helper.methods.clear()
        helper.methods.add(function("read", "()V", "androidx/compose/ui/Modifier"))
        assertTrue(errors(rule, file, helper).single().contains("CalendarKt#read()V"))
    }

    @Test
    fun pureRulesIgnoreCompilerStabilityButRejectNewDragDependencies() {
        val stability = "androidx/compose/runtime/internal/StabilityInferred"
        val offset = "androidx/compose/ui/geometry/Offset"
        val drag = "${TEST_ROOT}features/categories/presentation/CategoryAutoScrollStep"

        fun rules(
            name: String,
            vararg types: String,
        ) = node(name, *types).apply { sourceFile = "CategoryDragRules.kt" }
        assertTrue(errors(rules(drag, offset, stability)).isEmpty())
        assertTrue(errors(rules(drag, offset, "android/app/Activity")).single().contains("pure rules"))
        assertTrue(errors(rules("${UI}NewRule", offset)).single().contains("pure rules"))
    }
}
