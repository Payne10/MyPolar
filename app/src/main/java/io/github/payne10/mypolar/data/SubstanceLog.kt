package io.github.payne10.mypolar.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** Quantified consumption of a [ActivityTag] with kind = SUBSTANCE, per day. */
@Entity(
    tableName = "substance_logs",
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
data class SubstanceLog(
    val date: Long,
    val tagId: Long,
    val amount: Double,
)
