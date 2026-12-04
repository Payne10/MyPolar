package io.github.payne10.mypolar.ui.insights

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import io.github.payne10.mypolar.data.ActivityTag
import io.github.payne10.mypolar.data.EntryTag
import io.github.payne10.mypolar.data.EntryWarning
import io.github.payne10.mypolar.data.Medication
import io.github.payne10.mypolar.data.MedicationLog
import io.github.payne10.mypolar.data.HealthMetric
import io.github.payne10.mypolar.data.MoodDatabase
import io.github.payne10.mypolar.data.MoodEntry
import io.github.payne10.mypolar.data.SubstanceLog
import io.github.payne10.mypolar.data.WarningSign
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class Range(val label: String, val days: Int?) {
    Week("7d", 7),
    Month("30d", 30),
    Quarter("90d", 90),
    SixMonths("6m", 183),
    All("All", null),
}

class InsightsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = MoodDatabase.get(application)

    val entries: Flow<List<MoodEntry>> = db.moodDao().observeAll()
    val medications: Flow<List<Medication>> = db.medicationDao().observeMedications().map { it.filter { m -> m.active } }
    val allMedications: Flow<List<Medication>> = db.medicationDao().observeMedications()
    val medLogs: Flow<List<MedicationLog>> = db.medicationDao().observeLogs()
    val tags: Flow<List<ActivityTag>> = db.tagDao().observeAll()
    val entryTags: Flow<List<EntryTag>> = db.tagDao().observeEntryTags()
    val warnings: Flow<List<WarningSign>> = db.warningSignDao().observeAll()
    val entryWarnings: Flow<List<EntryWarning>> = db.warningSignDao().observeEntryWarnings()
    val substanceLogs: Flow<List<SubstanceLog>> = db.substanceDao().observeAll()
    val healthMetrics: Flow<List<HealthMetric>> = db.healthDao().observeAll()

    fun filter(entries: List<MoodEntry>, range: Range): List<MoodEntry> {
        val cutoff = range.days?.let { LocalDate.now().minusDays(it.toLong()).toEpochDay() }
        return entries.filter { cutoff == null || it.date >= cutoff }.sortedBy { it.date }
    }

    companion object {
        fun averageMood(entries: List<MoodEntry>): Float =
            if (entries.isEmpty()) 0f else entries.map { it.mood }.average().toFloat()

        fun averageSleep(entries: List<MoodEntry>): Float =
            if (entries.isEmpty()) 0f else entries.map { it.sleepHours }.average().toFloat()

        /** Consecutive logged days ending today, or yesterday when today isn't logged yet.
         *  Mirrors the home-screen widget so both tabs report the same streak. */
        fun streak(entries: List<MoodEntry>): Int {
            val days = entries.map { it.date }.toHashSet()
            var day = LocalDate.now().toEpochDay()
            if (!days.contains(day)) day--
            var count = 0
            while (days.contains(day)) { count++; day-- }
            return count
        }

        /** Collapse to one point per ~7-day bucket, averaging mood/sleep. */
        fun weekly(entries: List<MoodEntry>): List<MoodEntry> {
            if (entries.size <= 1) return entries
            return entries.sortedBy { it.date }
                .groupBy { it.date / 7 }
                .toSortedMap()
                .values
                .map { g ->
                    val n = g.size
                    MoodEntry(
                        date = g.first().date,
                        mood = (g.sumOf { it.mood }.toFloat() / n).roundToInt().coerceIn(-3, 3),
                        energy = (g.sumOf { it.energy }.toFloat() / n).roundToInt().coerceIn(1, 5),
                        anxiety = (g.sumOf { it.anxiety }.toFloat() / n).roundToInt().coerceIn(0, 4),
                        irritability = (g.sumOf { it.irritability }.toFloat() / n).roundToInt().coerceIn(0, 4),
                        sleepHours = g.sumOf { it.sleepHours.toDouble() }.toFloat() / n,
                    )
                }
        }

        /**
         * date -> adherence in 0..1 (taken meds / meds that were expected that day).
         *
         * The denominator is per-day: a medication only counts on dates between its
         * [Medication.startedOn] and [Medication.stoppedOn], so adding or stopping a
         * medication today no longer rewrites adherence for past days.
         */
        fun adherenceByDate(logs: List<MedicationLog>, medications: List<Medication>, dates: Set<Long>): Map<Long, Float> {
            if (medications.isEmpty()) return emptyMap()
            val takenByDate = logs.filter { it.taken }.groupingBy { it.date }.eachCount()
            return dates.associateWith { day ->
                val expected = medications.count { it.isExpectedOn(day) }
                if (expected == 0) 0f else (takenByDate[day] ?: 0).coerceAtMost(expected).toFloat() / expected
            }.filter { entry -> medications.any { it.isExpectedOn(entry.key) } }
        }
    }
}

data class Correlation(val name: String, val delta: Float, val withCount: Int, val withoutCount: Int, val avgAmount: Float? = null, val unit: String = "")

fun tagCorrelations(
    entries: List<MoodEntry>,
    tags: List<ActivityTag>,
    entryTags: List<EntryTag>,
    substanceLogs: List<SubstanceLog> = emptyList(),
): List<Correlation> {
    val moodByDate = entries.associateBy { it.date }.mapValues { it.value.mood }
    return tags.filter { it.active }.mapNotNull { tag ->
        val withDates = entryTags.filter { it.tagId == tag.id }.map { it.date }.toSet().filter { moodByDate.containsKey(it) }
        val without = moodByDate.keys.filter { it !in withDates }
        if (withDates.isEmpty() || without.isEmpty()) null
        else {
            val amounts = if (tag.kind == ActivityTag.KIND_SUBSTANCE) {
                substanceLogs.filter { it.tagId == tag.id && it.date in withDates }.map { it.amount }
            } else emptyList()
            Correlation(
                name = tag.name,
                delta = withDates.map { moodByDate[it]!! }.average().toFloat() - without.map { moodByDate[it]!! }.average().toFloat(),
                withCount = withDates.size,
                withoutCount = without.size,
                avgAmount = amounts.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
                unit = tag.unit,
            )
        }
    }.sortedByDescending { kotlin.math.abs(it.delta) }
}

fun warningCorrelations(
    entries: List<MoodEntry>,
    warnings: List<WarningSign>,
    entryWarnings: List<EntryWarning>,
): List<Correlation> {
    val moodByDate = entries.associateBy { it.date }.mapValues { it.value.mood }
    return warnings.filter { it.active }.mapNotNull { w ->
        val withDates = entryWarnings.filter { it.warningId == w.id }.map { it.date }.toSet().filter { moodByDate.containsKey(it) }
        val without = moodByDate.keys.filter { it !in withDates }
        if (withDates.isEmpty() || without.isEmpty()) null
        else Correlation(
            name = w.text,
            delta = withDates.map { moodByDate[it]!! }.average().toFloat() - without.map { moodByDate[it]!! }.average().toFloat(),
            withCount = withDates.size,
            withoutCount = without.size,
        )
    }.sortedByDescending { kotlin.math.abs(it.delta) }
}
