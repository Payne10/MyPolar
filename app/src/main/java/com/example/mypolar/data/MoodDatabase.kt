package com.example.mypolar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.mypolar.data.dao.MedicationDao
import com.example.mypolar.data.dao.SafetyPlanDao
import com.example.mypolar.data.dao.SettingsDao
import com.example.mypolar.data.dao.TagDao
import com.example.mypolar.data.dao.WarningSignDao

@Database(
    entities = [
        MoodEntry::class,
        Medication::class,
        MedicationLog::class,
        WarningSign::class,
        EntryWarning::class,
        ActivityTag::class,
        EntryTag::class,
        SafetyPlan::class,
        ReminderSettings::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class MoodDatabase : RoomDatabase() {

    abstract fun moodDao(): MoodDao
    abstract fun medicationDao(): MedicationDao
    abstract fun warningSignDao(): WarningSignDao
    abstract fun tagDao(): TagDao
    abstract fun safetyPlanDao(): SafetyPlanDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile
        private var instance: MoodDatabase? = null

        fun get(context: Context): MoodDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MoodDatabase::class.java,
                    "mypolar.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
    }
}
