package io.github.payne10.mypolar.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.payne10.mypolar.data.ReminderSettings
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
