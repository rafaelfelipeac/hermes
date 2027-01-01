package com.rafaelfelipeac.hermes.features.pacecalculator.domain

import com.rafaelfelipeac.hermes.features.settings.domain.model.PaceUnit
import com.rafaelfelipeac.hermes.features.settings.domain.model.meters
import com.rafaelfelipeac.hermes.test.forEachSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PaceCalculatorPropertyTest {
    @Test
    fun paceRecoversTimeAndDistanceInEachUnit() {
        forEachSeed { random ->
            val distance = (1 + random.nextInt(200_000)).toDouble()
            val time = (1 + random.nextInt(86_400)).toDouble()
            for (unit in PaceUnit.entries) {
                val meters = unit.meters()
                val pace = PaceCalculator.calculatePaceSecondsPerUnit(distance, time, meters)
                val context = "$distance m, $time s, $unit"
                val expectedMeters =
                    when (unit) {
                        PaceUnit.MIN_PER_KM -> 1_000.0
                        PaceUnit.MIN_PER_MI -> 1_609.344
                    }
                assertEquals(context, time * expectedMeters / distance, pace, 1e-6)
                assertEquals(context, time, PaceCalculator.calculateFinishTimeSeconds(distance, pace, meters), 1e-6)
                assertEquals(context, distance, PaceCalculator.calculateDistanceMeters(time, pace, meters), 1e-6)
            }
        }
    }

    @Test
    fun zeroResultsAreValidButDivisorsMustBePositive() {
        forEachSeed { random ->
            val value = (1 + random.nextInt(86_400)).toDouble()
            val unit = PaceUnit.MIN_PER_MI.meters()
            assertEquals(0.0, PaceCalculator.calculatePaceSecondsPerUnit(value, 0.0, unit), 0.0)
            assertEquals(0.0, PaceCalculator.calculateFinishTimeSeconds(0.0, value, unit), 0.0)
            assertEquals(0.0, PaceCalculator.calculateFinishTimeSeconds(value, 0.0, unit), 0.0)
            assertEquals(0.0, PaceCalculator.calculateDistanceMeters(0.0, value, unit), 0.0)
            for (invalid in listOf(0.0, -value)) {
                assertThrows(IllegalArgumentException::class.java) {
                    PaceCalculator.calculatePaceSecondsPerUnit(invalid, value, unit)
                }
                assertThrows(IllegalArgumentException::class.java) {
                    PaceCalculator.calculateDistanceMeters(value, invalid, unit)
                }
                assertThrows(IllegalArgumentException::class.java) {
                    PaceCalculator.calculatePaceSecondsPerUnit(value, value, invalid)
                }
                assertThrows(IllegalArgumentException::class.java) {
                    PaceCalculator.calculateDistanceMeters(value, value, invalid)
                }
                assertThrows(IllegalArgumentException::class.java) {
                    PaceCalculator.calculateFinishTimeSeconds(value, value, invalid)
                }
            }
        }
    }
}
