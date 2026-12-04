package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tags")
data class ActivityTag(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val active: Boolean = true,
    /** [KIND_ACTIVITY]: boolean pill. [KIND_SUBSTANCE]: quantified via [SubstanceLog]. */
    val kind: String = KIND_ACTIVITY,
    /** Measurement unit for substances, e.g. "units", "g", "cigarettes". Blank for activities. */
    val unit: String = "",
) {
    companion object {
        const val KIND_ACTIVITY = "ACTIVITY"
        const val KIND_SUBSTANCE = "SUBSTANCE"
    }
}
