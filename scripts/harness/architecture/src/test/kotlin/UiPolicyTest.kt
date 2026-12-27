package hermes.architecture

import org.junit.Assert.assertTrue
import org.junit.Test

class UiPolicyTest {
    private fun examples(
        rule: String,
        good: String,
        vararg bad: String,
        path: String = "main/java/sample/presentation/Example.kt",
    ) = withKotlinParser { parser ->
        fun scan(code: String) = checkUi(path, parser.createFile("Example.kt", code))
        val valid = scan(good)
        assertTrue(valid.toString(), valid.isEmpty())
        for (code in bad) {
            val errors = scan(code)
            assertTrue("$code produced $errors", errors.any { it.contains(rule) && it.contains("$path:") })
        }
    }

    @Test
    fun dimensionsAndAliases() {
        examples(
            "literal dp",
            "val x = SpacingMd // 16.dp",
            "val x = 16.dp",
            "import androidx.compose.ui.unit.dp as unit\nval x = 0.5.unit",
        )
        examples("Import individual", "import x.Dimens.SpacingMd", "import x.Dimens.*", "import x.MaterialTheme.*")
        examples("dimension directly", "val x = SpacingMd", "val x = Dimens.SpacingMd", "import x.Dimens as D\nval x = D.SpacingMd")
    }

    @Test
    fun materialThemeProperties() {
        examples(
            "MaterialTheme property",
            "import androidx.compose.material3.MaterialTheme.shapes\nval x = shapes.small",
            "val x = MaterialTheme.colorScheme",
            "import androidx.compose.material3.MaterialTheme as M\nval x = M.typography",
            "val x = androidx.compose.material3.MaterialTheme.shapes",
        )
    }

    @Test
    fun textAndTags() {
        examples(
            "localized",
            "fun title() = Text(stringResource(R.string.title))",
            "fun title() = Text(\"Hello\")",
            "fun title() = Icon(contentDescription = \"Home\")",
            "import androidx.compose.material3.Text as T\nfun title() = T(text = \"Hello \" + name)",
        )
        examples("named string", "const val EMPTY = \"\"", "val x = \"\"", "val x = \"\\n\"")
        examples(
            "named test tag",
            "val x = Modifier.testTag(\"\$PREFIX\$id\")",
            "val x = Modifier.testTag(\"item-\$id\")",
            "val x = Modifier.testTag(\"123\")",
            "val x = rule.onNodeWithTag(\"header\")",
            path = "androidTest/java/sample/Example.kt",
        )
    }

    @Test
    fun categoryAndThemeConstants() {
        examples(
            "CategoryDefaults",
            "val x = item(categoryId = CategoryDefaults.RUN_ID)",
            "val x = item(categoryId = 2L)",
            "val x = item(categoryColorId = \"run\")",
            "val x = model.colorId == \"red\"",
        )
        examples(
            "ThemeConstants",
            "val x = lerp(base, surface, BLEND)",
            "val x = lerp(base, surface, 0.2f)",
            "val x = bg.luminance() < 0.5f",
            "val x = color.copy(alpha = 0.3f)",
        )
    }
}
