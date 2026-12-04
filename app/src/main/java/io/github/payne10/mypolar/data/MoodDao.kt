package io.github.payne10.mypolar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MoodDao {

    @Query("SELECT * FROM mood_entries ORDER BY date DESC")
    fun observeAll(): Flow<List<MoodEntry>>

    @Query("SELECT * FROM mood_entries WHERE date = :epochDay LIMIT 1")
    suspend fun findByDate(epochDay: Long): MoodEntry?

    /** Blocking variant for the home-screen widget, which can't await. */
    @Query("SELECT * FROM mood_entries WHERE date = :epochDay LIMIT 1")
    fun findByDateBlocking(epochDay: Long): MoodEntry?

    /** All logged dates, newest first; the widget derives the streak from this. Uncapped so
     *  streaks longer than a month aren't truncated to 30. */
    @Query("SELECT date FROM mood_entries ORDER BY date DESC")
    fun recentDatesBlocking(): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MoodEntry): Long

    @Query("SELECT * FROM mood_entries ORDER BY date ASC")
    suspend fun allEntries(): List<MoodEntry>
}
