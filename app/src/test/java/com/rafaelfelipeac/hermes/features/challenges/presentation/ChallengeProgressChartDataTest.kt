package com.rafaelfelipeac.hermes.features.challenges.presentation

import com.rafaelfelipeac.hermes.features.challenges.domain.model.Challenge
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeLifecycle
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeProgressEntry
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeTargetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ChallengeProgressChartDataTest {
    @Test
    fun lateStart_keepsEarlierMonthsAtZeroAndSumsRepeatedEntries() {
        val data =
            chart(
                entries = listOf(entry("2026-08-03", 10), entry("2026-08-03", 20), entry("2026-08-04", 25)),
            )

        assertEquals(ChallengeChartGrouping.WEEKLY, data.grouping)
        assertEquals(LocalDate.parse("2026-01-01"), data.startDate)
        assertEquals(LocalDate.parse("2026-08-05"), data.endDate)
        assertTrue(data.points.filter { it.endDate < LocalDate.parse("2026-08-03") }.all { it.quantity == 0L })
        assertEquals(55L, data.points.last().quantity)
        assertEquals(55L, data.total)
    }

    @Test
    fun week_isSevenInclusiveDaysAndPreservesDailyHighsAndLows() {
        val data =
            chart(
                range = ChallengeChartRange.WEEK,
                entries =
                    listOf(
                        entry("2026-07-29", 100),
                        entry("2026-07-30", 10),
                        entry("2026-08-01", 30),
                        entry("2026-08-05", 25),
                        entry("2026-08-06", 100),
                        entry("2026-08-05", 100).copy(challengeId = 2L),
                    ),
            )

        assertEquals(ChallengeChartGrouping.DAILY, data.grouping)
        assertEquals(listOf(10L, 0L, 30L, 0L, 0L, 0L, 25L), data.points.map { it.quantity })
        assertEquals(65L, data.total)
        assertEquals(30L, data.axisMaximum)
    }

    @Test
    fun calendarMonths_handleLeapDayAndClampToChallengeStart() {
        val data =
            chart(
                today = "2024-03-31",
                range = ChallengeChartRange.MONTH,
                challenge = challenge("2024-01-01", "2024-12-31"),
            )
        assertEquals(LocalDate.parse("2024-03-01"), data.startDate)
        assertEquals(31, data.points.size)

        val leapDay =
            chart(
                today = "2024-02-29",
                challenge = challenge("2024-02-28", "2024-12-31"),
                range = ChallengeChartRange.MONTH,
                entries = listOf(entry("2024-02-29", 10)),
            )
        assertEquals(listOf(0L, 10L), leapDay.points.map { it.quantity })
    }

    @Test
    fun monthFilters_useCalendarWindowsRatherThanFixedDayCounts() {
        val three = chart(range = ChallengeChartRange.THREE_MONTHS)
        val six = chart(range = ChallengeChartRange.SIX_MONTHS)
        assertEquals(LocalDate.parse("2026-05-06"), three.startDate)
        assertEquals(LocalDate.parse("2026-02-06"), six.startDate)
        assertEquals(ChallengeChartGrouping.WEEKLY, three.grouping)
        assertEquals(ChallengeChartGrouping.WEEKLY, six.grouping)
    }

    @Test
    fun weeklyBuckets_startMondayAndClipPartialWeeksAcrossNewYear() {
        val data =
            chart(
                challenge = challenge("2025-12-31", "2026-12-31"),
                today = "2026-02-02",
                entries = listOf(entry("2025-12-31", 10), entry("2026-01-04", 20), entry("2026-01-05", 25)),
            )
        assertEquals(
            ChallengeChartPoint(LocalDate.parse("2025-12-31"), LocalDate.parse("2026-01-04"), 30L),
            data.points.first(),
        )
        assertEquals(LocalDate.parse("2026-01-05"), data.points[1].startDate)
        assertEquals(25L, data.points[1].quantity)
        assertEquals(
            ChallengeChartPoint(LocalDate.parse("2026-02-02"), LocalDate.parse("2026-02-02"), 0L),
            data.points.last(),
        )
    }

    @Test
    fun moreThanOneYear_groupsCalendarMonthsAndClipsPartialMonths() {
        val data =
            chart(
                challenge = challenge("2024-01-15", "2026-12-31"),
                today = "2025-02-02",
                entries = listOf(entry("2024-02-28", 10), entry("2024-02-29", 20), entry("2025-02-02", 25)),
            )
        assertEquals(ChallengeChartGrouping.MONTHLY, data.grouping)
        assertEquals(14, data.points.size)
        assertEquals(LocalDate.parse("2024-01-15"), data.points.first().startDate)
        assertEquals(LocalDate.parse("2024-01-31"), data.points.first().endDate)
        assertEquals(30L, data.points[1].quantity)
        assertEquals(
            ChallengeChartPoint(LocalDate.parse("2025-02-01"), LocalDate.parse("2025-02-02"), 25L),
            data.points.last(),
        )
        assertEquals(55L, data.total)
    }

    @Test
    fun leapYear_remainsWeeklyFor366Days() {
        val data = chart(challenge = challenge("2024-01-01", "2024-12-31"), today = "2024-12-31")
        assertEquals(ChallengeChartGrouping.WEEKLY, data.grouping)
    }

    @Test
    fun endedAndArchivedChallenge_stopAtEndDateAndExcludeOutOfBoundsEntries() {
        val challenge = challenge("2026-08-01", "2026-08-03").copy(lifecycle = ChallengeLifecycle.ARCHIVED)
        val data =
            chart(
                challenge = challenge,
                entries = listOf(entry("2026-07-31", 100), entry("2026-08-03", 25), entry("2026-08-04", 100)),
            )
        assertEquals(LocalDate.parse("2026-08-03"), data.endDate)
        assertEquals(listOf(0L, 0L, 25L), data.points.map { it.quantity })
        assertEquals(25L, data.total)
    }

    @Test
    fun futureChallenge_hasNoPointsInsteadOfInventingFutureZeros() {
        val data = chart(challenge = challenge("2026-09-01", "2026-12-31"))
        assertTrue(data.points.isEmpty())
        assertEquals(0L, data.total)
    }

    @Test
    fun emptyAndSingleDayChallenges_haveSafeAxisAndVisiblePoint() {
        val data = chart(challenge = challenge("2026-08-05", "2026-08-05"))
        assertEquals(1, data.points.size)
        assertEquals(0L, data.points.single().quantity)
        assertEquals(1L, data.axisMaximum)
        val maximum = chart(entries = listOf(entry("2026-08-05", Long.MAX_VALUE)))
        assertEquals(Long.MAX_VALUE, maximum.total)
        assertEquals(Long.MAX_VALUE, maximum.axisMaximum)
    }

    @Test
    fun pointSelection_roundsToNearestAndClampsToPlot() {
        assertEquals(0, challengeChartPointIndex(-1f, 7))
        assertEquals(3, challengeChartPointIndex(0.5f, 7))
        assertEquals(6, challengeChartPointIndex(2f, 7))
        assertEquals(0, challengeChartPointIndex(0.5f, 1))
    }

    private fun chart(
        challenge: Challenge = challenge(),
        entries: List<ChallengeProgressEntry> = emptyList(),
        today: String = "2026-08-05",
        range: ChallengeChartRange = ChallengeChartRange.ALL,
    ): ChallengeProgressChartData = challengeProgressChartData(challenge, entries, LocalDate.parse(today), range)

    private fun challenge(
        start: String = "2026-01-01",
        end: String = "2026-12-31",
    ) = Challenge(
        id = 1L,
        title = "Push-ups",
        targetType = ChallengeTargetType.DAILY,
        targetQuantity = 10L,
        startDate = LocalDate.parse(start),
        endDate = LocalDate.parse(end),
        lifecycle = ChallengeLifecycle.ACTIVE,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
    )

    private fun entry(
        date: String,
        quantity: Long,
    ) = ChallengeProgressEntry(
        id = 1L,
        challengeId = 1L,
        quantity = quantity,
        entryDate = LocalDate.parse(date),
        occurredAt = Instant.EPOCH,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
    )
}
