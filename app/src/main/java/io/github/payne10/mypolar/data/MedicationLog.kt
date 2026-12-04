package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "medication_logs",
    primaryKeys = ["medicationId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = Medication::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("medicationId"), Index("date")],
)
data class MedicationLog(
    val medicationId: Long,
    /** LocalDate.toEpochDay(). */
    val date: Long,
    val taken: Boolean,
)
