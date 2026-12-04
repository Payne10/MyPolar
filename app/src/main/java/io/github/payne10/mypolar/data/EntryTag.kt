package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "entry_tags",
    primaryKeys = ["date", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = ActivityTag::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("tagId")],
)
data class EntryTag(
    /** LocalDate.toEpochDay(). */
    val date: Long,
    val tagId: Long,
)
