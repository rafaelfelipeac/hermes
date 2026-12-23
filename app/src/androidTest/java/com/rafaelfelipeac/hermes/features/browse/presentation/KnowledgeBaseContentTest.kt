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
import com.rafaelfelipeac.hermes.core.ui.components.SESSION_NOTE_FIELD_TAG
import com.rafaelfelipeac.hermes.core.ui.theme.HermesTheme
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeEntry
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeLibrary
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class KnowledgeBaseContentTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val regular = KnowledgeEntry(1, KnowledgeNoteKind.NOTE, "Shoes", "Keep dry", LocalDate.of(2026, 1, 1), 1)
    private val session =
        regular.copy(kind = KnowledgeNoteKind.SESSION, title = "Run", body = "Hills", source = EventType.WORKOUT)
    private val race = session.copy(id = 2, source = EventType.RACE_EVENT, title = "Half", body = "")
    private val library = KnowledgeLibrary(listOf(regular, session), listOf(session, race))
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
        rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).assertTextContains(session.body).performTextReplacement("Uphill")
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
        rule.onNodeWithTag(SESSION_NOTE_FIELD_TAG).performTextInput("Even pace")
        rule.onNodeWithText(context.getString(R.string.save_changes)).performClick()
        assertEquals(race.id to "Even pace", saves.single())
        rule.onNodeWithText(context.getString(R.string.knowledge_title)).assertIsDisplayed()
    }

    @Test
    fun standaloneActionsRespectCancelAndDeleteConfirmation() {
        show()
        add(R.string.knowledge_regular)
        rule.onNodeWithTag(KNOWLEDGE_BODY_TAG).performTextInput("Discard this")
        rule.onNodeWithText(context.getString(R.string.add_workout_cancel)).performClick()
        add(R.string.knowledge_regular)
        rule.onNodeWithTag(KNOWLEDGE_BODY_TAG).performTextInput("Check kit")
        rule.onNodeWithText(context.getString(R.string.save_changes)).performClick()
        assertEquals(null to "Check kit", saves.single())
        rule.onNodeWithText(regular.title).performClick()
        rule.onNodeWithText(context.getString(R.string.knowledge_delete)).performClick()
        rule.onNodeWithText(context.getString(R.string.knowledge_delete_title)).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.knowledge_delete)).performClick()
        assertEquals(regular, deletes.single())
    }
}
