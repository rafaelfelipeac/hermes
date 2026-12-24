@file:Suppress("LargeClass", "LongMethod", "LongParameterList")

package com.rafaelfelipeac.hermes.features.trophies.domain

import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CATEGORY_ID
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CATEGORY_NAME
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_END_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_ID
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_LIFECYCLE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_PROGRESS_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_PROGRESS_ENTRY_ID
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_PROGRESS_QUANTITY
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_START_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_TARGET_QUANTITY
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_TARGET_TYPE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CHALLENGE_TITLE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.RESULT
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.WEEK_START_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataSerializer
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.APP
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.BUSY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.CATEGORY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.NOTE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.REST_DAY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.SETTINGS
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.SICK
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.WEEK
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionRecord
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.COMPLETE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.COMPLETE_WEEK_WORKOUTS
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.COMPLETE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.COPY_LAST_WEEK
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_BUSY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_CATEGORY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_CHALLENGE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_CHALLENGE_PROGRESS_ENTRY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_REST_DAY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_SICK
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.CREATE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.DELETE_CATEGORY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.DELETE_CHALLENGE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.DELETE_CHALLENGE_PROGRESS_ENTRY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.DELETE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.EXPORT_BACKUP
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.IMPORT_BACKUP
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.INCOMPLETE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.INCOMPLETE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.MOVE_WORKOUT_BETWEEN_DAYS
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.REORDER_CATEGORY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.REORDER_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.RESTORE_CHALLENGE
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_COMPLETE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_COMPLETE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_COPY_LAST_WEEK
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_DELETE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_INCOMPLETE_RACE_EVENT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_INCOMPLETE_WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UNDO_MOVE_WORKOUT_BETWEEN_DAYS
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.USE_PACE_CALCULATOR
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeLifecycle
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeTargetType
import com.rafaelfelipeac.hermes.features.trophies.domain.model.TrophyCategoryContext
import com.rafaelfelipeac.hermes.features.trophies.domain.model.TrophyFamily
import com.rafaelfelipeac.hermes.features.trophies.domain.model.TrophyId
import com.rafaelfelipeac.hermes.features.trophies.domain.model.TrophyMetric
import com.rafaelfelipeac.hermes.features.trophies.domain.model.TrophyProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TrophyEngineTest {
    private val engine = TrophyEngine()

    @Test
    fun notes_countCreationsAcrossSourcesAndKeepUnlocksAfterDeletion() {
        val creations =
            (1L..50L).map { id ->
                val source = listOf(NOTE, WORKOUT, RACE_EVENT)[(id % 3).toInt()]
                workoutAction(id, UserActionType.CREATE_NOTE, id, null, id).copy(entityType = source.name)
            }
        val changes =
            listOf(
                workoutAction(51L, UserActionType.UPDATE_NOTE, 1L, null, 51L),
                workoutAction(52L, UserActionType.DELETE_NOTE, 1L, null, 52L),
            )
        val partial = engine.compute(creations.take(9) + changes)
        assertEquals(9, partial.require(TrophyId.FIELD_NOTES).currentValue)
        assertFalse(partial.require(TrophyId.FIELD_NOTES).isUnlocked)
        val progress = engine.compute((creations + changes).reversed())
        assertEquals(1L, progress.require(TrophyId.FIRST_NOTE).unlockedAt)
        assertEquals(10L, progress.require(TrophyId.FIELD_NOTES).unlockedAt)
        assertEquals(50L, progress.require(TrophyId.TRAINING_JOURNAL).unlockedAt)
    }

    @Test
    fun challengeCreationTrophies_defineThreeOrderedLevels() {
        val definitions =
            TrophyDefinitions.supportedV1.filter {
                it.family == TrophyFamily.CHALLENGES && it.metric == TrophyMetric.CHALLENGE_CREATIONS
            }

        assertEquals(
            listOf(
                TrophyId.CHALLENGE_ACCEPTED,
                TrophyId.CHALLENGE_GOAL_SETTER,
                TrophyId.CHALLENGE_GOAL_ARCHITECT,
            ),
            definitions.map { it.id },
        )
        assertEquals(listOf(1, 5, 15), definitions.map { it.target })
        assertEquals(listOf(10, 20, 30), definitions.map { it.sortOrder })
        assertEquals(listOf(1, 2, 3), definitions.map { it.badgeRank })
    }

    @Test
    fun fullTimeAndInForm_useDistinctWeeksAndBestStreak() {
        val jan5 = LocalDate.of(2026, 1, 5)
        val jan12 = jan5.plusWeeks(1)
        val jan19 = jan5.plusWeeks(2)
        val feb2 = jan5.plusWeeks(4)

        val progress =
            engine.compute(
                listOf(
                    weekAction(1L, COMPLETE_WEEK_WORKOUTS, jan5, timestamp = 10L),
                    weekAction(2L, COMPLETE_WEEK_WORKOUTS, jan12, timestamp = 20L),
                    weekAction(3L, COMPLETE_WEEK_WORKOUTS, jan19, timestamp = 30L),
                    weekAction(4L, COMPLETE_WEEK_WORKOUTS, feb2, timestamp = 40L),
                    weekAction(5L, COMPLETE_WEEK_WORKOUTS, jan12, timestamp = 50L),
                ),
            )

        assertEquals(4, progress.require(TrophyId.FULL_TIME).currentValue)
        assertEquals(3, progress.require(TrophyId.IN_FORM).currentValue)
        assertNull(progress.require(TrophyId.IN_FORM).unlockedAt)
        assertFalse(progress.require(TrophyId.IN_FORM).isUnlocked)
        assertEquals(40L, progress.require(TrophyId.FULL_TIME).unlockedAt)
        assertFalse(progress.require(TrophyId.SEASON_BUILDER).isUnlocked)
    }

    @Test
    fun gamePlanAndComebackWeek_ignoreUndonePlanningChanges() {
        val weekA = LocalDate.of(2026, 2, 2)
        val weekB = weekA.plusWeeks(1)

        val progress =
            engine.compute(
                listOf(
                    workoutAction(
                        1L,
                        MOVE_WORKOUT_BETWEEN_DAYS,
                        workoutId = 100L,
                        weekStartDate = weekA,
                        timestamp = 10L,
                    ),
                    workoutAction(
                        2L,
                        UNDO_MOVE_WORKOUT_BETWEEN_DAYS,
                        workoutId = 100L,
                        weekStartDate = weekA,
                        timestamp = 20L,
                    ),
                    workoutAction(3L, REORDER_WORKOUT, workoutId = 200L, weekStartDate = weekA, timestamp = 30L),
                    weekAction(4L, COMPLETE_WEEK_WORKOUTS, weekA, timestamp = 40L),
                    workoutAction(
                        5L,
                        MOVE_WORKOUT_BETWEEN_DAYS,
                        workoutId = 300L,
                        weekStartDate = weekB,
                        timestamp = 50L,
                    ),
                    weekAction(6L, COMPLETE_WEEK_WORKOUTS, weekB, timestamp = 60L),
                ),
            )

        assertEquals(2, progress.require(TrophyId.GAME_PLAN).currentValue)
        assertEquals(2, progress.require(TrophyId.COMEBACK_WEEK).currentValue)
        assertNull(progress.require(TrophyId.COMEBACK_WEEK).unlockedAt)
        assertFalse(progress.require(TrophyId.COMEBACK_WEEK).isUnlocked)
    }

    @Test
    fun backInFormationAndHoldTheLine_ignoreUndoneCopies() {
        val weekA = LocalDate.of(2026, 3, 2)
        val weekB = weekA.plusWeeks(1)

        val progress =
            engine.compute(
                listOf(
                    weekAction(1L, COPY_LAST_WEEK, weekA, timestamp = 10L),
                    weekAction(2L, UNDO_COPY_LAST_WEEK, weekA, timestamp = 20L),
                    weekAction(3L, COMPLETE_WEEK_WORKOUTS, weekA, timestamp = 30L),
                    weekAction(4L, COPY_LAST_WEEK, weekB, timestamp = 40L),
                    weekAction(5L, COMPLETE_WEEK_WORKOUTS, weekB, timestamp = 50L),
                ),
            )

        assertEquals(1, progress.require(TrophyId.BACK_IN_FORMATION).currentValue)
        assertEquals(1, progress.require(TrophyId.HOLD_THE_LINE).currentValue)
        assertFalse(progress.require(TrophyId.BACK_IN_FORMATION).isUnlocked)
        assertFalse(progress.require(TrophyId.HOLD_THE_LINE).isUnlocked)
    }

    @Test
    fun matchFitness_ignoresUndoneCompletionActions() {
        val progress =
            engine.compute(
                listOf(
                    workoutAction(1L, COMPLETE_WORKOUT, workoutId = 10L, weekStartDate = null, timestamp = 10L),
                    workoutAction(2L, UNDO_COMPLETE_WORKOUT, workoutId = 10L, weekStartDate = null, timestamp = 20L),
                    workoutAction(3L, COMPLETE_WORKOUT, workoutId = 11L, weekStartDate = null, timestamp = 30L),
                ),
            )

        val matchFitness = progress.require(TrophyId.MATCH_FITNESS)

        assertEquals(1, matchFitness.currentValue)
        assertFalse(matchFitness.isUnlocked)
        assertNull(matchFitness.unlockedAt)
    }

    @Test
    fun matchFitness_dropsWhenWorkoutIsMarkedIncomplete() {
        val progress =
            engine.compute(
                listOf(
                    workoutAction(1L, COMPLETE_WORKOUT, workoutId = 10L, weekStartDate = null, timestamp = 10L),
                    workoutAction(2L, COMPLETE_WORKOUT, workoutId = 11L, weekStartDate = null, timestamp = 20L),
                    workoutAction(3L, INCOMPLETE_WORKOUT, workoutId = 11L, weekStartDate = null, timestamp = 30L),
                ),
            )

        assertEquals(1, progress.require(TrophyId.MATCH_FITNESS).currentValue)
    }

    @Test
    fun matchFitness_restoresWhenIncompleteActionIsUndone() {
        val progress =
            engine.compute(
                listOf(
                    workoutAction(1L, COMPLETE_WORKOUT, workoutId = 10L, weekStartDate = null, timestamp = 10L),
                    workoutAction(2L, COMPLETE_WORKOUT, workoutId = 11L, weekStartDate = null, timestamp = 20L),
                    workoutAction(3L, INCOMPLETE_WORKOUT, workoutId = 11L, weekStartDate = null, timestamp = 30L),
                    workoutAction(4L, UNDO_INCOMPLETE_WORKOUT, workoutId = 11L, weekStartDate = null, timestamp = 40L),
                ),
            )

        assertEquals(2, progress.require(TrophyId.MATCH_FITNESS).currentValue)
    }

    @Test
    fun completedWeekTrophies_dropWhenLastCompletionIsMarkedIncomplete() {
        val weekStart = LocalDate.of(2026, 4, 6)

        val progress =
            engine.compute(
                listOf(
                    weekAction(1L, COPY_LAST_WEEK, weekStart, timestamp = 10L),
                    workoutAction(
                        2L,
                        MOVE_WORKOUT_BETWEEN_DAYS,
                        workoutId = 10L,
                        weekStartDate = weekStart,
                        timestamp = 20L,
                    ),
                    workoutAction(3L, COMPLETE_WORKOUT, workoutId = 10L, weekStartDate = weekStart, timestamp = 30L),
                    weekAction(4L, COMPLETE_WEEK_WORKOUTS, weekStart, timestamp = 40L),
                    workoutAction(5L, INCOMPLETE_WORKOUT, workoutId = 10L, weekStartDate = weekStart, timestamp = 50L),
                ),
            )

        assertEquals(0, progress.require(TrophyId.FULL_TIME).currentValue)
        assertEquals(0, progress.require(TrophyId.IN_FORM).currentValue)
        assertEquals(0, progress.require(TrophyId.COMEBACK_WEEK).currentValue)
        assertEquals(0, progress.require(TrophyId.HOLD_THE_LINE).currentValue)
    }

    @Test
    fun completedWeekTrophies_dropWhenLastCompletionIsUndone() {
        val weekStart = LocalDate.of(2026, 4, 6)

        val progress =
            engine.compute(
                listOf(
                    weekAction(1L, COPY_LAST_WEEK, weekStart, timestamp = 10L),
                    workoutAction(
                        2L,
                        MOVE_WORKOUT_BETWEEN_DAYS,
                        workoutId = 10L,
                        weekStartDate = weekStart,
                        timestamp = 20L,
                    ),
                    workoutAction(
                        3L,
                        COMPLETE_WORKOUT,
                        workoutId = 10L,
                        weekStartDate = weekStart,
                        timestamp = 30L,
                    ),
                    weekAction(4L, COMPLETE_WEEK_WORKOUTS, weekStart, timestamp = 40L),
                    workoutAction(
                        5L,
                        UNDO_COMPLETE_WORKOUT,
                        workoutId = 10L,
                        weekStartDate = weekStart,
                        timestamp = 50L,
                    ),
                ),
            )

        assertEquals(0, progress.require(TrophyId.FULL_TIME).currentValue)
        assertEquals(0, progress.require(TrophyId.IN_FORM).currentValue)
        assertEquals(0, progress.require(TrophyId.COMEBACK_WEEK).currentValue)
        assertEquals(0, progress.require(TrophyId.HOLD_THE_LINE).currentValue)
    }

    @Test
    fun completedWeekTrophies_remainWhenWeekStillHasCompletedWorkout() {
        val weekStart = LocalDate.of(2026, 4, 6)

        val progress =
            engine.compute(
                listOf(
                    workoutAction(1L, COMPLETE_WORKOUT, workoutId = 10L, weekStartDate = weekStart, timestamp = 10L),
                    workoutAction(2L, COMPLETE_WORKOUT, workoutId = 11L, weekStartDate = weekStart, timestamp = 20L),
                    weekAction(3L, COMPLETE_WEEK_WORKOUTS, weekStart, timestamp = 30L),
                    workoutAction(4L, INCOMPLETE_WORKOUT, workoutId = 11L, weekStartDate = weekStart, timestamp = 40L),
                ),
            )

        assertEquals(1, progress.require(TrophyId.FULL_TIME).currentValue)
        assertEquals(1, progress.require(TrophyId.IN_FORM).currentValue)
    }

    @Test
    fun builderTrophies_countCategoryActionsAndSuccessfulBackups() {
        val progress =
            engine.compute(
                listOf(
                    categoryAction(1L, CREATE_CATEGORY, timestamp = 10L),
                    categoryAction(2L, REORDER_CATEGORY, timestamp = 20L),
                    categoryAction(3L, DELETE_CATEGORY, timestamp = 30L),
                    settingsAction(4L, EXPORT_BACKUP, result = "success", timestamp = 40L),
                    settingsAction(5L, IMPORT_BACKUP, result = "failure", timestamp = 50L),
                    settingsAction(6L, IMPORT_BACKUP, result = "success", timestamp = 60L),
                ),
            )

        val teamSheet = progress.require(TrophyId.TEAM_SHEET)
        val kitBag = progress.require(TrophyId.KIT_BAG)

        assertEquals(3, teamSheet.currentValue)
        assertNull(teamSheet.unlockedAt)
        assertEquals(2, kitBag.currentValue)
        assertNull(kitBag.unlockedAt)
    }

    @Test
    fun kickoffSeries_countsManualWorkoutCreationButNotCopiedWeeks() {
        val weekStart = LocalDate.of(2026, 4, 6)

        val progress =
            engine.compute(
                listOf(
                    workoutAction(1L, CREATE_WORKOUT, workoutId = 10L, weekStartDate = weekStart, timestamp = 10L),
                    workoutAction(2L, CREATE_WORKOUT, workoutId = 11L, weekStartDate = weekStart, timestamp = 20L),
                    weekAction(3L, COPY_LAST_WEEK, weekStart.plusWeeks(1), timestamp = 30L),
                ),
            )

        assertEquals(2, progress.require(TrophyId.KICKOFF).currentValue)
        assertEquals(2, progress.require(TrophyId.SET_PIECE).currentValue)
        assertFalse(progress.require(TrophyId.KICKOFF).isUnlocked)
    }

    @Test
    fun protectedTime_countsRestAndBusyButNotSick() {
        val weekStart = LocalDate.of(2026, 4, 6)

        val progress =
            engine.compute(
                listOf(
                    nonWorkoutAction(1L, CREATE_REST_DAY, REST_DAY, weekStart, timestamp = 10L),
                    nonWorkoutAction(2L, CREATE_BUSY, BUSY, weekStart, timestamp = 20L),
                    nonWorkoutAction(3L, CREATE_SICK, SICK, weekStart, timestamp = 30L),
                ),
            )

        val protectedTime = progress.require(TrophyId.PROTECTED_TIME)

        assertEquals(2, protectedTime.currentValue)
        assertFalse(protectedTime.isUnlocked)
        assertNull(protectedTime.unlockedAt)
    }

    @Test
    @Suppress("LongMethod")
    fun raceEventTrophies_unlockAndRevertThroughDeleteAndUndoDelete() {
        val progress =
            engine.compute(
                raceEventHistory(
                    raceAction(1L, CREATE_RACE_EVENT, eventId = 1L, timestamp = 10L),
                    raceAction(2L, CREATE_RACE_EVENT, eventId = 2L, timestamp = 20L),
                    raceAction(3L, CREATE_RACE_EVENT, eventId = 3L, timestamp = 30L),
                    raceAction(4L, CREATE_RACE_EVENT, eventId = 4L, timestamp = 40L),
                    raceAction(5L, CREATE_RACE_EVENT, eventId = 5L, timestamp = 50L),
                    raceAction(6L, CREATE_RACE_EVENT, eventId = 6L, timestamp = 60L),
                    raceAction(7L, CREATE_RACE_EVENT, eventId = 7L, timestamp = 70L),
                    raceAction(8L, CREATE_RACE_EVENT, eventId = 8L, timestamp = 80L),
                    raceAction(9L, CREATE_RACE_EVENT, eventId = 9L, timestamp = 90L),
                    raceAction(10L, CREATE_RACE_EVENT, eventId = 10L, timestamp = 100L),
                    raceAction(11L, COMPLETE_RACE_EVENT, eventId = 1L, timestamp = 110L),
                    raceAction(12L, COMPLETE_RACE_EVENT, eventId = 2L, timestamp = 120L),
                    raceAction(13L, COMPLETE_RACE_EVENT, eventId = 3L, timestamp = 130L),
                    raceAction(14L, COMPLETE_RACE_EVENT, eventId = 4L, timestamp = 140L),
                    raceAction(15L, COMPLETE_RACE_EVENT, eventId = 5L, timestamp = 150L),
                ),
            )

        val eventPlanner = progress.require(TrophyId.EVENT_PLANNER)
        val raceReady = progress.require(TrophyId.RACE_READY)

        assertEquals(10, eventPlanner.currentValue)
        assertTrue(eventPlanner.isUnlocked)
        assertEquals(5, raceReady.currentValue)
        assertTrue(raceReady.isUnlocked)

        val afterDelete =
            engine.compute(
                raceEventHistory(
                    raceAction(1L, CREATE_RACE_EVENT, eventId = 1L, timestamp = 10L),
                    raceAction(2L, CREATE_RACE_EVENT, eventId = 2L, timestamp = 20L),
                    raceAction(3L, CREATE_RACE_EVENT, eventId = 3L, timestamp = 30L),
                    raceAction(4L, CREATE_RACE_EVENT, eventId = 4L, timestamp = 40L),
                    raceAction(5L, CREATE_RACE_EVENT, eventId = 5L, timestamp = 50L),
                    raceAction(6L, CREATE_RACE_EVENT, eventId = 6L, timestamp = 60L),
                    raceAction(7L, CREATE_RACE_EVENT, eventId = 7L, timestamp = 70L),
                    raceAction(8L, CREATE_RACE_EVENT, eventId = 8L, timestamp = 80L),
                    raceAction(9L, CREATE_RACE_EVENT, eventId = 9L, timestamp = 90L),
                    raceAction(10L, CREATE_RACE_EVENT, eventId = 10L, timestamp = 100L),
                    raceAction(11L, COMPLETE_RACE_EVENT, eventId = 1L, timestamp = 110L),
                    raceAction(12L, COMPLETE_RACE_EVENT, eventId = 2L, timestamp = 120L),
                    raceAction(13L, COMPLETE_RACE_EVENT, eventId = 3L, timestamp = 130L),
                    raceAction(14L, COMPLETE_RACE_EVENT, eventId = 4L, timestamp = 140L),
                    raceAction(15L, COMPLETE_RACE_EVENT, eventId = 5L, timestamp = 150L),
                    raceAction(16L, DELETE_RACE_EVENT, eventId = 5L, timestamp = 160L),
                ),
            )

        assertEquals(9, afterDelete.require(TrophyId.EVENT_PLANNER).currentValue)
        assertFalse(afterDelete.require(TrophyId.EVENT_PLANNER).isUnlocked)
        assertEquals(4, afterDelete.require(TrophyId.RACE_READY).currentValue)
        assertFalse(afterDelete.require(TrophyId.RACE_READY).isUnlocked)

        val afterUndoDelete =
            engine.compute(
                raceEventHistory(
                    raceAction(1L, CREATE_RACE_EVENT, eventId = 1L, timestamp = 10L),
                    raceAction(2L, CREATE_RACE_EVENT, eventId = 2L, timestamp = 20L),
                    raceAction(3L, CREATE_RACE_EVENT, eventId = 3L, timestamp = 30L),
                    raceAction(4L, CREATE_RACE_EVENT, eventId = 4L, timestamp = 40L),
                    raceAction(5L, CREATE_RACE_EVENT, eventId = 5L, timestamp = 50L),
                    raceAction(6L, CREATE_RACE_EVENT, eventId = 6L, timestamp = 60L),
                    raceAction(7L, CREATE_RACE_EVENT, eventId = 7L, timestamp = 70L),
                    raceAction(8L, CREATE_RACE_EVENT, eventId = 8L, timestamp = 80L),
                    raceAction(9L, CREATE_RACE_EVENT, eventId = 9L, timestamp = 90L),
                    raceAction(10L, CREATE_RACE_EVENT, eventId = 10L, timestamp = 100L),
                    raceAction(11L, COMPLETE_RACE_EVENT, eventId = 1L, timestamp = 110L),
                    raceAction(12L, COMPLETE_RACE_EVENT, eventId = 2L, timestamp = 120L),
                    raceAction(13L, COMPLETE_RACE_EVENT, eventId = 3L, timestamp = 130L),
                    raceAction(14L, COMPLETE_RACE_EVENT, eventId = 4L, timestamp = 140L),
                    raceAction(15L, COMPLETE_RACE_EVENT, eventId = 5L, timestamp = 150L),
                    raceAction(16L, DELETE_RACE_EVENT, eventId = 5L, timestamp = 160L),
                    raceAction(17L, UNDO_DELETE_RACE_EVENT, eventId = 5L, timestamp = 170L),
                ),
            )

        assertEquals(10, afterUndoDelete.require(TrophyId.EVENT_PLANNER).currentValue)
        assertTrue(afterUndoDelete.require(TrophyId.EVENT_PLANNER).isUnlocked)
        assertEquals(5, afterUndoDelete.require(TrophyId.RACE_READY).currentValue)
        assertTrue(afterUndoDelete.require(TrophyId.RACE_READY).isUnlocked)
    }

    @Test
    fun raceEventCompletionTrophies_handleUndoCompleteAndUndoIncomplete() {
        val progress =
            engine.compute(
                listOf(
                    raceAction(1L, CREATE_RACE_EVENT, eventId = 1L, timestamp = 10L),
                    raceAction(2L, COMPLETE_RACE_EVENT, eventId = 1L, timestamp = 20L),
                    raceAction(3L, UNDO_COMPLETE_RACE_EVENT, eventId = 1L, timestamp = 30L),
                    raceAction(4L, UNDO_INCOMPLETE_RACE_EVENT, eventId = 1L, timestamp = 40L),
                    raceAction(5L, COMPLETE_RACE_EVENT, eventId = 2L, timestamp = 50L),
                    raceAction(6L, INCOMPLETE_RACE_EVENT, eventId = 2L, timestamp = 60L),
                    raceAction(7L, UNDO_INCOMPLETE_RACE_EVENT, eventId = 2L, timestamp = 70L),
                    raceAction(8L, COMPLETE_RACE_EVENT, eventId = 3L, timestamp = 80L),
                    raceAction(9L, COMPLETE_RACE_EVENT, eventId = 4L, timestamp = 90L),
                    raceAction(10L, COMPLETE_RACE_EVENT, eventId = 5L, timestamp = 100L),
                ),
            )

        val raceReady = progress.require(TrophyId.RACE_READY)

        assertEquals(5, raceReady.currentValue)
        assertTrue(raceReady.isUnlocked)
    }

    @Test
    fun categoryTrophies_areBuiltFromVisibleCategoryHistory() {
        val category = TrophyCategoryContext(id = 10L, name = "Strength", colorId = "strength")
        val weekStart = LocalDate.of(2026, 4, 6)

        val progress =
            engine.compute(
                actions =
                    listOf(
                        workoutAction(
                            id = 1L,
                            actionType = COMPLETE_WORKOUT,
                            workoutId = 300L,
                            weekStartDate = weekStart,
                            timestamp = 10L,
                            categoryId = category.id,
                            categoryName = category.name,
                        ),
                        workoutAction(
                            id = 2L,
                            actionType = MOVE_WORKOUT_BETWEEN_DAYS,
                            workoutId = 300L,
                            weekStartDate = weekStart,
                            timestamp = 20L,
                            categoryId = category.id,
                            categoryName = category.name,
                        ),
                        weekAction(3L, COMPLETE_WEEK_WORKOUTS, weekStart, timestamp = 30L),
                    ),
                categories = listOf(category),
            )

        val podiumPlace =
            progress.first { it.definition.id == TrophyId.PODIUM_PLACE && it.categoryId == category.id }
        val inRotation =
            progress.first { it.definition.id == TrophyId.IN_ROTATION && it.categoryId == category.id }
        val homeGround =
            progress.first { it.definition.id == TrophyId.HOME_GROUND && it.categoryId == category.id }
        val trainingBlock =
            progress.first { it.definition.id == TrophyId.TRAINING_BLOCK && it.categoryId == category.id }

        assertEquals(1, podiumPlace.currentValue)
        assertEquals(1, inRotation.currentValue)
        assertEquals(1, homeGround.currentValue)
        assertEquals(1, trainingBlock.currentValue)
        assertFalse(homeGround.isUnlocked)
        assertFalse(podiumPlace.isUnlocked)
    }

    @Test
    fun categoryTrophies_dropWhenWorkoutIsMarkedIncomplete() {
        val category = TrophyCategoryContext(id = 10L, name = "Strength", colorId = "strength")
        val weekStart = LocalDate.of(2026, 4, 6)

        val progress =
            engine.compute(
                actions =
                    listOf(
                        workoutAction(
                            id = 1L,
                            actionType = COMPLETE_WORKOUT,
                            workoutId = 300L,
                            weekStartDate = weekStart,
                            timestamp = 10L,
                            categoryId = category.id,
                            categoryName = category.name,
                        ),
                        workoutAction(
                            id = 2L,
                            actionType = INCOMPLETE_WORKOUT,
                            workoutId = 300L,
                            weekStartDate = weekStart,
                            timestamp = 20L,
                            categoryId = category.id,
                            categoryName = category.name,
                        ),
                        weekAction(3L, COMPLETE_WEEK_WORKOUTS, weekStart, timestamp = 30L),
                    ),
                categories = listOf(category),
            )

        val podiumPlace =
            progress.first { it.definition.id == TrophyId.PODIUM_PLACE && it.categoryId == category.id }
        val homeGround =
            progress.first { it.definition.id == TrophyId.HOME_GROUND && it.categoryId == category.id }

        assertEquals(0, podiumPlace.currentValue)
        assertEquals(0, homeGround.currentValue)
    }

    @Test
    fun repeatedSeriesUnlockIndependentlyFromSharedMetric() {
        val weeks = (0..15).map { LocalDate.of(2026, 1, 5).plusWeeks(it.toLong()) }
        val progress =
            engine.compute(
                weeks.mapIndexed { index, week ->
                    weekAction(
                        id = index.toLong() + 1,
                        actionType = COMPLETE_WEEK_WORKOUTS,
                        weekStartDate = week,
                        timestamp = (index + 1) * 10L,
                    )
                },
            )

        assertTrue(progress.require(TrophyId.FULL_TIME).isUnlocked)
        assertTrue(progress.require(TrophyId.SEASON_BUILDER).isUnlocked)
        assertFalse(progress.require(TrophyId.SEASON_ANCHOR).isUnlocked)
        assertEquals(160L, progress.require(TrophyId.SEASON_BUILDER).unlockedAt)
    }

    @Test
    fun paceCalculatorTrophies_countValidCalculationSessions() {
        val actions =
            (1L..10L).map { id ->
                UserActionRecord(
                    id = id,
                    actionType = USE_PACE_CALCULATOR.name,
                    entityType = APP.name,
                    entityId = null,
                    metadata = null,
                    timestamp = id * 10L,
                )
            }

        val progress = engine.compute(actions)

        assertTrue(progress.require(TrophyId.PACE_SETTER).isUnlocked)
        assertEquals(10, progress.require(TrophyId.SPLIT_STRATEGIST).currentValue)
        assertTrue(progress.require(TrophyId.SPLIT_STRATEGIST).isUnlocked)
        assertFalse(progress.require(TrophyId.PACE_MASTER).isUnlocked)
    }

    @Test
    fun challengeTrophies_trackCompletionRecoveryAndRestore() {
        val challengeId = 700L
        val day1 = LocalDate.of(2026, 8, 1)
        val day2 = day1.plusDays(1)

        val progress =
            engine.compute(
                listOf(
                    challengeAction(
                        id = 1L,
                        actionType = CREATE_CHALLENGE,
                        challengeId = challengeId,
                        title = "Pull-ups",
                        targetType = ChallengeTargetType.TOTAL,
                        targetQuantity = 2_000L,
                        startDate = day1,
                        endDate = day2,
                        timestamp = 10L,
                    ),
                    challengeProgressAction(
                        id = 2L,
                        actionType = CREATE_CHALLENGE_PROGRESS_ENTRY,
                        challengeId = challengeId,
                        entryId = 1L,
                        quantity = 400L,
                        entryDate = day1,
                        timestamp = 20L,
                    ),
                    challengeProgressAction(
                        id = 3L,
                        actionType = CREATE_CHALLENGE_PROGRESS_ENTRY,
                        challengeId = challengeId,
                        entryId = 2L,
                        quantity = 1_600L,
                        entryDate = day2,
                        timestamp = 30L,
                    ),
                ),
            )

        assertEquals(1, progress.require(TrophyId.CHALLENGE_ACCEPTED).currentValue)
        assertEquals(1, progress.require(TrophyId.FIRST_CHALLENGE_WIN).currentValue)
        assertEquals(1, progress.require(TrophyId.BACK_ON_TRACK).currentValue)
        assertTrue(progress.require(TrophyId.FIRST_CHALLENGE_WIN).isUnlocked)
        assertTrue(progress.require(TrophyId.BACK_ON_TRACK).isUnlocked)

        val afterDelete =
            engine.compute(
                listOf(
                    challengeAction(
                        id = 1L,
                        actionType = CREATE_CHALLENGE,
                        challengeId = challengeId,
                        title = "Pull-ups",
                        targetType = ChallengeTargetType.TOTAL,
                        targetQuantity = 2_000L,
                        startDate = day1,
                        endDate = day2,
                        timestamp = 10L,
                    ),
                    challengeProgressAction(
                        id = 2L,
                        actionType = CREATE_CHALLENGE_PROGRESS_ENTRY,
                        challengeId = challengeId,
                        entryId = 1L,
                        quantity = 400L,
                        entryDate = day1,
                        timestamp = 20L,
                    ),
                    challengeProgressAction(
                        id = 3L,
                        actionType = CREATE_CHALLENGE_PROGRESS_ENTRY,
                        challengeId = challengeId,
                        entryId = 2L,
                        quantity = 1_600L,
                        entryDate = day2,
                        timestamp = 30L,
                    ),
                    challengeProgressAction(
                        id = 4L,
                        actionType = DELETE_CHALLENGE_PROGRESS_ENTRY,
                        challengeId = challengeId,
                        entryId = 2L,
                        quantity = 1_600L,
                        entryDate = day2,
                        timestamp = 40L,
                    ),
                ),
            )

        assertEquals(0, afterDelete.require(TrophyId.FIRST_CHALLENGE_WIN).currentValue)
        assertEquals(0, afterDelete.require(TrophyId.BACK_ON_TRACK).currentValue)

        val afterRestore =
            engine.compute(
                listOf(
                    challengeAction(
                        id = 1L,
                        actionType = CREATE_CHALLENGE,
                        challengeId = challengeId,
                        title = "Pull-ups",
                        targetType = ChallengeTargetType.TOTAL,
                        targetQuantity = 2_000L,
                        startDate = day1,
                        endDate = day2,
                        timestamp = 10L,
                    ),
                    challengeProgressAction(
                        id = 2L,
                        actionType = CREATE_CHALLENGE_PROGRESS_ENTRY,
                        challengeId = challengeId,
                        entryId = 1L,
                        quantity = 400L,
                        entryDate = day1,
                        timestamp = 20L,
                    ),
                    challengeProgressAction(
                        id = 3L,
                        actionType = CREATE_CHALLENGE_PROGRESS_ENTRY,
                        challengeId = challengeId,
                        entryId = 2L,
                        quantity = 1_600L,
                        entryDate = day2,
                        timestamp = 30L,
                    ),
                    challengeAction(
                        id = 4L,
                        actionType = DELETE_CHALLENGE,
                        challengeId = challengeId,
                        title = "Pull-ups",
                        targetType = ChallengeTargetType.TOTAL,
                        targetQuantity = 2_000L,
                        startDate = day1,
                        endDate = day2,
                        timestamp = 40L,
                    ),
                    restoreChallengeAction(
                        id = 5L,
                        challengeId = challengeId,
                        title = "Pull-ups",
                        targetType = ChallengeTargetType.TOTAL,
                        targetQuantity = 2_000L,
                        startDate = day1,
                        endDate = day2,
                        timestamp = 50L,
                    ),
                ),
            )

        assertEquals(1, afterRestore.require(TrophyId.FIRST_CHALLENGE_WIN).currentValue)
        assertEquals(1, afterRestore.require(TrophyId.BACK_ON_TRACK).currentValue)
    }

    @Test
    fun challengeCreationTrophies_unlockAtFirstFifthAndFifteenthCreation() {
        val startDate = LocalDate.of(2026, 8, 1)
        val actions =
            List(15) { index ->
                challengeAction(
                    id = index + 1L,
                    actionType = CREATE_CHALLENGE,
                    challengeId = 800L + index,
                    title = "Challenge ${index + 1}",
                    targetType = ChallengeTargetType.TOTAL,
                    targetQuantity = 100L + index,
                    startDate = startDate.plusDays(index.toLong()),
                    endDate = startDate.plusDays(index.toLong() + 13),
                    timestamp = (index + 1L) * 10L,
                )
            }

        val progress = engine.compute(actions)

        assertEquals(15, progress.require(TrophyId.CHALLENGE_ACCEPTED).currentValue)
        assertEquals(15, progress.require(TrophyId.CHALLENGE_GOAL_SETTER).currentValue)
        assertEquals(15, progress.require(TrophyId.CHALLENGE_GOAL_ARCHITECT).currentValue)
        assertEquals(10L, progress.require(TrophyId.CHALLENGE_ACCEPTED).unlockedAt)
        assertEquals(50L, progress.require(TrophyId.CHALLENGE_GOAL_SETTER).unlockedAt)
        assertEquals(150L, progress.require(TrophyId.CHALLENGE_GOAL_ARCHITECT).unlockedAt)
        assertTrue(progress.require(TrophyId.CHALLENGE_ACCEPTED).isUnlocked)
        assertTrue(progress.require(TrophyId.CHALLENGE_GOAL_SETTER).isUnlocked)
        assertTrue(progress.require(TrophyId.CHALLENGE_GOAL_ARCHITECT).isUnlocked)
    }

    @Test
    fun challengeCreationTrophies_keepHigherLevelsLockedBelowThresholds() {
        val startDate = LocalDate.of(2026, 8, 1)
        val actions =
            List(4) { index ->
                challengeAction(
                    id = index + 1L,
                    actionType = CREATE_CHALLENGE,
                    challengeId = 900L + index,
                    title = "Challenge ${index + 1}",
                    targetType = ChallengeTargetType.TOTAL,
                    targetQuantity = 100L + index,
                    startDate = startDate.plusDays(index.toLong()),
                    endDate = startDate.plusDays(index.toLong() + 13),
                    timestamp = (index + 1L) * 10L,
                )
            }

        val progress = engine.compute(actions)

        assertEquals(4, progress.require(TrophyId.CHALLENGE_GOAL_SETTER).currentValue)
        assertEquals(4, progress.require(TrophyId.CHALLENGE_GOAL_ARCHITECT).currentValue)
        assertFalse(progress.require(TrophyId.CHALLENGE_GOAL_SETTER).isUnlocked)
        assertFalse(progress.require(TrophyId.CHALLENGE_GOAL_ARCHITECT).isUnlocked)
        assertNull(progress.require(TrophyId.CHALLENGE_GOAL_SETTER).unlockedAt)
        assertNull(progress.require(TrophyId.CHALLENGE_GOAL_ARCHITECT).unlockedAt)
    }

    @Test
    fun challengeTrophies_ignoreMalformedChallengeDates() {
        val progress =
            engine.compute(
                listOf(
                    malformedChallengeAction(
                        id = 1L,
                        challengeId = 700L,
                        startDate = "not-a-date",
                        endDate = "2026-08-02",
                        timestamp = 10L,
                    ),
                    challengeProgressAction(
                        id = 2L,
                        actionType = CREATE_CHALLENGE_PROGRESS_ENTRY,
                        challengeId = 700L,
                        entryId = 1L,
                        quantity = 100L,
                        entryDate = LocalDate.of(2026, 8, 2),
                        timestamp = 20L,
                    ),
                ),
            )

        assertEquals(0, progress.require(TrophyId.CHALLENGE_ACCEPTED).currentValue)
        assertEquals(0, progress.require(TrophyId.FIRST_CHALLENGE_WIN).currentValue)
        assertFalse(progress.require(TrophyId.FIRST_CHALLENGE_WIN).isUnlocked)
    }

    @Test
    fun challengeTrophies_ignoreMalformedProgressDates() {
        val progress =
            engine.compute(
                listOf(
                    challengeAction(
                        id = 1L,
                        actionType = CREATE_CHALLENGE,
                        challengeId = 701L,
                        title = "Pull-ups",
                        targetType = ChallengeTargetType.TOTAL,
                        targetQuantity = 100L,
                        startDate = LocalDate.of(2026, 8, 1),
                        endDate = LocalDate.of(2026, 8, 2),
                        timestamp = 10L,
                    ),
                    malformedChallengeProgressAction(
                        id = 2L,
                        challengeId = 701L,
                        entryId = 1L,
                        quantity = 100L,
                        entryDate = "not-a-date",
                        timestamp = 20L,
                    ),
                ),
            )

        assertEquals(1, progress.require(TrophyId.CHALLENGE_ACCEPTED).currentValue)
        assertEquals(0, progress.require(TrophyId.FIRST_CHALLENGE_WIN).currentValue)
        assertFalse(progress.require(TrophyId.FIRST_CHALLENGE_WIN).isUnlocked)
    }

    private fun List<TrophyProgress>.require(trophyId: TrophyId) = first { it.definition.id == trophyId }

    private fun weekAction(
        id: Long,
        actionType: com.rafaelfelipeac.hermes.core.useraction.model.UserActionType,
        weekStartDate: LocalDate,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = actionType.name,
            entityType = WEEK.name,
            entityId = weekStartDate.toEpochDay(),
            metadata = metadataJson(WEEK_START_DATE to weekStartDate.toString()),
            timestamp = timestamp,
        )
    }

    private fun workoutAction(
        id: Long,
        actionType: com.rafaelfelipeac.hermes.core.useraction.model.UserActionType,
        workoutId: Long,
        weekStartDate: LocalDate?,
        timestamp: Long,
        categoryId: Long? = null,
        categoryName: String? = null,
    ): UserActionRecord {
        val metadataPairs = linkedMapOf<String, String>()
        weekStartDate?.let { metadataPairs[WEEK_START_DATE] = it.toString() }
        categoryId?.let { metadataPairs[CATEGORY_ID] = it.toString() }
        categoryName?.let { metadataPairs[CATEGORY_NAME] = it }
        val metadata = metadataPairs.takeIf { it.isNotEmpty() }?.let { metadataJson(*it.toList().toTypedArray()) }

        return UserActionRecord(
            id = id,
            actionType = actionType.name,
            entityType = WORKOUT.name,
            entityId = workoutId,
            metadata = metadata,
            timestamp = timestamp,
        )
    }

    private fun categoryAction(
        id: Long,
        actionType: com.rafaelfelipeac.hermes.core.useraction.model.UserActionType,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = actionType.name,
            entityType = CATEGORY.name,
            entityId = id,
            metadata = null,
            timestamp = timestamp,
        )
    }

    private fun settingsAction(
        id: Long,
        actionType: com.rafaelfelipeac.hermes.core.useraction.model.UserActionType,
        result: String,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = actionType.name,
            entityType = SETTINGS.name,
            entityId = null,
            metadata = metadataJson(RESULT to result),
            timestamp = timestamp,
        )
    }

    private fun challengeAction(
        id: Long,
        actionType: UserActionType,
        challengeId: Long,
        title: String,
        targetType: ChallengeTargetType,
        targetQuantity: Long,
        startDate: LocalDate,
        endDate: LocalDate,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = actionType.name,
            entityType = com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.CHALLENGE.name,
            entityId = challengeId,
            metadata =
                metadataJson(
                    CHALLENGE_ID to challengeId.toString(),
                    CHALLENGE_TITLE to title,
                    CHALLENGE_TARGET_TYPE to targetType.name,
                    CHALLENGE_TARGET_QUANTITY to targetQuantity.toString(),
                    CHALLENGE_START_DATE to startDate.toString(),
                    CHALLENGE_END_DATE to endDate.toString(),
                    CHALLENGE_LIFECYCLE to ChallengeLifecycle.ACTIVE.name,
                ),
            timestamp = timestamp,
        )
    }

    private fun challengeProgressAction(
        id: Long,
        actionType: UserActionType,
        challengeId: Long,
        entryId: Long,
        quantity: Long,
        entryDate: LocalDate,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = actionType.name,
            entityType = com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.CHALLENGE.name,
            entityId = entryId,
            metadata =
                metadataJson(
                    CHALLENGE_ID to challengeId.toString(),
                    CHALLENGE_PROGRESS_ENTRY_ID to entryId.toString(),
                    CHALLENGE_PROGRESS_QUANTITY to quantity.toString(),
                    CHALLENGE_PROGRESS_DATE to entryDate.toString(),
                ),
            timestamp = timestamp,
        )
    }

    private fun malformedChallengeAction(
        id: Long,
        challengeId: Long,
        startDate: String,
        endDate: String,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = CREATE_CHALLENGE.name,
            entityType = com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.CHALLENGE.name,
            entityId = challengeId,
            metadata =
                metadataJson(
                    CHALLENGE_ID to challengeId.toString(),
                    CHALLENGE_TITLE to "Pull-ups",
                    CHALLENGE_TARGET_TYPE to ChallengeTargetType.TOTAL.name,
                    CHALLENGE_TARGET_QUANTITY to "100",
                    CHALLENGE_START_DATE to startDate,
                    CHALLENGE_END_DATE to endDate,
                    CHALLENGE_LIFECYCLE to ChallengeLifecycle.ACTIVE.name,
                ),
            timestamp = timestamp,
        )
    }

    private fun malformedChallengeProgressAction(
        id: Long,
        challengeId: Long,
        entryId: Long,
        quantity: Long,
        entryDate: String,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = CREATE_CHALLENGE_PROGRESS_ENTRY.name,
            entityType = com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.CHALLENGE.name,
            entityId = entryId,
            metadata =
                metadataJson(
                    CHALLENGE_ID to challengeId.toString(),
                    CHALLENGE_PROGRESS_ENTRY_ID to entryId.toString(),
                    CHALLENGE_PROGRESS_QUANTITY to quantity.toString(),
                    CHALLENGE_PROGRESS_DATE to entryDate,
                ),
            timestamp = timestamp,
        )
    }

    private fun restoreChallengeAction(
        id: Long,
        challengeId: Long,
        title: String,
        targetType: ChallengeTargetType,
        targetQuantity: Long,
        startDate: LocalDate,
        endDate: LocalDate,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = RESTORE_CHALLENGE.name,
            entityType = com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.CHALLENGE.name,
            entityId = challengeId,
            metadata =
                metadataJson(
                    CHALLENGE_ID to challengeId.toString(),
                    CHALLENGE_TITLE to title,
                    CHALLENGE_TARGET_TYPE to targetType.name,
                    CHALLENGE_TARGET_QUANTITY to targetQuantity.toString(),
                    CHALLENGE_START_DATE to startDate.toString(),
                    CHALLENGE_END_DATE to endDate.toString(),
                    CHALLENGE_LIFECYCLE to ChallengeLifecycle.ACTIVE.name,
                ),
            timestamp = timestamp,
        )
    }

    private fun nonWorkoutAction(
        id: Long,
        actionType: com.rafaelfelipeac.hermes.core.useraction.model.UserActionType,
        entityType: com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType,
        weekStartDate: LocalDate,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = actionType.name,
            entityType = entityType.name,
            entityId = id,
            metadata = metadataJson(WEEK_START_DATE to weekStartDate.toString()),
            timestamp = timestamp,
        )
    }

    private fun metadataJson(vararg pairs: Pair<String, String>): String {
        return UserActionMetadataSerializer.toJson(pairs.toMap())
    }

    private fun raceEventHistory(vararg actions: UserActionRecord): List<UserActionRecord> {
        return actions.toList()
    }

    private fun raceAction(
        id: Long,
        actionType: UserActionType,
        eventId: Long,
        timestamp: Long,
    ): UserActionRecord {
        return UserActionRecord(
            id = id,
            actionType = actionType.name,
            entityType = RACE_EVENT.name,
            entityId = eventId,
            metadata = null,
            timestamp = timestamp,
        )
    }
}
