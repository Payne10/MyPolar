package io.github.payne10.mypolar.theme

import androidx.compose.ui.graphics.Color

/**
 * Shared mood accent colors, indexed by the -3..3 mood scale.
 * Indigo for low moods, teal for neutral, warm gold for high moods.
 */
object MoodPalette {
    fun accent(mood: Int): Color = when {
        mood <= -2 -> Color(0xFF5C6BC0)
        mood == -1 -> Color(0xFF7E8CD8)
        mood == 0 -> Color(0xFF2A9D8F)
        mood == 1 -> Color(0xFFF4A261)
        else -> Color(0xFFE9C46A)
    }
}
