package com.rafaelfelipeac.hermes.core.time

import com.rafaelfelipeac.hermes.test.forEachSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DurationPartsPropertyTest {
    @Test
    fun normalizedPartsRecoverNonNegativeSeconds() {
        forEachSeed { random ->
            val total = random.nextInt(14 * 86_400).toLong()
            val parts = secondsToDurationParts(total)
            assertEquals(total / 3_600, parts.hours.toLong())
            assertTrue(parts.minutes in 0..59)
            assertTrue(parts.seconds in 0..59)
            assertEquals(
                total,
                durationPartsToSeconds(parts.hours.toLong(), parts.minutes.toLong(), parts.seconds.toLong()),
            )
            assertEquals(DurationParts(), secondsToDurationParts(-total - 1))
        }
    }
}
