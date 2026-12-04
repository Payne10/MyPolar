package io.github.payne10.mypolar.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import io.github.payne10.mypolar.data.EntryWarning
import io.github.payne10.mypolar.data.WarningSign
import kotlinx.coroutines.flow.Flow

@Dao
interface WarningSignDao {

    @Query("SELECT * FROM warning_signs ORDER BY active DESC, text COLLATE NOCASE")
    fun observeAll(): Flow<List<WarningSign>>

    @Insert
    suspend fun insert(sign: WarningSign): Long

    @Update
    suspend fun update(sign: WarningSign)

    @Query("DELETE FROM warning_signs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT warningId FROM entry_warnings WHERE date = :date")
    suspend fun warningIdsForDate(date: Long): List<Long>

    @Query("SELECT * FROM entry_warnings")
    fun observeEntryWarnings(): Flow<List<EntryWarning>>

    @Query("SELECT * FROM warning_signs ORDER BY id")
    suspend fun allWarnings(): List<WarningSign>

    @Query("SELECT * FROM entry_warnings ORDER BY date, warningId")
    suspend fun allEntryWarnings(): List<EntryWarning>

    @Insert
    suspend fun insertAll(signs: List<WarningSign>)

    @Query("INSERT OR REPLACE INTO entry_warnings(date, warningId) VALUES (:date, :warningId)")
    suspend fun addWarning(date: Long, warningId: Long)

    @Query("DELETE FROM entry_warnings WHERE date = :date AND warningId = :warningId")
    suspend fun removeWarning(date: Long, warningId: Long)
}
