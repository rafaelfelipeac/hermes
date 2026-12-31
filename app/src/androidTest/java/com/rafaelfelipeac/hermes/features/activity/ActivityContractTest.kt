package com.rafaelfelipeac.hermes.features.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelfelipeac.hermes.core.database.HermesDatabase
import com.rafaelfelipeac.hermes.core.strings.AndroidStringProvider
import com.rafaelfelipeac.hermes.core.strings.LocaleProvider
import com.rafaelfelipeac.hermes.core.time.CurrentDateProvider
import com.rafaelfelipeac.hermes.core.useraction.data.RoomUserActionLogger
import com.rafaelfelipeac.hermes.core.useraction.data.RoomUserActionRepository
import com.rafaelfelipeac.hermes.core.useraction.domain.UserAction
import com.rafaelfelipeac.hermes.core.useraction.domain.UserActionLogger
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionRecord
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType
import com.rafaelfelipeac.hermes.features.activity.presentation.formatter.ActivityUiFormatter
import com.rafaelfelipeac.hermes.features.categories.data.CategoryRepositoryImpl
import com.rafaelfelipeac.hermes.features.challenges.data.ChallengeRepositoryImpl
import com.rafaelfelipeac.hermes.features.challenges.domain.ChallengeCalculator
import com.rafaelfelipeac.hermes.features.challenges.domain.model.Challenge
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeLifecycle
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeProgressEntry
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeTargetType
import com.rafaelfelipeac.hermes.features.challenges.presentation.ChallengesViewModel
import com.rafaelfelipeac.hermes.features.weeklytraining.data.RoomWeeklyTrainingCommandRepository
import com.rafaelfelipeac.hermes.features.weeklytraining.data.local.WorkoutEntity
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WeeklyTrainingCommandResult
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutNoteCommand
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ActivityContractTest {
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HermesDatabase::class.java).build()
    private val actions = database.userActionDao()
    private val logger = RoomUserActionLogger(actions)
    private val today = LocalDate.of(2026, 9, 7)
    private val now = Instant.parse("2026-09-07T12:00:00Z")
    private val portuguese = Locale.forLanguageTag("pt-BR")

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun completingDistanceChallengeLogsOnlyAddedDistanceOnce() =
        runTest {
            val challenges = ChallengeRepositoryImpl(database.challengeDao())
            val challenge =
                Challenge(
                    id = 42L,
                    title = "Distance",
                    targetType = ChallengeTargetType.TOTAL,
                    targetQuantity = 10L,
                    startDate = today,
                    endDate = today.plusDays(1),
                    lifecycle = ChallengeLifecycle.ACTIVE,
                    createdAt = now,
                    updatedAt = now,
                )
            challenges.insertChallenge(challenge)
            val earlier = now.minusSeconds(60)
            val initial = ChallengeProgressEntry(8L, challenge.id, 7L, today, earlier, earlier, earlier)
            challenges.insertProgressEntry(initial)

            addDistance(challenges, challenge.id)

            val entries = challenges.getProgressEntries(challenge.id)
            assertEquals(2, entries.size)
            assertEquals(11L, entries.sumOf { it.quantity })
            val added = entries.single { it.quantity == 4L }
            val record =
                singleRecord(UserActionType.CREATE_CHALLENGE_PROGRESS_ENTRY, UserActionEntityType.CHALLENGE, added.id)
            val metadata = formatter(Locale.US).parseMetadata(record.metadata)
            assertEquals("4", metadata[UserActionMetadataKeys.CHALLENGE_PROGRESS_QUANTITY])
            assertEquals(added.id.toString(), metadata[UserActionMetadataKeys.CHALLENGE_PROGRESS_ENTRY_ID])
            assertEquals(challenge.id.toString(), metadata[UserActionMetadataKeys.CHALLENGE_ID])
            assertEquals("false", metadata[UserActionMetadataKeys.WAS_COMPLETED])
            assertEquals("true", metadata[UserActionMetadataKeys.IS_COMPLETED])
            assertEquals(now.toString(), metadata[UserActionMetadataKeys.CHALLENGE_FIRST_COMPLETION_AT])
            assertCopy(
                record,
                Locale.US,
                "You completed the challenge \"Distance\".",
                "Added 4 on Sep 7, 2026.\nTarget: 10 total.\nSep 7, 2026 to Sep 8, 2026.",
            )
            assertCopy(
                record,
                portuguese,
                "Você concluiu o desafio \"Distance\".",
                "Adicionado 4 em 7 de set. de 2026.\nMeta: 10 no total.\nDe 7 de set. de 2026 a 8 de set. de 2026.",
            )
        }

    private suspend fun addDistance(
        challenges: ChallengeRepositoryImpl,
        id: Long,
    ) = withContext(Dispatchers.Main) {
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        val mutation = CompletableDeferred<Job>()
        val trackingLogger =
            object : UserActionLogger {
                override suspend fun log(action: UserAction) {
                    logger.log(action)
                    mutation.complete(currentCoroutineContext().job)
                }
            }
        val locale = FixedLocale(Locale.US)
        val viewModel =
            ChallengesViewModel(
                repository = challenges,
                categoryRepository = CategoryRepositoryImpl(database.categoryDao()),
                userActionLogger = trackingLogger,
                stringProvider = AndroidStringProvider(ApplicationProvider.getApplicationContext(), locale),
                localeProvider = locale,
                clock = clock,
                currentDateProvider = CurrentDateProvider(clock) { ZoneOffset.UTC },
                calculator = ChallengeCalculator(),
                savedStateHandle = SavedStateHandle(),
            )
        try {
            viewModel.state.first { state ->
                state.allProgressEntries.size == 1 && state.activeChallenges.any { it.id == id }
            }
            assertFalse(viewModel.addProgressEntry(id, "0", today))
            assertTrue(viewModel.addProgressEntry(id, "4", today))
            mutation.await().join()
        } finally {
            viewModel.viewModelScope.coroutineContext.job.cancelAndJoin()
        }
    }

    @Test
    fun repeatedAndRolledBackNoteEditsKeepOnlyTheCommittedSessionContext() =
        runTest {
            val original =
                WorkoutEntity(
                    id = 17L,
                    weekStartDate = today,
                    dayOfWeek = 1,
                    type = "Run",
                    description = "Intervals",
                    isCompleted = true,
                    isRestDay = false,
                    categoryId = null,
                    note = "Private original",
                    noteUpdatedAt = 100L,
                    sortOrder = 0,
                )
            val workouts = database.workoutDao()
            workouts.insert(original)
            val commands = RoomWeeklyTrainingCommandRepository(database, logger)
            val edit = WorkoutNoteCommand(original.id, "Private revision", 200L)
            assertEquals(WeeklyTrainingCommandResult.DetailsChanged, commands.updateNote(edit))
            val committed = original.copy(note = edit.note, noteUpdatedAt = edit.updatedAt)
            assertEquals(committed, workouts.getWorkout(original.id))
            val record = singleRecord(UserActionType.UPDATE_NOTE, UserActionEntityType.WORKOUT, original.id)
            assertEquals(
                mapOf(
                    UserActionMetadataKeys.WEEK_START_DATE to today.toString(),
                    UserActionMetadataKeys.NEW_TYPE to "Run",
                ),
                formatter(Locale.US).parseMetadata(record.metadata),
            )
            assertCopy(record, Locale.US, "You edited a note.", "Week of Sep 7, 2026.\nRun")
            assertCopy(record, portuguese, "Você editou uma nota.", "Semana de 7 de set. de 2026.\nRun")

            val history = actions.getAll()
            val repeat = edit.copy(note = " Private revision ", updatedAt = 250L)
            assertEquals(WeeklyTrainingCommandResult.NoChange, commands.updateNote(repeat))
            assertEquals(committed, workouts.getWorkout(original.id))
            assertEquals(history, actions.getAll())
            assertFailedEditRollsBack(original.id)
            assertEquals(committed, workouts.getWorkout(original.id))
            assertEquals(history, actions.getAll())
        }

    private suspend fun assertFailedEditRollsBack(id: Long) {
        val failingLogger =
            object : UserActionLogger {
                override suspend fun log(action: UserAction) {
                    logger.log(action)
                    assertEquals(2, actions.getAll().size)
                    throw LogFailure()
                }
            }
        try {
            RoomWeeklyTrainingCommandRepository(database, failingLogger)
                .updateNote(WorkoutNoteCommand(id, "Uncommitted reflection", 300L))
            throw AssertionError("Expected logging failure")
        } catch (_: LogFailure) {
            return
        }
    }

    private suspend fun singleRecord(
        action: UserActionType,
        entity: UserActionEntityType,
        id: Long,
    ): UserActionRecord {
        val row = actions.getAll().single()
        assertEquals(action.name, row.actionType)
        assertEquals(entity.name, row.entityType)
        assertEquals(id, row.entityId)
        val record = RoomUserActionRepository(actions).observeActions().first().single()
        assertEquals(UserActionRecord(row.id, action.name, entity.name, id, row.metadata, row.timestamp), record)
        return record
    }

    private fun formatter(locale: Locale) =
        ActivityUiFormatter(AndroidStringProvider(ApplicationProvider.getApplicationContext(), FixedLocale(locale)))

    private fun assertCopy(
        record: UserActionRecord,
        locale: Locale,
        title: String,
        subtitle: String,
    ) {
        val formatter = formatter(locale)
        val metadata = formatter.parseMetadata(record.metadata)
        assertEquals(title, formatter.buildTitle(record, metadata))
        assertEquals(subtitle, formatter.buildSubtitle(record, metadata, locale))
    }

    private class FixedLocale(private val locale: Locale) : LocaleProvider {
        override fun current(): Locale = locale
    }

    private class LogFailure : RuntimeException()
}
