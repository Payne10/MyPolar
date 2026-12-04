package io.github.payne10.mypolar.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.payne10.mypolar.data.HealthMetric
import kotlinx.coroutines.flow.Flow
@Dao
interface HealthDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(metric: HealthMetric)

    @Query("SELECT * FROM health_metrics WHERE date = :date LIMIT 1")
    suspend fun forDate(date: Long): HealthMetric?

    @Query("SELECT * FROM health_metrics WHERE date BETWEEN :from AND :to ORDER BY date")
    suspend fun between(from: Long, to: Long): List<HealthMetric>

    @Query("SELECT * FROM health_metrics ORDER BY date")
    fun observeAll(): Flow<List<HealthMetric>>

    @Query("SELECT * FROM health_metrics ORDER BY date")
    suspend fun all(): List<HealthMetric>
}
