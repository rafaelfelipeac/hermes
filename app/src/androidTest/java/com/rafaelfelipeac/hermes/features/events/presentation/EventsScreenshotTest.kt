package com.rafaelfelipeac.hermes.features.events.presentation

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.EventsTestViewportHeight
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.EventsTestViewportWidth
import com.rafaelfelipeac.hermes.core.ui.theme.HermesTheme
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_RUN
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.RUN_ID
import com.rafaelfelipeac.hermes.features.categories.presentation.model.CategoryUi
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.canonicalStorageWeekStart
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType.RACE_EVENT
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.model.WorkoutUi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.Locale

private const val VIEWPORT = "events-viewport"
private const val RACE = "City 10K"
private const val RUN = "Run"
private const val CAPTURE = "hermesCapture"
private const val OUTPUT = "events.png"
private const val SCALE = 2f

class EventsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun populatedLight() {
        val state = fixture()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(SCALE, fontScale = 1f)) {
                HermesTheme(darkTheme = false, dynamicColor = false) {
                    Box(Modifier.size(EventsTestViewportWidth, EventsTestViewportHeight).testTag(VIEWPORT)) {
                        Surface {
                            EventsContent(
                                state = state,
                                onEditEvent = {},
                                onToggleCompleted = { _, _ -> },
                                onDeleteEvent = {},
                            )
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_024L)
        compose.onNodeWithText(RACE).assertIsDisplayed()
        if (InstrumentationRegistry.getArguments().containsKey(CAPTURE)) {
            capture()
        }
    }

    private fun capture() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(Locale.US, context.resources.configuration.locales[0])
        assertEquals(Locale.US, Locale.getDefault())
        val image = compose.onNodeWithTag(VIEWPORT).captureToImage().asAndroidBitmap()
        assertEquals(840, image.width)
        assertEquals(1440, image.height)
        File(context.cacheDir, OUTPUT).outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun fixture(): EventsUiState {
        val today = LocalDate.of(2026, 12, 28)
        val date = today.plusDays(6)
        val race =
            WorkoutUi(
                id = 1L,
                weekStartDate = canonicalStorageWeekStart(date),
                dayOfWeek = date.dayOfWeek,
                type = RACE,
                description = "Riverside Park",
                isCompleted = false,
                isRestDay = false,
                categoryId = RUN_ID,
                categoryColorId = COLOR_RUN,
                categoryName = RUN,
                order = 0,
                eventType = RACE_EVENT,
            )
        return EventsUiState(
            events = listOf(race),
            categories = listOf(CategoryUi(RUN_ID, RUN, COLOR_RUN, 0, isHidden = false, isSystem = true)),
            today = today,
        )
    }
}
