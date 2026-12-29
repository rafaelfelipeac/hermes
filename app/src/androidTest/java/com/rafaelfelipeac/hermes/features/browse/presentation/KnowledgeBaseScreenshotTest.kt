package com.rafaelfelipeac.hermes.features.browse.presentation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.ScreenshotVariant
import com.rafaelfelipeac.hermes.core.ui.captureIfRequested
import com.rafaelfelipeac.hermes.core.ui.renderFixture
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_RUN
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.RUN_ID
import com.rafaelfelipeac.hermes.features.categories.domain.model.Category
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNote
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind.NOTE
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeLibrary
import com.rafaelfelipeac.hermes.features.knowledge.presentation.buildLibrary
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset.UTC

private const val SCREEN = "knowledge-base"
private const val SESSION_NOTE = "Shorter strides helped on the last climb."
private const val NOTE_BODY = "Pack a spare pair of socks and a dry shirt."

class KnowledgeBaseScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun populatedLight() = show(ScreenshotVariant.LIGHT)

    @Test
    fun dark() = show(ScreenshotVariant.DARK)

    @Test
    fun portugueseBrazil() = show(ScreenshotVariant.BRAZIL)

    @Test
    fun arabicRtl() = show(ScreenshotVariant.RTL)

    @Test
    fun largeText() = show(ScreenshotVariant.LARGE)

    @Test
    fun emptyLight() = show(ScreenshotVariant.NO_DATA)

    private fun show(variant: ScreenshotVariant) {
        val library = if (variant == ScreenshotVariant.NO_DATA) KnowledgeLibrary() else fixture()
        compose.renderFixture(variant) {
            KnowledgeBaseContent(
                library = library,
                onBack = {},
                onSave = { _, _, _ -> },
                onDelete = {},
            )
        }
        if (variant == ScreenshotVariant.NO_DATA) {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            compose.onNodeWithText(context.getString(R.string.knowledge_empty)).assertIsDisplayed()
        } else {
            compose.onNodeWithText(SESSION_NOTE).assertIsDisplayed()
            compose.onNodeWithText(NOTE_BODY).assertIsDisplayed()
        }
        compose.captureIfRequested(variant.file(SCREEN))
    }

    private fun fixture(): KnowledgeLibrary {
        val monday = LocalDate.of(2026, 12, 28)
        val timestamp = monday.atStartOfDay(UTC).toInstant().toEpochMilli()
        val run =
            Workout(
                id = 1L,
                weekStartDate = monday,
                dayOfWeek = monday.dayOfWeek,
                type = "Hill repeats",
                description = "Six climbs with easy jogs downhill",
                isCompleted = true,
                isRestDay = false,
                categoryId = RUN_ID,
                order = 0,
                note = SESSION_NOTE,
                noteUpdatedAt = timestamp,
            )
        val note =
            KnowledgeNote(
                id = 1L,
                title = "Race day checklist",
                body = NOTE_BODY,
                kind = NOTE,
                createdAt = timestamp,
                updatedAt = timestamp,
            )
        return buildLibrary(
            workouts = listOf(run),
            notes = listOf(note),
            zone = UTC,
            categories = listOf(Category(RUN_ID, "Run", COLOR_RUN, 0, isHidden = false, isSystem = true)),
        )
    }
}
