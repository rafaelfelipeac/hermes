package com.rafaelfelipeac.hermes.features.backup.data

import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupSnapshot
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNote
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.test.forEachSeed
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random

class BackupNotesPropertyTest {
    @Test
    fun v8PreservesNotesAndOptionalVersionMetadata() {
        forEachSeed { random ->
            val snapshot = snapshot(random)
            assertEquals(BackupDecodeResult.Success(snapshot), BackupJsonCodec.decode(BackupJsonCodec.encode(snapshot)))
        }
    }

    @Test
    fun v8RejectsInvalidIdentitiesAmongValidNotes() {
        forEachSeed { random ->
            val snapshot = snapshot(random)
            val notes = snapshot.knowledgeNotes
            val invalidIds = listOf(0L, -notes.first().id, notes.last().id)
            for (id in invalidIds) {
                val invalid = notes.toMutableList()
                invalid[0] = notes.first().copy(id = id)
                val raw = BackupJsonCodec.encode(snapshot.copy(knowledgeNotes = invalid))
                assertEquals(
                    BackupDecodeResult.Failure(BackupDecodeError.INVALID_FIELD_VALUE),
                    BackupJsonCodec.decode(raw),
                )
            }
        }
    }

    private fun snapshot(random: Random): BackupSnapshot {
        val firstId = 3_000_000_000L + random.nextInt(100_000)
        val notes =
            List(2 + random.nextInt(5)) { index ->
                val created = 1_700_000_000_000L + random.nextInt(1_000_000)
                KnowledgeNote(
                    id = firstId + index,
                    title = text(random),
                    body = text(random),
                    kind = if (random.nextBoolean()) KnowledgeNoteKind.NOTE else KnowledgeNoteKind.IMPORTANT,
                    createdAt = created,
                    updatedAt = created + random.nextInt(86_400_000),
                )
            }
        return BackupSnapshot(
            schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V8,
            exportedAt = "2026-12-31T12:00:00Z",
            appVersion = if (random.nextBoolean()) text(random) else null,
            workouts = emptyList(),
            categories = emptyList(),
            personalRecordFamilies = emptyList(),
            personalRecordEntries = emptyList(),
            userActions = emptyList(),
            knowledgeNotes = notes,
        )
    }

    private fun text(random: Random): String {
        val tokens = listOf("Run", " ", "\n", "\"", "\\", "ação", "東京", "🏃")
        return buildString {
            repeat(random.nextInt(12)) { append(tokens[random.nextInt(tokens.size)]) }
        }
    }
}
