package com.rafaelfelipeac.hermes.features.events.presentation

import com.rafaelfelipeac.hermes.core.strings.StringProvider
import com.rafaelfelipeac.hermes.core.time.CurrentDateProvider
import com.rafaelfelipeac.hermes.core.useraction.domain.UserAction
import com.rafaelfelipeac.hermes.core.useraction.domain.UserActionLogger
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CATEGORY_NAME
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.DAY_OF_WEEK
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.IS_COMPLETED
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_CATEGORY_NAME
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_DAY_OF_WEEK
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_DESCRIPTION
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_ORDER
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_TYPE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_WEEK_START_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_DESCRIPTION
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.OLD_TYPE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.WAS_COMPLETED
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.WEEK_START_DATE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.UNCATEGORIZED_ID
import com.rafaelfelipeac.hermes.features.categories.domain.CategorySeeder
import com.rafaelfelipeac.hermes.features.categories.domain.model.Category
import com.rafaelfelipeac.hermes.features.categories.domain.repository.CategoryRepository
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.canonicalStorageWeekStart
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.CopyLastWeekCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.CreateWeeklyItemCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.UndoCompletionCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.UndoCopyLastWeekCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.UndoDeleteCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.UndoScheduleCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WeeklyTrainingCommandRepository
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WeeklyTrainingCommandResult
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutCompletionCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutDeleteCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutDetailsCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutNoteCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutScheduleCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.AddWorkoutRequest
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType.RACE_EVENT
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.TimeSlot
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.repository.WeeklyTrainingRepository
import com.rafaelfelipeac.hermes.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CATEGORY_ID as CATEGORY_ID_KEY

@OptIn(ExperimentalCoroutinesApi::class)
class EventsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun init_seedsDefaultCategoriesBeforeFirstEventCreation() =
        runTest(mainDispatcherRule.testDispatcher) {
            val categoryRepository = FakeCategoryRepository(initialCategories = emptyList())
            val viewModel = createViewModel(categoryRepository = categoryRepository)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()

            assertEquals(7, viewModel.state.value.categories.size)
            assertEquals(UNCATEGORIZED_ID, viewModel.state.value.categories.first().id)

            collectJob.cancel()
        }

    @Test
    fun state_observesOnlyRaceEventsWithCategories() =
        runTest(mainDispatcherRule.testDispatcher) {
            val eventDate = LocalDate.now().plusDays(14)
            val raceEvent =
                workout(
                    id = 1L,
                    eventDate = eventDate,
                    eventType = RACE_EVENT,
                    categoryId = CATEGORY_ID,
                    type = EVENT_TITLE,
                )
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            raceEvent,
                            workout(
                                id = 2L,
                                eventDate = eventDate,
                                eventType = EventType.WORKOUT,
                                type = WORKOUT_TITLE,
                            ),
                        ),
                )
            val viewModel = createViewModel(repository = repository)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()

            assertEquals(listOf(1L), viewModel.state.value.events.map { it.id })
            assertEquals(EVENT_TITLE, viewModel.state.value.events.single().type)
            assertEquals(CATEGORY_NAME, viewModel.state.value.events.single().categoryName)

            collectJob.cancel()
        }

    @Test
    fun state_updatesTodayWhenDateChanges() =
        runTest(mainDispatcherRule.testDispatcher) {
            val dateProvider = MutableCurrentDateProvider(TODAY)
            val viewModel = createViewModel(currentDateProvider = dateProvider)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }
            advanceUntilIdle()

            assertEquals(TODAY, viewModel.state.value.today)

            dateProvider.currentDate.value = TODAY.plusDays(1)
            advanceUntilIdle()

            assertEquals(TODAY.plusDays(1), viewModel.state.value.today)
            collectJob.cancel()
        }

    @Test
    fun addRaceEvent_schedulesIntoDerivedWeekAndLogsCreate() =
        runTest(mainDispatcherRule.testDispatcher) {
            val eventDate = LocalDate.now().plusDays(30)
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            workout(
                                id = 1L,
                                eventDate = eventDate,
                                eventType = EventType.WORKOUT,
                                order = 0,
                            ),
                            workout(
                                id = 2L,
                                eventDate = eventDate,
                                eventType = EventType.WORKOUT,
                                order = 1,
                            ),
                        ),
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.addRaceEvent(
                title = EVENT_TITLE,
                description = EVENT_DESCRIPTION,
                categoryId = CATEGORY_ID,
                eventDate = eventDate,
            )
            advanceUntilIdle()

            val inserted = repository.workouts.value.single { it.id == INSERTED_ID }
            val expectedWeekStart = canonicalStorageWeekStart(eventDate)
            assertEquals(expectedWeekStart, inserted.weekStartDate)
            assertEquals(eventDate.dayOfWeek, inserted.dayOfWeek)
            assertEquals(RACE_EVENT, inserted.eventType)
            assertEquals(2, inserted.order)
            assertEquals(CATEGORY_ID, inserted.categoryId)

            val action = logger.actions.single()
            assertEquals(UserActionType.CREATE_RACE_EVENT, action.actionType)
            assertEquals(UserActionEntityType.RACE_EVENT, action.entityType)
            assertEquals(INSERTED_ID, action.entityId)
            assertEquals(EVENT_TITLE, action.metadata?.get(NEW_TYPE))
            assertEquals("2", action.metadata?.get(NEW_ORDER))
            assertEquals(CATEGORY_ID.toString(), action.metadata?.get(CATEGORY_ID_KEY))

            collectJob.cancel()
        }

    @Test
    fun addRaceEvent_logsNormalizedCategoryWhenInputIsUnknown() =
        runTest(mainDispatcherRule.testDispatcher) {
            val eventDate = LocalDate.now().plusDays(30)
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            workout(
                                id = 1L,
                                eventDate = eventDate,
                                eventType = EventType.WORKOUT,
                            ),
                        ),
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.addRaceEvent(
                title = EVENT_TITLE,
                description = EVENT_DESCRIPTION,
                categoryId = 999L,
                eventDate = eventDate,
            )
            advanceUntilIdle()

            val inserted = repository.workouts.value.single { it.id == INSERTED_ID }
            assertEquals(UNCATEGORIZED_ID, inserted.categoryId)
            assertEquals(UNCATEGORIZED_ID.toString(), logger.actions.single().metadata?.get(CATEGORY_ID_KEY))

            collectJob.cancel()
        }

    @Test
    fun updateRaceEvent_reschedulesIntoNewDateAndLogsMove() =
        runTest(mainDispatcherRule.testDispatcher) {
            val originalDate = LocalDate.now().plusDays(10)
            val newDate = LocalDate.now().plusDays(40)
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            workout(id = EVENT_ID, eventDate = originalDate, eventType = RACE_EVENT),
                            workout(
                                id = 2L,
                                eventDate = newDate,
                                eventType = EventType.WORKOUT,
                                order = 2,
                            ),
                        ),
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.updateRaceEvent(
                eventId = EVENT_ID,
                title = UPDATED_TITLE,
                description = UPDATED_DESCRIPTION,
                categoryId = null,
                eventDate = newDate,
            )
            advanceUntilIdle()

            val updated = repository.workouts.value.single { it.id == EVENT_ID }
            val expectedWeekStart = canonicalStorageWeekStart(newDate)
            assertEquals(expectedWeekStart, updated.weekStartDate)
            assertEquals(newDate.dayOfWeek, updated.dayOfWeek)
            assertEquals(UPDATED_TITLE, updated.type)
            assertEquals(UPDATED_DESCRIPTION, updated.description)
            assertEquals(UNCATEGORIZED_ID, updated.categoryId)
            assertEquals(1, updated.order)

            val action = logger.actions.single()
            assertEquals(UserActionType.MOVE_RACE_EVENT, action.actionType)
            assertEquals(expectedWeekStart.toString(), action.metadata?.get(NEW_WEEK_START_DATE))
            assertEquals(newDate.dayOfWeek.value.toString(), action.metadata?.get(NEW_DAY_OF_WEEK))

            collectJob.cancel()
        }

    @Test
    fun updateRaceEvent_allowsPastEventDetailsWhenDateUnchanged() =
        runTest(mainDispatcherRule.testDispatcher) {
            val pastDate = LocalDate.now().minusDays(5)
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            workout(id = EVENT_ID, eventDate = pastDate, eventType = RACE_EVENT),
                        ),
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.updateRaceEvent(
                eventId = EVENT_ID,
                title = UPDATED_TITLE,
                description = UPDATED_DESCRIPTION,
                categoryId = CATEGORY_ID,
                eventDate = pastDate,
            )
            advanceUntilIdle()

            val updated = repository.workouts.value.single()
            assertEquals(UPDATED_TITLE, updated.type)
            assertEquals(UPDATED_DESCRIPTION, updated.description)
            assertEquals(pastDate.dayOfWeek, updated.dayOfWeek)
            assertEquals(UserActionType.UPDATE_RACE_EVENT, logger.actions.single().actionType)

            collectJob.cancel()
        }

    @Test
    fun updateRaceEvent_rejectsMoveIntoPast() =
        runTest(mainDispatcherRule.testDispatcher) {
            val futureDate = TODAY.plusDays(5)
            val pastDate = TODAY.minusDays(5)
            val original = workout(id = EVENT_ID, eventDate = futureDate, eventType = RACE_EVENT)
            val repository = FakeWeeklyTrainingRepository(initialWorkouts = listOf(original))
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.updateRaceEvent(
                eventId = EVENT_ID,
                title = UPDATED_TITLE,
                description = UPDATED_DESCRIPTION,
                categoryId = CATEGORY_ID,
                eventDate = pastDate,
            )
            advanceUntilIdle()

            assertEquals(original, repository.workouts.value.single())
            assertEquals(emptyList<UserAction>(), logger.actions)

            collectJob.cancel()
        }

    @Test
    fun updateRaceEventCompletion_updatesStateAndLogsCompletion() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            workout(
                                id = EVENT_ID,
                                eventDate = LocalDate.now().plusDays(5),
                                eventType = RACE_EVENT,
                                isCompleted = false,
                            ),
                        ),
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.updateRaceEventCompletion(eventId = EVENT_ID, isCompleted = true)
            advanceUntilIdle()

            assertEquals(true, repository.workouts.value.single().isCompleted)
            assertEquals(UserActionType.COMPLETE_RACE_EVENT, logger.actions.single().actionType)

            collectJob.cancel()
        }

    @Test
    fun undoRaceEventCompletion_restoresPreviousStateAndLogsUndo() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            workout(
                                id = EVENT_ID,
                                eventDate = LocalDate.now().plusDays(5),
                                eventType = RACE_EVENT,
                                isCompleted = false,
                            ),
                        ),
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.updateRaceEventCompletion(eventId = EVENT_ID, isCompleted = true)
            runCurrent()
            viewModel.undoLastAction()
            advanceUntilIdle()

            assertEquals(false, repository.workouts.value.single().isCompleted)
            assertEquals(
                listOf(UserActionType.COMPLETE_RACE_EVENT, UserActionType.UNDO_COMPLETE_RACE_EVENT),
                logger.actions.map { it.actionType },
            )
            assertEquals(null, viewModel.undoUiState.value)

            collectJob.cancel()
        }

    @Test
    fun undoRaceEventIncomplete_restoresPreviousStateAndLogsUndo() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            workout(
                                id = EVENT_ID,
                                eventDate = LocalDate.now().plusDays(5),
                                eventType = RACE_EVENT,
                                isCompleted = true,
                            ),
                        ),
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.updateRaceEventCompletion(eventId = EVENT_ID, isCompleted = false)
            runCurrent()
            viewModel.undoLastAction()
            advanceUntilIdle()

            assertEquals(true, repository.workouts.value.single().isCompleted)
            assertEquals(
                listOf(UserActionType.INCOMPLETE_RACE_EVENT, UserActionType.UNDO_INCOMPLETE_RACE_EVENT),
                logger.actions.map { it.actionType },
            )
            assertEquals(null, viewModel.undoUiState.value)

            collectJob.cancel()
        }

    @Test
    fun deleteRaceEvent_removesEventAndLogsDelete() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            workout(id = EVENT_ID, eventDate = LocalDate.now().plusDays(5), eventType = RACE_EVENT),
                        ),
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.deleteRaceEvent(EVENT_ID)
            advanceUntilIdle()

            assertEquals(emptyList<Workout>(), repository.workouts.value)
            val action = logger.actions.single()
            assertEquals(UserActionType.DELETE_RACE_EVENT, action.actionType)
            assertEquals("Race", action.metadata?.get(OLD_TYPE))
            assertEquals("", action.metadata?.get(OLD_DESCRIPTION))

            collectJob.cancel()
        }

    @Test
    fun undoDeleteRaceEvent_restoresEventAndLogsUndoDelete() =
        runTest(mainDispatcherRule.testDispatcher) {
            val deletedEvent =
                workout(
                    id = EVENT_ID,
                    eventDate = LocalDate.now().plusDays(5),
                    eventType = RACE_EVENT,
                    type = EVENT_TITLE,
                    description = EVENT_DESCRIPTION,
                ).copy(note = "Even splits", noteUpdatedAt = 456L)
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts = listOf(deletedEvent),
                    reassignInsertedIds = true,
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.deleteRaceEvent(EVENT_ID)
            runCurrent()
            viewModel.undoLastAction()
            advanceUntilIdle()

            assertEquals(listOf(deletedEvent.copy(id = INSERTED_ID)), repository.workouts.value)
            assertEquals(
                listOf(UserActionType.DELETE_RACE_EVENT, UserActionType.UNDO_DELETE_RACE_EVENT),
                logger.actions.map { it.actionType },
            )
            assertEquals(INSERTED_ID, logger.actions.last().entityId)
            assertEquals(null, viewModel.undoUiState.value)

            collectJob.cancel()
        }

    @Test
    fun undoDeleteRaceEvent_appendsAfterBucketMaxOrderWhenChanged() =
        runTest(mainDispatcherRule.testDispatcher) {
            val eventDate = LocalDate.now().plusDays(5)
            val deletedEvent =
                workout(
                    id = EVENT_ID,
                    eventDate = eventDate,
                    eventType = RACE_EVENT,
                    order = 0,
                    type = EVENT_TITLE,
                    description = EVENT_DESCRIPTION,
                )
            val repository =
                FakeWeeklyTrainingRepository(
                    initialWorkouts =
                        listOf(
                            deletedEvent,
                            workout(
                                id = 2L,
                                eventDate = eventDate,
                                eventType = EventType.WORKOUT,
                                order = 1,
                                type = WORKOUT_TITLE,
                            ),
                        ),
                    reassignInsertedIds = true,
                )
            val logger = RecordingUserActionLogger()
            val viewModel = createViewModel(repository = repository, logger = logger)
            val collectJob = backgroundScope.launch { viewModel.state.collect {} }

            advanceUntilIdle()
            viewModel.deleteRaceEvent(EVENT_ID)
            repository.workouts.update { items ->
                items +
                    workout(
                        id = 3L,
                        eventDate = eventDate,
                        eventType = EventType.WORKOUT,
                        order = 4,
                        type = "Later",
                    )
            }
            runCurrent()
            viewModel.undoLastAction()
            advanceUntilIdle()

            val restored = repository.workouts.value.single { it.id == INSERTED_ID }
            assertEquals(5, restored.order)
            assertEquals(
                listOf(UserActionType.DELETE_RACE_EVENT, UserActionType.UNDO_DELETE_RACE_EVENT),
                logger.actions.map { it.actionType },
            )
            assertEquals(INSERTED_ID, logger.actions.last().entityId)

            collectJob.cancel()
        }

    private fun createViewModel(
        repository: FakeWeeklyTrainingRepository = FakeWeeklyTrainingRepository(),
        categoryRepository: FakeCategoryRepository = FakeCategoryRepository(),
        logger: RecordingUserActionLogger = RecordingUserActionLogger(),
        commandRepository: WeeklyTrainingCommandRepository =
            FakeWeeklyTrainingCommandRepository(repository, categoryRepository, logger),
        currentDateProvider: CurrentDateProvider = FixedCurrentDateProvider(TODAY),
    ): EventsViewModel {
        return EventsViewModel(
            repository = repository,
            categoryRepository = categoryRepository,
            categorySeeder = CategorySeeder(categoryRepository, FakeStringProvider()),
            weeklyTrainingCommandRepository = commandRepository,
            currentDateProvider = currentDateProvider,
        )
    }

    private open class FixedCurrentDateProvider(private val date: LocalDate) : CurrentDateProvider(TEST_CLOCK) {
        override fun today(): LocalDate = date

        override fun observeToday(): Flow<LocalDate> = flowOf(date)
    }

    private class MutableCurrentDateProvider(initialDate: LocalDate) : CurrentDateProvider(TEST_CLOCK) {
        val currentDate = MutableStateFlow(initialDate)

        override fun today(): LocalDate = currentDate.value

        override fun observeToday(): Flow<LocalDate> = currentDate
    }

    private class FakeWeeklyTrainingCommandRepository(
        private val repository: FakeWeeklyTrainingRepository,
        private val categoryRepository: FakeCategoryRepository,
        private val logger: RecordingUserActionLogger,
    ) : WeeklyTrainingCommandRepository {
        override suspend fun updateNote(request: WorkoutNoteCommand) = WeeklyTrainingCommandResult.NoChange

        override suspend fun createItem(request: CreateWeeklyItemCommand): WeeklyTrainingCommandResult {
            val nextOrder =
                repository.getWorkoutsForWeek(request.storageWeekStart).count { workout ->
                    workout.dayOfWeek == request.dayOfWeek && workout.timeSlot == request.timeSlot
                }
            val itemId =
                repository.insertWorkout(
                    Workout(
                        id = 0L,
                        weekStartDate = request.storageWeekStart,
                        dayOfWeek = request.dayOfWeek,
                        type = request.type,
                        description = request.description,
                        isCompleted = false,
                        isRestDay = false,
                        categoryId = request.categoryId,
                        order = nextOrder,
                        eventType = request.eventType,
                        timeSlot = request.timeSlot,
                    ),
                )
            val categoryName = request.categoryId?.let { categoryRepository.getCategory(it)?.name }

            logger.log(
                actionType = UserActionType.CREATE_RACE_EVENT,
                entityType = UserActionEntityType.RACE_EVENT,
                entityId = itemId,
                metadata =
                    mutableMapOf(
                        WEEK_START_DATE to request.displayWeekStart.toString(),
                        DAY_OF_WEEK to (request.dayOfWeek?.value?.toString() ?: UNPLANNED_DAY),
                        NEW_ORDER to nextOrder.toString(),
                        NEW_TYPE to request.type,
                        NEW_DESCRIPTION to request.description,
                    ).apply {
                        request.categoryId?.let { put(CATEGORY_ID_KEY, it.toString()) }
                        if (!categoryName.isNullOrBlank()) {
                            put(CATEGORY_NAME, categoryName)
                            put(NEW_CATEGORY_NAME, categoryName)
                        }
                    },
            )

            return WeeklyTrainingCommandResult.ItemCreated(itemId)
        }

        override suspend fun copyLastWeek(request: CopyLastWeekCommand) = missingCommand()

        override suspend fun undoCopyLastWeek(request: UndoCopyLastWeekCommand) = missingCommand()

        override suspend fun updateSchedule(request: WorkoutScheduleCommand) = missingCommand()

        override suspend fun undoSchedule(request: UndoScheduleCommand) = missingCommand()

        override suspend fun updateDetails(request: WorkoutDetailsCommand): WeeklyTrainingCommandResult {
            val original =
                repository.workouts.value.firstOrNull { it.id == request.workoutId }
                    ?: return WeeklyTrainingCommandResult.NoChange
            val plan = buildDetailsPlan(request, original)

            if (plan.dateChanged) {
                repository.updateWorkoutSchedule(
                    workoutId = request.workoutId,
                    weekStartDate = plan.targetWeekStart,
                    dayOfWeek = plan.targetDayOfWeek,
                    timeSlot = null,
                    order = plan.order,
                )
            }
            repository.updateWorkoutDetails(
                workoutId = request.workoutId,
                type = request.type,
                description = request.description,
                eventType = request.eventType,
                categoryId = request.categoryId,
            )

            logger.log(
                actionType = if (plan.dateChanged) UserActionType.MOVE_RACE_EVENT else UserActionType.UPDATE_RACE_EVENT,
                entityType = UserActionEntityType.RACE_EVENT,
                entityId = request.workoutId,
                metadata = buildDetailsMetadata(request, original, plan),
            )

            return WeeklyTrainingCommandResult.DetailsChanged
        }

        private suspend fun buildDetailsPlan(
            request: WorkoutDetailsCommand,
            original: Workout,
        ): FakeDetailsUpdatePlan {
            val targetDate =
                request.targetDate
                    ?: original.dayOfWeek?.let { day ->
                        original.weekStartDate.plusDays((day.value - 1).toLong())
                    }
            val targetWeekStart = targetDate?.let(::canonicalStorageWeekStart) ?: original.weekStartDate
            val targetDayOfWeek = targetDate?.dayOfWeek ?: original.dayOfWeek
            val dateChanged =
                targetDate != null &&
                    original.eventType == RACE_EVENT &&
                    (original.weekStartDate != targetWeekStart || original.dayOfWeek != targetDayOfWeek)
            val order =
                if (dateChanged) {
                    repository.getWorkoutsForWeek(targetWeekStart).count { workout ->
                        workout.id != request.workoutId &&
                            workout.dayOfWeek == targetDayOfWeek &&
                            workout.timeSlot == null
                    }
                } else {
                    original.order
                }

            return FakeDetailsUpdatePlan(
                targetWeekStart = targetWeekStart,
                targetDayOfWeek = targetDayOfWeek,
                dateChanged = dateChanged,
                order = order,
            )
        }

        private fun buildDetailsMetadata(
            request: WorkoutDetailsCommand,
            original: Workout,
            plan: FakeDetailsUpdatePlan,
        ): Map<String, String> {
            return if (plan.dateChanged) {
                mapOf(
                    NEW_WEEK_START_DATE to plan.targetWeekStart.toString(),
                    NEW_DAY_OF_WEEK to plan.targetDayOfWeek?.value.toString(),
                    NEW_ORDER to plan.order.toString(),
                    NEW_TYPE to request.type,
                    NEW_DESCRIPTION to request.description,
                )
            } else {
                mapOf(
                    WEEK_START_DATE to plan.targetWeekStart.toString(),
                    OLD_TYPE to original.type,
                    NEW_TYPE to request.type,
                    OLD_DESCRIPTION to original.description,
                    NEW_DESCRIPTION to request.description,
                )
            }
        }

        override suspend fun updateCompletion(request: WorkoutCompletionCommand): WeeklyTrainingCommandResult {
            val original = repository.workouts.value.firstOrNull { it.id == request.workoutId }
            val result =
                if (original == null || original.isCompleted == request.isCompleted) {
                    WeeklyTrainingCommandResult.NoChange
                } else {
                    repository.updateWorkoutCompletion(request.workoutId, request.isCompleted)
                    logger.log(
                        actionType =
                            if (request.isCompleted) {
                                UserActionType.COMPLETE_RACE_EVENT
                            } else {
                                UserActionType.INCOMPLETE_RACE_EVENT
                            },
                        entityType = UserActionEntityType.RACE_EVENT,
                        entityId = request.workoutId,
                        metadata = completionMetadata(original, request.isCompleted),
                    )

                    WeeklyTrainingCommandResult.CompletionChanged(
                        previousCompleted = original.isCompleted,
                        eventType = original.eventType,
                    )
                }

            return result
        }

        override suspend fun undoCompletion(request: UndoCompletionCommand): WeeklyTrainingCommandResult {
            val original = repository.workouts.value.firstOrNull { it.id == request.workoutId }
            val result =
                if (original == null || original.isCompleted == request.previousCompleted) {
                    WeeklyTrainingCommandResult.NoChange
                } else {
                    repository.updateWorkoutCompletion(request.workoutId, request.previousCompleted)
                    logger.log(
                        actionType =
                            if (request.newCompleted) {
                                UserActionType.UNDO_COMPLETE_RACE_EVENT
                            } else {
                                UserActionType.UNDO_INCOMPLETE_RACE_EVENT
                            },
                        entityType = UserActionEntityType.RACE_EVENT,
                        entityId = request.workoutId,
                        metadata = completionMetadata(original, request.previousCompleted),
                    )

                    WeeklyTrainingCommandResult.UndoApplied
                }

            return result
        }

        private suspend fun completionMetadata(
            original: Workout,
            isCompleted: Boolean,
        ): Map<String, String> {
            return mutableMapOf(
                WEEK_START_DATE to original.weekStartDate.toString(),
                WAS_COMPLETED to original.isCompleted.toString(),
                IS_COMPLETED to isCompleted.toString(),
                NEW_TYPE to original.type,
                NEW_DESCRIPTION to original.description,
            ).apply {
                original.categoryId?.let { put(CATEGORY_ID_KEY, it.toString()) }
                val categoryName = original.categoryId?.let { categoryRepository.getCategory(it)?.name }
                if (!categoryName.isNullOrBlank()) {
                    put(CATEGORY_NAME, categoryName)
                    put(NEW_CATEGORY_NAME, categoryName)
                }
            }
        }

        override suspend fun deleteWorkout(request: WorkoutDeleteCommand): WeeklyTrainingCommandResult {
            val original = repository.workouts.value.firstOrNull { it.id == request.workoutId }
            val result =
                if (original == null) {
                    WeeklyTrainingCommandResult.NoChange
                } else {
                    repository.deleteWorkout(request.workoutId)
                    logger.log(
                        actionType = UserActionType.DELETE_RACE_EVENT,
                        entityType = UserActionEntityType.RACE_EVENT,
                        entityId = request.workoutId,
                        metadata = deleteMetadata(original),
                    )
                    WeeklyTrainingCommandResult.WorkoutDeleted
                }

            return result
        }

        override suspend fun undoDelete(request: UndoDeleteCommand): WeeklyTrainingCommandResult {
            val restoredId = repository.insertWorkout(request.workout)
            logger.log(
                actionType = UserActionType.UNDO_DELETE_RACE_EVENT,
                entityType = UserActionEntityType.RACE_EVENT,
                entityId = restoredId,
                metadata = undoDeleteMetadata(request.workout),
            )

            return WeeklyTrainingCommandResult.UndoApplied
        }

        private suspend fun deleteMetadata(original: Workout): Map<String, String> {
            val categoryName = original.categoryId?.let { categoryRepository.getCategory(it)?.name }
            return mutableMapOf(
                WEEK_START_DATE to original.weekStartDate.toString(),
                OLD_TYPE to original.type,
                OLD_DESCRIPTION to original.description,
            ).apply {
                original.categoryId?.let { put(CATEGORY_ID_KEY, it.toString()) }
                if (!categoryName.isNullOrBlank()) {
                    put(CATEGORY_NAME, categoryName)
                }
            }
        }

        private suspend fun undoDeleteMetadata(restored: Workout): Map<String, String> {
            val categoryName = restored.categoryId?.let { categoryRepository.getCategory(it)?.name }
            return mutableMapOf(
                WEEK_START_DATE to restored.weekStartDate.toString(),
                DAY_OF_WEEK to restored.dayOfWeek?.value.toString(),
                NEW_ORDER to restored.order.toString(),
                NEW_TYPE to restored.type,
                NEW_DESCRIPTION to restored.description,
            ).apply {
                restored.categoryId?.let { put(CATEGORY_ID_KEY, it.toString()) }
                if (!categoryName.isNullOrBlank()) {
                    put(CATEGORY_NAME, categoryName)
                    put(NEW_CATEGORY_NAME, categoryName)
                }
            }
        }

        private fun missingCommand(): WeeklyTrainingCommandResult = error("Not needed")
    }

    private data class FakeDetailsUpdatePlan(
        val targetWeekStart: LocalDate,
        val targetDayOfWeek: DayOfWeek?,
        val dateChanged: Boolean,
        val order: Int,
    )

    private class FakeWeeklyTrainingRepository(
        initialWorkouts: List<Workout> = emptyList(),
        private val reassignInsertedIds: Boolean = false,
    ) : WeeklyTrainingRepository {
        val workouts = MutableStateFlow(initialWorkouts)
        private var nextId = INSERTED_ID

        override fun observeWorkoutsForWeek(weekStartDate: LocalDate): Flow<List<Workout>> {
            return workouts.map { items -> items.filter { it.weekStartDate == weekStartDate } }
        }

        override fun observeAllWorkouts(): Flow<List<Workout>> = workouts

        override fun observeWorkoutsByEventType(eventType: EventType): Flow<List<Workout>> {
            return workouts.map { items -> items.filter { it.eventType == eventType } }
        }

        override fun observeWorkoutsForWeekStarts(weekStartDates: List<LocalDate>): Flow<List<Workout>> {
            return workouts.map { items -> items.filter { it.weekStartDate in weekStartDates } }
        }

        override suspend fun getWorkoutsForWeek(weekStartDate: LocalDate): List<Workout> {
            return workouts.value.filter { it.weekStartDate == weekStartDate }
        }

        override suspend fun getWorkoutsForWeekStarts(weekStartDates: List<LocalDate>): List<Workout> {
            return workouts.value.filter { it.weekStartDate in weekStartDates }
        }

        override suspend fun addWorkout(request: AddWorkoutRequest): Long = error("Not needed")

        override suspend fun addEvent(
            weekStartDate: LocalDate,
            dayOfWeek: DayOfWeek?,
            eventType: EventType,
            order: Int,
        ): Long = error("Not needed")

        override suspend fun insertWorkout(workout: Workout): Long {
            val id = if (workout.id == 0L || reassignInsertedIds) nextId++ else workout.id
            workouts.update { items -> items + workout.copy(id = id) }
            return id
        }

        override suspend fun updateWorkoutDayAndOrder(
            workoutId: Long,
            dayOfWeek: DayOfWeek?,
            timeSlot: TimeSlot?,
            order: Int,
        ) = error("Not needed")

        override suspend fun updateWorkoutSchedule(
            workoutId: Long,
            weekStartDate: LocalDate,
            dayOfWeek: DayOfWeek?,
            timeSlot: TimeSlot?,
            order: Int,
        ) {
            workouts.update { items ->
                items.map { workout ->
                    if (workout.id == workoutId) {
                        workout.copy(
                            weekStartDate = weekStartDate,
                            dayOfWeek = dayOfWeek,
                            timeSlot = timeSlot,
                            order = order,
                        )
                    } else {
                        workout
                    }
                }
            }
        }

        override suspend fun updateWorkoutCompletion(
            workoutId: Long,
            isCompleted: Boolean,
        ) {
            workouts.update { items ->
                items.map { workout ->
                    if (workout.id == workoutId) {
                        workout.copy(isCompleted = isCompleted)
                    } else {
                        workout
                    }
                }
            }
        }

        override suspend fun updateWorkoutDetails(
            workoutId: Long,
            type: String,
            description: String,
            eventType: EventType,
            categoryId: Long?,
        ) {
            workouts.update { items ->
                items.map { workout ->
                    if (workout.id == workoutId) {
                        workout.copy(
                            type = type,
                            description = description,
                            eventType = eventType,
                            isRestDay = eventType == EventType.REST,
                            categoryId = categoryId,
                        )
                    } else {
                        workout
                    }
                }
            }
        }

        override suspend fun assignNullCategoryTo(uncategorizedId: Long) = error("Not needed")

        override suspend fun reassignCategory(
            deletedCategoryId: Long,
            uncategorizedId: Long,
        ) = error("Not needed")

        override suspend fun deleteWorkout(workoutId: Long) {
            workouts.update { items -> items.filterNot { it.id == workoutId } }
        }

        override suspend fun deleteWorkoutsForWeek(weekStartDate: LocalDate) = error("Not needed")

        override suspend fun replaceWorkoutsForWeek(
            weekStartDate: LocalDate,
            sourceWorkouts: List<Workout>,
        ) = error("Not needed")
    }

    private class FakeCategoryRepository(
        initialCategories: List<Category> = defaultCategories(),
    ) : CategoryRepository {
        private val categories = MutableStateFlow(initialCategories)

        override fun observeCategories(): Flow<List<Category>> = categories

        override suspend fun getCategories(): List<Category> = categories.value

        override suspend fun getCategory(id: Long): Category? = categories.value.firstOrNull { it.id == id }

        override suspend fun getCount(): Int = categories.value.size

        override suspend fun insertCategory(category: Category): Long {
            categories.update { items -> items + category }
            return category.id
        }

        override suspend fun insertCategories(categories: List<Category>): List<Long> {
            this.categories.update { items -> items + categories }
            return categories.map { it.id }
        }

        override suspend fun updateCategory(category: Category) = error("Not needed")

        override suspend fun updateCategoryName(
            id: Long,
            name: String,
        ) = error("Not needed")

        override suspend fun updateCategoryColor(
            id: Long,
            colorId: String,
        ) = error("Not needed")

        override suspend fun updateCategoryVisibility(
            id: Long,
            isHidden: Boolean,
        ) = error("Not needed")

        override suspend fun updateCategorySortOrder(
            id: Long,
            sortOrder: Int,
        ) = error("Not needed")

        override suspend fun deleteCategory(id: Long) = error("Not needed")

        companion object {
            private fun defaultCategories(): List<Category> {
                return listOf(
                    Category(
                        id = UNCATEGORIZED_ID,
                        name = UNCATEGORIZED_NAME,
                        colorId = UNCATEGORIZED_COLOR_ID,
                        sortOrder = 0,
                        isHidden = false,
                        isSystem = true,
                    ),
                    Category(
                        id = CATEGORY_ID,
                        name = CATEGORY_NAME,
                        colorId = CATEGORY_COLOR_ID,
                        sortOrder = 1,
                        isHidden = false,
                        isSystem = false,
                    ),
                )
            }
        }
    }

    private class FakeStringProvider : StringProvider {
        override fun get(
            id: Int,
            vararg args: Any,
        ): String = id.toString()

        override fun getForLanguage(
            languageTag: String?,
            id: Int,
            vararg args: Any,
        ): String = id.toString()
    }

    private class RecordingUserActionLogger : UserActionLogger {
        val actions = mutableListOf<UserAction>()

        override suspend fun log(action: UserAction) {
            actions += action
        }
    }

    private companion object {
        const val EVENT_ID = 10L
        const val INSERTED_ID = 99L
        const val CATEGORY_ID = 7L
        const val CATEGORY_NAME = "Race"
        const val CATEGORY_COLOR_ID = "blue"
        const val UNCATEGORIZED_NAME = "Uncategorized"
        const val UNCATEGORIZED_COLOR_ID = "uncategorized"
        const val EVENT_TITLE = "Half Marathon"
        const val UPDATED_TITLE = "City Marathon"
        const val WORKOUT_TITLE = "Easy Run"
        const val EVENT_DESCRIPTION = "Race prep"
        const val UPDATED_DESCRIPTION = "Updated race prep"
        const val UNPLANNED_DAY = "unplanned"
        val TODAY: LocalDate = LocalDate.of(2026, 5, 18)
        val TEST_CLOCK: Clock = Clock.fixed(Instant.parse("2026-05-18T12:00:00Z"), ZoneOffset.UTC)
    }
}

private fun workout(
    id: Long,
    eventDate: LocalDate,
    eventType: EventType,
    type: String = "Race",
    description: String = "",
    categoryId: Long? = UNCATEGORIZED_ID,
    order: Int = 0,
    isCompleted: Boolean = false,
): Workout {
    return Workout(
        id = id,
        weekStartDate = canonicalStorageWeekStart(eventDate),
        dayOfWeek = eventDate.dayOfWeek,
        type = type,
        description = description,
        isCompleted = isCompleted,
        isRestDay = eventType == EventType.REST,
        categoryId = categoryId,
        order = order,
        eventType = eventType,
        timeSlot = null,
    )
}
