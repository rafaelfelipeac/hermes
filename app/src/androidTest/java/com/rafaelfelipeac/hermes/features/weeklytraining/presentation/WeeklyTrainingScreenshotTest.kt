package com.rafaelfelipeac.hermes.features.weeklytraining.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.rafaelfelipeac.hermes.core.ui.captureIfRequested
import com.rafaelfelipeac.hermes.core.ui.components.calendar.weeklytraining.WeeklyTrainingContent
import com.rafaelfelipeac.hermes.core.ui.renderLight
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_RUN
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_STRENGTH
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.RUN_ID
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.STRENGTH_ID
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.model.WorkoutUi
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.TUESDAY
import java.time.LocalDate

private const val RUN = "Easy run"
private const val STRENGTH = "Lower body"
private const val OUTPUT = "weekly-training.png"

class WeeklyTrainingScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun populatedLight() {
        val monday = LocalDate.of(2026, 12, 28)
        val workouts = workouts(monday)
        compose.renderLight {
            WeeklyTrainingContent(
                selectedDate = monday,
                workouts = workouts,
                onWorkoutMoved = { _, _, _, _ -> },
                onWorkoutCompletionChanged = { _, _ -> },
                onWorkoutEdit = {},
                onWorkoutDelete = {},
            )
        }
        compose.onNodeWithText(RUN).assertIsDisplayed()
        compose.onNodeWithText(STRENGTH).assertIsDisplayed()
        compose.captureIfRequested(OUTPUT)
    }

    private fun workouts(monday: LocalDate): List<WorkoutUi> =
        listOf(
            WorkoutUi(
                id = 1L,
                weekStartDate = monday,
                dayOfWeek = MONDAY,
                type = RUN,
                description = "30 minutes at a conversational pace",
                isCompleted = true,
                isRestDay = false,
                categoryId = RUN_ID,
                categoryColorId = COLOR_RUN,
                categoryName = "Run",
                order = 0,
            ),
            WorkoutUi(
                id = 2L,
                weekStartDate = monday,
                dayOfWeek = TUESDAY,
                type = STRENGTH,
                description = "Squats and reverse lunges",
                isCompleted = false,
                isRestDay = false,
                categoryId = STRENGTH_ID,
                categoryColorId = COLOR_STRENGTH,
                categoryName = "Strength",
                order = 0,
            ),
        )
}
