package com.rafaelfelipeac.hermes.features.knowledge.presentation

import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.UNCATEGORIZED_ID
import com.rafaelfelipeac.hermes.features.categories.domain.model.Category
import com.rafaelfelipeac.hermes.features.categories.presentation.model.CategoryUi
import com.rafaelfelipeac.hermes.features.categories.presentation.toUi
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNote
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.mapper.toUi
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.model.WorkoutUi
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
    val session: WorkoutUi? = null,
    val weekStart: LocalDate? = null,
) {
    val source = session?.eventType
    val key = if (source == null) "note-$id" else "session-$id"

    fun matches(query: String): Boolean {
        val text = query.trim()
        return title.contains(text, ignoreCase = true) || body.contains(text, ignoreCase = true)
    }
}

internal data class KnowledgeLibrary(
    val entries: List<KnowledgeEntry> = emptyList(),
    val sessions: List<KnowledgeEntry> = emptyList(),
    val sessionCategories: List<CategoryUi> = emptyList(),
) {
    fun search(
        query: String,
        filter: KnowledgeNoteKind?,
    ) = entries.filter { (filter == null || filter == it.kind) && it.matches(query) }

    fun searchSessions(
        query: String,
        categoryId: Long?,
    ): List<KnowledgeEntry> {
        val text = query.trim()
        return sessions.filter { entry ->
            val session = entry.session
            (categoryId == null || session?.categoryId == categoryId) &&
                (entry.matches(text) || session?.description?.contains(text, ignoreCase = true) == true)
        }
    }
}

internal fun buildLibrary(
    workouts: List<Workout>,
    notes: List<KnowledgeNote>,
    zone: ZoneId = ZoneId.systemDefault(),
    categories: List<Category> = emptyList(),
): KnowledgeLibrary {
    fun date(timestamp: Long) = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

    val categoriesById = categories.map { it.toUi() }.associateBy { it.id }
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
                    session = workout.toUi(categoriesById[workout.categoryId] ?: categoriesById[UNCATEGORIZED_ID]),
                    weekStart = workout.weekStartDate.takeIf { scheduled == null },
                )
            }.sortedByDescending { it.date }
    val standalone =
        notes.map { KnowledgeEntry(it.id, it.kind, it.title, it.body, date(it.updatedAt), it.updatedAt) }
    val entries = sessions.filter { it.body.isNotBlank() } + standalone
    val usedIds = sessions.mapNotNull { it.session?.categoryId }.toSet()
    return KnowledgeLibrary(
        entries =
            entries.sortedWith(
                compareByDescending<KnowledgeEntry> { it.date }.thenByDescending { it.updatedAt }.thenBy { it.key },
            ),
        sessions = sessions,
        sessionCategories =
            categoriesById.values
                .filter { it.id in usedIds && (!it.isHidden || it.id == UNCATEGORIZED_ID) }
                .sortedWith(compareBy<CategoryUi> { it.id == UNCATEGORIZED_ID }.thenBy { it.sortOrder }),
    )
}
