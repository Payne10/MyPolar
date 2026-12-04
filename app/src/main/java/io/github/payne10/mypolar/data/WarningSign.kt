package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "warning_signs")
data class WarningSign(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val active: Boolean = true,
    /** BOTH, MANIA, or DEPRESSION. */
    val kind: String = "BOTH",
)
