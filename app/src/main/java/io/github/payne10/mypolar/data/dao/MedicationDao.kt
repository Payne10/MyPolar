package io.github.payne10.mypolar.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import io.github.payne10.mypolar.data.Medication
import io.github.payne10.mypolar.data.MedicationLog
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {

    @Query("SELECT * FROM medications ORDER BY active DESC, name COLLATE NOCASE")
    fun observeMedications(): Flow<List<Medication>>

    @Query("SELECT * FROM medications WHERE active = 1 ORDER BY name COLLATE NOCASE")
    suspend fun activeMedications(): List<Medication>

    @Insert
    suspend fun insert(medication: Medication): Long

    @Update
    suspend fun update(medication: Medication)

    @Query("DELETE FROM medications WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Upsert
    suspend fun upsertLog(log: MedicationLog)

    @Query("SELECT * FROM medication_logs WHERE date = :date")
    suspend fun logsForDate(date: Long): List<MedicationLog>

    @Query("SELECT * FROM medication_logs WHERE medicationId = :medicationId AND date = :date LIMIT 1")
    suspend fun logForDate(medicationId: Long, date: Long): MedicationLog?

    @Query("SELECT * FROM medication_logs")
    fun observeLogs(): Flow<List<MedicationLog>>

    @Query("SELECT * FROM medications ORDER BY id")
    suspend fun allMedications(): List<Medication>

    @Query("SELECT * FROM medication_logs ORDER BY medicationId, date")
    suspend fun allLogs(): List<MedicationLog>

    @Insert
    suspend fun insertAll(medications: List<Medication>)

    @Insert
    suspend fun insertAllLogs(logs: List<MedicationLog>)
}
