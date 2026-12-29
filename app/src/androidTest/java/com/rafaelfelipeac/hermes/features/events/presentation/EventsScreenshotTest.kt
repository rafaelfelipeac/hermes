package com.rafaelfelipeac.hermes.features.events.presentation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.rafaelfelipeac.hermes.core.ui.ScreenshotVariant
import com.rafaelfelipeac.hermes.core.ui.captureIfRequested
import com.rafaelfelipeac.hermes.core.ui.renderFixture
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_RUN
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.RUN_ID
import com.rafaelfelipeac.hermes.features.categories.presentation.model.CategoryUi
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.canonicalStorageWeekStart
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType.RACE_EVENT
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.model.WorkoutUi
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

private const val RACE = "City 10K"
private const val RUN = "Run"
private const val OUTPUT = "events.png"

class EventsScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun populatedLight() {
        val state = fixture()
        compose.renderFixture(ScreenshotVariant.LIGHT) {
            EventsContent(
                state = state,
                onEditEvent = {},
                onToggleCompleted = { _, _ -> },
                onDeleteEvent = {},
            )
        }
        compose.onNodeWithText(RACE).assertIsDisplayed()
        compose.captureIfRequested(OUTPUT)
    }

    private fun fixture(): EventsUiState {
        val today = LocalDate.of(2026, 12, 28)
        val date = today.plusDays(6)
        val race =
            WorkoutUi(
                id = 1L,
                weekStartDate = canonicalStorageWeekStart(date),
                dayOfWeek = date.dayOfWeek,
                type = RACE,
                description = "Riverside Park",
                isCompleted = false,
                isRestDay = false,
                categoryId = RUN_ID,
                categoryColorId = COLOR_RUN,
                categoryName = RUN,
                order = 0,
                eventType = RACE_EVENT,
            )
        return EventsUiState(
            events = listOf(race),
            categories = listOf(CategoryUi(RUN_ID, RUN, COLOR_RUN, 0, isHidden = false, isSystem = true)),
            today = today,
        )
    }
}
