package com.rafaelfelipeac.hermes.features.knowledge.presentation

import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults
import com.rafaelfelipeac.hermes.features.categories.domain.model.Category
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNote
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.copyWorkoutToNextWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

class KnowledgeLibraryTest {
    private val monday = LocalDate.parse("2026-12-21")
    private val run =
        Workout(1, monday, DayOfWeek.FRIDAY, "Run", "8 km", false, false, null, 0, note = "Hills", noteUpdatedAt = 1L)

    @Test
    fun searchSpansWeeksAndKeepsSessionAndStandaloneIdsDistinct() {
        val race = run.copy(id = 2, weekStartDate = monday.minusWeeks(1), eventType = EventType.RACE_EVENT)
        val note = KnowledgeNote(1, "Shoes", "Hills", KnowledgeNoteKind.NOTE, 1L, 2L)
        val library = buildLibrary(listOf(race, run), listOf(note), ZoneOffset.UTC)
        assertEquals(3, library.search(" HILLS ", null).map { it.key }.distinct().size)
        assertEquals(listOf(1L, 2L), library.search("run", null).map { it.id })
        assertEquals("Shoes", library.search("hill", KnowledgeNoteKind.NOTE).single().title)
        assertEquals(monday.plusDays(4), library.entries.first().date)
    }

    @Test
    fun sessionFiltersRespectCategoryIdsVisibilityAndSearch() {
        val road = Category(CategoryDefaults.RUN_ID, "Road", CategoryDefaults.COLOR_RUN, 2, false, true)
        val pool = Category(CategoryDefaults.SWIM_ID, "Pool", CategoryDefaults.COLOR_SWIM, 1, false, true)
        val other =
            Category(
                CategoryDefaults.UNCATEGORIZED_ID,
                "Other",
                CategoryDefaults.COLOR_UNCATEGORIZED,
                0,
                false,
                true,
            )
        val race = run.copy(id = 2, categoryId = road.id, eventType = EventType.RACE_EVENT, note = null)
        val swim = run.copy(id = 3, categoryId = pool.id, description = "Laps")
        val all = listOf(run, race, swim)
        val library = buildLibrary(all, emptyList(), categories = listOf(road, other, pool))
        assertEquals(listOf(pool.id, road.id, other.id), library.sessionCategories.map { it.id })
        assertEquals(race.id, library.searchSessions(" 8 KM ", road.id).single().id)
        assertEquals(run.id, library.searchSessions("Hills", other.id).single().id)
        assertEquals(swim.id, library.searchSessions("run", pool.id).single().id)
        assertEquals(0, library.searchSessions("Hills", road.id).size)
        assertEquals(3, library.searchSessions("run", null).size)
        val hidden = buildLibrary(all, emptyList(), categories = listOf(road.copy(isHidden = true), pool))
        assertEquals(listOf(pool.id), hidden.sessionCategories.map { it.id })
        assertEquals("Road", hidden.sessions.single { it.id == race.id }.session?.categoryName)
    }

    @Test
    fun pickerIncludesUnannotatedSessionsAndExcludesRestDays() {
        val rest = run.copy(id = 2, eventType = EventType.REST, isRestDay = true)
        val copy = copyWorkoutToNextWeek(run).copy(id = 3, dayOfWeek = null)
        assertNull(copy.note)
        assertNull(copy.noteUpdatedAt)
        val library = buildLibrary(listOf(run, rest, copy), emptyList(), ZoneOffset.UTC)
        assertEquals(run.id, library.entries.single().id)
        assertEquals(listOf(3L, 1L), library.sessions.map { it.id })
        assertEquals(monday.plusWeeks(1), library.sessions.first().weekStart)
    }
}
