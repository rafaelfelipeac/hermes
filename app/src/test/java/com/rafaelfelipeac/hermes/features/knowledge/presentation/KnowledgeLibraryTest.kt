package com.rafaelfelipeac.hermes.features.knowledge.presentation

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
        val note = KnowledgeNote(1, "Shoes", "Hills", KnowledgeNoteKind.IMPORTANT, 1L, 2L)
        val library = buildLibrary(listOf(race, run), listOf(note), ZoneOffset.UTC)
        assertEquals(3, library.search(" HILLS ", null).map { it.key }.distinct().size)
        assertEquals(listOf(1L, 2L), library.search("run", null).map { it.id })
        assertEquals("Shoes", library.search("hill", KnowledgeNoteKind.IMPORTANT).single().title)
        assertEquals(monday.plusDays(4), library.entries.first().date)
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
