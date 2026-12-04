package io.github.payne10.mypolar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import io.github.payne10.mypolar.data.dao.HealthDao
import io.github.payne10.mypolar.data.dao.MedicationDao
import io.github.payne10.mypolar.data.dao.SafetyPlanDao
import io.github.payne10.mypolar.data.dao.SettingsDao
import io.github.payne10.mypolar.data.dao.SubstanceDao
import io.github.payne10.mypolar.data.dao.TagDao
import io.github.payne10.mypolar.data.dao.WarningSignDao

@Database(
    entities = [
        MoodEntry::class,
        Medication::class,
        MedicationLog::class,
        WarningSign::class,
        EntryWarning::class,
        ActivityTag::class,
        EntryTag::class,
        SubstanceLog::class,
        SafetyPlan::class,
        ReminderSettings::class,
        HealthMetric::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class MoodDatabase : RoomDatabase() {

    abstract fun moodDao(): MoodDao
    abstract fun medicationDao(): MedicationDao
    abstract fun warningSignDao(): WarningSignDao
    abstract fun tagDao(): TagDao
    abstract fun substanceDao(): SubstanceDao
    abstract fun healthDao(): HealthDao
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
    }
}
