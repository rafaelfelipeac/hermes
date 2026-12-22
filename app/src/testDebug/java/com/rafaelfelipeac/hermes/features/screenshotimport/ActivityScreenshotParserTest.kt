package com.rafaelfelipeac.hermes.features.screenshotimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ActivityScreenshotParserTest {
    @Test
    fun pairsMetricsWithTheirOwnColumnsAndReadsExplicitDate() {
        val screenshot =
            listOf(
                segment("Run", 16, 40),
                segment("December 18, 2026 at 10:12 AM", 74, 108, width = 230),
                segment("Avg Pace", 250, 210),
                segment("Distance", 30, 210),
                segment("4:54 /km", 250, 229),
                segment("8.01 km", 30, 230),
                segment("Elevation Gain", 250, 270),
                segment("Moving Time", 30, 271),
                segment("19 m", 250, 290),
                segment("39:13", 30, 290),
            )

        assertEquals(
            ScreenshotActivityDraft(ScreenshotActivityType.RUN, LocalDate.of(2026, 12, 18), 8.01, 2_353L),
            parseActivityScreenshot(screenshot),
        )
    }

    @Test
    fun leavesTheDateOpenWhenTheScreenshotOnlySaysToday() {
        val screenshot =
            listOf(
                segment("Virtual Ride", 16, 40),
                segment("Today at 9:10 AM · Virtual", 74, 108),
                segment("Distance", 30, 210),
                segment("14.42 km", 30, 230),
                segment("Moving Time", 30, 270),
                segment("50:06", 30, 290),
            )

        assertEquals(
            ScreenshotActivityDraft(type = ScreenshotActivityType.VIRTUAL_RIDE, distanceKm = 14.42, movingTimeSeconds = 3_006L),
            parseActivityScreenshot(screenshot),
        )
    }

    @Test
    fun validatesEditableDistanceAndMovingTime() {
        assertEquals(8.01, requireNotNull(parseDistanceKm("8,01")), 0.0)
        assertEquals(8.01, requireNotNull(parseDistanceKm("٨٫٠١")), 0.0)
        assertEquals(3_665L, parseMovingTime("١:٠١:٠٥"))
        assertNull(parseDistanceKm("NaN"))
        assertNull(parseMovingTime("39:90"))
        assertNull(parseMovingTime("1:60:09"))
    }

    private fun segment(
        text: String,
        left: Int,
        top: Int,
        width: Int = 75,
    ) = RecognizedTextSegment(text, left, top, left + width, top + 14)
}
