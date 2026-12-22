package com.rafaelfelipeac.hermes.features.backup.data

import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupCategoryRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupChallengeProgressEntryRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupChallengeRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupPersonalRecordEntryRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupPersonalRecordFamilyRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupSettingsRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupSnapshot
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupUserActionRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupWorkoutRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonCodecTest {
    @Test
    fun encodeDecode_v5RoundTrip_preservesUncategorizedChallenge() {
        val restored = roundTripChallengeSnapshot(schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V5, categoryId = null)

        assertEquals(null, restored.challenges.single().categoryId)
        assertEquals(1L, restored.challengeProgressEntries.single().challengeId)
    }

    @Test
    fun encodeDecode_v6RoundTrip_preservesChallengeCategoryAssignment() {
        val restored = roundTripChallengeSnapshot(schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V6, categoryId = 7L)

        assertEquals(7L, restored.challenges.single().categoryId)
        assertEquals(1L, restored.challengeProgressEntries.single().challengeId)
    }

    @Test
    fun encodeDecode_v6RoundTrip_preservesUncategorizedChallenge() {
        val restored = roundTripChallengeSnapshot(schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V6, categoryId = null)

        assertEquals(null, restored.challenges.single().categoryId)
    }

    @Test
    fun encodeDecode_v7RoundTrip_preservesDynamicColorPreference() {
        val snapshot =
            challengeSnapshot(BackupJsonCodec.SCHEMA_VERSION_V7, categoryId = null).copy(
                settings =
                    BackupSettingsRecord(
                        themeMode = "SYSTEM",
                        languageTag = "en",
                        slotModePolicy = "AUTO_WHEN_MULTIPLE",
                        weekStartDay = "MONDAY",
                        distanceUnit = "KILOMETERS",
                        paceUnit = "MIN_PER_KM",
                        weightUnit = "KILOGRAMS",
                        useDynamicColor = true,
                    ),
            )

        val decoded = BackupJsonCodec.decode(BackupJsonCodec.encode(snapshot))

        assertTrue(decoded is BackupDecodeResult.Success)
        assertEquals(true, (decoded as BackupDecodeResult.Success).snapshot.settings?.useDynamicColor)
    }

    @Test
    fun decode_v6Settings_defaultsDynamicColorToFalse() {
        val snapshot =
            challengeSnapshot(BackupJsonCodec.SCHEMA_VERSION_V6, categoryId = null).copy(
                settings =
                    BackupSettingsRecord(
                        themeMode = "SYSTEM",
                        languageTag = "en",
                        slotModePolicy = "AUTO_WHEN_MULTIPLE",
                        weekStartDay = "MONDAY",
                        distanceUnit = "KILOMETERS",
                        paceUnit = "MIN_PER_KM",
                        weightUnit = "KILOGRAMS",
                    ),
            )

        val decoded = BackupJsonCodec.decode(BackupJsonCodec.encode(snapshot))

        assertTrue(decoded is BackupDecodeResult.Success)
        assertEquals(false, (decoded as BackupDecodeResult.Success).snapshot.settings?.useDynamicColor)
    }

    @Test
    fun decode_v7SettingsMissingDynamicColor_returnsInvalidFieldValue() {
        val raw =
            """
            {
              "schemaVersion": 7,
              "exportedAt": "2026-09-02T12:00:00Z",
              "challenges": [],
              "challengeProgressEntries": [],
              "workouts": [],
              "categories": [],
              "personalRecordFamilies": [],
              "personalRecordEntries": [],
              "userActions": [],
              "settings": {
                "themeMode": "SYSTEM",
                "languageTag": "en",
                "slotModePolicy": "AUTO_WHEN_MULTIPLE",
                "weekStartDay": "MONDAY",
                "distanceUnit": "KILOMETERS",
                "paceUnit": "MIN_PER_KM",
                "weightUnit": "KILOGRAMS"
              }
            }
            """.trimIndent()

        val result = BackupJsonCodec.decode(raw)

        assertEquals(BackupDecodeResult.Failure(BackupDecodeError.INVALID_FIELD_VALUE), result)
    }

    @Test
    fun decode_v5DailyChallengeWithMalformedDate_returnsInvalidFieldValue() {
        val raw =
            """
            {
              "schemaVersion": 5,
              "exportedAt": "2026-09-02T12:00:00Z",
              "challenges": [{
                "id": 1,
                "title": "Invalid dates",
                "targetType": "DAILY",
                "targetQuantity": 1,
                "startDate": "not-a-date",
                "endDate": "2026-09-03",
                "lifecycle": "ACTIVE",
                "archivedAt": null,
                "createdAt": "2026-09-02T12:00:00Z",
                "updatedAt": "2026-09-02T12:00:00Z"
              }],
              "challengeProgressEntries": [],
              "workouts": [],
              "categories": [],
              "personalRecordFamilies": [],
              "personalRecordEntries": [],
              "userActions": []
            }
            """.trimIndent()

        val result = BackupJsonCodec.decode(raw)

        assertEquals(BackupDecodeResult.Failure(BackupDecodeError.INVALID_FIELD_VALUE), result)
    }

    @Test
    fun decode_v6ChallengeWithMalformedCategoryId_returnsInvalidFieldValue() {
        val encoded = BackupJsonCodec.encode(challengeSnapshot(BackupJsonCodec.SCHEMA_VERSION_V6, categoryId = 7L))
        val malformed = encoded.replace(Regex("\"categoryId\"\\s*:\\s*7"), "\"categoryId\": \"run\"")

        val result = BackupJsonCodec.decode(malformed)

        assertEquals(BackupDecodeResult.Failure(BackupDecodeError.INVALID_FIELD_VALUE), result)
    }

    @Test
    @Suppress("LongMethod")
    fun encodeDecode_roundTrip_preservesCoreFields() {
        val snapshot =
            BackupSnapshot(
                schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V7,
                exportedAt = "2026-02-25T10:00:00Z",
                appVersion = "1.3.0",
                workouts =
                    listOf(
                        BackupWorkoutRecord(
                            id = 10L,
                            weekStartDate = "2026-02-23",
                            dayOfWeek = 1,
                            timeSlot = "MORNING",
                            sortOrder = 0,
                            eventType = "WORKOUT",
                            type = "Run",
                            description = "Easy run",
                            isCompleted = false,
                            categoryId = 1L,
                            note = "Felt strong after the first interval.",
                            noteUpdatedAt = 1772013600000L,
                        ),
                        BackupWorkoutRecord(
                            id = 11L,
                            weekStartDate = "2026-03-02",
                            dayOfWeek = 6,
                            timeSlot = null,
                            sortOrder = 0,
                            eventType = "RACE_EVENT",
                            type = "Race day",
                            description = "Half marathon",
                            isCompleted = false,
                            categoryId = 1L,
                        ),
                    ),
                categories =
                    listOf(
                        BackupCategoryRecord(
                            id = 1L,
                            name = "Run",
                            colorId = "COLOR_RUN",
                            sortOrder = 0,
                            isHidden = false,
                            isSystem = true,
                        ),
                    ),
                personalRecordFamilies =
                    listOf(
                        BackupPersonalRecordFamilyRecord(
                            id = 200L,
                            categoryId = 1L,
                            title = "5K PR",
                            metricType = "DISTANCE",
                            defaultUnit = "MILE",
                            comparisonRule = "LOWER_IS_BETTER",
                            manualCurrentEntryId = 300L,
                            sortOrder = 0,
                            createdAt = "2026-02-25T10:00:00Z",
                            updatedAt = "2026-02-26T10:00:00Z",
                        ),
                    ),
                personalRecordEntries =
                    listOf(
                        BackupPersonalRecordEntryRecord(
                            id = 300L,
                            familyId = 200L,
                            value = 20.5,
                            unit = "MILE",
                            customUnitLabel = null,
                            recordDate = "2026-02-24",
                            note = "All-out effort",
                            createdAt = "2026-02-25T10:15:00Z",
                            updatedAt = "2026-02-26T10:15:00Z",
                        ),
                    ),
                userActions =
                    listOf(
                        BackupUserActionRecord(
                            id = 100L,
                            actionType = "CREATE_WORKOUT",
                            entityType = "WORKOUT",
                            entityId = 10L,
                            metadata = "{\"new_type\":\"Run\"}",
                            timestamp = 1_772_040_000_000L,
                        ),
                    ),
                settings =
                    BackupSettingsRecord(
                        themeMode = "DARK",
                        languageTag = "en",
                        slotModePolicy = "AUTO_WHEN_MULTIPLE",
                        weekStartDay = "WEDNESDAY",
                        distanceUnit = "MILES",
                        paceUnit = "MIN_PER_MI",
                        weightUnit = "POUNDS",
                    ),
            )

        val encoded = BackupJsonCodec.encode(snapshot)
        val decoded = BackupJsonCodec.decode(encoded)

        assertTrue(decoded is BackupDecodeResult.Success)
        val restored = (decoded as BackupDecodeResult.Success).snapshot
        assertEquals(snapshot.schemaVersion, restored.schemaVersion)
        assertEquals(snapshot.exportedAt, restored.exportedAt)
        assertEquals(snapshot.appVersion, restored.appVersion)
        assertEquals("WORKOUT", restored.workouts.first().eventType)
        assertEquals("RACE_EVENT", restored.workouts.last().eventType)
        assertEquals(snapshot.categories.single().name, restored.categories.single().name)
        assertEquals(snapshot.personalRecordFamilies.single().title, restored.personalRecordFamilies.single().title)
        assertEquals(snapshot.workouts.first().note, restored.workouts.first().note)
        assertEquals(snapshot.workouts.first().noteUpdatedAt, restored.workouts.first().noteUpdatedAt)
        assertEquals(snapshot.personalRecordEntries.single().note, restored.personalRecordEntries.single().note)
        assertEquals(snapshot.userActions.single().actionType, restored.userActions.single().actionType)
        assertEquals(snapshot.settings?.slotModePolicy, restored.settings?.slotModePolicy)
        assertEquals(snapshot.settings?.weekStartDay, restored.settings?.weekStartDay)
        assertEquals(snapshot.settings?.distanceUnit, restored.settings?.distanceUnit)
        assertEquals(snapshot.settings?.paceUnit, restored.settings?.paceUnit)
        assertEquals(snapshot.settings?.weightUnit, restored.settings?.weightUnit)
    }

    private fun roundTripChallengeSnapshot(
        schemaVersion: Int,
        categoryId: Long?,
    ): BackupSnapshot {
        val decoded = BackupJsonCodec.decode(BackupJsonCodec.encode(challengeSnapshot(schemaVersion, categoryId)))

        assertTrue(decoded is BackupDecodeResult.Success)
        return (decoded as BackupDecodeResult.Success).snapshot
    }

    private fun challengeSnapshot(
        schemaVersion: Int,
        categoryId: Long?,
    ): BackupSnapshot {
        return BackupSnapshot(
            schemaVersion = schemaVersion,
            exportedAt = "2026-09-02T12:00:00Z",
            challenges =
                listOf(
                    BackupChallengeRecord(
                        id = 1L,
                        categoryId = categoryId,
                        title = "September consistency",
                        description = null,
                        targetType = "TOTAL",
                        targetQuantity = 30L,
                        startDate = "2026-09-01",
                        endDate = "2026-09-30",
                        lifecycle = "ACTIVE",
                        archivedAt = null,
                        createdAt = "2026-09-01T12:00:00Z",
                        updatedAt = "2026-09-02T12:00:00Z",
                    ),
                ),
            challengeProgressEntries =
                listOf(
                    BackupChallengeProgressEntryRecord(
                        id = 10L,
                        challengeId = 1L,
                        quantity = 3L,
                        entryDate = "2026-09-02",
                        occurredAt = "2026-09-02T12:00:00Z",
                        createdAt = "2026-09-02T12:00:00Z",
                        updatedAt = "2026-09-02T12:00:00Z",
                    ),
                ),
            workouts = emptyList(),
            categories =
                categoryId?.let {
                    listOf(
                        BackupCategoryRecord(
                            id = it,
                            name = "Run",
                            colorId = "COLOR_RUN",
                            sortOrder = 0,
                            isHidden = false,
                            isSystem = true,
                        ),
                    )
                }.orEmpty(),
            personalRecordFamilies = emptyList(),
            personalRecordEntries = emptyList(),
            userActions = emptyList(),
        )
    }

    @Test
    fun decode_v2Backup_withRaceEventCompatibleData_stillWorks() {
        val raw =
            """
            {
              "schemaVersion": 2,
              "exportedAt": "2026-02-25T10:00:00Z",
              "workouts": [
                {
                  "id": 10,
                  "weekStartDate": "2026-02-23",
                  "dayOfWeek": 1,
                  "timeSlot": "MORNING",
                  "sortOrder": 0,
                  "eventType": "RACE_EVENT",
                  "type": "Race day",
                  "description": "Half marathon",
                  "isCompleted": false,
                  "categoryId": 1
                }
              ],
              "categories": [],
              "userActions": []
            }
            """.trimIndent()

        val result = BackupJsonCodec.decode(raw)

        assertTrue(result is BackupDecodeResult.Success)
        assertEquals("RACE_EVENT", (result as BackupDecodeResult.Success).snapshot.workouts.single().eventType)
    }

    @Test
    fun decode_missingRequiredSection_returnsMissingRequiredSection() {
        val raw =
            """
            {
              "schemaVersion": 1,
              "exportedAt": "2026-02-25T10:00:00Z",
              "categories": [],
              "userActions": []
            }
            """.trimIndent()

        val result = BackupJsonCodec.decode(raw)

        assertTrue(result is BackupDecodeResult.Failure)
        assertEquals(
            BackupDecodeError.MISSING_REQUIRED_SECTION,
            (result as BackupDecodeResult.Failure).error,
        )
    }

    @Test
    fun decode_v1Settings_defaultsWeekStartDayToMonday() {
        val raw =
            """
            {
              "schemaVersion": 1,
              "exportedAt": "2026-02-25T10:00:00Z",
              "workouts": [],
              "categories": [],
              "userActions": [],
              "settings": {
                "themeMode": "SYSTEM",
                "languageTag": "en",
                "slotModePolicy": "AUTO_WHEN_MULTIPLE"
              }
            }
            """.trimIndent()

        val result = BackupJsonCodec.decode(raw)

        assertTrue(result is BackupDecodeResult.Success)
        assertEquals(
            "MONDAY",
            (result as BackupDecodeResult.Success).snapshot.settings?.weekStartDay,
        )
    }

    @Test
    fun decode_v3DefaultsMissingPersonalRecordsAndUnitPreferences() {
        val raw =
            """
            {
              "schemaVersion": 3,
              "exportedAt": "2026-02-25T10:00:00Z",
              "workouts": [],
              "categories": [],
              "userActions": [],
              "settings": {
                "themeMode": "SYSTEM",
                "languageTag": "en",
                "slotModePolicy": "AUTO_WHEN_MULTIPLE",
                "weekStartDay": "FRIDAY"
              }
            }
            """.trimIndent()

        val result = BackupJsonCodec.decode(raw)

        assertTrue(result is BackupDecodeResult.Success)
        val snapshot = (result as BackupDecodeResult.Success).snapshot
        assertTrue(snapshot.personalRecordFamilies.isEmpty())
        assertTrue(snapshot.personalRecordEntries.isEmpty())
        assertEquals("KILOMETERS", snapshot.settings?.distanceUnit)
        assertEquals("MIN_PER_KM", snapshot.settings?.paceUnit)
        assertEquals("KILOGRAMS", snapshot.settings?.weightUnit)
    }

    @Test
    fun decode_unknownFutureSchema_returnsUnsupportedSchema() {
        val raw =
            """
            {
              "schemaVersion": 8,
              "exportedAt": "2026-02-25T10:00:00Z",
              "workouts": [],
              "categories": [],
              "userActions": []
            }
            """.trimIndent()

        val result = BackupJsonCodec.decode(raw)

        assertTrue(result is BackupDecodeResult.Failure)
        assertEquals(
            BackupDecodeError.UNSUPPORTED_SCHEMA_VERSION,
            (result as BackupDecodeResult.Failure).error,
        )
    }

    @Test
    fun decode_workoutsWrongType_returnsInvalidFieldValue() {
        val raw =
            """
            {
              "schemaVersion": 2,
              "exportedAt": "2026-02-25T10:00:00Z",
              "workouts": {},
              "categories": [],
              "userActions": []
            }
            """.trimIndent()

        val result = BackupJsonCodec.decode(raw)

        assertTrue(result is BackupDecodeResult.Failure)
        assertEquals(
            BackupDecodeError.INVALID_FIELD_VALUE,
            (result as BackupDecodeResult.Failure).error,
        )
    }

    @Test
    fun decode_settingsWrongType_returnsInvalidFieldValue() {
        val raw =
            """
            {
              "schemaVersion": 2,
              "exportedAt": "2026-02-25T10:00:00Z",
              "workouts": [],
              "categories": [],
              "userActions": [],
              "settings": []
            }
            """.trimIndent()

        val result = BackupJsonCodec.decode(raw)

        assertTrue(result is BackupDecodeResult.Failure)
        assertEquals(
            BackupDecodeError.INVALID_FIELD_VALUE,
            (result as BackupDecodeResult.Failure).error,
        )
    }
}
