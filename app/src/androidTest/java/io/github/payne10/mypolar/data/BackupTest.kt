package io.github.payne10.mypolar.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupTest {

    private lateinit var db: MoodDatabase

    @Before fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, MoodDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun teardown() = db.close()

    @Test fun backupRestoreRoundTrip() = runBlocking {
        // seed every table
        db.moodDao().upsert(MoodEntry(date = 20785L, mood = -2, energy = 2, anxiety = 3, irritability = 2, sleepHours = 5.0f, note = "rough night"))
        val medId = db.medicationDao().insert(Medication(name = "Lithium", dose = "100mg", schedule = "morning", reminderEnabled = true, reminderMinutes = 480))
        db.medicationDao().upsertLog(MedicationLog(medicationId = medId, date = 20785L, taken = true))
        val warnId = db.warningSignDao().insert(WarningSign(text = "Sleeping less", kind = "MANIA"))
        db.warningSignDao().addWarning(20785L, warnId)
        val tagId = db.tagDao().insert(ActivityTag(name = "Exercise"))
        db.tagDao().addTag(20785L, tagId)
        db.safetyPlanDao().upsert(SafetyPlan(reasonsForLiving = "Family", emergencyNumber = "911"))
        db.settingsDao().upsert(ReminderSettings(dailyLogEnabled = true, dailyLogMinutes = 1200))

        val json = Backup.exportJson(db)

        // wipe + restore
        db.clearAllTables()
        assertEquals(true, db.moodDao().allEntries().isEmpty())
        Backup.importJson(db, json)

        // verify everything came back
        val entries = db.moodDao().allEntries()
        assertEquals(1, entries.size)
        assertEquals(-2, entries[0].mood)
        assertEquals("rough night", entries[0].note)

        val meds = db.medicationDao().allMedications()
        assertEquals(1, meds.size)
        assertEquals("Lithium", meds[0].name)
        assertEquals(medId, meds[0].id)
        assertEquals(480, meds[0].reminderMinutes)

        assertEquals(1, db.medicationDao().allLogs().size)
        assertEquals(true, db.medicationDao().allLogs()[0].taken)

        assertEquals(1, db.warningSignDao().allWarnings().size)
        assertEquals(listOf(warnId), db.warningSignDao().warningIdsForDate(20785L))

        assertEquals(1, db.tagDao().allTags().size)
        assertEquals(listOf(tagId), db.tagDao().tagIdsForDate(20785L))

        assertEquals("Family", db.safetyPlanDao().get()!!.reasonsForLiving)
        assertEquals("911", db.safetyPlanDao().get()!!.emergencyNumber)

        assertEquals(true, db.settingsDao().get()!!.dailyLogEnabled)
        assertEquals(1200, db.settingsDao().get()!!.dailyLogMinutes)
    }

    @Test fun encryptedBackupRoundTrip() = runBlocking {
        db.moodDao().upsert(MoodEntry(date = 20785L, mood = 1, energy = 3, anxiety = 1, irritability = 0, sleepHours = 7.5f, note = "ok"))
        val json = Backup.exportJson(db, "secret-pass")
        assertEquals(true, Backup.isEncrypted(json))
        db.clearAllTables()
        Backup.importJson(db, json, "secret-pass")
        assertEquals(1, db.moodDao().allEntries().size)
        assertEquals("ok", db.moodDao().allEntries()[0].note)
    }

    @Test(expected = IllegalArgumentException::class)
    fun encryptedBackupWrongPassphraseFails() = runBlocking {
        db.moodDao().upsert(MoodEntry(date = 20785L, mood = 1, energy = 3, anxiety = 1, irritability = 0, sleepHours = 7.5f, note = "ok"))
        val json = Backup.exportJson(db, "secret-pass")
        db.clearAllTables()
        Backup.importJson(db, json, "wrong")
    }
}
