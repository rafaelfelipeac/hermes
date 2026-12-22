package com.rafaelfelipeac.hermes.features.challenges.presentation

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.components.formatWorkoutDate
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ChallengeChartCompactViewportWidth
import com.rafaelfelipeac.hermes.core.ui.theme.HermesTheme
import com.rafaelfelipeac.hermes.features.challenges.domain.model.Challenge
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeLifecycle
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeProgressEntry
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeQuantity
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeTargetType
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

private const val CHART_LIGHT_PREVIEW = "challenge-chart-light.png"
private const val CHART_DARK_PREVIEW = "challenge-chart-dark-large-text.png"

class ChallengeProgressChartTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val today = LocalDate.of(2026, 8, 5)
    private val locale = Locale.getDefault()

    @Test
    fun defaultsToFullChallengeAndFiltersToDailyPointsWithTouchAndDrag() {
        showChart(listOf(entry(today.minusDays(2), 30L), entry(today, 25L)))
        composeRule.onNodeWithText(context.getString(R.string.challenges_chart_weekly)).assertIsDisplayed()
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_TOTAL).assertTextEquals(quantity(55L))

        selectWeek()
        composeRule.onNodeWithText(context.getString(R.string.challenges_chart_daily)).assertIsDisplayed()
        selectLastPoint()
        assertSelection(today, 25L)

        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_PLOT).performTouchInput {
            swipe(Offset(width * 0.9f, centerY), Offset.Zero.copy(y = centerY))
        }
        assertSelection(today.minusDays(6), 0L)
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_PLOT).performTouchInput {
            swipe(Offset(width * 0.1f, centerY), Offset(width.toFloat(), centerY))
        }
        assertSelection(today, 25L)
    }

    @Test
    fun filterAndSelectedPointSurviveRestorationAndResetForAnotherChallenge() {
        var challenge by mutableStateOf(challenge())
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            HermesTheme {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ChallengeProgressChartCard(challenge, listOf(entry(today, 25L)), today)
                }
            }
        }
        selectWeek()
        selectLastPoint()
        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText(context.getString(R.string.challenges_chart_range_week)).assertIsSelected()
        assertSelection(today, 25L)
        composeRule.runOnIdle { challenge = challenge.copy(id = 2L) }
        composeRule.onNodeWithText(context.getString(R.string.challenges_chart_weekly)).assertIsDisplayed()
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_SELECTION)
            .assertTextEquals(context.getString(R.string.challenges_chart_touch_hint))
    }

    @Test
    fun entriesAndMidnightRefreshTotalsAndSelectedPoint() {
        var entries by mutableStateOf(listOf(entry(today, 10L)))
        var currentDay by mutableStateOf(today)
        composeRule.setContent {
            HermesTheme {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ChallengeProgressChartCard(challenge(), entries, currentDay)
                }
            }
        }
        selectWeek()
        selectLastPoint()
        assertSelection(today, 10L)
        composeRule.runOnIdle { entries = entries + entry(today, 20L).copy(id = 2L) }
        assertSelection(today, 30L)
        composeRule.runOnIdle { entries = listOf(entry(today.minusDays(1L), 25L)) }
        assertSelection(today, 0L)
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_TOTAL).assertTextEquals(quantity(25L))
        composeRule.runOnIdle { entries = emptyList() }
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_TOTAL).assertTextEquals(quantity(0L))
        composeRule.runOnIdle { entries = listOf(entry(today, 10L)) }
        assertSelection(today, 10L)
        composeRule.runOnIdle { currentDay = today.plusDays(1L) }
        selectLastPoint()
        assertSelection(today.plusDays(1L), 0L)
    }

    @Test
    fun accessibilityActionsExplorePointsAndChangingRangeClearsSelection() {
        showChart(listOf(entry(today.minusDays(6L), 10L)))
        selectWeek()
        val nextLabel = context.getString(R.string.challenges_chart_next)
        val next =
            composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_PLOT)
                .fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == nextLabel }
        composeRule.runOnIdle { next.action() }
        assertSelection(today.minusDays(6L), 10L)
        composeRule.onNodeWithText(context.getString(R.string.challenges_chart_range_month)).performClick()
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_SELECTION)
            .assertTextEquals(context.getString(R.string.challenges_chart_touch_hint))
    }

    @Test
    fun futureChallengeShowsExplanationWithoutFutureZeroPoints() {
        showChart(emptyList(), challenge().copy(startDate = today.plusDays(1L)))
        composeRule.onNodeWithText(context.getString(R.string.challenges_chart_not_started)).assertIsDisplayed()
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_PLOT).assertDoesNotExist()
    }

    @Test
    fun emptySingleDayChallengeShowsZeroWithoutInteraction() {
        showChart(emptyList(), challenge().copy(startDate = today, endDate = today))
        composeRule.onNodeWithText(context.getString(R.string.challenges_chart_empty))
            .performScrollTo().assertIsDisplayed()
        assertSelection(today, 0L)
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_FILTERS).assertDoesNotExist()
    }

    @Test
    fun completedSingleDayChallengeShowsCombinedCountAndOneDate() {
        showChart(
            listOf(entry(today, 10L), entry(today, 15L).copy(id = 2L)),
            challenge().copy(
                startDate = today,
                endDate = today,
                targetType = ChallengeTargetType.TOTAL,
                targetQuantity = 25L,
            ),
        )
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_TOTAL).assertTextEquals(quantity(25L))
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_PLOT).assertIsDisplayed()
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_FILTERS).assertDoesNotExist()
        assertSelection(today, 25L)
    }

    @Test
    fun compactChartSupportsLightAndDarkThemesAndLargeText() {
        var dark by mutableStateOf(false)
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, if (dark) 1.5f else 1f)) {
                HermesTheme(darkTheme = dark, dynamicColor = false) {
                    Box(Modifier.width(ChallengeChartCompactViewportWidth).verticalScroll(rememberScrollState())) {
                        ChallengeProgressChartCard(
                            challenge(),
                            listOf(entry(today.minusDays(6), 10L), entry(today.minusDays(2), 30L), entry(today, 25L)),
                            today,
                        )
                    }
                }
            }
        }
        selectWeek()
        selectLastPoint()
        assertSelection(today, 25L)
        val plot = composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_PLOT).fetchSemanticsNode().boundsInRoot
        val readout = composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_SELECTION).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Short axis labels should leave at least 85% of the content width for the plot",
            plot.width >= readout.width * 0.85f,
        )
        savePreview(CHART_LIGHT_PREVIEW)
        composeRule.runOnIdle { dark = true }
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_SELECTION).performScrollTo().assertIsDisplayed()
        assertSelection(today, 25L)
        savePreview(CHART_DARK_PREVIEW)
    }

    private fun savePreview(name: String) {
        val bitmap = composeRule.onNodeWithTag(CHALLENGES_TAG_DETAIL_CHART).captureToImage().asAndroidBitmap()
        File(context.filesDir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun showChart(
        entries: List<ChallengeProgressEntry>,
        challenge: Challenge = challenge(),
    ) {
        composeRule.setContent {
            HermesTheme {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ChallengeProgressChartCard(challenge, entries, today)
                }
            }
        }
    }

    private fun selectWeek() {
        val label = context.getString(R.string.challenges_chart_range_week)
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_FILTERS).performScrollTo()
            .performScrollToNode(hasText(label))
        composeRule.onNodeWithText(label).performClick()
    }

    private fun selectLastPoint() {
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_PLOT).performScrollTo().performTouchInput {
            click(Offset(width - 1f, centerY))
        }
    }

    private fun assertSelection(
        date: LocalDate,
        quantity: Long,
    ) {
        composeRule.onNodeWithTag(CHALLENGES_TAG_CHART_SELECTION).assertTextEquals(
            context.getString(R.string.challenges_chart_point, formatWorkoutDate(date, locale), quantity(quantity)),
        )
    }

    private fun quantity(value: Long) = ChallengeQuantity.format(value, locale)

    private fun challenge() =
        Challenge(
            id = 1L,
            title = "Push-ups",
            targetType = ChallengeTargetType.DAILY,
            targetQuantity = 10L,
            startDate = LocalDate.of(2026, 1, 1),
            endDate = LocalDate.of(2026, 12, 31),
            lifecycle = ChallengeLifecycle.ACTIVE,
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
        )

    private fun entry(
        date: LocalDate,
        quantity: Long,
    ) = ChallengeProgressEntry(
        id = 1L,
        challengeId = 1L,
        quantity = quantity,
        entryDate = date,
        occurredAt = Instant.EPOCH,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
    )
}
