package io.github.payne10.mypolar.analytics

import io.github.payne10.mypolar.data.MoodEntry
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CycleEstimatorTest {

    // Periods are picked well away from the 30-day detrend window's spectral notch (~31d),
    // and amplitudes large enough to survive integer mood quantization.

    @Test
    fun detectsFiftySixDayCycle() {
        val entries = sineEntries(days = 210, period = 56.0, amplitude = 3.0)
        val result = CycleEstimator.estimate(entries)
        assertNotNull(result)
        assertTrue("period ${result?.periodDays} not near 56", result!!.periodDays in 54..58)
        assertTrue(
            "should be at least moderate, got ${result.confidence}",
            result.confidence in listOf("moderate", "strong"),
        )
    }

    @Test
    fun detectsNinetyDayCycle() {
        val entries = sineEntries(days = 300, period = 90.0, amplitude = 3.0)
        val result = CycleEstimator.estimate(entries)
        assertNotNull(result)
        assertTrue("period ${result?.periodDays} not near 90", result!!.periodDays in 88..92)
    }

    @Test
    fun toleratesMissingDays() {
        // Every third day skipped; interpolation should still recover the period.
        val entries = sineEntries(days = 210, period = 56.0, amplitude = 3.0)
            .filterIndexed { i, _ -> i % 3 != 0 }
        val result = CycleEstimator.estimate(entries)
        assertNotNull(result)
        assertTrue("period ${result?.periodDays} not near 56", result!!.periodDays in 53..59)
    }

    @Test
    fun flatSeriesReturnsNull() {
        val entries = (0 until 100).map { entry(it.toLong(), mood = 0) }
        assertNull(CycleEstimator.estimate(entries))
    }

    @Test
    fun tooFewEntriesReturnsNull() {
        val entries = sineEntries(days = 30, period = 56.0, amplitude = 3.0)
        assertNull(CycleEstimator.estimate(entries))
    }

    @Test
    fun insufficientSpanReturnsNull() {
        // Enough entries, but packed into fewer than 40 days.
        val entries = (0 until 45).map { entry((it % 20).toLong(), mood = 1 + (it % 5)) }
        assertNull(CycleEstimator.estimate(entries))
    }

    @Test
    fun noiseWithoutCycleReturnsNull() {
        // Deterministic SplitMix64 jitter — truly aperiodic (unlike LCG bit-slices,
        // which carry low-order quasi-periodicity the estimator would rightly flag).
        var state = 0x9E3779B97F4A7C15UL
        fun smix(): Long {
            state += 0x9E3779B97F4A7C15UL
            var z = state
            z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9UL
            z = (z xor (z shr 27)) * 0x94D049BB133111EBUL
            return (z xor (z shr 31)).toLong()
        }
        val entries = (0 until 300).map { d ->
            entry(d.toLong(), mood = (smix() % 5).toInt() - 2)
        }
        assertNull(CycleEstimator.estimate(entries))
    }

    private fun sineEntries(days: Int, period: Double, amplitude: Double): List<MoodEntry> =
        (0 until days).map { d ->
            val mood = (3 + amplitude * sin(2 * PI * d / period)).roundToInt()
            entry(d.toLong(), mood = mood.coerceIn(-3, 3))
        }

    private fun entry(date: Long, mood: Int): MoodEntry =
        MoodEntry(date = date, mood = mood, energy = 3, anxiety = 1, irritability = 1, sleepHours = 7f)
}
