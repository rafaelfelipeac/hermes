package com.rafaelfelipeac.hermes.features.weeklytraining.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.database.HermesDatabase
import com.rafaelfelipeac.hermes.core.useraction.domain.UserAction
import com.rafaelfelipeac.hermes.core.useraction.domain.UserActionLogger
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CATEGORY_ID
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CATEGORY_NAME
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.DAY_OF_WEEK
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.IS_COMPLETED
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_CATEGORY_ID
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_CATEGORY_NAME
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_DAY_OF_WEEK
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_DESCRIPTION
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_ORDER
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_TIME_SLOT
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_TYPE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_WEEK_START_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_CATEGORY_ID
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_CATEGORY_NAME
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_DAY_OF_WEEK
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_DESCRIPTION
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_ORDER
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_TIME_SLOT
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_TYPE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_WEEK_START_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.WAS_COMPLETED
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.WEEK_START_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataValues.UNPLANNED
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.REST
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.WEEK
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.COMPLETE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.COMPLETE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.COPY_LAST_WEEK
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_REST_DAY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.DELETE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.MOVE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.MOVE_WORKOUT_BETWEEN_DAYS
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.REORDER_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_COMPLETE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_COPY_LAST_WEEK
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_DELETE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_MOVE_WORKOUT_BETWEEN_DAYS
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UPDATE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UPDATE_WORKOUT
import com.rafaelfelipeac.hermes.features.backup.data.BackupRepositoryImpl
import com.rafaelfelipeac.hermes.features.backup.data.BackupSettingsDataSource
import com.rafaelfelipeac.hermes.features.backup.domain.repository.ImportBackupResult
import com.rafaelfelipeac.hermes.features.categories.data.local.CategoryEntity
import com.rafaelfelipeac.hermes.features.knowledge.data.KnowledgeNoteRepository
import com.rafaelfelipeac.hermes.features.knowledge.data.local.KnowledgeNoteEntity
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.settings.domain.model.SettingsSnapshot
import com.rafaelfelipeac.hermes.features.weeklytraining.data.local.WorkoutEntity
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.CopyLastWeekCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.CreateWeeklyItemCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.UndoCompletionCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.UndoCopyLastWeekCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.UndoDeleteCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.UndoScheduleCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WeeklyTrainingCommandResult
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutCompletionCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutDeleteCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutDetailsCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutNoteCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutScheduleChange
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutScheduleCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.TimeSlot
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RoomWeeklyTrainingCommandRepositoryTest {
    private lateinit var context: Context
    private lateinit var database: HermesDatabase
    private lateinit var logger: FakeUserActionLogger
    private lateinit var repository: RoomWeeklyTrainingCommandRepository

    @Before
    fun setUp() =
        runTest {
            context = ApplicationProvider.getApplicationContext()
            database =
                Room.inMemoryDatabaseBuilder(context, HermesDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
            logger = FakeUserActionLogger()
            repository = RoomWeeklyTrainingCommandRepository(database, logger)
        }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createItem_insertsWorkoutWithNextOrderAndLogsInTransaction() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(id = 10, sortOrder = 0, timeSlot = TimeSlot.MORNING.name))

            val result = repository.createItem(createWorkoutCommand())

            val itemId = (result as WeeklyTrainingCommandResult.ItemCreated).itemId
            val createdWorkout = database.workoutDao().getWorkout(itemId)
            assertEquals(TimeSlot.MORNING.name, createdWorkout?.timeSlot)
            assertEquals(1, createdWorkout?.sortOrder)
            assertEquals(WORKOUT_CATEGORY_ID, createdWorkout?.categoryId)
            logger.assertCreateWorkoutLoggedOnce(itemId)
        }

    @Test
    fun createItem_insertsNonWorkoutEventWithoutWorkoutMetadata() =
        runTest {
            val result = repository.createItem(createRestCommand())

            val itemId = (result as WeeklyTrainingCommandResult.ItemCreated).itemId
            val createdWorkout = database.workoutDao().getWorkout(itemId)
            assertEquals(EventType.REST.name, createdWorkout?.eventType)
            assertEquals(true, createdWorkout?.isRestDay)
            assertEquals(null, createdWorkout?.categoryId)
            assertEquals(0, createdWorkout?.sortOrder)
            logger.assertCreateRestLoggedOnce(itemId)
        }

    @Test
    fun createItem_rollsBackWhenLoggerFails() =
        runTest {
            seedCategory()
            logger.failNextLog = true

            val result = runCatching { repository.createItem(createWorkoutCommand()) }

            assertTrue(result.isFailure)
            assertTrue(database.workoutDao().getAll().isEmpty())
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun updateCompletion_updatesWorkoutAndLogsFromPersistedState() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout())

            val result = repository.updateCompletion(completionCommand(isCompleted = true))

            assertEquals(
                WeeklyTrainingCommandResult.CompletionChanged(
                    previousCompleted = false,
                    eventType = EventType.WORKOUT,
                ),
                result,
            )
            assertEquals(true, database.workoutDao().getWorkout(WORKOUT_ID)?.isCompleted)
            logger.assertCompletionLoggedOnce(
                actionType = COMPLETE_WORKOUT,
                entityType = WORKOUT,
            )
        }

    @Test
    fun updateCompletion_logsRaceEventTypeFromPersistedState() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(eventType = EventType.RACE_EVENT))

            val result = repository.updateCompletion(completionCommand(isCompleted = true))

            assertEquals(
                WeeklyTrainingCommandResult.CompletionChanged(
                    previousCompleted = false,
                    eventType = EventType.RACE_EVENT,
                ),
                result,
            )
            logger.assertCompletionLoggedOnce(
                actionType = COMPLETE_RACE_EVENT,
                entityType = RACE_EVENT,
            )
        }

    @Test
    fun updateCompletion_returnsNoChangeWhenPersistedStateAlreadyMatches() =
        runTest {
            seedWorkout(sampleWorkout(isCompleted = true))

            val result = repository.updateCompletion(completionCommand(isCompleted = true))

            assertEquals(WeeklyTrainingCommandResult.NoChange, result)
            assertEquals(true, database.workoutDao().getWorkout(WORKOUT_ID)?.isCompleted)
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun updateCompletion_returnsNoChangeForEventThatDoesNotSupportCompletion() =
        runTest {
            seedWorkout(sampleWorkout(eventType = EventType.REST, isRestDay = true))

            val result = repository.updateCompletion(completionCommand(isCompleted = true))

            assertEquals(WeeklyTrainingCommandResult.NoChange, result)
            assertEquals(false, database.workoutDao().getWorkout(WORKOUT_ID)?.isCompleted)
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun updateCompletion_rollsBackWhenLoggerFails() =
        runTest {
            seedWorkout(sampleWorkout())
            logger.failNextLog = true

            val result = runCatching { repository.updateCompletion(completionCommand(isCompleted = true)) }

            assertTrue(result.isFailure)
            assertEquals(false, database.workoutDao().getWorkout(WORKOUT_ID)?.isCompleted)
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun undoCompletion_restoresPreviousStateAndLogsInTransaction() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(isCompleted = true))

            val result = repository.undoCompletion(undoCompletionCommand())

            assertEquals(WeeklyTrainingCommandResult.UndoApplied, result)
            assertEquals(false, database.workoutDao().getWorkout(WORKOUT_ID)?.isCompleted)
            logger.assertUndoCompletionLoggedOnce()
        }

    @Test
    fun undoCompletion_rollsBackWhenLoggerFails() =
        runTest {
            val original = sampleWorkout(isCompleted = true)
            seedWorkout(original)
            logger.failNextLog = true

            val result = runCatching { repository.undoCompletion(undoCompletionCommand()) }

            assertTrue(result.isFailure)
            assertEquals(original, database.workoutDao().getWorkout(WORKOUT_ID))
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun deleteWorkout_deletesWorkoutNormalizesBucketAndLogsFromPersistedState() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(id = 10, sortOrder = 0))
            seedWorkout(sampleWorkout(id = WORKOUT_ID, sortOrder = 1))
            seedWorkout(sampleWorkout(id = 30, sortOrder = 2))

            val result = repository.deleteWorkout(deleteCommand())

            assertEquals(WeeklyTrainingCommandResult.WorkoutDeleted, result)
            assertEquals(null, database.workoutDao().getWorkout(WORKOUT_ID))
            assertEquals(0, database.workoutDao().getWorkout(10)?.sortOrder)
            assertEquals(1, database.workoutDao().getWorkout(30)?.sortOrder)
            logger.assertDeleteLoggedOnce(
                actionType = DELETE_WORKOUT,
                entityType = WORKOUT,
            )
        }

    @Test
    fun deleteWorkout_returnsNoChangeForMissingWorkout() =
        runTest {
            val result = repository.deleteWorkout(deleteCommand())

            assertEquals(WeeklyTrainingCommandResult.NoChange, result)
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun deleteWorkout_rollsBackWhenLoggerFails() =
        runTest {
            seedWorkout(sampleWorkout())
            logger.failNextLog = true

            val result = runCatching { repository.deleteWorkout(deleteCommand()) }

            assertTrue(result.isFailure)
            assertEquals(sampleWorkout(), database.workoutDao().getWorkout(WORKOUT_ID))
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun undoDelete_restoresWorkoutAndLogsInTransaction() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(id = 10, sortOrder = 0, timeSlot = TimeSlot.MORNING.name))

            val result = repository.undoDelete(undoDeleteCommand())

            assertEquals(WeeklyTrainingCommandResult.UndoApplied, result)
            val restoredWorkout = database.workoutDao().getWorkout(WORKOUT_ID)
            assertEquals(sampleWorkout(timeSlot = TimeSlot.MORNING.name), restoredWorkout)
            logger.assertUndoDeleteLoggedOnce()
        }

    @Test
    fun undoDelete_rollsBackWhenLoggerFails() =
        runTest {
            logger.failNextLog = true

            val result = runCatching { repository.undoDelete(undoDeleteCommand()) }

            assertTrue(result.isFailure)
            assertEquals(null, database.workoutDao().getWorkout(WORKOUT_ID))
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun updateSchedule_updatesChangesAndLogsMoveFromPersistedState() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(id = 10, sortOrder = 0, timeSlot = TimeSlot.MORNING.name))
            seedWorkout(sampleWorkout(id = WORKOUT_ID, sortOrder = 1, timeSlot = TimeSlot.MORNING.name))

            val result =
                repository.updateSchedule(
                    scheduleCommand(
                        WorkoutScheduleChange(
                            workoutId = 10,
                            weekStartDate = LocalDate.parse("2026-09-07"),
                            dayOfWeek = DayOfWeek.MONDAY,
                            timeSlot = TimeSlot.MORNING,
                            order = 0,
                        ),
                        WorkoutScheduleChange(
                            workoutId = WORKOUT_ID,
                            weekStartDate = LocalDate.parse("2026-09-07"),
                            dayOfWeek = DayOfWeek.TUESDAY,
                            timeSlot = TimeSlot.AFTERNOON,
                            order = 0,
                        ),
                    ),
                )

            assertEquals(WeeklyTrainingCommandResult.ScheduleChanged, result)
            val movedWorkout = database.workoutDao().getWorkout(WORKOUT_ID)
            assertEquals(DayOfWeek.TUESDAY.value, movedWorkout?.dayOfWeek)
            assertEquals(TimeSlot.AFTERNOON.name, movedWorkout?.timeSlot)
            assertEquals(0, movedWorkout?.sortOrder)
            logger.assertScheduleLoggedOnce(
                actionType = MOVE_WORKOUT_BETWEEN_DAYS,
                oldDayOfWeek = DayOfWeek.MONDAY.value.toString(),
                newDayOfWeek = DayOfWeek.TUESDAY.value.toString(),
                oldTimeSlot = TimeSlot.MORNING.name,
                newTimeSlot = TimeSlot.AFTERNOON.name,
                oldOrder = "1",
                newOrder = "0",
            )
        }

    @Test
    fun updateSchedule_logsReorderWhenDayAndSlotDoNotChange() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(sortOrder = 1, timeSlot = TimeSlot.MORNING.name))

            val result =
                repository.updateSchedule(
                    scheduleCommand(
                        WorkoutScheduleChange(
                            workoutId = WORKOUT_ID,
                            weekStartDate = LocalDate.parse("2026-09-07"),
                            dayOfWeek = DayOfWeek.MONDAY,
                            timeSlot = TimeSlot.MORNING,
                            order = 0,
                        ),
                    ),
                )

            assertEquals(WeeklyTrainingCommandResult.ScheduleChanged, result)
            logger.assertScheduleLoggedOnce(
                actionType = REORDER_WORKOUT,
                oldDayOfWeek = DayOfWeek.MONDAY.value.toString(),
                newDayOfWeek = DayOfWeek.MONDAY.value.toString(),
                oldTimeSlot = TimeSlot.MORNING.name,
                newTimeSlot = TimeSlot.MORNING.name,
                oldOrder = "1",
                newOrder = "0",
            )
        }

    @Test
    fun updateSchedule_rollsBackWhenLoggerFails() =
        runTest {
            val original = sampleWorkout(sortOrder = 1)
            seedWorkout(original)
            logger.failNextLog = true

            val result =
                runCatching {
                    repository.updateSchedule(
                        scheduleCommand(
                            WorkoutScheduleChange(
                                workoutId = WORKOUT_ID,
                                weekStartDate = LocalDate.parse("2026-09-07"),
                                dayOfWeek = DayOfWeek.TUESDAY,
                                timeSlot = null,
                                order = 0,
                            ),
                        ),
                    )
                }

            assertTrue(result.isFailure)
            assertEquals(original, database.workoutDao().getWorkout(WORKOUT_ID))
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun undoSchedule_restoresPreviousPositionsAndLogsInTransaction() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(id = 10, sortOrder = 0, timeSlot = TimeSlot.MORNING.name))
            seedWorkout(
                sampleWorkout(
                    id = WORKOUT_ID,
                    dayOfWeek = DayOfWeek.TUESDAY.value,
                    sortOrder = 0,
                    timeSlot = TimeSlot.AFTERNOON.name,
                ),
            )

            val result = repository.undoSchedule(undoScheduleCommand())

            assertEquals(WeeklyTrainingCommandResult.UndoApplied, result)
            val movedWorkout = database.workoutDao().getWorkout(WORKOUT_ID)
            assertEquals(DayOfWeek.MONDAY.value, movedWorkout?.dayOfWeek)
            assertEquals(TimeSlot.MORNING.name, movedWorkout?.timeSlot)
            assertEquals(1, movedWorkout?.sortOrder)
            logger.assertScheduleLoggedOnce(
                actionType = UNDO_MOVE_WORKOUT_BETWEEN_DAYS,
                oldDayOfWeek = DayOfWeek.TUESDAY.value.toString(),
                newDayOfWeek = DayOfWeek.MONDAY.value.toString(),
                oldTimeSlot = TimeSlot.AFTERNOON.name,
                newTimeSlot = TimeSlot.MORNING.name,
                oldOrder = "0",
                newOrder = "1",
            )
        }

    @Test
    fun undoSchedule_rollsBackWhenLoggerFails() =
        runTest {
            val moved =
                sampleWorkout(
                    id = WORKOUT_ID,
                    dayOfWeek = DayOfWeek.TUESDAY.value,
                    sortOrder = 0,
                    timeSlot = TimeSlot.AFTERNOON.name,
                )
            seedWorkout(sampleWorkout(id = 10, sortOrder = 0, timeSlot = TimeSlot.MORNING.name))
            seedWorkout(moved)
            logger.failNextLog = true

            val result = runCatching { repository.undoSchedule(undoScheduleCommand()) }

            assertTrue(result.isFailure)
            assertEquals(moved, database.workoutDao().getWorkout(WORKOUT_ID))
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun backupRestoresNotesTogetherWithTheirSessionsAndReplacesStandaloneNotes() =
        runTest {
            val backup =
                BackupRepositoryImpl(
                    database = database,
                    challengeDao = database.challengeDao(),
                    workoutDao = database.workoutDao(),
                    categoryDao = database.categoryDao(),
                    userActionDao = database.userActionDao(),
                    personalRecordDao = database.personalRecordDao(),
                    settingsDataSource =
                        object : BackupSettingsDataSource(context) {
                            override suspend fun replace(snapshot: SettingsSnapshot) = Unit
                        },
                )
            seedCategory()
            val workout = sampleWorkout().copy(note = "Felt strong", noteUpdatedAt = 555L)
            val race = workout.copy(id = 999L, eventType = EventType.RACE_EVENT.name, note = "Even splits")
            seedWorkout(workout)
            seedWorkout(race)
            val notes = KnowledgeNoteRepository(database, logger)
            val legacy = KnowledgeNoteEntity(7L, "Fuel", "Try earlier", "IMPORTANT", 4L, 9L)
            database.knowledgeNoteDao().insert(legacy)
            val saved = listOf(legacy.copy(kind = "NOTE"))
            val raw = backup.exportBackupJson("test").getOrThrow()
            assertTrue("IMPORTANT" !in raw)
            val oldExport = raw.replace("\"NOTE\"", "\"IMPORTANT\"")
            assertTrue(oldExport != raw)
            database.workoutDao().deleteAll()
            database.knowledgeNoteDao().deleteAll()
            notes.save(null, "Extra", "After backup")
            assertTrue(backup.importBackupJson(oldExport) is ImportBackupResult.Success)
            assertEquals(workout, database.workoutDao().getWorkout(workout.id))
            assertEquals(race, database.workoutDao().getWorkout(race.id))
            assertEquals(saved, database.knowledgeNoteDao().getAll())
        }

    @Test
    fun deletingRaceNotePreservesTheCompletedRaceAndLogsOnlyNoteDeletion() =
        runTest {
            seedCategory()
            val original = sampleWorkout(eventType = EventType.RACE_EVENT, isCompleted = true)
            seedWorkout(original.copy(note = "Race reflection", noteUpdatedAt = 123L))

            repository.updateNote(WorkoutNoteCommand(original.id, note = null, updatedAt = null))

            assertEquals(original, database.workoutDao().getWorkout(original.id))
            val action = logger.actions.single()
            assertEquals(UserActionType.DELETE_NOTE, action.actionType)
            assertEquals(RACE_EVENT, action.entityType)
            assertEquals(original.id, action.entityId)
        }

    @Test
    fun noteChangesArePrivateAndIndependentOfCompletionAndPlanning() =
        runTest {
            seedCategory()
            val original = sampleWorkout(isCompleted = true)
            seedWorkout(original)
            val request = detailsCommand().copy(noteDraft = "  Private thought  ")
            repository.updateDetails(request)
            val saved = checkNotNull(database.workoutDao().getWorkout(WORKOUT_ID))
            assertEquals("Private thought", saved.note)
            assertTrue(saved.noteUpdatedAt != null)
            assertEquals(original, saved.copy(note = null, noteUpdatedAt = null))
            assertEquals(WeeklyTrainingCommandResult.NoChange, repository.updateDetails(request))
            assertEquals(UserActionType.CREATE_NOTE, logger.actions.single().actionType)
            repository.updateNote(WorkoutNoteCommand(WORKOUT_ID, "Private update", 123L))
            repository.updateDetails(detailsCommand().copy(noteDraft = " "))
            assertEquals(original, database.workoutDao().getWorkout(WORKOUT_ID))
            assertEquals(
                listOf(UserActionType.CREATE_NOTE, UserActionType.UPDATE_NOTE, UserActionType.DELETE_NOTE),
                logger.actions.map { it.actionType },
            )
            assertTrue(logger.actions.all { it.entityId == WORKOUT_ID && "Private" !in it.metadata.toString() })
        }

    @Test
    fun retiredImportantNotesStayEditableAndKeepIdentityWithoutAnActivityEntry() =
        runTest {
            val legacy = KnowledgeNoteEntity(7L, "Shoes", "Use the blue pair", "IMPORTANT", 10L, 20L)
            database.knowledgeNoteDao().insert(legacy)
            val notes = KnowledgeNoteRepository(database, logger)
            val current = notes.observe().first().single()
            assertEquals(KnowledgeNoteKind.NOTE, current.kind)
            assertEquals(legacy.id, current.id)
            assertEquals(legacy.title, current.title)
            assertEquals(legacy.body, current.body)
            assertEquals(legacy.createdAt, current.createdAt)
            assertEquals(legacy.updatedAt, current.updatedAt)
            notes.save(current.id, current.title, current.body)
            assertTrue(logger.actions.isEmpty())
            notes.save(current.id, current.title, "Use the red pair")
            val edited = database.knowledgeNoteDao().getAll().single()
            assertEquals(legacy.id, edited.id)
            assertEquals(legacy.createdAt, edited.createdAt)
            assertEquals(KnowledgeNoteKind.NOTE.name, edited.kind)
            assertEquals("Use the red pair", edited.body)
            assertEquals(UserActionType.UPDATE_NOTE, logger.actions.single().actionType)
        }

    @Test
    fun standaloneNotesUpdateInPlaceAndNeverLogTitleOrBody() =
        runTest {
            val notes = KnowledgeNoteRepository(database, logger)
            notes.save(null, "Private title", "Private text")
            val saved = database.knowledgeNoteDao().getAll().single()
            notes.save(saved.id, saved.title, saved.body)
            notes.save(saved.id, saved.title, "Private update")
            assertEquals(KnowledgeNoteKind.NOTE.name, database.knowledgeNoteDao().getAll().single().kind)
            notes.delete(saved.id)
            assertTrue(database.knowledgeNoteDao().getAll().isEmpty())
            assertEquals(
                listOf(UserActionType.CREATE_NOTE, UserActionType.UPDATE_NOTE, UserActionType.DELETE_NOTE),
                logger.actions.map { it.actionType },
            )
            assertTrue(logger.actions.all { it.entityId == saved.id && "Private" !in it.metadata.toString() })
        }

    @Test
    fun updateDetails_updatesWorkoutAndLogsPersistedMetadata() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(type = "Easy", description = "Aerobic"))

            val result =
                repository.updateDetails(
                    detailsCommand(
                        type = "Tempo",
                        description = "Threshold",
                    ),
                )

            assertEquals(WeeklyTrainingCommandResult.DetailsChanged, result)
            val workout = database.workoutDao().getWorkout(WORKOUT_ID)
            assertEquals("Tempo", workout?.type)
            assertEquals("Threshold", workout?.description)
            logger.assertDetailsLoggedOnce(
                actionType = UPDATE_WORKOUT,
                entityType = WORKOUT,
                oldType = "Easy",
                newType = "Tempo",
                oldDescription = "Aerobic",
                newDescription = "Threshold",
            )
        }

    @Test
    fun updateDetails_movesRaceEventAndNormalizesSourceBucket() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(id = 10, eventType = EventType.RACE_EVENT, sortOrder = 0))
            seedWorkout(sampleWorkout(id = WORKOUT_ID, eventType = EventType.RACE_EVENT, sortOrder = 1))
            seedWorkout(sampleWorkout(id = 30, eventType = EventType.RACE_EVENT, sortOrder = 2))

            val result =
                repository.updateDetails(
                    detailsCommand(
                        type = "Race",
                        description = "10K",
                        eventType = EventType.RACE_EVENT,
                        targetDate = LocalDate.parse("2026-09-08"),
                    ),
                )

            assertEquals(WeeklyTrainingCommandResult.DetailsChanged, result)
            assertEquals(1, database.workoutDao().getWorkout(30)?.sortOrder)
            logger.assertMovedDetailsLoggedOnce(
                actionType = MOVE_RACE_EVENT,
                entityType = RACE_EVENT,
                oldDayOfWeek = DayOfWeek.MONDAY.value.toString(),
                newDayOfWeek = DayOfWeek.TUESDAY.value.toString(),
                oldOrder = "1",
                newOrder = "0",
            )
        }

    @Test
    fun updateDetails_updatesRaceEventWithoutMove() =
        runTest {
            seedCategory()
            seedWorkout(sampleWorkout(eventType = EventType.RACE_EVENT))

            val result =
                repository.updateDetails(
                    detailsCommand(
                        type = "Race",
                        description = "10K",
                        eventType = EventType.RACE_EVENT,
                        targetDate = LocalDate.parse("2026-09-07"),
                    ),
                )

            assertEquals(WeeklyTrainingCommandResult.DetailsChanged, result)
            logger.assertDetailsLoggedOnce(
                actionType = UPDATE_RACE_EVENT,
                entityType = RACE_EVENT,
                oldType = WORKOUT_TYPE,
                newType = "Race",
                oldDescription = WORKOUT_DESCRIPTION,
                newDescription = "10K",
            )
        }

    @Test
    fun updateDetails_rollsBackWhenLoggerFails() =
        runTest {
            val original = sampleWorkout()
            seedWorkout(original)
            logger.failNextLog = true

            val result = runCatching { repository.updateDetails(detailsCommand(type = "Tempo")) }

            assertTrue(result.isFailure)
            assertEquals(original, database.workoutDao().getWorkout(WORKOUT_ID))
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun copyLastWeek_replacesDisplayWeekAndLogsInTransaction() =
        runTest {
            val previousWorkout =
                sampleWorkout(id = 10, type = "Old", description = "Target").copy(note = "Old note", noteUpdatedAt = 1L)
            seedWorkout(previousWorkout)

            val result =
                repository.copyLastWeek(
                    copyLastWeekCommand(
                        replacementWorkouts =
                            listOf(
                                previousWorkout.toDomainWorkout(id = 0L, type = "New", description = "Source"),
                            ),
                    ),
                )

            assertEquals(WeeklyTrainingCommandResult.WeekCopied(listOf(previousWorkout.toDomainWorkout())), result)
            val workouts = database.workoutDao().getWorkoutsForWeek(LocalDate.parse("2026-09-07"))
            assertEquals(1, workouts.size)
            assertEquals("New", workouts.single().type)
            assertEquals(null, workouts.single().note)
            assertEquals(null, workouts.single().noteUpdatedAt)
            assertEquals(false, workouts.single().isCompleted)
            logger.assertWeekCopyLoggedOnce()
        }

    @Test
    fun copyLastWeek_rollsBackWhenLoggerFails() =
        runTest {
            val previousWorkout = sampleWorkout(id = 10, type = "Old", description = "Target")
            seedWorkout(previousWorkout)
            logger.failNextLog = true

            val result =
                runCatching {
                    repository.copyLastWeek(
                        copyLastWeekCommand(
                            replacementWorkouts =
                                listOf(
                                    previousWorkout.toDomainWorkout(id = 0L, type = "New", description = "Source"),
                                ),
                        ),
                    )
                }

            assertTrue(result.isFailure)
            assertEquals(listOf(previousWorkout), database.workoutDao().getWorkoutsForWeek(LocalDate.parse("2026-09-07")))
            assertTrue(logger.actions.isEmpty())
        }

    @Test
    fun undoCopyLastWeek_restoresPreviousDisplayWeekAndLogsInTransaction() =
        runTest {
            val copiedWorkout = sampleWorkout(id = 10, type = "Copied", description = "Current")
            val previousWorkout =
                sampleWorkout(id = 20, type = "Previous", description = "Target")
                    .copy(note = "Restore this", noteUpdatedAt = 1L)
            seedWorkout(copiedWorkout)

            val result =
                repository.undoCopyLastWeek(
                    undoCopyLastWeekCommand(
                        previousWorkouts = listOf(previousWorkout.toDomainWorkout()),
                    ),
                )

            assertEquals(WeeklyTrainingCommandResult.UndoApplied, result)
            assertEquals(
                listOf(previousWorkout),
                database.workoutDao().getWorkoutsForWeek(LocalDate.parse("2026-09-07")),
            )
            logger.assertWeekUndoCopyLoggedOnce()
        }

    @Test
    fun undoCopyLastWeek_rollsBackWhenLoggerFails() =
        runTest {
            val copiedWorkout = sampleWorkout(id = 10, type = "Copied", description = "Current")
            val previousWorkout = sampleWorkout(id = 20, type = "Previous", description = "Target")
            seedWorkout(copiedWorkout)
            logger.failNextLog = true

            val result =
                runCatching {
                    repository.undoCopyLastWeek(
                        undoCopyLastWeekCommand(
                            previousWorkouts = listOf(previousWorkout.toDomainWorkout()),
                        ),
                    )
                }

            assertTrue(result.isFailure)
            assertEquals(
                listOf(copiedWorkout),
                database.workoutDao().getWorkoutsForWeek(LocalDate.parse("2026-09-07")),
            )
            assertTrue(logger.actions.isEmpty())
        }

    private suspend fun seedCategory() {
        database.categoryDao().insert(
            CategoryEntity(
                id = WORKOUT_CATEGORY_ID,
                name = CATEGORY_NAME_VALUE,
                colorId = "run",
                sortOrder = 0,
                isHidden = false,
                isSystem = true,
            ),
        )
    }

    private suspend fun seedWorkout(workout: WorkoutEntity) {
        database.workoutDao().insert(workout)
    }

    private fun completionCommand(isCompleted: Boolean) =
        WorkoutCompletionCommand(
            workoutId = WORKOUT_ID,
            isCompleted = isCompleted,
            displayWeekStart = LocalDate.parse("2026-09-07"),
        )

    private fun undoCompletionCommand() =
        UndoCompletionCommand(
            workoutId = WORKOUT_ID,
            previousCompleted = false,
            newCompleted = true,
            displayWeekStart = LocalDate.parse("2026-09-07"),
        )

    private fun deleteCommand() =
        WorkoutDeleteCommand(
            workoutId = WORKOUT_ID,
            displayWeekStart = LocalDate.parse("2026-09-07"),
        )

    private fun createWorkoutCommand() =
        CreateWeeklyItemCommand(
            eventType = EventType.WORKOUT,
            storageWeekStart = LocalDate.parse("2026-09-07"),
            displayWeekStart = LocalDate.parse("2026-09-07"),
            dayOfWeek = DayOfWeek.MONDAY,
            timeSlot = TimeSlot.MORNING,
            type = WORKOUT_TYPE,
            description = WORKOUT_DESCRIPTION,
            categoryId = WORKOUT_CATEGORY_ID,
        )

    private fun createRestCommand() =
        CreateWeeklyItemCommand(
            eventType = EventType.REST,
            storageWeekStart = LocalDate.parse("2026-09-07"),
            displayWeekStart = LocalDate.parse("2026-09-07"),
            dayOfWeek = null,
            timeSlot = null,
            type = EMPTY,
            description = EMPTY,
            categoryId = null,
        )

    private fun undoDeleteCommand() =
        UndoDeleteCommand(
            workout = sampleWorkout(timeSlot = TimeSlot.MORNING.name).toDomainWorkout(),
            displayWeekStart = LocalDate.parse("2026-09-07"),
            previousPositions =
                listOf(
                    WorkoutScheduleChange(
                        workoutId = 10,
                        weekStartDate = LocalDate.parse("2026-09-07"),
                        dayOfWeek = DayOfWeek.MONDAY,
                        timeSlot = TimeSlot.MORNING,
                        order = 1,
                    ),
                ),
        )

    private fun scheduleCommand(vararg changes: WorkoutScheduleChange) =
        WorkoutScheduleCommand(
            movedWorkoutId = WORKOUT_ID,
            displayWeekStart = LocalDate.parse("2026-09-07"),
            changes = changes.toList(),
        )

    private fun undoScheduleCommand() =
        UndoScheduleCommand(
            movedWorkoutId = WORKOUT_ID,
            displayWeekStart = LocalDate.parse("2026-09-07"),
            previousPositions =
                listOf(
                    WorkoutScheduleChange(
                        workoutId = 10,
                        weekStartDate = LocalDate.parse("2026-09-07"),
                        dayOfWeek = DayOfWeek.MONDAY,
                        timeSlot = TimeSlot.MORNING,
                        order = 0,
                    ),
                    WorkoutScheduleChange(
                        workoutId = WORKOUT_ID,
                        weekStartDate = LocalDate.parse("2026-09-07"),
                        dayOfWeek = DayOfWeek.MONDAY,
                        timeSlot = TimeSlot.MORNING,
                        order = 1,
                    ),
                ),
        )

    private fun detailsCommand(
        type: String = WORKOUT_TYPE,
        description: String = WORKOUT_DESCRIPTION,
        eventType: EventType = EventType.WORKOUT,
        targetDate: LocalDate? = null,
    ) = WorkoutDetailsCommand(
        workoutId = WORKOUT_ID,
        type = type,
        description = description,
        eventType = eventType,
        categoryId = WORKOUT_CATEGORY_ID,
        displayWeekStart = LocalDate.parse("2026-09-07"),
        targetDate = targetDate,
    )

    private fun copyLastWeekCommand(replacementWorkouts: List<Workout>) =
        CopyLastWeekCommand(
            targetStorageWeekStarts = listOf(LocalDate.parse("2026-09-07")),
            targetDisplayWeekStart = LocalDate.parse("2026-09-07"),
            targetUnassignedStorageWeekStart = LocalDate.parse("2026-09-07"),
            sourceDisplayWeekStart = LocalDate.parse("2026-08-31"),
            replacementWorkouts = replacementWorkouts,
        )

    private fun undoCopyLastWeekCommand(previousWorkouts: List<Workout>) =
        UndoCopyLastWeekCommand(
            targetStorageWeekStarts = listOf(LocalDate.parse("2026-09-07")),
            targetDisplayWeekStart = LocalDate.parse("2026-09-07"),
            targetUnassignedStorageWeekStart = LocalDate.parse("2026-09-07"),
            previousWorkouts = previousWorkouts,
        )

    private fun sampleWorkout(
        id: Long = WORKOUT_ID,
        eventType: EventType = EventType.WORKOUT,
        isCompleted: Boolean = false,
        isRestDay: Boolean = false,
        dayOfWeek: Int? = DayOfWeek.MONDAY.value,
        timeSlot: String? = null,
        sortOrder: Int = 0,
        type: String = WORKOUT_TYPE,
        description: String = WORKOUT_DESCRIPTION,
    ) = WorkoutEntity(
        id = id,
        weekStartDate = LocalDate.parse("2026-09-07"),
        dayOfWeek = dayOfWeek,
        type = type,
        description = description,
        isCompleted = isCompleted,
        isRestDay = isRestDay,
        eventType = eventType.name,
        timeSlot = timeSlot,
        categoryId = WORKOUT_CATEGORY_ID,
        sortOrder = sortOrder,
    )

    private fun WorkoutEntity.toDomainWorkout(
        id: Long = this.id,
        type: String = this.type,
        description: String = this.description,
    ) = Workout(
        id = id,
        weekStartDate = weekStartDate,
        dayOfWeek = dayOfWeek?.let(DayOfWeek::of),
        type = type,
        description = description,
        isCompleted = isCompleted,
        isRestDay = isRestDay,
        eventType = eventType.toTestEventType(isRestDay),
        timeSlot = timeSlot?.let(TimeSlot::valueOf),
        categoryId = categoryId,
        order = sortOrder,
        note = note,
        noteUpdatedAt = noteUpdatedAt,
    )

    private class FakeUserActionLogger : UserActionLogger {
        val actions = mutableListOf<UserAction>()
        var failNextLog = false

        override suspend fun log(action: UserAction) {
            if (failNextLog) {
                failNextLog = false
                error("Forced logger failure")
            }

            actions.add(action)
        }

        private fun assertCommonAction(
            actionType: UserActionType,
            entityType: UserActionEntityType,
            entityId: Long = WORKOUT_ID,
        ): UserAction {
            val action = actions.single()
            assertEquals(actionType, action.actionType)
            assertEquals(entityType, action.entityType)
            assertEquals(entityId, action.entityId)
            assertEquals("2026-09-07", action.metadata?.get(WEEK_START_DATE))
            return action
        }

        fun assertCompletionLoggedOnce(
            actionType: UserActionType,
            entityType: UserActionEntityType,
        ) {
            val action = assertCommonAction(actionType, entityType)
            assertEquals("false", action.metadata?.get(WAS_COMPLETED))
            assertEquals("true", action.metadata?.get(IS_COMPLETED))
            assertEquals(WORKOUT_TYPE, action.metadata?.get(NEW_TYPE))
            assertEquals(WORKOUT_DESCRIPTION, action.metadata?.get(NEW_DESCRIPTION))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(CATEGORY_NAME))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(NEW_CATEGORY_NAME))
        }

        fun assertUndoCompletionLoggedOnce() {
            val action = assertCommonAction(UNDO_COMPLETE_WORKOUT, WORKOUT)
            assertEquals("true", action.metadata?.get(WAS_COMPLETED))
            assertEquals("false", action.metadata?.get(IS_COMPLETED))
            assertEquals(WORKOUT_TYPE, action.metadata?.get(NEW_TYPE))
            assertEquals(WORKOUT_DESCRIPTION, action.metadata?.get(NEW_DESCRIPTION))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(CATEGORY_NAME))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(NEW_CATEGORY_NAME))
        }

        fun assertDeleteLoggedOnce(
            actionType: UserActionType,
            entityType: UserActionEntityType,
        ) {
            val action = assertCommonAction(actionType, entityType)
            assertEquals(WORKOUT_TYPE, action.metadata?.get(OLD_TYPE))
            assertEquals(WORKOUT_DESCRIPTION, action.metadata?.get(OLD_DESCRIPTION))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(CATEGORY_NAME))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(OLD_CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(OLD_CATEGORY_NAME))
        }

        fun assertUndoDeleteLoggedOnce() {
            val action = assertCommonAction(UNDO_DELETE_WORKOUT, WORKOUT)
            assertEquals(DayOfWeek.MONDAY.value.toString(), action.metadata?.get(DAY_OF_WEEK))
            assertEquals(TimeSlot.MORNING.name, action.metadata?.get(NEW_TIME_SLOT))
            assertEquals("0", action.metadata?.get(NEW_ORDER))
            assertEquals(WORKOUT_TYPE, action.metadata?.get(NEW_TYPE))
            assertEquals(WORKOUT_DESCRIPTION, action.metadata?.get(NEW_DESCRIPTION))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(CATEGORY_NAME))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(NEW_CATEGORY_NAME))
        }

        fun assertCreateWorkoutLoggedOnce(itemId: Long) {
            val action = assertCommonAction(CREATE_WORKOUT, WORKOUT, itemId)
            assertEquals(DayOfWeek.MONDAY.value.toString(), action.metadata?.get(DAY_OF_WEEK))
            assertEquals("1", action.metadata?.get(NEW_ORDER))
            assertEquals(WORKOUT_TYPE, action.metadata?.get(NEW_TYPE))
            assertEquals(WORKOUT_DESCRIPTION, action.metadata?.get(NEW_DESCRIPTION))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(CATEGORY_NAME))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(NEW_CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(NEW_CATEGORY_NAME))
        }

        fun assertCreateRestLoggedOnce(itemId: Long) {
            val action = assertCommonAction(CREATE_REST_DAY, REST, itemId)
            assertEquals(UNPLANNED, action.metadata?.get(DAY_OF_WEEK))
            assertEquals("0", action.metadata?.get(NEW_ORDER))
        }

        fun assertScheduleLoggedOnce(
            actionType: UserActionType,
            oldDayOfWeek: String,
            newDayOfWeek: String,
            oldTimeSlot: String,
            newTimeSlot: String,
            oldOrder: String,
            newOrder: String,
        ) {
            val action = assertCommonAction(actionType, WORKOUT)
            assertEquals(oldDayOfWeek, action.metadata?.get(OLD_DAY_OF_WEEK))
            assertEquals(newDayOfWeek, action.metadata?.get(NEW_DAY_OF_WEEK))
            assertEquals(oldTimeSlot, action.metadata?.get(OLD_TIME_SLOT))
            assertEquals(newTimeSlot, action.metadata?.get(NEW_TIME_SLOT))
            assertEquals(oldOrder, action.metadata?.get(OLD_ORDER))
            assertEquals(newOrder, action.metadata?.get(NEW_ORDER))
            assertEquals(WORKOUT_TYPE, action.metadata?.get(NEW_TYPE))
            assertEquals(WORKOUT_DESCRIPTION, action.metadata?.get(NEW_DESCRIPTION))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(CATEGORY_NAME))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(NEW_CATEGORY_NAME))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(OLD_CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(OLD_CATEGORY_NAME))
        }

        fun assertDetailsLoggedOnce(
            actionType: UserActionType,
            entityType: UserActionEntityType,
            oldType: String,
            newType: String,
            oldDescription: String,
            newDescription: String,
        ) {
            val action = assertCommonAction(actionType, entityType)
            assertEquals(oldType, action.metadata?.get(OLD_TYPE))
            assertEquals(newType, action.metadata?.get(NEW_TYPE))
            assertEquals(oldDescription, action.metadata?.get(OLD_DESCRIPTION))
            assertEquals(newDescription, action.metadata?.get(NEW_DESCRIPTION))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(CATEGORY_NAME))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(NEW_CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(NEW_CATEGORY_NAME))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(OLD_CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(OLD_CATEGORY_NAME))
        }

        fun assertMovedDetailsLoggedOnce(
            actionType: UserActionType,
            entityType: UserActionEntityType,
            oldDayOfWeek: String,
            newDayOfWeek: String,
            oldOrder: String,
            newOrder: String,
        ) {
            val action = assertCommonAction(actionType, entityType)
            assertEquals(oldDayOfWeek, action.metadata?.get(OLD_DAY_OF_WEEK))
            assertEquals(newDayOfWeek, action.metadata?.get(NEW_DAY_OF_WEEK))
            assertEquals(oldOrder, action.metadata?.get(OLD_ORDER))
            assertEquals(newOrder, action.metadata?.get(NEW_ORDER))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(CATEGORY_NAME))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(NEW_CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(NEW_CATEGORY_NAME))
            assertEquals(WORKOUT_CATEGORY_ID.toString(), action.metadata?.get(OLD_CATEGORY_ID))
            assertEquals(CATEGORY_NAME_VALUE, action.metadata?.get(OLD_CATEGORY_NAME))
        }

        fun assertWeekCopyLoggedOnce() {
            val action = actions.single()
            assertEquals(COPY_LAST_WEEK, action.actionType)
            assertEquals(WEEK, action.entityType)
            assertEquals(null, action.entityId)
            assertEquals("2026-09-07", action.metadata?.get(WEEK_START_DATE))
            assertEquals("2026-08-31", action.metadata?.get(OLD_WEEK_START_DATE))
            assertEquals("2026-09-07", action.metadata?.get(NEW_WEEK_START_DATE))
        }

        fun assertWeekUndoCopyLoggedOnce() {
            val action = actions.single()
            assertEquals(UNDO_COPY_LAST_WEEK, action.actionType)
            assertEquals(WEEK, action.entityType)
            assertEquals(LocalDate.parse("2026-09-07").toEpochDay(), action.entityId)
            assertEquals("2026-09-07", action.metadata?.get(WEEK_START_DATE))
        }
    }

    private fun String.toTestEventType(isRestDay: Boolean): EventType {
        return runCatching { EventType.valueOf(this) }
            .getOrDefault(if (isRestDay) EventType.REST else EventType.WORKOUT)
    }

    private companion object {
        const val WORKOUT_ID = 100L
        const val WORKOUT_CATEGORY_ID = 200L
        const val CATEGORY_NAME_VALUE = "Run"
        const val WORKOUT_TYPE = "Easy run"
        const val WORKOUT_DESCRIPTION = "Aerobic"
    }
}
