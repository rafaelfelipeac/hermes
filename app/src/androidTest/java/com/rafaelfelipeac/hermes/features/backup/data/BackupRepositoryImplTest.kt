package com.rafaelfelipeac.hermes.features.backup.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelfelipeac.hermes.core.database.HermesDatabase
import com.rafaelfelipeac.hermes.core.useraction.data.local.UserActionEntity
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupChallengeProgressEntryRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupChallengeRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupSettingsRecord
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupSnapshot
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupUserActionRecord
import com.rafaelfelipeac.hermes.features.backup.domain.repository.ImportBackupError
import com.rafaelfelipeac.hermes.features.backup.domain.repository.ImportBackupResult
import com.rafaelfelipeac.hermes.features.categories.data.local.CategoryEntity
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
import com.rafaelfelipeac.hermes.features.settings.data.SettingsRepositoryImpl
import com.rafaelfelipeac.hermes.features.settings.data.settingsDataStore
import com.rafaelfelipeac.hermes.features.settings.domain.model.AppLanguage
import com.rafaelfelipeac.hermes.features.settings.domain.model.DistanceUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.PaceUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.SettingsSnapshot
import com.rafaelfelipeac.hermes.features.settings.domain.model.SlotModePolicy
import com.rafaelfelipeac.hermes.features.settings.domain.model.ThemeMode
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeightUnit
import com.rafaelfelipeac.hermes.features.settings.domain.repository.SettingsRepository
import com.rafaelfelipeac.hermes.features.weeklytraining.data.local.WorkoutEntity
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class BackupRepositoryImplTest {
    private lateinit var context: Context
    private lateinit var database: HermesDatabase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var repository: BackupRepositoryImpl

    @Before
    fun setUp() =
        runTest {
            context = ApplicationProvider.getApplicationContext()
            context.settingsDataStore.edit { it.clear() }
            database =
                Room.inMemoryDatabaseBuilder(context, HermesDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
            settingsRepository = SettingsRepositoryImpl(context)
            repository =
                BackupRepositoryImpl(
                    database = database,
                    challengeDao = database.challengeDao(),
                    workoutDao = database.workoutDao(),
                    categoryDao = database.categoryDao(),
                    userActionDao = database.userActionDao(),
                    personalRecordDao = database.personalRecordDao(),
                    settingsDataSource = BackupSettingsDataSource(context),
                )
        }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun exportBackupJson_writesPersonalRecordsAndUnitPreferencesInV5() =
        runTest {
            settingsRepository.setDistanceUnit(DistanceUnit.MILES)
            settingsRepository.setPaceUnit(PaceUnit.MIN_PER_MI)
            settingsRepository.setWeightUnit(WeightUnit.POUNDS)
            settingsRepository.setWeekStartDay(WeekStartDay.WEDNESDAY)

            val familyId =
                database.personalRecordDao().insertFamily(
                    PersonalRecordFamilyEntity(
                        categoryId = null,
                        title = "5K PR",
                        metricType = PersonalRecordMetricType.DISTANCE,
                        defaultUnit = PersonalRecordUnit.MILE,
                        comparisonRule = PersonalRecordComparisonRule.LOWER_IS_BETTER,
                        manualCurrentEntryId = null,
                        sortOrder = 0,
                        createdAt = Instant.parse("2026-02-25T10:00:00Z").toEpochMilli(),
                        updatedAt = Instant.parse("2026-02-25T10:00:00Z").toEpochMilli(),
                    ),
                )
            database.personalRecordDao().insertEntry(
                PersonalRecordEntryEntity(
                    familyId = familyId,
                    value = 20.5,
                    unit = PersonalRecordUnit.MILE,
                    customUnitLabel = null,
                    recordDate = LocalDate.parse("2026-02-24"),
                    note = "All-out effort",
                    createdAt = Instant.parse("2026-02-25T10:15:00Z").toEpochMilli(),
                    updatedAt = Instant.parse("2026-02-25T10:15:00Z").toEpochMilli(),
                ),
            )

            val note = KnowledgeNoteEntity(44L, "Shoes", "Race day", "IMPORTANT", 1L, 2L)
            database.knowledgeNoteDao().insert(note)
            val exportResult = repository.exportBackupJson(TEST_APP_VERSION)

            assertTrue(exportResult.isSuccess)
            val decoded = BackupJsonCodec.decode(checkNotNull(exportResult.getOrNull()))
            assertTrue(decoded is com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult.Success)
            val snapshot =
                (decoded as com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult.Success).snapshot
            assertEquals(BackupJsonCodec.SCHEMA_VERSION_V8, snapshot.schemaVersion)
            assertEquals(note.body, snapshot.knowledgeNotes.single().body)
            database.knowledgeNoteDao().insert(note.copy(id = 55L))
            repository.importBackupJson(checkNotNull(exportResult.getOrNull()))
            assertEquals(listOf(note.copy(kind = "NOTE")), database.knowledgeNoteDao().getAll())
            assertEquals(1, snapshot.personalRecordFamilies.size)
            assertEquals(1, snapshot.personalRecordEntries.size)
            assertEquals(WeekStartDay.WEDNESDAY.name, snapshot.settings?.weekStartDay)
            assertEquals(DistanceUnit.MILES.name, snapshot.settings?.distanceUnit)
            assertEquals(PaceUnit.MIN_PER_MI.name, snapshot.settings?.paceUnit)
            assertEquals(WeightUnit.POUNDS.name, snapshot.settings?.weightUnit)
        }

    @Test
    fun exportBackupJson_returnsFailureWhenSnapshotBuildFails() =
        runTest {
            val failingSettingsDataSource = FailingSettingsDataSource(context)
            val repositoryWithFailingSettings =
                BackupRepositoryImpl(
                    database = database,
                    challengeDao = database.challengeDao(),
                    workoutDao = database.workoutDao(),
                    categoryDao = database.categoryDao(),
                    userActionDao = database.userActionDao(),
                    personalRecordDao = database.personalRecordDao(),
                    settingsDataSource = failingSettingsDataSource,
                )

            val result = repositoryWithFailingSettings.exportBackupJson(TEST_APP_VERSION)

            assertTrue(result.isFailure)
        }

    @Test
    fun importBackupJson_v4RestoresPersonalRecordsAndUnitPreferences() =
        runTest {
            val raw =
                buildImportBackupJson(
                    schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V4,
                    weekStartDay = WeekStartDay.FRIDAY.name,
                    distanceUnit = DistanceUnit.MILES.name,
                    paceUnit = PaceUnit.MIN_PER_MI.name,
                    weightUnit = WeightUnit.POUNDS.name,
                    includePersonalRecords = true,
                )

            val result = repository.importBackupJson(raw)

            assertTrue(result is ImportBackupResult.Success)
            assertEquals(WeekStartDay.FRIDAY, settingsRepository.weekStartDay.first())
            assertEquals(DistanceUnit.MILES, settingsRepository.distanceUnit.first())
            assertEquals(PaceUnit.MIN_PER_MI, settingsRepository.paceUnit.first())
            assertEquals(WeightUnit.POUNDS, settingsRepository.weightUnit.first())
            assertEquals(1, database.personalRecordDao().getFamilies().size)
            assertEquals(1, database.personalRecordDao().getEntries().size)
        }

    @Test
    fun importBackupJson_v3DefaultsUnitPreferencesAndClearsPersonalRecords() =
        runTest {
            val familyId =
                database.personalRecordDao().insertFamily(
                    PersonalRecordFamilyEntity(
                        categoryId = null,
                        title = "Old PR",
                        metricType = PersonalRecordMetricType.WEIGHT,
                        defaultUnit = PersonalRecordUnit.KILOGRAM,
                        comparisonRule = PersonalRecordComparisonRule.HIGHER_IS_BETTER,
                        manualCurrentEntryId = null,
                        sortOrder = 0,
                        createdAt = Instant.parse("2026-02-24T10:00:00Z").toEpochMilli(),
                        updatedAt = Instant.parse("2026-02-24T10:00:00Z").toEpochMilli(),
                    ),
                )
            database.personalRecordDao().insertEntry(
                PersonalRecordEntryEntity(
                    familyId = familyId,
                    value = 100.0,
                    unit = PersonalRecordUnit.KILOGRAM,
                    customUnitLabel = null,
                    recordDate = LocalDate.parse("2026-02-23"),
                    note = null,
                    createdAt = Instant.parse("2026-02-24T10:15:00Z").toEpochMilli(),
                    updatedAt = Instant.parse("2026-02-24T10:15:00Z").toEpochMilli(),
                ),
            )
            settingsRepository.setDistanceUnit(DistanceUnit.MILES)
            settingsRepository.setPaceUnit(PaceUnit.MIN_PER_MI)
            settingsRepository.setWeightUnit(WeightUnit.POUNDS)
            settingsRepository.setWeekStartDay(WeekStartDay.SATURDAY)
            val raw =
                buildImportBackupJson(
                    schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V3,
                    weekStartDay = WeekStartDay.FRIDAY.name,
                    distanceUnit = null,
                    paceUnit = null,
                    weightUnit = null,
                    includePersonalRecords = false,
                )

            val result = repository.importBackupJson(raw)

            assertTrue(result is ImportBackupResult.Success)
            assertEquals(WeekStartDay.FRIDAY, settingsRepository.weekStartDay.first())
            assertEquals(DistanceUnit.KILOMETERS, settingsRepository.distanceUnit.first())
            assertEquals(PaceUnit.MIN_PER_KM, settingsRepository.paceUnit.first())
            assertEquals(WeightUnit.KILOGRAMS, settingsRepository.weightUnit.first())
            assertTrue(database.personalRecordDao().getFamilies().isEmpty())
            assertTrue(database.personalRecordDao().getEntries().isEmpty())
        }

    @Test
    fun importBackupJson_rejectsChallengeProgressAggregateOverflowBeforeWriting() =
        runTest {
            val raw =
                """
                {
                  "$KEY_SCHEMA_VERSION": ${BackupJsonCodec.SCHEMA_VERSION_V6},
                  "$KEY_EXPORTED_AT": "$EXPORTED_AT",
                  "$KEY_WORKOUTS": [],
                  "$KEY_CATEGORIES": [],
                  "$KEY_USER_ACTIONS": [],
                  "$KEY_PERSONAL_RECORD_FAMILIES": [],
                  "$KEY_PERSONAL_RECORD_ENTRIES": [],
                  "$KEY_CHALLENGES": [
                    {
                      "$KEY_ID": 1,
                      "$KEY_CATEGORY_ID": null,
                      "$KEY_TITLE": "Overflow target",
                      "$KEY_DESCRIPTION": null,
                      "$KEY_TARGET_TYPE": "TOTAL",
                      "$KEY_TARGET_QUANTITY": $LONG_MAX_VALUE,
                      "$KEY_START_DATE": "2026-08-01",
                      "$KEY_END_DATE": "2026-08-02",
                      "$KEY_LIFECYCLE": "ACTIVE",
                      "$KEY_ARCHIVED_AT": null,
                      "$KEY_CREATED_AT": "2026-08-01T10:00:00Z",
                      "$KEY_UPDATED_AT": "2026-08-01T10:00:00Z"
                    }
                  ],
                  "$KEY_CHALLENGE_PROGRESS_ENTRIES": [
                    {
                      "$KEY_ID": 1,
                      "$KEY_CHALLENGE_ID": 1,
                      "$KEY_VALUE": $LONG_MAX_VALUE,
                      "$KEY_ENTRY_DATE": "2026-08-01",
                      "$KEY_OCCURRED_AT": "2026-08-01T11:00:00Z",
                      "$KEY_CREATED_AT": "2026-08-01T11:00:00Z",
                      "$KEY_UPDATED_AT": "2026-08-01T11:00:00Z"
                    },
                    {
                      "$KEY_ID": 2,
                      "$KEY_CHALLENGE_ID": 1,
                      "$KEY_VALUE": 1,
                      "$KEY_ENTRY_DATE": "2026-08-02",
                      "$KEY_OCCURRED_AT": "2026-08-02T11:00:00Z",
                      "$KEY_CREATED_AT": "2026-08-02T11:00:00Z",
                      "$KEY_UPDATED_AT": "2026-08-02T11:00:00Z"
                    }
                  ],
                  "$KEY_SETTINGS": {
                    "$KEY_THEME_MODE": "$THEME_MODE_SYSTEM",
                    "$KEY_LANGUAGE_TAG": "$LANGUAGE_TAG_ENGLISH",
                    "$KEY_SLOT_MODE_POLICY": "$SLOT_MODE_POLICY_AUTO_WHEN_MULTIPLE"
                  }
                }
                """.trimIndent()

            val result = repository.importBackupJson(raw)

            assertEquals(ImportBackupResult.Failure(ImportBackupError.INVALID_FIELD_VALUE), result)
            assertTrue(database.challengeDao().getAllChallenges().isEmpty())
            assertTrue(database.challengeDao().getAllProgressEntries().isEmpty())
        }

    @Test
    fun importBackupJson_rejectsInvalidReferencesBeforeReplacingDataOrSettings() =
        runTest {
            seedBaselineData()
            val raw = repository.exportBackupJson(TEST_APP_VERSION).getOrThrow()
            val baseline = (BackupJsonCodec.decode(raw) as BackupDecodeResult.Success).snapshot
            val settings = checkNotNull(baseline.settings)
            val candidate = baseline.copy(settings = settings.copy(useDynamicColor = !settings.useDynamicColor))
            val changes = totalChanges()

            invalidReferences(candidate).forEach { (relation, invalid) ->
                val result = repository.importBackupJson(BackupJsonCodec.encode(invalid))

                assertEquals(relation, ImportBackupResult.Failure(ImportBackupError.INVALID_REFERENCE), result)
                assertEquals(relation, changes, totalChanges())
                assertEquals(relation, settings.useDynamicColor, settingsRepository.useDynamicColor.first())
            }

            val control = repository.importBackupJson(BackupJsonCodec.encode(candidate))
            assertTrue(control is ImportBackupResult.Success)
            assertTrue(totalChanges() > changes)
            assertEquals(!settings.useDynamicColor, settingsRepository.useDynamicColor.first())
        }

    @Test
    fun importBackupJson_rollsBackDatabaseChangesWhenWriteFailsMidTransaction() =
        runTest {
            seedBaselineData()
            val workout = database.workoutDao().getAll().single()
            val session = workout.copy(note = "Original session", noteUpdatedAt = 100L)
            database.workoutDao().updateNote(session.id, session.note, session.noteUpdatedAt)
            val note = KnowledgeNoteEntity(44L, "Shoes", "Original note", "IMPORTANT", 10L, 20L)
            database.knowledgeNoteDao().insert(note)
            val action =
                UserActionEntity(
                    id = 9L,
                    actionType = UserActionType.UPDATE_NOTE.name,
                    entityType = UserActionEntityType.WORKOUT.name,
                    entityId = workout.id,
                    metadata = null,
                    timestamp = 100L,
                )
            database.userActionDao().insert(action)
            settingsRepository.setWeekStartDay(WeekStartDay.WEDNESDAY)
            val challenge = database.challengeDao().getAllChallenges().single()
            val progress = database.challengeDao().getAllProgressEntries().single()
            val category = database.categoryDao().getCategories().single()
            val family = database.personalRecordDao().getFamilies().single()
            val entry = database.personalRecordDao().getEntries().single()
            val preferences = context.settingsDataStore.data.first().asMap()

            database.openHelper.writableDatabase.execSQL(
                """
                CREATE TRIGGER backup_import_fail_on_user_actions
                AFTER INSERT ON user_actions
                BEGIN
                    SELECT RAISE(ABORT, 'backup import failure');
                END
                """.trimIndent(),
            )

            val raw =
                BackupJsonCodec.encode(
                    BackupSnapshot(
                        schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V6,
                        exportedAt = EXPORTED_AT,
                        challenges =
                            listOf(
                                BackupChallengeRecord(
                                    id = 2L,
                                    categoryId = null,
                                    title = "Imported challenge",
                                    description = null,
                                    targetType = ChallengeTargetType.TOTAL.name,
                                    targetQuantity = 10L,
                                    startDate = "2026-02-01",
                                    endDate = "2026-02-28",
                                    lifecycle = ChallengeLifecycle.ACTIVE.name,
                                    archivedAt = null,
                                    createdAt = "2026-02-01T10:00:00Z",
                                    updatedAt = "2026-02-01T10:00:00Z",
                                ),
                            ),
                        challengeProgressEntries =
                            listOf(
                                BackupChallengeProgressEntryRecord(
                                    id = 2L,
                                    challengeId = 2L,
                                    quantity = 3L,
                                    entryDate = "2026-02-02",
                                    occurredAt = "2026-02-02T11:00:00Z",
                                    createdAt = "2026-02-02T11:00:00Z",
                                    updatedAt = "2026-02-02T11:00:00Z",
                                ),
                            ),
                        workouts = emptyList(),
                        categories = emptyList(),
                        personalRecordFamilies = emptyList(),
                        personalRecordEntries = emptyList(),
                        userActions =
                            listOf(
                                BackupUserActionRecord(
                                    id = 1L,
                                    actionType = "CREATE_WORKOUT",
                                    entityType = "WORKOUT",
                                    entityId = 1L,
                                    metadata = null,
                                    timestamp = 1740456000000,
                                ),
                            ),
                        settings =
                            BackupSettingsRecord(
                                themeMode = ThemeMode.SYSTEM.name,
                                languageTag = "en",
                                slotModePolicy = SlotModePolicy.AUTO_WHEN_MULTIPLE.name,
                                weekStartDay = WeekStartDay.FRIDAY.name,
                                distanceUnit = DistanceUnit.MILES.name,
                                paceUnit = PaceUnit.MIN_PER_MI.name,
                                weightUnit = WeightUnit.POUNDS.name,
                            ),
                    ),
                )

            val result = repository.importBackupJson(raw)

            assertEquals(ImportBackupResult.Failure(ImportBackupError.WRITE_FAILED), result)
            assertEquals(challenge, database.challengeDao().getAllChallenges().single())
            assertEquals(progress, database.challengeDao().getAllProgressEntries().single())
            assertEquals(category, database.categoryDao().getCategories().single())
            assertEquals(session, database.workoutDao().getAll().single())
            assertEquals(note, database.knowledgeNoteDao().getAll().single())
            assertEquals(family, database.personalRecordDao().getFamilies().single())
            assertEquals(entry, database.personalRecordDao().getEntries().single())
            assertEquals(action, database.userActionDao().getAll().single())
            assertEquals(preferences, context.settingsDataStore.data.first().asMap())

            database.openHelper.writableDatabase.execSQL("DROP TRIGGER backup_import_fail_on_user_actions")
            val control = repository.importBackupJson(raw)
            assertTrue(control is ImportBackupResult.Success && control.settingsImported)
            assertEquals(2L, database.challengeDao().getAllChallenges().single().id)
            assertEquals(2L, database.challengeDao().getAllProgressEntries().single().challengeId)
            assertEquals(1L, database.userActionDao().getAll().single().id)
            assertTrue(database.workoutDao().getAll().isEmpty())
            assertTrue(database.knowledgeNoteDao().getAll().isEmpty())
            assertEquals(WeekStartDay.FRIDAY, settingsRepository.weekStartDay.first())
        }

    @Test
    fun importBackupJson_keepsCoreDataWhenSettingsRestoreFails() =
        runTest {
            seedBaselineData()
            database.knowledgeNoteDao().insert(KnowledgeNoteEntity(44L, "Shoes", "Before import", "NOTE", 10L, 20L))
            settingsRepository.setWeekStartDay(WeekStartDay.WEDNESDAY)
            settingsRepository.setUseDynamicColor(true)
            val preferences = context.settingsDataStore.data.first().asMap()
            val originalSettings = checkNotNull(exportedSnapshot().settings)
            val attempts = mutableListOf<SettingsSnapshot>()
            val committed = mutableListOf<BackupSnapshot>()
            val failingSettingsDataSource =
                FailingSettingsDataSource(context) { requested ->
                    attempts.add(requested)
                    check(!database.inTransaction())
                    committed.add(exportedSnapshot())
                }
            val repositoryWithFailingSettings =
                BackupRepositoryImpl(
                    database = database,
                    challengeDao = database.challengeDao(),
                    workoutDao = database.workoutDao(),
                    categoryDao = database.categoryDao(),
                    userActionDao = database.userActionDao(),
                    personalRecordDao = database.personalRecordDao(),
                    settingsDataSource = failingSettingsDataSource,
                )

            val raw =
                buildImportBackupJson(
                    schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V6,
                    weekStartDay = WeekStartDay.FRIDAY.name,
                    distanceUnit = DistanceUnit.MILES.name,
                    paceUnit = PaceUnit.MIN_PER_MI.name,
                    weightUnit = WeightUnit.POUNDS.name,
                    includePersonalRecords = true,
                    includeUserActions = true,
                )
            val incoming = (BackupJsonCodec.decode(raw) as BackupDecodeResult.Success).snapshot
            val expected =
                incoming.copy(
                    schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V8,
                    appVersion = TEST_APP_VERSION,
                    settings = originalSettings,
                )

            val result = repositoryWithFailingSettings.importBackupJson(raw)

            assertEquals(
                ImportBackupResult.Success(
                    schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V6,
                    challengesCount = 0,
                    challengeProgressEntriesCount = 0,
                    workoutsCount = 0,
                    categoriesCount = 0,
                    userActionsCount = 1,
                    settingsImported = false,
                ),
                result,
            )
            assertEquals(
                SettingsSnapshot(
                    themeMode = ThemeMode.SYSTEM,
                    useDynamicColor = false,
                    language = AppLanguage.ENGLISH,
                    slotModePolicy = SlotModePolicy.AUTO_WHEN_MULTIPLE,
                    weekStartDay = WeekStartDay.FRIDAY,
                    distanceUnit = DistanceUnit.MILES,
                    paceUnit = PaceUnit.MIN_PER_MI,
                    weightUnit = WeightUnit.POUNDS,
                ),
                attempts.single(),
            )
            assertEquals(expected, committed.single())
            assertEquals(preferences, context.settingsDataStore.data.first().asMap())
            assertEquals(expected, exportedSnapshot())
            assertEquals(WeekStartDay.WEDNESDAY, settingsRepository.weekStartDay.first())
            assertEquals(DistanceUnit.KILOMETERS, settingsRepository.distanceUnit.first())
            assertEquals("5K PR", database.personalRecordDao().getFamilies().single().title)
            assertEquals("All-out effort", database.personalRecordDao().getEntries().single().note)
        }

    private suspend fun exportedSnapshot(): BackupSnapshot {
        val raw = repository.exportBackupJson(TEST_APP_VERSION).getOrThrow()
        return (BackupJsonCodec.decode(raw) as BackupDecodeResult.Success).snapshot.copy(exportedAt = EXPORTED_AT)
    }

    private fun totalChanges(): Long =
        database.openHelper.writableDatabase.query("SELECT total_changes()").use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getLong(0)
        }

    private fun invalidReferences(snapshot: BackupSnapshot): Map<String, BackupSnapshot> {
        val challenge = snapshot.challenges.single()
        val progress = snapshot.challengeProgressEntries.single()
        val workout = snapshot.workouts.single()
        val family = snapshot.personalRecordFamilies.single()
        val entry = snapshot.personalRecordEntries.single()
        val missingCategory = snapshot.categories.single().id + 1
        val otherFamily = family.copy(id = family.id + 1, title = "Other record", manualCurrentEntryId = entry.id)
        return mapOf(
            "challenge.category" to snapshot.copy(challenges = listOf(challenge.copy(categoryId = missingCategory))),
            "progress.challenge" to
                snapshot.copy(challengeProgressEntries = listOf(progress.copy(challengeId = challenge.id + 1))),
            "workout.category" to snapshot.copy(workouts = listOf(workout.copy(categoryId = missingCategory))),
            "family.category" to
                snapshot.copy(personalRecordFamilies = listOf(family.copy(categoryId = missingCategory))),
            "entry.family" to snapshot.copy(personalRecordEntries = listOf(entry.copy(familyId = family.id + 1))),
            "family.missingManualEntry" to
                snapshot.copy(personalRecordFamilies = listOf(family.copy(manualCurrentEntryId = entry.id + 1))),
            "family.anotherFamilyManualEntry" to snapshot.copy(personalRecordFamilies = listOf(family, otherFamily)),
        )
    }

    private suspend fun seedBaselineData() {
        database.challengeDao().insertChallenges(
            listOf(
                ChallengeEntity(
                    id = 1L,
                    title = "Before import",
                    description = null,
                    targetType = ChallengeTargetType.TOTAL,
                    targetQuantity = 10L,
                    categoryId = null,
                    startDate = LocalDate.parse("2026-02-01"),
                    endDate = LocalDate.parse("2026-02-28"),
                    lifecycle = ChallengeLifecycle.ACTIVE,
                    archivedAt = null,
                    createdAt = Instant.parse("2026-02-01T10:00:00Z").toEpochMilli(),
                    updatedAt = Instant.parse("2026-02-01T10:00:00Z").toEpochMilli(),
                ),
            ),
        )
        database.challengeDao().insertProgressEntries(
            listOf(
                ChallengeProgressEntryEntity(
                    id = 1L,
                    challengeId = 1L,
                    quantity = 5L,
                    entryDate = LocalDate.parse("2026-02-02"),
                    occurredAt = Instant.parse("2026-02-02T10:00:00Z").toEpochMilli(),
                    createdAt = Instant.parse("2026-02-02T10:00:00Z").toEpochMilli(),
                    updatedAt = Instant.parse("2026-02-02T10:00:00Z").toEpochMilli(),
                ),
            ),
        )
        database.categoryDao().insertAll(
            listOf(
                CategoryEntity(
                    id = 1L,
                    name = "Run",
                    colorId = "COLOR_RUN",
                    sortOrder = 0,
                    isHidden = false,
                    isSystem = true,
                ),
            ),
        )
        database.workoutDao().insertAllReplace(
            listOf(
                WorkoutEntity(
                    id = 1L,
                    weekStartDate = LocalDate.parse("2026-02-02"),
                    dayOfWeek = 1,
                    type = "Run",
                    description = "",
                    isCompleted = false,
                    isRestDay = false,
                    eventType = EventType.WORKOUT.name,
                    timeSlot = null,
                    categoryId = null,
                    sortOrder = 0,
                ),
            ),
        )
        database.personalRecordDao().insertFamily(
            PersonalRecordFamilyEntity(
                categoryId = null,
                title = "Baseline PR",
                metricType = PersonalRecordMetricType.DISTANCE,
                defaultUnit = PersonalRecordUnit.MILE,
                comparisonRule = PersonalRecordComparisonRule.LOWER_IS_BETTER,
                manualCurrentEntryId = null,
                sortOrder = 0,
                createdAt = Instant.parse("2026-02-01T10:00:00Z").toEpochMilli(),
                updatedAt = Instant.parse("2026-02-01T10:00:00Z").toEpochMilli(),
            ),
        ).let { familyId ->
            database.personalRecordDao().insertEntry(
                PersonalRecordEntryEntity(
                    familyId = familyId,
                    value = 20.5,
                    unit = PersonalRecordUnit.MILE,
                    customUnitLabel = null,
                    recordDate = LocalDate.parse("2026-02-02"),
                    note = null,
                    createdAt = Instant.parse("2026-02-02T10:00:00Z").toEpochMilli(),
                    updatedAt = Instant.parse("2026-02-02T10:00:00Z").toEpochMilli(),
                ),
            )
        }
    }

    private class FailingSettingsDataSource(
        context: Context,
        private val onReplace: suspend (SettingsSnapshot) -> Unit = {},
    ) : BackupSettingsDataSource(context) {
        override suspend fun snapshot(): SettingsSnapshot {
            throw IllegalStateException("settings snapshot failed")
        }

        override suspend fun replace(snapshot: SettingsSnapshot) {
            onReplace(snapshot)
            throw IllegalStateException("settings restore failed")
        }
    }
}

private fun buildImportBackupJson(
    schemaVersion: Int,
    weekStartDay: String?,
    distanceUnit: String?,
    paceUnit: String?,
    weightUnit: String?,
    includePersonalRecords: Boolean,
    includeUserActions: Boolean = false,
): String {
    val weekStartDayField =
        weekStartDay?.let { value ->
            """
            ,
                "$KEY_WEEK_START_DAY": "$value"
            """.trimIndent()
        }.orEmpty()
    val unitFields =
        buildString {
            distanceUnit?.let { append(",\n                \"$KEY_DISTANCE_UNIT\": \"$it\"") }
            paceUnit?.let { append(",\n                \"$KEY_PACE_UNIT\": \"$it\"") }
            weightUnit?.let { append(",\n                \"$KEY_WEIGHT_UNIT\": \"$it\"") }
        }
    val personalRecordFamiliesField =
        if (includePersonalRecords) {
            """
              ,
            "$KEY_PERSONAL_RECORD_FAMILIES": [
              {
                "$KEY_ID": 1,
                "$KEY_CATEGORY_ID": null,
                "$KEY_TITLE": "5K PR",
                "$KEY_METRIC_TYPE": "DISTANCE",
                "$KEY_DEFAULT_UNIT": "MILE",
                "$KEY_COMPARISON_RULE": "LOWER_IS_BETTER",
                "$KEY_MANUAL_CURRENT_ENTRY_ID": 1,
                "$KEY_SORT_ORDER": 0,
                "$KEY_CREATED_AT": "2026-02-25T10:00:00Z",
                "$KEY_UPDATED_AT": "2026-02-25T10:00:00Z"
              }
            ]
            """.trimIndent()
        } else {
            ""
        }
    val personalRecordEntriesField =
        if (includePersonalRecords) {
            """
              ,
            "$KEY_PERSONAL_RECORD_ENTRIES": [
              {
                "$KEY_ID": 1,
                "$KEY_FAMILY_ID": 1,
                "$KEY_VALUE": 20.5,
                "$KEY_UNIT": "MILE",
                "$KEY_CUSTOM_UNIT_LABEL": null,
                "$KEY_RECORD_DATE": "2026-02-24",
                "$KEY_NOTE": "All-out effort",
                "$KEY_CREATED_AT": "2026-02-25T10:15:00Z",
                "$KEY_UPDATED_AT": "2026-02-25T10:15:00Z"
              }
            ]
            """.trimIndent()
        } else {
            ""
        }
    val challengeFields =
        if (schemaVersion >= BackupJsonCodec.SCHEMA_VERSION_V5) {
            """
            ,
            "$KEY_CHALLENGES": [],
            "$KEY_CHALLENGE_PROGRESS_ENTRIES": []
            """.trimIndent()
        } else {
            ""
        }
    val userActionsField =
        if (includeUserActions) {
            """
              ,
            "$KEY_USER_ACTIONS": [
              {
                "$KEY_ID": 1,
                "$KEY_ACTION_TYPE": "CREATE_WORKOUT",
                "$KEY_ENTITY_TYPE": "WORKOUT",
                "$KEY_ENTITY_ID": 1,
                "$KEY_METADATA": null,
                "$KEY_TIMESTAMP": 1740456000000
              }
            ]
            """.trimIndent()
        } else {
            """
            ,
                "$KEY_USER_ACTIONS": []
            """.trimIndent()
        }

    return """
        {
          "$KEY_SCHEMA_VERSION": $schemaVersion,
          "$KEY_EXPORTED_AT": "$EXPORTED_AT",
          "$KEY_WORKOUTS": [],
          "$KEY_CATEGORIES": []$challengeFields$userActionsField$personalRecordFamiliesField$personalRecordEntriesField,
          "$KEY_SETTINGS": {
            "$KEY_THEME_MODE": "$THEME_MODE_SYSTEM",
            "$KEY_LANGUAGE_TAG": "$LANGUAGE_TAG_ENGLISH",
            "$KEY_SLOT_MODE_POLICY": "$SLOT_MODE_POLICY_AUTO_WHEN_MULTIPLE"$weekStartDayField
            $unitFields
          }
        }
        """.trimIndent()
}

private const val EXPORTED_AT = "2026-02-25T10:00:00Z"
private const val TEST_APP_VERSION = "1.5.0"
private const val THEME_MODE_SYSTEM = "SYSTEM"
private const val LANGUAGE_TAG_ENGLISH = "en"
private const val SLOT_MODE_POLICY_AUTO_WHEN_MULTIPLE = "AUTO_WHEN_MULTIPLE"
private const val LONG_MAX_VALUE = Long.MAX_VALUE
