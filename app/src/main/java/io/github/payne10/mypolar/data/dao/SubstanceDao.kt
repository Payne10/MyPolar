package io.github.payne10.mypolar.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.payne10.mypolar.data.SubstanceLog
import kotlinx.coroutines.flow.Flow

@Dao
interface SubstanceDao {

    @Query("SELECT * FROM substance_logs WHERE date = :date ORDER BY tagId")
    fun observeLogsForDate(date: Long): Flow<List<SubstanceLog>>

    @Query("SELECT * FROM substance_logs ORDER BY date, tagId")
    fun observeAll(): Flow<List<SubstanceLog>>
    @Query("SELECT * FROM substance_logs WHERE date BETWEEN :from AND :to ORDER BY date, tagId")
    suspend fun logsBetween(from: Long, to: Long): List<SubstanceLog>

    @Query("SELECT * FROM substance_logs ORDER BY date, tagId")
    suspend fun allLogs(): List<SubstanceLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: SubstanceLog)

    @Query("DELETE FROM substance_logs WHERE date = :date AND tagId = :tagId")
    suspend fun delete(date: Long, tagId: Long)
}
