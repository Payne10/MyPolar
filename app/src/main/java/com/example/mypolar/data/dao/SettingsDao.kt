package com.example.mypolar.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.mypolar.data.ReminderSettings
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {

    @Query("SELECT * FROM settings WHERE id = 0 LIMIT 1")
    fun observe(): Flow<ReminderSettings?>

    @Query("SELECT * FROM settings WHERE id = 0 LIMIT 1")
    suspend fun get(): ReminderSettings?

    @Upsert
    suspend fun upsert(settings: ReminderSettings)
}
