package com.rafaelfelipeac.hermes.features.backup.data

import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult
import kotlinx.serialization.json.JsonArray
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

    private fun backup(
        schema: Int?,
        appVersion: String?,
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
                        put("note", "Even splits")
                        put("noteUpdatedAt", 123)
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
            if (format >= 8) put("knowledgeNotes", empty)
        }.toString()
    }
}
