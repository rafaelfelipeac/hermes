package com.rafaelfelipeac.hermes.core.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Dp
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.KeyboardVisibleDialogContentMaxHeight
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.UNCATEGORIZED_ID
import com.rafaelfelipeac.hermes.features.categories.presentation.model.CategoryUi
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class AddRaceEventDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun titleAndDescriptionAreCapitalizedBeforeSave() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val savedValues = mutableListOf<String>()
        val eventDate = LocalDate.now().plusDays(5)

        composeRule.setContent {
            AddRaceEventDialog(
                onDismiss = {},
                onSave = { title, description, _, _ ->
                    savedValues += title
                    savedValues += description
                },
                onManageCategories = { _, _, _, _ -> },
                isEdit = false,
                categories =
                    listOf(
                        CategoryUi(
                            id = UNCATEGORIZED_ID,
                            name = "Uncategorized",
                            colorId = "uncategorized",
                            sortOrder = 0,
                            isHidden = false,
                            isSystem = true,
                        ),
                    ),
                selectedCategoryId = UNCATEGORIZED_ID,
                weekStartDay = WeekStartDay.MONDAY,
                selectedDate = eventDate,
            )
        }

        composeRule.onNodeWithTag(RACE_EVENT_DIALOG_TITLE_FIELD_TAG).performTextInput("marathon")
        composeRule.onNodeWithTag(RACE_EVENT_DIALOG_DESCRIPTION_FIELD_TAG).performTextInput("city race")
        composeRule
            .onNodeWithText(context.getString(R.string.race_event_dialog_add_race_event_confirm))
            .performClick()

        assertEquals(listOf("Marathon", "City race"), savedValues)
    }

    @Test
    fun scrollingToNoteKeepsPickersVisibleAboveTheFields() {
        showEditor(KeyboardVisibleDialogContentMaxHeight)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.race_event_dialog_date)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.workout_dialog_add_workout_category)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.save_changes)).assertIsDisplayed()
    }

    @Test
    fun veryShortFormLetsPickersScrollAwayAndBack() {
        showEditor(KeyboardVisibleDialogContentMaxHeight / 2)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val date = composeRule.onNodeWithText(context.getString(R.string.race_event_dialog_date), useUnmergedTree = true)
        composeRule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).performScrollTo().assertIsDisplayed()
        date.assertIsNotDisplayed()
        date.performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.save_changes)).assertIsDisplayed()
    }

    private fun showEditor(maxHeight: Dp) {
        composeRule.setContent {
            AddRaceEventDialog(
                modifier = Modifier.heightIn(max = maxHeight),
                onDismiss = {},
                onSave = { _, _, _, _ -> },
                onManageCategories = { _, _, _, _ -> },
                isEdit = true,
                categories = emptyList(),
                selectedCategoryId = null,
                weekStartDay = WeekStartDay.MONDAY,
                selectedDate = LocalDate.of(2026, 12, 25),
                initialTitle = "Long run",
                initialDescription = "Steady",
                noteField = { SessionNoteField("Windy") {} },
            )
        }
    }

    @Test
    fun focusedTitle_keepsCancelAndAddVisible() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        composeRule.setContent {
            AddRaceEventDialog(
                onDismiss = {},
                onSave = { _, _, _, _ -> },
                onManageCategories = { _, _, _, _ -> },
                isEdit = false,
                categories = emptyList(),
                selectedCategoryId = null,
                weekStartDay = WeekStartDay.MONDAY,
                selectedDate = LocalDate.now().plusDays(5),
                initialTitle = "Race",
            )
        }

        composeRule.onNodeWithTag(RACE_EVENT_DIALOG_TITLE_FIELD_TAG).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.add_workout_cancel)).assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.race_event_dialog_add_race_event_confirm))
            .assertIsDisplayed()
    }
}
