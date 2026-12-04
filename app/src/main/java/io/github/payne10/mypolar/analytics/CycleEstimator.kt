package io.github.payne10.mypolar.analytics

import io.github.payne10.mypolar.data.MoodEntry
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Estimates the dominant mood-cycle period via detrended autocorrelation.
 *
 * The mood series is resampled onto a contiguous daily grid (linear interpolation
 * over gaps), detrended with a 30-day moving average, normalized, and the
 * autocorrelation is scanned for its strongest prominent peak in the clinically
 * plausible 14-120 day band.
 */
object CycleEstimator {

    data class Result(
        val periodDays: Int,
        /** Normalized autocorrelation at the peak, 0..1. Higher = clearer cycle. */
        val strength: Double,
    ) {
        val confidence: String
            get() = when {
                strength >= 0.45 -> "strong"
                strength >= 0.30 -> "moderate"
                else -> "weak"
            }
    }

    private const val MIN_DAYS = 40
    private const val MIN_PERIOD = 14
    private const val MAX_PERIOD = 120
    private const val DETREND_WINDOW = 30
    private const val MIN_STRENGTH = 0.25

    fun estimate(entries: List<MoodEntry>): Result? {
        if (entries.size < MIN_DAYS) return null
        val sorted = entries.sortedBy { it.date }
        val first = sorted.first().date
        val last = sorted.last().date
        val span = (last - first).toInt() + 1
        if (span < MIN_DAYS) return null

        // Resample onto the contiguous daily grid.
        val byDay = sorted.associate { it.date to it.mood.toDouble() }
        val series = DoubleArray(span)
        var prevIdx = 0
        for (d in 0 until span) {
            val v = byDay[first + d.toLong()]
            if (v != null) {
                prevIdx = d
                series[d] = v
            } else {
                // Linear interpolate from the previous known day to the next.
                var nextIdx = d + 1
                while (nextIdx < span && byDay[first + nextIdx.toLong()] == null) nextIdx++
                if (nextIdx < span) {
                    val a = series[prevIdx]
                    val b = byDay.getValue(first + nextIdx.toLong())
                    series[d] = a + (b - a) * (d - prevIdx) / (nextIdx - prevIdx)
                } else {
                    series[d] = series[prevIdx]
                }
            }
        }

        // Detrend: subtract centered 30-day moving average.
        val half = DETREND_WINDOW / 2
        val detrended = DoubleArray(span)
        for (d in 0 until span) {
            var sum = 0.0
            var n = 0
            for (w in (d - half)..(d + half)) {
                if (w in 0 until span) {
                    sum += series[w]
                    n++
                }
            }
            detrended[d] = series[d] - sum / n
        }

        val std = sqrt(detrended.sumOf { it * it } / span)
        if (std < 0.25) return null // effectively flat; no cycle to detect

        val maxLag = minOf(MAX_PERIOD, span - 2)
        if (maxLag <= MIN_PERIOD) return null

        // Autocorrelation (biased estimator is fine for peak picking).
        val acf = DoubleArray(maxLag + 1)
        for (lag in 0..maxLag) {
            var sum = 0.0
            for (d in 0 until span - lag) sum += detrended[d] * detrended[d + lag]
            acf[lag] = sum / (span * std * std)
        }

        // Strongest locally-prominent peak in the plausible band.
        var bestLag = -1
        var bestValue = 0.0
        for (lag in MIN_PERIOD..maxLag) {
            val v = acf[lag]
            if (v <= bestValue) continue
            val left = if (lag - 2 >= 0) acf[lag - 2] else acf[lag]
            val right = if (lag + 2 <= maxLag) acf[lag + 2] else acf[lag]
            if (v >= left && v >= right) {
                bestLag = lag
                bestValue = v
            }
        }
        if (bestLag < 0 || bestValue < MIN_STRENGTH) return null
        return Result(bestLag, bestValue.coerceIn(0.0, 1.0))
    }
}
