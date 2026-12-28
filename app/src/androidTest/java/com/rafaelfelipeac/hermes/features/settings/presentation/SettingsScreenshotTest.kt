package com.rafaelfelipeac.hermes.features.settings.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.rafaelfelipeac.hermes.core.ui.captureIfRequested
import com.rafaelfelipeac.hermes.core.ui.renderLight
import com.rafaelfelipeac.hermes.features.settings.domain.model.AppLanguage
import com.rafaelfelipeac.hermes.features.settings.domain.model.SlotModePolicy
import com.rafaelfelipeac.hermes.features.settings.domain.model.ThemeMode
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import org.junit.Rule
import org.junit.Test

private const val OUTPUT = "settings.png"
private const val APP_VERSION = "1.14.0-dev"

class SettingsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun mainLight() {
        val state =
            SettingsState(
                themeMode = ThemeMode.LIGHT,
                language = AppLanguage.ENGLISH,
                slotModePolicy = SlotModePolicy.AUTO_WHEN_MULTIPLE,
                weekStartDay = WeekStartDay.MONDAY,
                isLoaded = true,
            )
        compose.renderLight {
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
        compose.captureIfRequested(OUTPUT)
    }
}
