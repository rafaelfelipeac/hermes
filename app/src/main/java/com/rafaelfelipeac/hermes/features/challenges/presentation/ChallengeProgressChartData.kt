package com.rafaelfelipeac.hermes.features.challenges.presentation

import com.rafaelfelipeac.hermes.features.challenges.domain.model.Challenge
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeProgressEntry
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeQuantity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

internal enum class ChallengeChartRange(val months: Long? = null) {
    WEEK,
    MONTH(1),
    THREE_MONTHS(3),
    SIX_MONTHS(6),
    ALL,
}

internal enum class ChallengeChartGrouping {
    DAILY,
    WEEKLY,
    MONTHLY,
}

internal data class ChallengeChartPoint(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val quantity: Long,
)

internal data class ChallengeProgressChartData(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val grouping: ChallengeChartGrouping,
    val points: List<ChallengeChartPoint>,
    val total: Long,
) {
    val axisMaximum: Long = (points.maxOfOrNull { it.quantity } ?: 0L).coerceAtLeast(1L)
}

internal fun challengeProgressChartData(
    challenge: Challenge,
    entries: List<ChallengeProgressEntry>,
    today: LocalDate,
    range: ChallengeChartRange,
): ChallengeProgressChartData {
    val end = minOf(today, challenge.endDate)
    val start = maxOf(challenge.startDate, chartRangeStart(range, end, challenge.startDate))
    val days = ChronoUnit.DAYS.between(start, end) + 1L
    val grouping =
        when {
            days <= 31L -> ChallengeChartGrouping.DAILY
            days <= 366L -> ChallengeChartGrouping.WEEKLY
            else -> ChallengeChartGrouping.MONTHLY
        }
    val quantities =
        entries.asSequence()
            .filter { it.challengeId == challenge.id && it.entryDate in start..end }
            .groupBy { chartBucketStart(it.entryDate, grouping) }
            .mapValues { (_, bucket) -> bucket.fold(0L) { sum, entry -> ChallengeQuantity.add(sum, entry.quantity) } }
    val points =
        buildList {
            var bucketStart = chartBucketStart(start, grouping)
            while (bucketStart <= end && start <= end) {
                val next = chartNextBucket(bucketStart, grouping)
                add(
                    ChallengeChartPoint(
                        startDate = maxOf(start, bucketStart),
                        endDate = minOf(end, next.minusDays(1L)),
                        quantity = quantities[bucketStart] ?: 0L,
                    ),
                )
                bucketStart = next
            }
        }
    return ChallengeProgressChartData(
        startDate = start,
        endDate = end,
        grouping = grouping,
        points = points,
        total = points.fold(0L) { sum, point -> ChallengeQuantity.add(sum, point.quantity) },
    )
}

private fun chartRangeStart(
    range: ChallengeChartRange,
    end: LocalDate,
    challengeStart: LocalDate,
): LocalDate =
    when (range) {
        ChallengeChartRange.WEEK -> end.minusDays(6L)
        ChallengeChartRange.ALL -> challengeStart
        else -> end.minusMonths(requireNotNull(range.months)).plusDays(1L)
    }

private fun chartBucketStart(
    date: LocalDate,
    grouping: ChallengeChartGrouping,
): LocalDate =
    when (grouping) {
        ChallengeChartGrouping.DAILY -> date
        ChallengeChartGrouping.WEEKLY -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        ChallengeChartGrouping.MONTHLY -> date.withDayOfMonth(1)
    }

private fun chartNextBucket(
    date: LocalDate,
    grouping: ChallengeChartGrouping,
): LocalDate =
    when (grouping) {
        ChallengeChartGrouping.DAILY -> date.plusDays(1L)
        ChallengeChartGrouping.WEEKLY -> date.plusWeeks(1L)
        ChallengeChartGrouping.MONTHLY -> date.plusMonths(1L)
    }

internal fun challengeChartPointIndex(
    fraction: Float,
    pointCount: Int,
): Int {
    if (pointCount <= 1) return 0
    return (fraction.coerceIn(0f, 1f) * (pointCount - 1)).roundToInt()
}
