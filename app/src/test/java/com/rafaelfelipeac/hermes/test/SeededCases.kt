package com.rafaelfelipeac.hermes.test

import java.util.Random

private const val ROOT_SEED = 8_001L
private const val CASE_COUNT = 128
private const val REPLAY = "HERMES_REPLAY_SEED"

internal fun forEachSeed(property: (Random) -> Unit) {
    fun runCase(
        seed: Long,
        label: String,
    ) {
        val context = "$label $REPLAY=$seed"
        try {
            property(Random(seed))
        } catch (failure: AssertionError) {
            throw AssertionError("$context: ${failure.message}", failure)
        } catch (failure: Exception) {
            throw AssertionError("$context: ${failure.message}", failure)
        }
    }

    System.getenv(REPLAY)?.let { runCase(it.toLong(), "Replay") }
    val seeds = Random(ROOT_SEED)
    repeat(CASE_COUNT) { runCase(seeds.nextLong(), "Case $it") }
}
