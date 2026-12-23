package com.rafaelfelipeac.hermes.features.knowledge.data

import androidx.room.withTransaction
import com.rafaelfelipeac.hermes.core.database.HermesDatabase
import com.rafaelfelipeac.hermes.core.useraction.domain.UserActionLogger
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_VALUE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_VALUE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType
import com.rafaelfelipeac.hermes.features.knowledge.data.local.KnowledgeNoteEntity
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNote
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind.NOTE
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class KnowledgeNoteRepository
    @Inject
    constructor(
        private val database: HermesDatabase,
        private val logger: UserActionLogger,
    ) {
        private val dao = database.knowledgeNoteDao()

        fun observe(): Flow<List<KnowledgeNote>> = dao.observeAll().map { notes -> notes.map { it.toDomain() } }

        suspend fun save(
            id: Long?,
            title: String,
            body: String,
        ) {
            if (body.isBlank()) return
            database.withTransaction {
                val current = id?.let { dao.get(it) ?: return@withTransaction }
                val now = System.currentTimeMillis()
                val note =
                    KnowledgeNoteEntity(
                        id = id ?: 0L,
                        title = title.trim(),
                        body = body.trim(),
                        kind = NOTE.name,
                        createdAt = current?.createdAt ?: now,
                        updatedAt = current?.updatedAt ?: now,
                    )
                if (current?.copy(kind = note.kind) == note) return@withTransaction
                val savedId =
                    if (current == null) {
                        dao.insert(note)
                    } else {
                        dao.update(note.copy(updatedAt = now))
                        current.id
                    }
                logger.log(
                    actionType = if (current == null) UserActionType.CREATE_NOTE else UserActionType.UPDATE_NOTE,
                    entityType = UserActionEntityType.NOTE,
                    entityId = savedId,
                    metadata = mapOf(NEW_VALUE to note.kind),
                )
            }
        }

        suspend fun delete(id: Long) {
            database.withTransaction {
                val current = dao.get(id) ?: return@withTransaction
                dao.delete(current)
                logger.log(
                    actionType = UserActionType.DELETE_NOTE,
                    entityType = UserActionEntityType.NOTE,
                    entityId = id,
                    metadata = mapOf(OLD_VALUE to NOTE.name),
                )
            }
        }
    }

// Only workouts and races own session notes. Legacy standalone labels are read as general notes.
internal fun KnowledgeNoteEntity.toDomain() = KnowledgeNote(id, title, body, NOTE, createdAt, updatedAt)

// Version 8 backups may still contain the retired IMPORTANT kind.
internal fun KnowledgeNote.toEntity() = KnowledgeNoteEntity(id, title, body, NOTE.name, createdAt, updatedAt)
