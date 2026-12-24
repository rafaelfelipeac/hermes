@file:Suppress("CyclomaticComplexMethod", "LongMethod", "ReturnCount")

package com.rafaelfelipeac.hermes.features.backup.data

import android.util.Log
import com.rafaelfelipeac.hermes.features.backup.BACKUP_IMPORT_LOG_TAG
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupCategoryRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupChallengeProgressEntryRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupChallengeRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError.INVALID_FIELD_VALUE
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError.INVALID_REFERENCE
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError.MISSING_REQUIRED_SECTION
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult.Failure
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult.Success
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupPersonalRecordEntryRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupPersonalRecordFamilyRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupSettingsRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupSnapshot
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupUserActionRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupWorkoutRecord
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeLifecycle
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeTargetType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

internal object BackupV5Decoder {
    fun decode(
        root: JsonObject,
        schemaVersion: Int = BackupJsonCodec.SCHEMA_VERSION_V5,
    ): BackupDecodeResult {
        val exportedAt =
            root.stringOrNull(KEY_EXPORTED_AT)
                ?: return Failure(INVALID_FIELD_VALUE)

        val challengesJson =
            root.arrayOrNull(KEY_CHALLENGES)
                ?: return Failure(root.requiredArrayError(KEY_CHALLENGES))

        val challengeProgressEntriesJson =
            root.arrayOrNull(KEY_CHALLENGE_PROGRESS_ENTRIES)
                ?: return Failure(root.requiredArrayError(KEY_CHALLENGE_PROGRESS_ENTRIES))

        val workoutsJson =
            root.arrayOrNull(KEY_WORKOUTS)
                ?: return Failure(root.requiredArrayError(KEY_WORKOUTS))

        val categoriesJson =
            root.arrayOrNull(KEY_CATEGORIES)
                ?: return Failure(root.requiredArrayError(KEY_CATEGORIES))

        val personalRecordFamiliesJson =
            root.arrayOrNull(KEY_PERSONAL_RECORD_FAMILIES)
                ?: return Failure(root.requiredArrayError(KEY_PERSONAL_RECORD_FAMILIES))

        val personalRecordEntriesJson =
            root.arrayOrNull(KEY_PERSONAL_RECORD_ENTRIES)
                ?: return Failure(root.requiredArrayError(KEY_PERSONAL_RECORD_ENTRIES))

        val userActionsJson =
            root.arrayOrNull(KEY_USER_ACTIONS)
                ?: return Failure(root.requiredArrayError(KEY_USER_ACTIONS))

        val challenges =
            challengesJson.mapOrNull { decodeChallenge(it, schemaVersion) }
                ?: return Failure(INVALID_FIELD_VALUE)

        val challengeProgressEntries =
            challengeProgressEntriesJson.mapOrNull(::decodeChallengeProgressEntry)
                ?: return Failure(INVALID_FIELD_VALUE)

        val workouts =
            workoutsJson.mapOrNull(::decodeWorkout)
                ?: return Failure(INVALID_FIELD_VALUE)

        val categories =
            categoriesJson.mapOrNull(::decodeCategory)
                ?: return Failure(INVALID_FIELD_VALUE)

        val personalRecordFamilies =
            personalRecordFamiliesJson.mapOrNull(::decodePersonalRecordFamily)
                ?: return Failure(INVALID_FIELD_VALUE)

        val personalRecordEntries =
            personalRecordEntriesJson.mapOrNull(::decodePersonalRecordEntry)
                ?: return Failure(INVALID_FIELD_VALUE)

        val userActions =
            userActionsJson.mapOrNull(::decodeUserAction)
                ?: return Failure(INVALID_FIELD_VALUE)

        val settings =
            root.objectOrNull(KEY_SETTINGS)?.let(::decodeSettings)
                ?: run {
                    if (root.containsKey(KEY_SETTINGS)) {
                        return Failure(INVALID_FIELD_VALUE)
                    }
                    null
                }

        val challengeIds = challenges.map { it.id }.toSet()
        val categoryIds = categories.map { it.id }.toSet()
        challenges.forEach { challenge ->
            if (runCatching { ChallengeTargetType.valueOf(challenge.targetType) }.isFailure) {
                return Failure(INVALID_FIELD_VALUE)
            }
            if (challenge.targetQuantity <= 0L) return Failure(INVALID_FIELD_VALUE)
            if (runCatching { ChallengeLifecycle.valueOf(challenge.lifecycle) }.isFailure) {
                return Failure(INVALID_FIELD_VALUE)
            }
            try {
                val startDate = LocalDate.parse(challenge.startDate)
                val endDate = LocalDate.parse(challenge.endDate)
                if (startDate.isAfter(endDate)) return Failure(INVALID_FIELD_VALUE)
                if (challenge.targetType == ChallengeTargetType.DAILY.name) {
                    val periodDays = ChronoUnit.DAYS.between(startDate, endDate) + 1
                    Math.multiplyExact(challenge.targetQuantity, periodDays)
                }
                Instant.parse(challenge.createdAt)
                Instant.parse(challenge.updatedAt)
                challenge.archivedAt?.let(Instant::parse)
            } catch (_: DateTimeParseException) {
                return Failure(INVALID_FIELD_VALUE)
            } catch (_: ArithmeticException) {
                return Failure(INVALID_FIELD_VALUE)
            }
            if (challenge.lifecycle == ChallengeLifecycle.ACTIVE.name && challenge.archivedAt != null) {
                return Failure(INVALID_FIELD_VALUE)
            }
            if (challenge.lifecycle == ChallengeLifecycle.ARCHIVED.name && challenge.archivedAt == null) {
                return Failure(INVALID_FIELD_VALUE)
            }
            if (challenge.categoryId != null && challenge.categoryId !in categoryIds) {
                Log.e(
                    BACKUP_IMPORT_LOG_TAG,
                    LOG_MISSING_CHALLENGE_CATEGORY_FORMAT.format(
                        challenge.id,
                        challenge.categoryId,
                        categoryIds.size,
                    ),
                )
                return Failure(INVALID_REFERENCE)
            }
        }

        challengeProgressEntries.forEach { entry ->
            if (entry.quantity <= 0L) return Failure(INVALID_FIELD_VALUE)
            if (entry.challengeId !in challengeIds) {
                Log.e(
                    BACKUP_IMPORT_LOG_TAG,
                    LOG_MISSING_PROGRESS_CHALLENGE_FORMAT.format(
                        entry.id,
                        entry.challengeId,
                        challengeIds.size,
                    ),
                )
                return Failure(INVALID_REFERENCE)
            }

            val challenge = challenges.first { it.id == entry.challengeId }
            try {
                val entryDate = LocalDate.parse(entry.entryDate)
                val challengeStartDate = LocalDate.parse(challenge.startDate)
                val challengeEndDate = LocalDate.parse(challenge.endDate)
                Instant.parse(entry.occurredAt)
                Instant.parse(entry.createdAt)
                Instant.parse(entry.updatedAt)
                if (entryDate !in challengeStartDate..challengeEndDate) {
                    return Failure(INVALID_FIELD_VALUE)
                }
            } catch (_: DateTimeParseException) {
                return Failure(INVALID_FIELD_VALUE)
            }
        }

        return Success(
            snapshot =
                BackupSnapshot(
                    schemaVersion = schemaVersion,
                    exportedAt = exportedAt,
                    appVersion = root.stringOrNull(KEY_APP_VERSION),
                    challenges = challenges,
                    challengeProgressEntries = challengeProgressEntries,
                    workouts = workouts,
                    categories = categories,
                    personalRecordFamilies = personalRecordFamilies,
                    personalRecordEntries = personalRecordEntries,
                    userActions = userActions,
                    settings = settings,
                ),
        )
    }

    private fun decodeChallenge(
        element: JsonElement,
        schemaVersion: Int,
    ): BackupChallengeRecord? {
        val obj = element as? JsonObject ?: return null
        val categoryId =
            when {
                schemaVersion < BackupJsonCodec.SCHEMA_VERSION_V6 -> null
                !obj.containsKey(KEY_CATEGORY_ID) -> return null
                obj[KEY_CATEGORY_ID] is JsonNull -> null
                else -> obj.longOrNull(KEY_CATEGORY_ID) ?: return null
            }

        return BackupChallengeRecord(
            id = obj.longOrNull(KEY_ID) ?: return null,
            categoryId = categoryId,
            title = obj.stringOrNull(KEY_TITLE) ?: return null,
            description = obj.stringOrNull(KEY_DESCRIPTION),
            targetType = obj.stringOrNull(KEY_TARGET_TYPE) ?: return null,
            targetQuantity = obj.longOrNull(KEY_TARGET_QUANTITY) ?: return null,
            startDate = obj.stringOrNull(KEY_START_DATE) ?: return null,
            endDate = obj.stringOrNull(KEY_END_DATE) ?: return null,
            lifecycle = obj.stringOrNull(KEY_LIFECYCLE) ?: return null,
            archivedAt = obj.stringOrNull(KEY_ARCHIVED_AT),
            createdAt = obj.stringOrNull(KEY_CREATED_AT) ?: return null,
            updatedAt = obj.stringOrNull(KEY_UPDATED_AT) ?: return null,
        )
    }

    private fun decodeChallengeProgressEntry(element: JsonElement): BackupChallengeProgressEntryRecord? {
        val obj = element as? JsonObject ?: return null

        return BackupChallengeProgressEntryRecord(
            id = obj.longOrNull(KEY_ID) ?: return null,
            challengeId = obj.longOrNull(KEY_CHALLENGE_ID) ?: return null,
            quantity = obj.longOrNull(KEY_VALUE) ?: return null,
            entryDate = obj.stringOrNull(KEY_ENTRY_DATE) ?: return null,
            occurredAt = obj.stringOrNull(KEY_OCCURRED_AT) ?: return null,
            createdAt = obj.stringOrNull(KEY_CREATED_AT) ?: return null,
            updatedAt = obj.stringOrNull(KEY_UPDATED_AT) ?: return null,
        )
    }

    private fun decodeWorkout(element: JsonElement): BackupWorkoutRecord? {
        val obj = element as? JsonObject ?: return null

        return BackupWorkoutRecord(
            id = obj.longOrNull(KEY_ID) ?: return null,
            weekStartDate = obj.stringOrNull(KEY_WEEK_START_DATE) ?: return null,
            dayOfWeek = obj.intOrNull(KEY_DAY_OF_WEEK),
            timeSlot = obj.stringOrNull(KEY_TIME_SLOT),
            sortOrder = obj.intOrNull(KEY_SORT_ORDER) ?: return null,
            eventType = obj.stringOrNull(KEY_EVENT_TYPE) ?: return null,
            type = obj.stringOrNull(KEY_TYPE) ?: return null,
            description = obj.stringOrNull(KEY_DESCRIPTION) ?: return null,
            isCompleted = obj.booleanOrNull(KEY_IS_COMPLETED) ?: return null,
            categoryId = obj.longOrNull(KEY_CATEGORY_ID),
            note = obj.stringOrNull(KEY_NOTE),
            noteUpdatedAt = obj.longOrNull(KEY_NOTE_UPDATED_AT),
        )
    }

    private fun decodeCategory(element: JsonElement): BackupCategoryRecord? {
        val obj = element as? JsonObject ?: return null

        return BackupCategoryRecord(
            id = obj.longOrNull(KEY_ID) ?: return null,
            name = obj.stringOrNull(KEY_NAME) ?: return null,
            colorId = obj.stringOrNull(KEY_COLOR_ID) ?: return null,
            sortOrder = obj.intOrNull(KEY_SORT_ORDER) ?: return null,
            isHidden = obj.booleanOrNull(KEY_IS_HIDDEN) ?: return null,
            isSystem = obj.booleanOrNull(KEY_IS_SYSTEM) ?: return null,
        )
    }

    private fun decodePersonalRecordFamily(element: JsonElement): BackupPersonalRecordFamilyRecord? {
        val obj = element as? JsonObject ?: return null

        return BackupPersonalRecordFamilyRecord(
            id = obj.longOrNull(KEY_ID) ?: return null,
            categoryId = obj.longOrNull(KEY_CATEGORY_ID),
            title = obj.stringOrNull(KEY_TITLE) ?: return null,
            metricType = obj.stringOrNull(KEY_METRIC_TYPE) ?: return null,
            defaultUnit = obj.stringOrNull(KEY_DEFAULT_UNIT) ?: return null,
            comparisonRule = obj.stringOrNull(KEY_COMPARISON_RULE) ?: return null,
            manualCurrentEntryId = obj.longOrNull(KEY_MANUAL_CURRENT_ENTRY_ID),
            sortOrder = obj.intOrNull(KEY_SORT_ORDER) ?: return null,
            createdAt = obj.stringOrNull(KEY_CREATED_AT) ?: return null,
            updatedAt = obj.stringOrNull(KEY_UPDATED_AT) ?: return null,
        )
    }

    private fun decodePersonalRecordEntry(element: JsonElement): BackupPersonalRecordEntryRecord? {
        val obj = element as? JsonObject ?: return null

        return BackupPersonalRecordEntryRecord(
            id = obj.longOrNull(KEY_ID) ?: return null,
            familyId = obj.longOrNull(KEY_FAMILY_ID) ?: return null,
            value = obj.doubleOrNull(KEY_VALUE) ?: return null,
            unit = obj.stringOrNull(KEY_UNIT) ?: return null,
            customUnitLabel = obj.stringOrNull(KEY_CUSTOM_UNIT_LABEL),
            recordDate = obj.stringOrNull(KEY_RECORD_DATE) ?: return null,
            note = obj.stringOrNull(KEY_NOTE),
            createdAt = obj.stringOrNull(KEY_CREATED_AT) ?: return null,
            updatedAt = obj.stringOrNull(KEY_UPDATED_AT) ?: return null,
        )
    }

    private fun decodeUserAction(element: JsonElement): BackupUserActionRecord? {
        val obj = element as? JsonObject ?: return null

        return BackupUserActionRecord(
            id = obj.longOrNull(KEY_ID) ?: return null,
            actionType = obj.stringOrNull(KEY_ACTION_TYPE) ?: return null,
            entityType = obj.stringOrNull(KEY_ENTITY_TYPE) ?: return null,
            entityId = obj.longOrNull(KEY_ENTITY_ID),
            metadata = obj.stringOrNull(KEY_METADATA),
            timestamp = obj.longOrNull(KEY_TIMESTAMP) ?: return null,
        )
    }

    private fun decodeSettings(obj: JsonObject): BackupSettingsRecord? {
        return BackupSettingsRecord(
            themeMode = obj.stringOrNull(KEY_THEME_MODE) ?: return null,
            languageTag = obj.stringOrNull(KEY_LANGUAGE_TAG) ?: return null,
            slotModePolicy = obj.stringOrNull(KEY_SLOT_MODE_POLICY) ?: return null,
            weekStartDay = obj.stringOrNull(KEY_WEEK_START_DAY) ?: return null,
            distanceUnit = obj.stringOrNull(KEY_DISTANCE_UNIT) ?: return null,
            paceUnit = obj.stringOrNull(KEY_PACE_UNIT) ?: return null,
            weightUnit = obj.stringOrNull(KEY_WEIGHT_UNIT) ?: return null,
        )
    }

    private fun JsonObject.stringOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.intOrNull(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.longOrNull(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.booleanOrNull(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.doubleOrNull(key: String): Double? {
        return (this[key] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
    }

    private fun JsonObject.arrayOrNull(key: String): JsonArray? = this[key] as? JsonArray

    private fun JsonObject.requiredArrayError(key: String): BackupDecodeError {
        return if (containsKey(key)) {
            INVALID_FIELD_VALUE
        } else {
            MISSING_REQUIRED_SECTION
        }
    }

    private fun JsonObject.objectOrNull(key: String): JsonObject? = this[key] as? JsonObject

    private fun <T> JsonArray.mapOrNull(transform: (JsonElement) -> T?): List<T>? {
        val mapped = mutableListOf<T>()

        for (element in this) {
            val value = transform(element) ?: return null
            mapped += value
        }

        return mapped
    }
}

private const val LOG_MISSING_CHALLENGE_CATEGORY_FORMAT =
    "Invalid reference; relation=challenge.category, challengeId=%d, categoryId=%d, availableCategories=%d"
private const val LOG_MISSING_PROGRESS_CHALLENGE_FORMAT =
    "Invalid reference; relation=challengeProgress.challenge, entryId=%d, challengeId=%d, availableChallenges=%d"
