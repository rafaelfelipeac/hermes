package com.rafaelfelipeac.hermes.core.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.ContextThemeWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.EventsTestViewportHeight
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.EventsTestViewportWidth
import com.rafaelfelipeac.hermes.core.ui.theme.HermesTheme
import com.rafaelfelipeac.hermes.features.settings.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import java.io.File
import java.util.Locale

private const val VIEWPORT = "screenshot-viewport"
private const val CAPTURE = "hermesCapture"
private const val SCALE = 2f

internal enum class ScreenshotVariant(
    private val suffix: String,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val fontScale: Float = 1f,
) {
    LIGHT(EMPTY),
    DARK("-dark"),
    BRAZIL("-pt-br", AppLanguage.PORTUGUESE_BRAZIL),
    RTL("-rtl", AppLanguage.ARABIC),
    LARGE("-large", fontScale = 1.5f),
    NO_DATA("-empty"),
    ;

    val direction: LayoutDirection
        get() = if (this == RTL) LayoutDirection.Rtl else LayoutDirection.Ltr

    fun file(screen: String) = "$screen$suffix.png"
}

internal fun AndroidComposeTestRule<*, ComponentActivity>.renderFixture(
    variant: ScreenshotVariant,
    content: @Composable () -> Unit,
) {
    mainClock.autoAdvance = false
    runOnUiThread {
        val config =
            Configuration().apply {
                fontScale = variant.fontScale
                if (variant.language != AppLanguage.ENGLISH) {
                    setLocale(Locale.forLanguageTag(variant.language.tag))
                }
                uiMode =
                    if (variant == ScreenshotVariant.DARK) {
                        Configuration.UI_MODE_NIGHT_YES
                    } else {
                        Configuration.UI_MODE_NIGHT_NO
                    }
            }
        val context = ContextThemeWrapper(activity, 0).apply { applyOverrideConfiguration(config) }
        val view = ComposeView(context)
        activity.setContentView(view)
        view.setContent { Box { ScreenshotViewport(variant, content) } }
    }
    mainClock.advanceTimeBy(1_024L)
    val layout = onNodeWithTag(VIEWPORT).fetchSemanticsNode().layoutInfo
    assertEquals(variant.direction, layout.layoutDirection)
    assertEquals(variant.fontScale, layout.density.fontScale)
}

@Composable
private fun ScreenshotViewport(
    variant: ScreenshotVariant,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalDensity provides Density(SCALE, variant.fontScale),
        LocalLayoutDirection provides variant.direction,
    ) {
        HermesTheme(darkTheme = variant == ScreenshotVariant.DARK, dynamicColor = false) {
            Box(Modifier.size(EventsTestViewportWidth, EventsTestViewportHeight).testTag(VIEWPORT)) {
                Surface { content() }
            }
        }
    }
}

internal fun ComposeContentTestRule.captureIfRequested(output: String) {
    saveIfRequested(output) {
        val image = onNodeWithTag(VIEWPORT).captureToImage().asAndroidBitmap()
        assertEquals(840, image.width)
        assertEquals(1440, image.height)
        image
    }
}

internal fun ComposeContentTestRule.captureDialogIfRequested(output: String) {
    saveIfRequested(output) {
        onNode(isDialog()).captureToImage().asAndroidBitmap()
    }
}

private fun saveIfRequested(
    output: String,
    capture: () -> Bitmap,
) {
    if (!InstrumentationRegistry.getArguments().containsKey(CAPTURE)) return

    val context = InstrumentationRegistry.getInstrumentation().targetContext
    assertEquals(Locale.US, context.resources.configuration.locales[0])
    assertEquals(Locale.US, Locale.getDefault())
    val image = capture()
    File(context.cacheDir, output).outputStream().use {
        check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
    }
}
