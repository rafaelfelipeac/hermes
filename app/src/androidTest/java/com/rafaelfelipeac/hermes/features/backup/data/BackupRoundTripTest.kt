package com.rafaelfelipeac.hermes.features.backup.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelfelipeac.hermes.core.database.HermesDatabase
import com.rafaelfelipeac.hermes.core.useraction.data.local.UserActionEntity
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_TYPE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.WEEK_START_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataSerializer
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult
import com.rafaelfelipeac.hermes.features.backup.domain.repository.ImportBackupResult
import com.rafaelfelipeac.hermes.features.categories.data.local.CategoryEntity
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_RUN
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_SWIM
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.RUN_ID
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.SWIM_ID
import com.rafaelfelipeac.hermes.features.challenges.data.local.ChallengeEntity
import com.rafaelfelipeac.hermes.features.challenges.data.local.ChallengeProgressEntryEntity
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeLifecycle
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeTargetType
import com.rafaelfelipeac.hermes.features.knowledge.data.local.KnowledgeNoteEntity
import com.rafaelfelipeac.hermes.features.personalrecords.data.local.PersonalRecordEntryEntity
import com.rafaelfelipeac.hermes.features.personalrecords.data.local.PersonalRecordFamilyEntity
import com.rafaelfelipeac.hermes.features.personalrecords.domain.model.PersonalRecordComparisonRule
import com.rafaelfelipeac.hermes.features.personalrecords.domain.model.PersonalRecordMetricType
import com.rafaelfelipeac.hermes.features.personalrecords.domain.model.PersonalRecordUnit
import com.rafaelfelipeac.hermes.features.settings.data.settingsDataStore
import com.rafaelfelipeac.hermes.features.settings.domain.model.AppLanguage
import com.rafaelfelipeac.hermes.features.settings.domain.model.DistanceUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.PaceUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.SettingsSnapshot
import com.rafaelfelipeac.hermes.features.settings.domain.model.SlotModePolicy
import com.rafaelfelipeac.hermes.features.settings.domain.model.ThemeMode
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeightUnit
import com.rafaelfelipeac.hermes.features.weeklytraining.data.local.WorkoutEntity
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.TimeSlot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private const val APP_VERSION = "round-trip"

@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val source = Room.inMemoryDatabaseBuilder(context, HermesDatabase::class.java).build()
    private val target = Room.inMemoryDatabaseBuilder(context, HermesDatabase::class.java).build()
    private val settings = BackupSettingsDataSource(context)

    @After
    fun tearDown() {
        source.close()
        target.close()
    }

    @Test
    fun v8_replacesExistingDataAndPreservesLinkedRecordsOnReexport() =
        runTest {
            val previous = context.settingsDataStore.data.first()
            try {
                seed(source, CategoryEntity(RUN_ID, "Run", COLOR_RUN, 1, false, true))
                seed(target, CategoryEntity(SWIM_ID, "Swim", COLOR_SWIM, 2, true, true))
                val preferences =
                    SettingsSnapshot(
                        themeMode = ThemeMode.DARK,
                        useDynamicColor = true,
                        language = AppLanguage.PORTUGUESE_BRAZIL,
                        slotModePolicy = SlotModePolicy.ALWAYS_SHOW,
                        weekStartDay = WeekStartDay.WEDNESDAY,
                        distanceUnit = DistanceUnit.MILES,
                        paceUnit = PaceUnit.MIN_PER_MI,
                        weightUnit = WeightUnit.POUNDS,
                    )
                settings.replace(preferences)
                val raw = repository(source).exportBackupJson(APP_VERSION).getOrThrow()
                val exported = (BackupJsonCodec.decode(raw) as BackupDecodeResult.Success).snapshot
                assertEquals(8, exported.schemaVersion)
                context.settingsDataStore.edit { it.clear() }

                val destination = repository(target)
                val result = destination.importBackupJson(raw)

                assertEquals(
                    ImportBackupResult.Success(
                        schemaVersion = 8,
                        challengesCount = 1,
                        challengeProgressEntriesCount = 1,
                        workoutsCount = 2,
                        categoriesCount = 1,
                        userActionsCount = 1,
                        settingsImported = true,
                    ),
                    result,
                )
                assertRestoredRows()
                assertEquals(preferences, settings.snapshot())
                val restored = destination.exportBackupJson(APP_VERSION).getOrThrow()
                val reexported = (BackupJsonCodec.decode(restored) as BackupDecodeResult.Success).snapshot
                assertEquals(
                    exported.copy(workouts = exported.workouts.sortedBy { it.id }),
                    reexported.copy(exportedAt = exported.exportedAt, workouts = reexported.workouts.sortedBy { it.id }),
                )
            } finally {
                context.settingsDataStore.updateData { previous }
            }
        }

    private fun repository(database: HermesDatabase) =
        BackupRepositoryImpl(
            database = database,
            challengeDao = database.challengeDao(),
            workoutDao = database.workoutDao(),
            categoryDao = database.categoryDao(),
            userActionDao = database.userActionDao(),
            personalRecordDao = database.personalRecordDao(),
            settingsDataSource = settings,
        )

    private suspend fun assertRestoredRows() {
        assertEquals(source.categoryDao().getCategories(), target.categoryDao().getCategories())
        assertEquals(source.challengeDao().getAllChallenges(), target.challengeDao().getAllChallenges())
        assertEquals(source.challengeDao().getAllProgressEntries(), target.challengeDao().getAllProgressEntries())
        assertEquals(source.personalRecordDao().getFamilies(), target.personalRecordDao().getFamilies())
        assertEquals(source.personalRecordDao().getEntries(), target.personalRecordDao().getEntries())
        assertEquals(source.workoutDao().getAll().sortedBy { it.id }, target.workoutDao().getAll().sortedBy { it.id })
        assertEquals(source.knowledgeNoteDao().getAll(), target.knowledgeNoteDao().getAll())
        assertEquals(source.userActionDao().getAll(), target.userActionDao().getAll())
    }

    private suspend fun seed(
        database: HermesDatabase,
        category: CategoryEntity,
    ) {
        val day = LocalDate.of(2026, 9, 7)
        val id = category.id * 100
        val time = 1_788_777_600_123L + id
        database.categoryDao().insert(category)
        val workout =
            WorkoutEntity(
                id = id + 1,
                weekStartDate = day,
                dayOfWeek = 1,
                type = category.name,
                description = "Intervals",
                isCompleted = true,
                isRestDay = false,
                timeSlot = TimeSlot.MORNING.name,
                categoryId = category.id,
                note = "Easy finish",
                noteUpdatedAt = time,
                sortOrder = 3,
            )
        val race =
            workout.copy(
                id = id + 2,
                eventType = EventType.RACE_EVENT.name,
                description = "Race",
                note = "Even splits",
                noteUpdatedAt = time + 1,
                sortOrder = 4,
            )
        database.workoutDao().insertAll(listOf(workout, race))
        database.knowledgeNoteDao().insert(KnowledgeNoteEntity(id + 3, "Kit", "Spare laces", "NOTE", time, time + 2))
        database.userActionDao().insert(
            UserActionEntity(
                id = id + 4,
                actionType = UserActionType.UPDATE_NOTE.name,
                entityType = UserActionEntityType.WORKOUT.name,
                entityId = workout.id,
                metadata =
                    UserActionMetadataSerializer.toJson(
                        mapOf(WEEK_START_DATE to day.toString(), NEW_TYPE to workout.type),
                    ),
                timestamp = time + 3,
            ),
        )
        seedChallengeAndRecord(database, category.id, day, time, id)
    }

    private suspend fun seedChallengeAndRecord(
        database: HermesDatabase,
        categoryId: Long,
        day: LocalDate,
        time: Long,
        id: Long,
    ) {
        val challenge =
            ChallengeEntity(
                id = id + 5,
                categoryId = categoryId,
                title = "September",
                description = "Consistency",
                targetType = ChallengeTargetType.TOTAL,
                targetQuantity = 30L,
                startDate = day,
                endDate = day.plusDays(7),
                lifecycle = ChallengeLifecycle.ACTIVE,
                archivedAt = null,
                createdAt = time,
                updatedAt = time + 4,
            )
        database.challengeDao().insertChallenges(listOf(challenge))
        val progress = ChallengeProgressEntryEntity(id + 6, challenge.id, 7L, day, time, time + 1, time + 2)
        database.challengeDao().insertProgressEntries(listOf(progress))
        val family =
            PersonalRecordFamilyEntity(
                id = id + 7,
                categoryId = categoryId,
                title = "Longest session",
                metricType = PersonalRecordMetricType.DISTANCE,
                defaultUnit = PersonalRecordUnit.MILE,
                comparisonRule = PersonalRecordComparisonRule.MANUAL,
                manualCurrentEntryId = id + 8,
                sortOrder = 2,
                createdAt = time,
                updatedAt = time + 5,
            )
        database.personalRecordDao().insertFamily(family)
        database.personalRecordDao().insertEntry(
            PersonalRecordEntryEntity(
                id = checkNotNull(family.manualCurrentEntryId),
                familyId = family.id,
                value = 12.75,
                unit = PersonalRecordUnit.MILE,
                customUnitLabel = null,
                recordDate = day,
                note = "Hills",
                createdAt = time,
                updatedAt = time + 6,
            ),
        )
    }
}
