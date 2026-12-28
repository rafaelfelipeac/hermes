package com.rafaelfelipeac.hermes.core.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.EventsTestViewportHeight
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.EventsTestViewportWidth
import com.rafaelfelipeac.hermes.core.ui.theme.HermesTheme
import org.junit.Assert.assertEquals
import java.io.File
import java.util.Locale

private const val VIEWPORT = "screenshot-viewport"
private const val CAPTURE = "hermesCapture"
private const val SCALE = 2f

internal fun ComposeContentTestRule.renderLight(content: @Composable () -> Unit) {
    mainClock.autoAdvance = false
    setContent {
        CompositionLocalProvider(LocalDensity provides Density(SCALE, fontScale = 1f)) {
            HermesTheme(darkTheme = false, dynamicColor = false) {
                Box(Modifier.size(EventsTestViewportWidth, EventsTestViewportHeight).testTag(VIEWPORT)) {
                    Surface { content() }
                }
            }
        }
    }
    mainClock.advanceTimeBy(1_024L)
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
