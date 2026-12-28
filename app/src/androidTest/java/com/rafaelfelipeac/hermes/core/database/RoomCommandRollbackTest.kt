package com.rafaelfelipeac.hermes.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelfelipeac.hermes.core.useraction.data.RoomUserActionLogger
import com.rafaelfelipeac.hermes.core.useraction.data.local.UserActionEntity
import com.rafaelfelipeac.hermes.core.useraction.domain.UserAction
import com.rafaelfelipeac.hermes.core.useraction.domain.UserActionLogger
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.CATEGORY_NAME
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.NEW_TYPE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataKeys.WEEK_START_DATE
import com.rafaelfelipeac.hermes.core.useraction.metadata.UserActionMetadataSerializer
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.CATEGORY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionEntityType.WORKOUT
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.REORDER_CATEGORY
import com.rafaelfelipeac.hermes.core.useraction.model.UserActionType.UPDATE_NOTE
import com.rafaelfelipeac.hermes.features.categories.data.RoomCategoryCommandRepository
import com.rafaelfelipeac.hermes.features.categories.data.local.CategoryEntity
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_CYCLING
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_RUN
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_SWIM
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.CYCLING_ID
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.RUN_ID
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.SWIM_ID
import com.rafaelfelipeac.hermes.features.weeklytraining.data.RoomWeeklyTrainingCommandRepository
import com.rafaelfelipeac.hermes.features.weeklytraining.data.local.WorkoutEntity
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutNoteCommand
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RoomCommandRollbackTest {
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HermesDatabase::class.java)
            .build()

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun moveCategory_rollsBackSwapAndActivity() =
        runTest {
            assertReorderRollback(listOf(SWIM_ID, RUN_ID, CYCLING_ID)) {
                it.moveCategory(RUN_ID, delta = 1)
            }
        }

    @Test
    fun moveCategoryToPosition_rollsBackEntireRangeAndActivity() =
        runTest {
            assertReorderRollback(listOf(SWIM_ID, CYCLING_ID, RUN_ID)) {
                it.moveCategoryToPosition(RUN_ID, targetIndex = 2)
            }
        }

    @Test
    fun updateNote_rollsBackTextTimestampAndActivity() =
        runTest {
            val original =
                WorkoutEntity(
                    id = 10L,
                    weekStartDate = LocalDate.of(2026, 9, 7),
                    dayOfWeek = 2,
                    type = "Run",
                    description = "Intervals",
                    isCompleted = true,
                    isRestDay = false,
                    categoryId = null,
                    note = "Original reflection",
                    noteUpdatedAt = 123L,
                    sortOrder = 0,
                )
            val edited = original.copy(note = "Private revision", noteUpdatedAt = 456L)
            val workouts = database.workoutDao()
            workouts.insert(original)
            val logger =
                failAfterInsert { row ->
                    assertEquals(edited, workouts.getWorkout(original.id))
                    assertEquals(UPDATE_NOTE.name, row.actionType)
                    assertEquals(WORKOUT.name, row.entityType)
                    assertEquals(original.id, row.entityId)
                    assertEquals(
                        mapOf(WEEK_START_DATE to original.weekStartDate.toString(), NEW_TYPE to original.type),
                        UserActionMetadataSerializer.fromJson(row.metadata),
                    )
                }
            val repository = RoomWeeklyTrainingCommandRepository(database, logger)

            expectLogFailure {
                repository.updateNote(WorkoutNoteCommand(original.id, edited.note, edited.noteUpdatedAt))
            }

            assertEquals(original, workouts.getWorkout(original.id))
            assertTrue(database.userActionDao().getAll().isEmpty())
        }

    private suspend fun assertReorderRollback(
        expectedOrder: List<Long>,
        move: suspend (RoomCategoryCommandRepository) -> Unit,
    ) {
        val original =
            listOf(
                CategoryEntity(RUN_ID, "Run", COLOR_RUN, 0, false, false),
                CategoryEntity(SWIM_ID, "Swim", COLOR_SWIM, 1, false, false),
                CategoryEntity(CYCLING_ID, "Cycle", COLOR_CYCLING, 2, false, false),
            )
        val categories = database.categoryDao()
        categories.insertAll(original)
        val logger =
            failAfterInsert { row ->
                val moved = categories.getCategories()
                assertEquals(expectedOrder, moved.map { it.id })
                assertEquals(listOf(0, 1, 2), moved.map { it.sortOrder })
                assertEquals(REORDER_CATEGORY.name, row.actionType)
                assertEquals(CATEGORY.name, row.entityType)
                assertEquals(RUN_ID, row.entityId)
                assertEquals(
                    mapOf(CATEGORY_NAME to original.first().name),
                    UserActionMetadataSerializer.fromJson(row.metadata),
                )
            }

        expectLogFailure { move(RoomCategoryCommandRepository(database, logger)) }

        assertEquals(original, categories.getCategories())
        assertTrue(database.userActionDao().getAll().isEmpty())
    }

    private fun failAfterInsert(checkWrites: suspend (UserActionEntity) -> Unit): UserActionLogger =
        object : UserActionLogger {
            override suspend fun log(action: UserAction) {
                val actions = database.userActionDao()
                RoomUserActionLogger(actions).log(action)
                checkWrites(actions.getAll().single())
                throw LogFailure()
            }
        }

    private suspend fun expectLogFailure(command: suspend () -> Unit) {
        try {
            command()
            throw AssertionError("Expected failure after Activity insert")
        } catch (_: LogFailure) {
            return
        }
    }

    private class LogFailure : RuntimeException()
}
