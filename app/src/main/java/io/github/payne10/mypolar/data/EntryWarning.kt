package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "entry_warnings",
    primaryKeys = ["date", "warningId"],
    foreignKeys = [
        ForeignKey(
            entity = WarningSign::class,
            parentColumns = ["id"],
            childColumns = ["warningId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("warningId")],
)
data class EntryWarning(
    /** LocalDate.toEpochDay(). */
    val date: Long,
    val warningId: Long,
)
