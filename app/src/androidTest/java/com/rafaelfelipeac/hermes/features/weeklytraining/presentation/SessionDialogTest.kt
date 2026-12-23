package com.rafaelfelipeac.hermes.features.weeklytraining.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.AppConstants.NEW_LINE
import com.rafaelfelipeac.hermes.core.ui.components.ADD_WORKOUT_DIALOG_DESCRIPTION_FIELD_TAG
import com.rafaelfelipeac.hermes.core.ui.components.RACE_EVENT_DIALOG_DESCRIPTION_FIELD_TAG
import com.rafaelfelipeac.hermes.core.ui.components.SESSION_NOTE_FIELD_TAG
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults
import com.rafaelfelipeac.hermes.features.categories.presentation.model.CategoryUi
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.model.WorkoutUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun longCategoryIsShortenedOnlyInTheClosedField() {
        val category =
            CategoryUi(
                id = CategoryDefaults.RUN_ID,
                name = "Long distance running and marathon preparation with hill repeats",
                colorId = CategoryDefaults.COLOR_RUN,
                sortOrder = 0,
                isHidden = false,
                isSystem = false,
            )
        rule.setContent {
            WeeklyTrainingWorkoutDialog(
                visible = true,
                isEdit = false,
                categories = listOf(category),
                selectedCategoryId = category.id,
                weekStartDay = WeekStartDay.MONDAY,
                selectedDate = null,
                onDismiss = {},
                onSave = { _, _, _, _ -> },
                onManageCategories = {},
            )
        }
        val field = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(category.name, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(field) }
        assertTrue(field.single().isLineEllipsized(0))
        rule.onNodeWithText(category.name).performClick()
        val option = mutableListOf<TextLayoutResult>()
        rule.onNode(hasText(category.name) and hasAnyAncestor(isPopup()), useUnmergedTree = true)
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(option) }
        assertTrue(option.single().lineCount > 1)
        assertTrue(!option.single().hasVisualOverflow)
    }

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
        val description =
            if (type == EventType.WORKOUT) {
                ADD_WORKOUT_DIALOG_DESCRIPTION_FIELD_TAG
            } else {
                RACE_EVENT_DIALOG_DESCRIPTION_FIELD_TAG
            }
        var savedDescription: String? = null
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
                onSave = { _, text, _, _ -> savedDescription = text },
                onManageCategories = {},
            )
        }
        rule.onAllNodes(isDialog()).assertCountEquals(1)
        verifyFieldLayout(description)
        rule.onNodeWithText(session.description).assertIsDisplayed()
        val note = rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG)
        note.assertTextContains("Cold day")
        verifyThreeLineLimit(SESSION_NOTE_FIELD_TAG)
        note.performTextReplacement("Windy")
        rule.onNodeWithText(session.description).assertIsDisplayed()
        val fullDescription = verifyThreeLineLimit(description)
        note.assertTextContains("Windy")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        rule.onNodeWithText(context.getString(R.string.save_changes)).performClick()
        assertEquals(fullDescription, savedDescription)
    }

    private fun verifyThreeLineLimit(tag: String): String {
        val field = rule.onNodeWithTag(tag)
        field.performClick().assertIsFocused()

        fun fieldHeight() = field.getUnclippedBoundsInRoot().run { bottom - top }

        val oneLine = fieldHeight()
        field.performTextReplacement(EMPTY)
        assertEquals(oneLine, fieldHeight())
        assertPickersAndActionsVisible()

        val lines = listOf("Steady", "Windy", "Strong finish", "Rest tomorrow")
        field.performTextReplacement(lines.take(2).joinToString(NEW_LINE))
        val twoLines = fieldHeight()
        field.performTextReplacement(lines.take(3).joinToString(NEW_LINE))
        val threeLines = fieldHeight()
        assertTrue(oneLine < twoLines && twoLines < threeLines)

        field.performTextReplacement("Windy")
        assertEquals(oneLine, fieldHeight())
        val fullText = lines.joinToString(NEW_LINE)
        field.performTextReplacement(fullText)
        field.assertIsFocused().assertIsDisplayed().assertTextContains(fullText)
        assertEquals(threeLines, fieldHeight())
        assertPickersAndActionsVisible()
        return fullText
    }

    private fun assertPickersAndActionsVisible() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(
            R.string.race_event_dialog_date,
            R.string.workout_dialog_add_workout_category,
            R.string.add_workout_cancel,
            R.string.save_changes,
        ).forEach {
            rule.onNodeWithText(context.getString(it), useUnmergedTree = true).assertIsDisplayed()
        }
    }

    private fun verifyFieldLayout(description: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val labels =
            listOf(
                R.string.race_event_dialog_date,
                R.string.workout_dialog_add_workout_category,
                R.string.workout_dialog_add_workout_title,
                R.string.workout_dialog_add_workout_description,
                R.string.knowledge_reflection,
            )
        val bounds =
            labels.map {
                rule.onNodeWithText(context.getString(it), useUnmergedTree = true).getUnclippedBoundsInRoot()
            }
        val (date, category) = bounds
        assertEquals(date.top, category.top)
        assertTrue(date.right < category.left || category.right < date.left)
        assertTrue(bounds.drop(1).zipWithNext().all { (first, second) -> first.top < second.top })
        val descriptionBounds = rule.onNodeWithTag(description).getUnclippedBoundsInRoot()
        val noteBounds = rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).getUnclippedBoundsInRoot()
        assertEquals(descriptionBounds.bottom - descriptionBounds.top, noteBounds.bottom - noteBounds.top)
    }
}
