package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One entry per day. [date] is a [java.time.LocalDate.toEpochDay] value so it can be
 * sorted and compared with plain SQL, and the unique index enforces once-daily logging.
 */
@Entity(
    tableName = "mood_entries",
    indices = [Index(value = ["date"], unique = true)],
)
data class MoodEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: Long,
    /** -3 severe depression … 0 stable … +3 mania. */
    val mood: Int,
    /** 1 exhausted … 5 wired. */
    val energy: Int,
    /** 0 none … 4 severe. */
    val anxiety: Int,
    /** 0 none … 4 severe. */
    val irritability: Int,
    val sleepHours: Float,
    val note: String = "",
) {
    companion object {
        val MOOD_LABELS = mapOf(
            -3 to "Severe low",
            -2 to "Low",
            -1 to "Slightly low",
            0 to "Stable",
            1 to "Slightly high",
            2 to "High",
            3 to "Manic",
        )

        val ENERGY_LABELS = listOf("Exhausted", "Low", "Okay", "Good", "Wired")
        val LEVEL_LABELS = listOf("None", "Mild", "Moderate", "High", "Severe")
    }
}
