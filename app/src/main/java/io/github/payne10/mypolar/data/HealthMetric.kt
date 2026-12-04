package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Objective metrics synced from Health Connect, one row per day. Nulls = not reported. */
@Entity(tableName = "health_metrics")
data class HealthMetric(
    @PrimaryKey val date: Long,
    val sleepMinutes: Int? = null,
    val steps: Int? = null,
)
