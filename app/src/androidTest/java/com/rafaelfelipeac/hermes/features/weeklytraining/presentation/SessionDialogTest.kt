package com.rafaelfelipeac.hermes.features.weeklytraining.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import com.rafaelfelipeac.hermes.core.ui.components.SESSION_NOTE_FIELD_TAG
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.model.WorkoutUi
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class SessionDialogTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun workoutEditorHasOneDialogAndSeparateNoteAndDescription() = verifyEditor(EventType.WORKOUT)

    @Test
    fun raceEditorHasOneDialogAndSeparateNoteAndDescription() = verifyEditor(EventType.RACE_EVENT)

    private fun verifyEditor(type: EventType) {
        val session =
            WorkoutUi(
                id = 1L,
                dayOfWeek = DayOfWeek.MONDAY,
                type = "Run",
                description = "Warm up",
                isCompleted = false,
                isRestDay = false,
                categoryId = null,
                categoryColorId = null,
                categoryName = null,
                order = 0,
                eventType = type,
                note = "Cold day",
            )
        rule.setContent {
            var draft by remember { mutableStateOf<String?>(null) }
            WeeklyTrainingWorkoutDialog(
                visible = true,
                isEdit = true,
                workout = session,
                noteDraft = draft,
                onNoteChange = { draft = it },
                categories = emptyList(),
                weekStartDay = WeekStartDay.MONDAY,
                selectedDate = LocalDate.of(2026, 12, 21),
                onDismiss = {},
                onSave = { _, _, _, _ -> },
                onManageCategories = {},
            )
        }
        rule.onAllNodes(isDialog()).assertCountEquals(1)
        rule.onNodeWithText(session.description).assertIsDisplayed()
        rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).assertTextContains("Cold day").performTextReplacement("Windy")
        rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).assertTextContains("Windy")
        rule.onNodeWithText(session.description).assertExists()
    }
}
