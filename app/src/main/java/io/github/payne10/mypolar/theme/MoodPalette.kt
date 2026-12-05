package io.github.payne10.mypolar.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Shared mood accent colors, indexed by the -3..3 mood scale.
 * Cool slate-blue for low moods, calm teal for neutral, warm amber for high moods.
 * Each stop has a light- and dark-mode variant so accents stay legible on both.
 */
object MoodPalette {

    // 0xAARRGGBB, ordered -3 .. +3.
    private val light = intArrayOf(
        0xFF5A6E92.toInt(), // -3
        0xFF6B7FA6.toInt(), // -2
        0xFF7C8FB8.toInt(), // -1
        0xFF3E7C74.toInt(), //  0 (brand teal)
        0xFFC08A45.toInt(), // +1
        0xFFD49A50.toInt(), // +2
        0xFFE0A458.toInt(), // +3
    )

    private val dark = intArrayOf(
        0xFF8496BC.toInt(), // -3
        0xFF8DA0C6.toInt(), // -2
        0xFF93A5CE.toInt(), // -1
        0xFF8FD0C5.toInt(), //  0 (brand teal)
        0xFFE0AE68.toInt(), // +1
        0xFFE8B872.toInt(), // +2
        0xFFEFC484.toInt(), // +3
    )

    @Composable
    fun accent(mood: Int): Color = Color(argb(mood, isSystemInDarkTheme()))

    /** Non-composable variant for widgets and code outside composition. */
    fun argb(mood: Int, isDark: Boolean): Int =
        (if (isDark) dark else light)[(mood + 3).coerceIn(0, 6)]
}