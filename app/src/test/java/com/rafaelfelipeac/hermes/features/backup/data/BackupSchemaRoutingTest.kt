package com.rafaelfelipeac.hermes.features.backup.data

import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSchemaRoutingTest {
    @Test
    fun supportedSchemas_ignoreAppVersionForCompatibilityAndRetainItAsMetadata() {
        for (schema in 1..8) {
            val baseline = BackupJsonCodec.decode(backup(schema, appVersion = null))
            assertTrue("Schema $schema without appVersion returned $baseline", baseline is BackupDecodeResult.Success)
            val snapshot = (baseline as BackupDecodeResult.Success).snapshot
            assertEquals(schema, snapshot.schemaVersion)
            assertEquals(null, snapshot.appVersion)
            assertTrue(snapshot.knowledgeNotes.isEmpty())
            val workout = snapshot.workouts.single()
            assertEquals(42L, workout.id)
            assertEquals(if (schema >= 7) "Even splits" else null, workout.note)
            assertEquals(if (schema >= 7) 123L else null, workout.noteUpdatedAt)

            for (version in listOf("1.0.0", "999.0.0", "local-build")) {
                assertEquals(
                    "Schema $schema with appVersion $version",
                    BackupDecodeResult.Success(snapshot.copy(appVersion = version)),
                    BackupJsonCodec.decode(backup(schema, version)),
                )
            }
        }
    }

    @Test
    fun futureSchema_isRejectedEvenWithReleasedAppVersionAndCompleteSections() {
        assertEquals(
            BackupDecodeResult.Failure(BackupDecodeError.UNSUPPORTED_SCHEMA_VERSION),
            BackupJsonCodec.decode(backup(schema = 9, appVersion = "1.14.0")),
        )
    }

    @Test
    fun missingSchema_cannotBeInferredFromAppVersion() {
        assertEquals(
            BackupDecodeResult.Failure(BackupDecodeError.INVALID_FIELD_VALUE),
            BackupJsonCodec.decode(backup(schema = null, appVersion = "1.14.0")),
        )
    }

    @Test
    fun v8_rejectsMalformedStandaloneNotesEvenAlongsideAValidNote() {
        val note =
            buildJsonObject {
                put("id", 1)
                put("title", "Shoes")
                put("body", "Easy run")
                put("kind", "NOTE")
                put("createdAt", 100)
                put("updatedAt", 200)
            }
        val second = JsonObject(note + ("id" to JsonPrimitive(2)))
        val pair = listOf(note, second)
        val control = BackupJsonCodec.decode(backup(8, null, JsonArray(pair))) as BackupDecodeResult.Success
        assertEquals(listOf(1L, 2L), control.snapshot.knowledgeNotes.map { it.id })
        assertInvalid(backup(8, null, note))
        assertInvalid(backup(8, null, JsonArray(listOf(note, JsonPrimitive(false)))))
        val invalidFields =
            listOf(
                "id" to JsonPrimitive(0),
                "id" to JsonPrimitive("2"),
                "title" to JsonPrimitive(false),
                "createdAt" to JsonPrimitive("100"),
                "updatedAt" to JsonPrimitive(200.5),
            )
        for ((key, value) in invalidFields) {
            val malformed = JsonObject(second + (key to value))
            assertInvalid(backup(8, null, JsonArray(listOf(note, malformed))))
        }
    }

    @Test
    fun v8_sessionTimestampRequiresTextAndIntegerMilliseconds() {
        val control = BackupJsonCodec.decode(backup(8, null, noteUpdatedAt = null)) as BackupDecodeResult.Success
        assertEquals("Even splits", control.snapshot.workouts.single().note)
        assertEquals(null, control.snapshot.workouts.single().noteUpdatedAt)
        assertInvalid(backup(8, null, note = null))
        assertInvalid(backup(8, null, note = JsonPrimitive("  ")))
        assertInvalid(backup(8, null, note = JsonPrimitive(false)))
        assertInvalid(backup(8, null, noteUpdatedAt = JsonPrimitive("123")))
        assertInvalid(backup(8, null, noteUpdatedAt = JsonPrimitive(123.5)))
    }

    private fun assertInvalid(raw: String) {
        val expected = BackupDecodeResult.Failure(BackupDecodeError.INVALID_FIELD_VALUE)
        assertEquals(raw, expected, BackupJsonCodec.decode(raw))
    }

    private fun backup(
        schema: Int?,
        appVersion: String?,
        knowledgeNotes: JsonElement = JsonArray(emptyList()),
        note: JsonElement? = JsonPrimitive("Even splits"),
        noteUpdatedAt: JsonElement? = JsonPrimitive(123),
    ): String {
        val format = schema ?: 8
        val empty = JsonArray(emptyList())
        return buildJsonObject {
            if (schema != null) put("schemaVersion", schema)
            if (appVersion != null) put("appVersion", appVersion)
            put("exportedAt", "2026-09-07T12:00:00Z")
            put("categories", empty)
            put("userActions", empty)
            putJsonArray("workouts") {
                addJsonObject {
                    put("id", 42)
                    put("weekStartDate", "2026-09-07")
                    put("sortOrder", 0)
                    put("eventType", "WORKOUT")
                    put("type", "Run")
                    put("description", "Tempo")
                    put("isCompleted", true)
                    if (format >= 7) {
                        if (note != null) put("note", note)
                        if (noteUpdatedAt != null) put("noteUpdatedAt", noteUpdatedAt)
                    }
                }
            }
            if (format >= 4) {
                put("personalRecordFamilies", empty)
                put("personalRecordEntries", empty)
            }
            if (format >= 5) {
                put("challenges", empty)
                put("challengeProgressEntries", empty)
            }
            if (format >= 8) put("knowledgeNotes", knowledgeNotes)
        }.toString()
    }
}
