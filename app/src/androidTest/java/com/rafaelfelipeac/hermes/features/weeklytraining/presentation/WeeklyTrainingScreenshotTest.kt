package com.rafaelfelipeac.hermes.features.weeklytraining.presentation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.ScreenshotVariant
import com.rafaelfelipeac.hermes.core.ui.captureIfRequested
import com.rafaelfelipeac.hermes.core.ui.components.calendar.weeklytraining.WeeklyTrainingContent
import com.rafaelfelipeac.hermes.core.ui.renderFixture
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
private const val SCREEN = "weekly-training"

class WeeklyTrainingScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun populatedLight() = show(ScreenshotVariant.LIGHT)

    @Test
    fun dark() = show(ScreenshotVariant.DARK)

    @Test
    fun portugueseBrazil() = show(ScreenshotVariant.BRAZIL)

    @Test
    fun arabicRtl() = show(ScreenshotVariant.RTL)

    @Test
    fun largeText() = show(ScreenshotVariant.LARGE)

    @Test
    fun emptyLight() = show(ScreenshotVariant.NO_DATA)

    private fun show(variant: ScreenshotVariant) {
        val monday = LocalDate.of(2026, 12, 28)
        val workouts = if (variant == ScreenshotVariant.NO_DATA) emptyList() else workouts(monday)
        compose.renderFixture(variant) {
            WeeklyTrainingContent(
                selectedDate = monday,
                workouts = workouts,
                onWorkoutMoved = { _, _, _, _ -> },
                onWorkoutCompletionChanged = { _, _ -> },
                onWorkoutEdit = {},
                onWorkoutDelete = {},
            )
        }
        if (variant == ScreenshotVariant.NO_DATA) {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            compose.onAllNodesWithText(context.getString(R.string.weekly_training_no_workouts))[0].assertIsDisplayed()
        } else {
            compose.onNodeWithText(RUN).assertIsDisplayed()
            compose.onNodeWithText(STRENGTH).assertIsDisplayed()
        }
        compose.captureIfRequested(variant.file(SCREEN))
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
