package com.rafaelfelipeac.hermes.features.knowledge.presentation

import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNote
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal data class KnowledgeEntry(
    val id: Long,
    val kind: KnowledgeNoteKind,
    val title: String,
    val body: String,
    val date: LocalDate,
    val updatedAt: Long,
    val source: EventType? = null,
    val weekStart: LocalDate? = null,
) {
    val key = if (source == null) "note-$id" else "session-$id"

    fun matches(query: String): Boolean {
        val text = query.trim()
        return title.contains(text, ignoreCase = true) || body.contains(text, ignoreCase = true)
    }
}

internal data class KnowledgeLibrary(
    val entries: List<KnowledgeEntry> = emptyList(),
    val sessions: List<KnowledgeEntry> = emptyList(),
) {
    fun search(
        query: String,
        filter: KnowledgeNoteKind?,
    ) = entries.filter { (filter == null || filter == it.kind) && it.matches(query) }
}

internal fun buildLibrary(
    workouts: List<Workout>,
    notes: List<KnowledgeNote>,
    zone: ZoneId = ZoneId.systemDefault(),
): KnowledgeLibrary {
    fun date(timestamp: Long) = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

    val sessions =
        workouts.filter { it.eventType == EventType.WORKOUT || it.eventType == EventType.RACE_EVENT }
            .map { workout ->
                val scheduled = workout.dayOfWeek?.let { workout.weekStartDate.plusDays(it.value - 1L) }
                KnowledgeEntry(
                    id = workout.id,
                    kind = KnowledgeNoteKind.SESSION,
                    title = workout.type,
                    body = workout.note.orEmpty(),
                    date = scheduled ?: workout.noteUpdatedAt?.let(::date) ?: workout.weekStartDate,
                    updatedAt = workout.noteUpdatedAt ?: 0L,
                    source = workout.eventType,
                    weekStart = workout.weekStartDate.takeIf { scheduled == null },
                )
            }.sortedByDescending { it.date }
    val standalone =
        notes.map { KnowledgeEntry(it.id, it.kind, it.title, it.body, date(it.updatedAt), it.updatedAt) }
    val entries = sessions.filter { it.body.isNotBlank() } + standalone
    return KnowledgeLibrary(
        entries =
            entries.sortedWith(
                compareByDescending<KnowledgeEntry> { it.date }.thenByDescending { it.updatedAt }.thenBy { it.key },
            ),
        sessions = sessions,
    )
}
