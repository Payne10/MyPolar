package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "settings")
data class ReminderSettings(
    @PrimaryKey val id: Long = 0L,
    val dailyLogEnabled: Boolean = false,
    /** Minutes after midnight. */
    val dailyLogMinutes: Int = 21 * 60,
)
