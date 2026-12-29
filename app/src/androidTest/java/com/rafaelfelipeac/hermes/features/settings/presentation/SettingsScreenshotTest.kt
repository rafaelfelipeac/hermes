package com.rafaelfelipeac.hermes.features.settings.presentation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.rafaelfelipeac.hermes.core.ui.ScreenshotVariant
import com.rafaelfelipeac.hermes.core.ui.captureIfRequested
import com.rafaelfelipeac.hermes.core.ui.renderFixture
import com.rafaelfelipeac.hermes.features.settings.domain.model.SlotModePolicy
import com.rafaelfelipeac.hermes.features.settings.domain.model.ThemeMode
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import org.junit.Rule
import org.junit.Test

private const val SCREEN = "settings"
private const val APP_VERSION = "1.14.0-dev"

class SettingsScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun mainLight() = show(ScreenshotVariant.LIGHT)

    @Test
    fun dark() = show(ScreenshotVariant.DARK)

    @Test
    fun portugueseBrazil() = show(ScreenshotVariant.BRAZIL)

    @Test
    fun arabicRtl() = show(ScreenshotVariant.RTL)

    @Test
    fun largeText() = show(ScreenshotVariant.LARGE)

    private fun show(variant: ScreenshotVariant) {
        val state =
            SettingsState(
                themeMode = if (variant == ScreenshotVariant.DARK) ThemeMode.DARK else ThemeMode.LIGHT,
                language = variant.language,
                slotModePolicy = SlotModePolicy.AUTO_WHEN_MULTIPLE,
                weekStartDay = WeekStartDay.MONDAY,
                isLoaded = true,
            )
        compose.renderFixture(variant) {
            SettingsContent(
                state = state,
                appVersion = APP_VERSION,
                onBack = {},
                onThemeClick = {},
                onLanguageClick = {},
                onWeekStartClick = {},
                onSlotModeClick = {},
                onUnitsClick = {},
                onFeedbackClick = { _, _ -> },
                onRateClick = {},
            )
        }
        compose.onNodeWithTag(SETTINGS_WEEK_START_ROW_TAG).assertIsDisplayed()
        compose.onNodeWithTag(SETTINGS_THEME_ROW_TAG).assertIsDisplayed()
        compose.captureIfRequested(variant.file(SCREEN))
    }
}
