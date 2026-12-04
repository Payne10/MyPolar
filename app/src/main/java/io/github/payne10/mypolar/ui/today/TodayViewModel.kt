package io.github.payne10.mypolar.ui.today

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.payne10.mypolar.data.ActivityTag
import io.github.payne10.mypolar.data.Medication
import io.github.payne10.mypolar.data.MedicationLog
import io.github.payne10.mypolar.data.MoodDatabase
import io.github.payne10.mypolar.data.MoodEntry
import io.github.payne10.mypolar.data.SubstanceLog
import io.github.payne10.mypolar.data.WarningSign
import io.github.payne10.mypolar.widget.CheckInWidgetProvider
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayUiState(
    val mood: Int = 0,
    val energy: Int = 3,
    val anxiety: Int = 1,
    val irritability: Int = 1,
    val sleepHours: Float = 7.5f,
    val sleepFromDevice: Boolean = false,
    val note: String = "",
    val hasEntry: Boolean = false,
    val justSaved: Boolean = false,
)

class TodayViewModel(application: Application) : AndroidViewModel(application) {

    private val db = MoodDatabase.get(application)
    private val moodDao = db.moodDao()
    private val medDao = db.medicationDao()
    private val warnDao = db.warningSignDao()
    private val tagDao = db.tagDao()
    private val substanceDao = db.substanceDao()
    /**
     * The day currently being edited. Refreshed at midnight and whenever the screen resumes,
     * so an app left open overnight never writes into yesterday's entry.
     */
    private val day = MutableStateFlow(LocalDate.now())
    private val todayEpochDay: StateFlow<Long> = day
        .map { it.toEpochDay() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, day.value.toEpochDay())

    var uiState by mutableStateOf(TodayUiState())
        private set

    val activeMedications: Flow<List<Medication>> =
        medDao.observeMedications().map { list -> list.filter { it.active } }

    val medLogsToday: Flow<List<MedicationLog>> =
        combine(medDao.observeLogs(), todayEpochDay) { logs, date -> logs.filter { it.date == date } }

    val activeWarnings: Flow<List<WarningSign>> =
        warnDao.observeAll().map { list -> list.filter { it.active } }

    val warningIdsToday: Flow<Set<Long>> =
        combine(warnDao.observeEntryWarnings(), todayEpochDay) { rows, date ->
            rows.filter { it.date == date }.map { it.warningId }.toSet()
        }

    val activeTags: Flow<List<ActivityTag>> =
        tagDao.observeAll().map { list -> list.filter { it.active } }

    val tagIdsToday: Flow<Set<Long>> =
        combine(tagDao.observeEntryTags(), todayEpochDay) { rows, date ->
            rows.filter { it.date == date }.map { it.tagId }.toSet()
        }

    /** tagId -> amount for substance tags logged today. */
    val substanceToday: Flow<Map<Long, Double>> =
        combine(substanceDao.observeAll(), todayEpochDay) { logs, date ->
            logs.filter { it.date == date }.associate { it.tagId to it.amount }
        }

    init {
        // Reload the entry whenever the day changes (midnight or resume).
        viewModelScope.launch {
            todayEpochDay.collect { date -> loadEntry(date) }
        }
        // Tick over at local midnight while the app stays in the foreground.
        viewModelScope.launch {
            while (true) {
                delay(millisUntilMidnight())
                day.value = LocalDate.now()
            }
        }
    }

    /** Call on resume: catches the case where the device slept past midnight. */
    fun refreshDay() {
        day.value = LocalDate.now()
    }

    private suspend fun loadEntry(epochDay: Long) {
        val saved = moodDao.findByDate(epochDay)
        if (saved == null) {
            // Prefill sleep from Health Connect when a sync covered today; otherwise keep the default.
            val hcHours = db.healthDao().forDate(epochDay)?.sleepMinutes
                ?.takeIf { it > 0 }
                ?.let { it.toDouble() / 60.0 }
            uiState = if (hcHours != null) {
                TodayUiState(sleepHours = hcHours.toFloat(), sleepFromDevice = true)
            } else {
                TodayUiState()
            }
        } else {
            uiState = TodayUiState(
                mood = saved.mood,
                energy = saved.energy,
                anxiety = saved.anxiety,
                irritability = saved.irritability,
                sleepHours = saved.sleepHours,
                note = saved.note,
                hasEntry = true,
            )
        }
    }

    private fun millisUntilMidnight(): Long {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val next = now.toLocalDate().plusDays(1).atStartOfDay(zone)
        return Duration.between(now, next).toMillis().coerceAtLeast(1_000L)
    }

    fun update(transform: (TodayUiState) -> TodayUiState) { uiState = transform(uiState) }

    fun save() {
        val state = uiState
        viewModelScope.launch {
            moodDao.upsert(
                MoodEntry(
                    date = todayEpochDay.value,
                    mood = state.mood,
                    energy = state.energy,
                    anxiety = state.anxiety,
                    irritability = state.irritability,
                    sleepHours = state.sleepHours,
                    note = state.note.trim(),
                )
            )
            uiState = uiState.copy(hasEntry = true, justSaved = true)
            CheckInWidgetProvider.updateAll(getApplication())
        }
    }

    fun consumeSaved() { uiState = uiState.copy(justSaved = false) }

    fun setMedicationTaken(medicationId: Long, taken: Boolean) {
        viewModelScope.launch { medDao.upsertLog(MedicationLog(medicationId, todayEpochDay.value, taken)) }
    }

    fun setWarningActive(warningId: Long, active: Boolean) {
        viewModelScope.launch {
            if (active) warnDao.addWarning(todayEpochDay.value, warningId) else warnDao.removeWarning(todayEpochDay.value, warningId)
        }
    }

    fun setTagActive(tagId: Long, active: Boolean) {
        viewModelScope.launch {
            if (active) tagDao.addTag(todayEpochDay.value, tagId) else tagDao.removeTag(todayEpochDay.value, tagId)
        }
    }

    /** Sets today's amount for a substance tag; 0 clears it. Keeps entry_tags in sync with presence. */
    fun setSubstanceAmount(tagId: Long, amount: Double) {
        val date = todayEpochDay.value
        viewModelScope.launch {
            if (amount <= 0.0) substanceDao.delete(date, tagId) else substanceDao.upsert(SubstanceLog(date, tagId, amount))
            val present = tagDao.tagIdsForDate(date).contains(tagId)
            if (amount > 0.0 && !present) tagDao.addTag(date, tagId)
            if (amount <= 0.0 && present) tagDao.removeTag(date, tagId)
        }
    }
}
