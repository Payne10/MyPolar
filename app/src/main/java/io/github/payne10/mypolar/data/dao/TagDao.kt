package io.github.payne10.mypolar.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import io.github.payne10.mypolar.data.ActivityTag
import io.github.payne10.mypolar.data.EntryTag
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags ORDER BY active DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<ActivityTag>>

    @Insert
    suspend fun insert(tag: ActivityTag): Long

    @Update
    suspend fun update(tag: ActivityTag)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT tagId FROM entry_tags WHERE date = :date")
    suspend fun tagIdsForDate(date: Long): List<Long>

    @Query("SELECT * FROM entry_tags")
    fun observeEntryTags(): Flow<List<EntryTag>>

    @Query("SELECT * FROM tags ORDER BY id")
    suspend fun allTags(): List<ActivityTag>

    @Query("SELECT * FROM entry_tags ORDER BY date, tagId")
    suspend fun allEntryTags(): List<EntryTag>

    @Insert
    suspend fun insertAll(tags: List<ActivityTag>)

    @Query("INSERT OR REPLACE INTO entry_tags(date, tagId) VALUES (:date, :tagId)")
    suspend fun addTag(date: Long, tagId: Long)

    @Query("DELETE FROM entry_tags WHERE date = :date AND tagId = :tagId")
    suspend fun removeTag(date: Long, tagId: Long)
}
