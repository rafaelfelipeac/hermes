package com.rafaelfelipeac.hermes.features.browse.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.ui.components.SESSION_NOTE_FIELD_TAG
import com.rafaelfelipeac.hermes.core.ui.theme.HermesTheme
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults
import com.rafaelfelipeac.hermes.features.categories.domain.model.Category
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeEntry
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeLibrary
import com.rafaelfelipeac.hermes.features.knowledge.presentation.buildLibrary
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class KnowledgeBaseContentTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val regular = KnowledgeEntry(1, KnowledgeNoteKind.NOTE, "Shoes", "Keep dry", LocalDate.of(2026, 1, 1), 1)
    private val running = Category(CategoryDefaults.RUN_ID, "Running", CategoryDefaults.COLOR_RUN, 0, false, true)
    private val swimming = Category(CategoryDefaults.SWIM_ID, "Swimming", CategoryDefaults.COLOR_SWIM, 1, false, true)
    private val workout =
        Workout(
            1, LocalDate.of(2026, 1, 5), DayOfWeek.MONDAY, "Run", "Hill repeats", true, false, running.id, 0,
            note = "Hills",
        )
    private val event =
        workout.copy(
            id = 2,
            eventType = EventType.RACE_EVENT,
            type = "Half",
            description = "Open water",
            categoryId = swimming.id,
            note = null,
        )
    private val sessions = buildLibrary(listOf(workout, event), emptyList(), categories = listOf(running, swimming))
    private val session = sessions.entries.single()
    private val race = sessions.sessions.single { it.id == event.id }
    private val library = sessions.copy(entries = listOf(regular, session))
    private val saves = mutableListOf<Pair<Long?, String>>()
    private val deletes = mutableListOf<KnowledgeEntry>()
    private var backs = 0

    private fun show(
        data: KnowledgeLibrary = library,
        dark: Boolean = true,
        dynamic: Boolean = false,
        scale: Float = 1f,
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                HermesTheme(darkTheme = dark, dynamicColor = dynamic) {
                    KnowledgeBaseContent(
                        library = data,
                        onBack = { backs++ },
                        onSave = { entry, _, body -> saves.add(entry?.id to body) },
                        onDelete = { deletes.add(it) },
                    )
                }
            }
        }
    }

    private fun add(label: Int) {
        rule.onNodeWithTag(KNOWLEDGE_ADD_TAG).performClick()
        rule.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag(KNOWLEDGE_MENU_TAG))).assertCountEquals(2)
        rule.onNode(hasText(context.getString(label)) and hasAnyAncestor(hasTestTag(KNOWLEDGE_MENU_TAG))).performClick()
    }

    @Test
    fun emptyLibraryInLightThemeOffersCreationAndHandlesMissingSessions() {
        show(data = KnowledgeLibrary(), dark = false)
        rule.onNodeWithText(context.getString(R.string.knowledge_empty)).assertIsDisplayed()
        add(R.string.knowledge_session)
        rule.onNodeWithText(context.getString(R.string.knowledge_no_sessions)).assertIsDisplayed()
        rule.onNodeWithContentDescription(context.getString(R.string.trophies_back)).performClick()
        rule.onNodeWithTag(KNOWLEDGE_ADD_TAG).assertIsDisplayed()
        assertEquals(0, backs)
    }

    @Test
    fun dynamicColorsAndLargerTextKeepFilterAndAddUsable() {
        show(dark = false, dynamic = true, scale = 1.4f)
        rule.onNodeWithText(context.getString(R.string.knowledge_filter_sessions)).performClick()
        rule.onNodeWithText(regular.title).assertDoesNotExist()
        rule.onNodeWithText(session.title).assertIsDisplayed()
        add(R.string.knowledge_regular)
        rule.onNodeWithTag(KNOWLEDGE_BODY_TAG).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.save_changes)).assertIsDisplayed()
    }

    @Test
    fun searchEditAndBackStayInLibrary() {
        show()
        rule.onNodeWithText(context.getString(R.string.knowledge_title)).assertIsDisplayed()
        rule.onNodeWithTag(KNOWLEDGE_SEARCH_TAG).performTextInput("hill")
        rule.onNodeWithText(regular.title).assertDoesNotExist()
        rule.onNodeWithText(session.title).performClick()
        rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).assertTextContains(session.body).performTextReplacement("uphill")
        rule.onNodeWithText(context.getString(R.string.save_changes)).performClick()
        assertEquals(session.id to "Uphill", saves.single())
        rule.onNodeWithTag(KNOWLEDGE_SEARCH_TAG).assertTextContains("hill")
        rule.onNodeWithContentDescription(context.getString(R.string.trophies_back)).performClick()
        assertEquals(1, backs)
    }

    @Test
    fun sessionActionSelectsAnActualRaceBeforeWriting() {
        show()
        add(R.string.knowledge_session)
        rule.onNodeWithText(context.getString(R.string.knowledge_choose)).assertIsDisplayed()
        rule.onNodeWithText(race.title).performClick()
        rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).performTextInput("even pace")
        rule.onNodeWithText(context.getString(R.string.save_changes)).performClick()
        assertEquals(race.id to "Even pace", saves.single())
        rule.onNodeWithText(context.getString(R.string.knowledge_title)).assertIsDisplayed()
    }

    @Test
    fun workoutTitlePreviewsDetailsAndReturnsToUnsavedNote() {
        show()
        rule.onNodeWithText(session.title).performClick()
        rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).performTextReplacement("Keep this draft")
        rule.onNode(hasText(session.title) and hasAnyAncestor(isDialog())).performClick()
        rule.onAllNodes(isDialog()).assertCountEquals(1)
        rule.onNodeWithText(workout.description).assertIsDisplayed()
        rule.onNode(hasText(running.name) and hasAnyAncestor(isDialog())).assertIsDisplayed()
        rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.trophies_back)).performClick()
        rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).assertTextContains("Keep this draft")
        assertEquals(0, backs)
        assertEquals(0, saves.size)
        rule.onNodeWithText(context.getString(R.string.save_changes)).performClick()
        assertEquals(session.id to "Keep this draft", saves.single())
    }

    @Test
    fun sessionPickerCombinesCategoryAndSearchAndKeepsSelectionAfterEventPreview() {
        show()
        add(R.string.knowledge_session)
        rule.onNode(hasText(swimming.name) and isNotSelected()).performClick()
        rule.onNodeWithText(session.title).assertDoesNotExist()
        rule.onNodeWithTag(KNOWLEDGE_SEARCH_TAG).performTextReplacement("repeats")
        rule.onNodeWithText(context.getString(R.string.knowledge_no_matches)).assertIsDisplayed()
        rule.onNodeWithContentDescription(context.getString(R.string.filters_clear)).performClick()
        rule.onNodeWithText(session.title).assertIsDisplayed()
        rule.onNodeWithTag(KNOWLEDGE_SEARCH_TAG).performTextReplacement("water")
        rule.onNode(hasText(swimming.name) and isNotSelected()).performClick()
        rule.onNodeWithText(race.title).performClick()
        rule.onNode(
            hasText(context.getString(R.string.race_event_label), substring = true) and hasAnyAncestor(isDialog()),
        ).performClick()
        rule.onNodeWithText(event.description).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.trophies_back)).performClick()
        rule.onNodeWithText(context.getString(R.string.add_workout_cancel)).performClick()
        rule.onNodeWithTag(KNOWLEDGE_SEARCH_TAG).assertTextContains("water")
        rule.onNodeWithContentDescription(context.getString(R.string.filters_clear)).assertIsDisplayed()
        assertEquals(0, backs)
        assertEquals(0, saves.size)
    }

    @Test
    fun sessionNotesCombineCategoryAndSearchWithoutFilteringGeneralNotesOrThePicker() {
        val annotatedRace = race.copy(body = "Even pace")
        show(data = library.copy(entries = library.entries + annotatedRace))
        rule.onNodeWithText(running.name, useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText(swimming.name, useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.knowledge_filter_sessions)).performClick()
        rule.onNode(hasText(running.name) and isNotSelected()).performClick()
        rule.onNodeWithText(race.title).assertDoesNotExist()
        rule.onNodeWithTag(KNOWLEDGE_SEARCH_TAG).performTextReplacement("Even")
        rule.onNodeWithText(context.getString(R.string.knowledge_no_matches)).assertIsDisplayed()
        rule.onNodeWithContentDescription(context.getString(R.string.filters_clear)).performClick()
        rule.onNodeWithText(race.title).assertIsDisplayed()
        rule.onNodeWithTag(KNOWLEDGE_SEARCH_TAG).performTextReplacement(EMPTY)
        rule.onNode(hasText(running.name) and isNotSelected()).performClick()
        add(R.string.knowledge_session)
        rule.onNodeWithText(race.title).assertIsDisplayed()
        rule.onNodeWithContentDescription(context.getString(R.string.trophies_back)).performClick()
        rule.onNodeWithText(race.title).assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.knowledge_filter_general)).performClick()
        rule.onNodeWithText(regular.title).assertIsDisplayed()
        rule.onNode(hasText(running.name) and isNotSelected()).assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.activity_filter_all)).performClick()
        rule.onNodeWithText(race.title).assertIsDisplayed()
        rule.onNodeWithText(session.title).assertIsDisplayed()
    }

    @Test
    fun sessionDeleteConfirmsOnlyTheSelectedNoteAndIsHiddenInThePicker() {
        val annotatedRace = race.copy(body = "Even pace")
        show(data = library.copy(entries = library.entries + annotatedRace))
        val delete = context.getString(R.string.knowledge_delete)
        val search = rule.onNodeWithTag(KNOWLEDGE_SEARCH_TAG)
        search.performTextReplacement(session.title)
        rule.onNodeWithContentDescription(delete).performClick()
        rule.onNodeWithText(context.getString(R.string.add_workout_cancel)).performClick()
        assertEquals(0, deletes.size)
        rule.onNodeWithContentDescription(delete).performClick()
        rule.onNodeWithText(delete).performClick()
        search.performTextReplacement(race.title)
        rule.onNodeWithContentDescription(delete).performClick()
        rule.onNodeWithText(delete).performClick()
        assertEquals(listOf(session, annotatedRace), deletes)
        assertEquals(0, saves.size)
        add(R.string.knowledge_session)
        rule.onNodeWithContentDescription(delete).assertDoesNotExist()
    }

    @Test
    fun standaloneActionsRespectCancelAndDeleteConfirmation() {
        show(data = library.copy(entries = listOf(regular)))
        add(R.string.knowledge_regular)
        rule.onNodeWithTag(KNOWLEDGE_BODY_TAG).performTextInput("Discard this")
        rule.onNodeWithText(context.getString(R.string.add_workout_cancel)).performClick()
        add(R.string.knowledge_regular)
        rule.onNodeWithText(context.getString(R.string.workout_dialog_add_workout_title))
            .performTextInput("race ABC")
        rule.onNodeWithText("Race ABC").assertIsDisplayed()
        rule.onNodeWithTag(KNOWLEDGE_BODY_TAG).performTextInput("check kit")
        rule.onNodeWithText(context.getString(R.string.save_changes)).performClick()
        assertEquals(null to "Check kit", saves.single())
        rule.onNodeWithText(regular.title).performClick()
        rule.onNode(hasText(context.getString(R.string.knowledge_delete)) and hasAnyAncestor(isDialog()))
            .assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.add_workout_cancel)).performClick()
        rule.onNodeWithContentDescription(context.getString(R.string.knowledge_delete)).performClick()
        assertEquals(0, deletes.size)
        rule.onNodeWithText(context.getString(R.string.add_workout_cancel)).performClick()
        rule.onNodeWithTag(KNOWLEDGE_BODY_TAG).assertDoesNotExist()
        rule.onNodeWithText(regular.title).assertIsDisplayed()
        rule.onNodeWithContentDescription(context.getString(R.string.knowledge_delete)).performClick()
        rule.onNodeWithText(context.getString(R.string.knowledge_delete_title)).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.knowledge_delete)).performClick()
        assertEquals(regular, deletes.single())
    }
}
