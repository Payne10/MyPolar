package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "safety_plan")
data class SafetyPlan(
    @PrimaryKey val id: Long = 0L,
    val reasonsForLiving: String = "",
    val personalWarningSigns: String = "",
    val copingStrategies: String = "",
    val peopleToContact: String = "",
    val professionalContact: String = "",
    val emergencyNumber: String = "",
    val hospital: String = "",
)
