package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "medications")
data class Medication(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val dose: String = "",
    val schedule: String = "",
    val active: Boolean = true,
    val reminderEnabled: Boolean = false,
    /** Minutes after midnight, or null. */
    val reminderMinutes: Int? = null,
    /** Epoch day this medication was started, or null when unknown (treated as always). */
    val startedOn: Long? = null,
    /** Epoch day this medication was stopped, or null while active / unknown. */
    val stoppedOn: Long? = null,
) {
    /**
     * Whether this medication should be counted in the adherence denominator on [epochDay].
     * Unknown (null) bounds are handled conservatively so historical charts are not rewritten
     * when a medication is added or stopped today.
     */
    fun isExpectedOn(epochDay: Long): Boolean {
        if (startedOn != null && epochDay < startedOn) return false
        return if (active) stoppedOn == null || epochDay <= stoppedOn
        else stoppedOn != null && epochDay <= stoppedOn
    }
}
