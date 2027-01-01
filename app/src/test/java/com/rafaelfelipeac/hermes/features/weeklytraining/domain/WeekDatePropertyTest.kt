package com.rafaelfelipeac.hermes.features.weeklytraining.domain

import com.rafaelfelipeac.hermes.test.forEachSeed
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.YearMonth

class WeekDatePropertyTest {
    @Test
    fun displayWeekRecoversEachDateAcrossMonthBoundaries() {
        forEachSeed { random ->
            val month = YearMonth.of(1900 + random.nextInt(201), 1 + random.nextInt(12))
            val date = month.atEndOfMonth().plusDays(random.nextInt(7) - 3L)
            for (firstDay in DayOfWeek.values()) {
                val start = weekStart(date, firstDay)
                assertEquals(firstDay, start.dayOfWeek)
                assertEquals(date, displayDateForDay(start, firstDay, date.dayOfWeek))
                val dates = weekDates(start)
                assertEquals(List(7) { start.plusDays(it.toLong()) }, dates)
                assertEquals(dates.map { it.dayOfWeek }, orderedDays(firstDay))
                val monday = start.minusDays(firstDay.value - 1L)
                val buckets = if (start == monday) listOf(monday) else listOf(monday, monday.plusWeeks(1))
                assertEquals(buckets, storageWeekStartsForDisplayWeek(start))
            }
        }
    }
}
