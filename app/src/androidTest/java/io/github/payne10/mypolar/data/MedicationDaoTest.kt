package io.github.payne10.mypolar.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedicationDaoTest {

    private lateinit var db: MoodDatabase

    @Before
    fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, MoodDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() = db.close()

    @Test
    fun insertAndQueryMedication() = runBlocking {
        val id = db.medicationDao().insert(Medication(name = "Lithium", dose = "100mg", schedule = "morning"))
        val meds = db.medicationDao().activeMedications()
        assertEquals(1, meds.size)
        assertEquals("Lithium", meds[0].name)
        assertEquals(id, meds[0].id)
    }

    @Test
    fun logMedicationAdherence() = runBlocking {
        val id = db.medicationDao().insert(Medication(name = "Lamotrigine"))
        db.medicationDao().upsertLog(MedicationLog(medicationId = id, date = 20785L, taken = true))
        val log = db.medicationDao().logForDate(id, 20785L)
        assertNotNull(log)
        assertEquals(true, log!!.taken)
    }

    @Test
    fun cascadeDeleteRemovesLogs() = runBlocking {
        val id = db.medicationDao().insert(Medication(name = "Temp"))
        db.medicationDao().upsertLog(MedicationLog(medicationId = id, date = 20785L, taken = true))
        db.medicationDao().deleteById(id)
        assertEquals(true, db.medicationDao().logsForDate(20785L).isEmpty())
    }

    @Test
    fun warningSignFlow() = runBlocking {
        val id = db.warningSignDao().insert(WarningSign(text = "Sleeping less than 5h"))
        db.warningSignDao().addWarning(20785L, id)
        assertEquals(listOf(id), db.warningSignDao().warningIdsForDate(20785L))
        db.warningSignDao().removeWarning(20785L, id)
        assertEquals(true, db.warningSignDao().warningIdsForDate(20785L).isEmpty())
    }

    @Test
    fun tagFlow() = runBlocking {
        val id = db.tagDao().insert(ActivityTag(name = "Exercise"))
        db.tagDao().addTag(20785L, id)
        assertEquals(listOf(id), db.tagDao().tagIdsForDate(20785L))
    }

    @Test
    fun safetyPlanUpsert() = runBlocking {
        assertEquals(true, db.safetyPlanDao().get() == null)
        db.safetyPlanDao().upsert(SafetyPlan(reasonsForLiving = "Family", emergencyNumber = "911"))
        assertEquals("Family", db.safetyPlanDao().get()!!.reasonsForLiving)
        db.safetyPlanDao().upsert(SafetyPlan(reasonsForLiving = "Family", emergencyNumber = "999"))
        assertEquals("999", db.safetyPlanDao().get()!!.emergencyNumber)
    }

    @Test
    fun settingsUpsert() = runBlocking {
        db.settingsDao().upsert(ReminderSettings(dailyLogEnabled = true, dailyLogMinutes = 1200))
        val s = db.settingsDao().get()!!
        assertEquals(true, s.dailyLogEnabled)
        assertEquals(1200, s.dailyLogMinutes)
    }
}
