package io.github.payne10.mypolar.ui.manage

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.payne10.mypolar.data.ActivityTag
import io.github.payne10.mypolar.data.Backup
import io.github.payne10.mypolar.data.Medication
import io.github.payne10.mypolar.data.MockData
import io.github.payne10.mypolar.data.MoodDatabase
import io.github.payne10.mypolar.data.ReminderSettings
import io.github.payne10.mypolar.data.SafetyPlan
import io.github.payne10.mypolar.data.WarningSign
import io.github.payne10.mypolar.data.health.HealthConnectService
import io.github.payne10.mypolar.reminders.HealthSyncWorker
import io.github.payne10.mypolar.reminders.Reminders
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ManageViewModel(application: Application) : AndroidViewModel(application) {

    private val db = MoodDatabase.get(application)
    private val medicationDao = db.medicationDao()
    private val warningDao = db.warningSignDao()
    private val tagDao = db.tagDao()
    private val safetyDao = db.safetyPlanDao()
    private val settingsDao = db.settingsDao()

    val medications: Flow<List<Medication>> = medicationDao.observeMedications()
    val warnings: Flow<List<WarningSign>> = warningDao.observeAll()
    val tags: Flow<List<ActivityTag>> = tagDao.observeAll()

    val safetyPlan: StateFlow<SafetyPlan?> = safetyDao.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settings: StateFlow<ReminderSettings?> = settingsDao.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // ---- medications ----
    fun addMedication(name: String, dose: String, schedule: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            medicationDao.insert(
                Medication(
                    name = name.trim(),
                    dose = dose.trim(),
                    schedule = schedule.trim(),
                    startedOn = LocalDate.now().toEpochDay(),
                )
            )
        }
    }

    fun updateMedication(med: Medication) {
        viewModelScope.launch {
            medicationDao.update(med)
            if (med.active && med.reminderEnabled && med.reminderMinutes != null) {
                Reminders.scheduleMedication(getApplication(), med)
            } else {
                Reminders.cancelMedication(getApplication(), med.id)
            }
        }
    }

    /** Stop or resume a medication without deleting its history. */
    fun setMedicationActive(med: Medication, active: Boolean) {
        viewModelScope.launch {
            val updated = med.copy(
                active = active,
                stoppedOn = if (active) null else (med.stoppedOn ?: LocalDate.now().toEpochDay()),
            )
            medicationDao.update(updated)
            if (active && updated.reminderEnabled && updated.reminderMinutes != null) {
                Reminders.scheduleMedication(getApplication(), updated)
            } else {
                Reminders.cancelMedication(getApplication(), updated.id)
            }
        }
    }

    // ---- warning signs ----
    fun addWarning(text: String, kind: String = "BOTH") {
        if (text.isBlank()) return
        viewModelScope.launch { warningDao.insert(WarningSign(text = text.trim(), kind = kind)) }
    }

    fun updateWarning(sign: WarningSign) = viewModelScope.launch { warningDao.update(sign) }
    fun deleteWarning(id: Long) = viewModelScope.launch { warningDao.deleteById(id) }

    // ---- tags ----
    fun addTag(name: String, isSubstance: Boolean = false, unit: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch {
            tagDao.insert(
                ActivityTag(
                    name = name.trim(),
                    kind = if (isSubstance) ActivityTag.KIND_SUBSTANCE else ActivityTag.KIND_ACTIVITY,
                    unit = if (isSubstance) unit.trim() else "",
                )
            )
        }
    }

    fun updateTag(tag: ActivityTag) = viewModelScope.launch { tagDao.update(tag) }
    fun deleteTag(id: Long) = viewModelScope.launch { tagDao.deleteById(id) }

    // ---- demo data ----
    fun loadDemoData() = viewModelScope.launch {
        withContext(Dispatchers.IO) { MockData.seed(db) }
        rescheduleAllReminders()
    }

    // ---- backup / restore ----
    suspend fun backupJson(passphrase: String? = null): String =
        withContext(Dispatchers.IO) { Backup.exportJson(db, passphrase) }
    fun isBackupEncrypted(json: String): Boolean = Backup.isEncrypted(json)
    suspend fun restoreJson(json: String, passphrase: String? = null) {
        withContext(Dispatchers.IO) {
            // Alarms for medications the restore removes would otherwise linger and fire into the void.
            val before = db.medicationDao().allMedications().map { it.id }.toSet()
            Backup.importJson(db, json, passphrase)
            val after = db.medicationDao().allMedications().map { it.id }.toSet()
            (before - after).forEach { Reminders.cancelMedication(getApplication(), it) }
        }
        rescheduleAllReminders()
    }

    private suspend fun rescheduleAllReminders() {
        val ctx = getApplication<Application>()
        val meds = withContext(Dispatchers.IO) { db.medicationDao().allMedications() }
        meds.forEach { med ->
            if (med.active && med.reminderEnabled && med.reminderMinutes != null) {
                Reminders.scheduleMedication(ctx, med)
            } else {
                Reminders.cancelMedication(ctx, med.id)
            }
        }
        val s = withContext(Dispatchers.IO) { db.settingsDao().get() }
        if (s?.dailyLogEnabled == true) Reminders.scheduleDailyLog(ctx, s.dailyLogMinutes)
        else Reminders.cancelDailyLog(ctx)
    }

    fun deleteAllData() = viewModelScope.launch {
        val ctx = getApplication<Application>()
        val meds = withContext(Dispatchers.IO) { db.medicationDao().allMedications() }
        meds.forEach { Reminders.cancelMedication(ctx, it.id) }
        Reminders.cancelDailyLog(ctx)
        withContext(Dispatchers.IO) {
            db.clearAllTables()
            // Exported CSV/PDF copies survive in the cache; "delete everything" must
            // include them. Legacy names cover files written by older versions.
            listOf("exports", "mypolar_export.csv", "mypolar_export.pdf").forEach {
                File(ctx.cacheDir, it).deleteRecursively()
            }
        }
    }

    // ---- safety plan ----
    fun saveSafetyPlan(plan: SafetyPlan) = viewModelScope.launch { safetyDao.upsert(plan.copy(id = 0L)) }

    // ---- reminders ----
    fun setDailyLogReminder(enabled: Boolean, minutes: Int) {
        viewModelScope.launch {
            val current = settingsDao.get() ?: ReminderSettings()
            settingsDao.upsert(current.copy(dailyLogEnabled = enabled, dailyLogMinutes = minutes))
            if (enabled) Reminders.scheduleDailyLog(getApplication(), minutes)
            else Reminders.cancelDailyLog(getApplication())
        }
    }

    // ---- Health Connect ----

    /** Immediate pull of yesterday + today from Health Connect. */
    fun syncHealthNow(onDone: (String) -> Unit) {
        viewModelScope.launch {
            val today = LocalDate.now()
            HealthConnectService.syncIntoDb(getApplication(), today.minusDays(1), today)
            onDone("Synced.")
        }
    }
}
