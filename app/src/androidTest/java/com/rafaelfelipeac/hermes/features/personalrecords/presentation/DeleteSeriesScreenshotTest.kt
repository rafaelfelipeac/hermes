package com.rafaelfelipeac.hermes.features.personalrecords.presentation

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.ScreenshotVariant
import com.rafaelfelipeac.hermes.core.ui.captureDialogIfRequested
import com.rafaelfelipeac.hermes.core.ui.renderFixture
import org.junit.Rule
import org.junit.Test
import java.util.Locale

private const val SCREEN = "delete-series"
private const val ENTRY_COUNT = 12

class DeleteSeriesScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun confirmDeletionLight() = show(ScreenshotVariant.LIGHT)

    @Test
    fun dark() = show(ScreenshotVariant.DARK)

    @Test
    fun portugueseBrazil() = show(ScreenshotVariant.BRAZIL)

    @Test
    fun arabicRtl() = show(ScreenshotVariant.RTL)

    @Test
    fun largeText() = show(ScreenshotVariant.LARGE)

    private fun show(variant: ScreenshotVariant) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val config = Configuration(context.resources.configuration)
        config.setLocale(Locale.forLanguageTag(variant.language.tag))
        val localized = context.createConfigurationContext(config)
        val message = localized.getString(R.string.personal_records_delete_family_message, ENTRY_COUNT)
        compose.renderFixture(variant) {
            PersonalRecordDeleteFamilyDialog(
                entryCount = ENTRY_COUNT,
                onDismiss = {},
                onConfirm = {},
            )
        }
        compose.onNode(isDialog()).assertIsDisplayed()
        compose.onNodeWithText(message).assertIsDisplayed()
        compose.captureDialogIfRequested(variant.file(SCREEN))
    }
}
