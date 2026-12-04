package io.github.payne10.mypolar.data

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

/** Deterministic 6-month (~180 day) demo dataset. Loads through [Backup.importJson]. */
object MockData {

    private const val DAYS = 180
    private const val SEED = 20261128L

    suspend fun seed(db: MoodDatabase) {
        val random = Random(SEED)
        val today = java.time.LocalDate.now().toEpochDay()
        val start = today - (DAYS - 1)

        val moodEntries = JSONArray()
        val medicationLogs = JSONArray()
        val entryTags = JSONArray()
        val entryWarnings = JSONArray()
        val substanceLogs = JSONArray()

        // fixed actors
        val medId = 1L
        val exerciseTag = 1L
        val alcoholTag = 2L
        val socialTag = 3L
        val poorSleepTag = 4L
        val warnLessSleep = 1L
        val warnHighEnergy = 2L
        val warnIrritable = 3L

        for (i in 0 until DAYS) {
            val day = start + i

            // Slow ~35-day mood oscillation (bipolar-style cycling) + noise.
            val cycle = sin(2.0 * PI * i / 35.0)
            var mood = (cycle * 1.4).roundToInt()

            // Two manic episodes: low sleep, high energy, +2/+3, irritability.
            val inMania = i in 52..58 || i in 121..126
            // One depressive episode: -2/-3, low energy, oversleep.
            val inDepression = i in 95..108

            if (inMania) mood = if (random.nextFloat() < 0.4f) 3 else 2
            if (inDepression) mood = if (random.nextFloat() < 0.4f) -3 else -2

            // Medication adherence improves stability: on good days user is likelier to take meds.
            val adherent = random.nextFloat() < if (inMania || inDepression) 0.75f else 0.88f
            if (adherent && !inMania && !inDepression && random.nextFloat() < 0.15f) mood = mood.coerceIn(-1, 1)

            // Sleep: ~7.5 normally; undersleep in mania; oversleep in depression.
            var sleep = 7.5f + random.nextInt(-15, 15) / 10f
            if (inMania) sleep = 4.5f + random.nextInt(0, 15) / 10f
            if (inDepression) sleep = 9.0f + random.nextInt(0, 20) / 10f
            sleep = sleep.coerceIn(0f, 12f)

            // Energy tracks mood.
            val energy = (3 + mood + random.nextInt(-1, 1)).coerceIn(1, 5)
            val anxiety = ((if (inMania || inDepression) 2 else 1) + random.nextInt(0, 2)).coerceIn(0, 4)
            val irritability = ((if (inMania) 3 else if (inDepression) 1 else 1) + random.nextInt(0, 1)).coerceIn(0, 4)

            // Tags
            if (random.nextFloat() < 0.4f && !inDepression) {
                entryTags.put(JSONObject().apply { put("date", day); put("tagId", exerciseTag) })
            }
            if (random.nextFloat() < 0.18f) {
                entryTags.put(JSONObject().apply { put("date", day); put("tagId", alcoholTag) })
                // 1-3 units normally, 3-6 during mania.
                val units = if (inMania) 3 + random.nextInt(0, 4) else 1 + random.nextInt(0, 3)
                substanceLogs.put(JSONObject().apply { put("date", day); put("tagId", alcoholTag); put("amount", units.toDouble()) })
            }
            if (random.nextFloat() < 0.3f && !inDepression) {
                entryTags.put(JSONObject().apply { put("date", day); put("tagId", socialTag) })
            }
            if (sleep < 6f) {
                entryTags.put(JSONObject().apply { put("date", day); put("tagId", poorSleepTag) })
            }

            // Warning signs
            if (sleep < 5.5f) entryWarnings.put(JSONObject().apply { put("date", day); put("warningId", warnLessSleep) })
            if (inMania && energy >= 5) entryWarnings.put(JSONObject().apply { put("date", day); put("warningId", warnHighEnergy) })
            if (irritability >= 3) entryWarnings.put(JSONObject().apply { put("date", day); put("warningId", warnIrritable) })

            // Medication log
            medicationLogs.put(JSONObject().apply { put("medicationId", medId); put("date", day); put("taken", adherent) })

            // Note on notable days
            val note = when {
                inMania && day == start + 52 -> "Felt wired, talking fast, barely slept."
                inDepression && day == start + 95 -> "Couldn't get out of bed."
                random.nextFloat() < 0.04f -> randomNote(random)
                else -> ""
            }

            moodEntries.put(JSONObject().apply {
                put("id", i + 1); put("date", day); put("mood", mood); put("energy", energy)
                put("anxiety", anxiety); put("irritability", irritability); put("sleepHours", sleep.toDouble()); put("note", note)
            })
        }

        val meds = JSONArray().put(JSONObject().apply {
            put("id", medId); put("name", "Lithium"); put("dose", "100mg"); put("schedule", "morning")
            put("active", true); put("reminderEnabled", false); put("reminderMinutes", JSONObject.NULL)
        })
        val tags = JSONArray()
            .put(tagJson(exerciseTag, "Exercise"))
            .put(tagJson(alcoholTag, "Alcohol", kind = "SUBSTANCE", unit = "units"))
            .put(tagJson(socialTag, "Social"))
            .put(tagJson(poorSleepTag, "Poor sleep"))
        val warnings = JSONArray()
            .put(warnJson(warnLessSleep, "Sleeping less than 5.5h", "MANIA"))
            .put(warnJson(warnHighEnergy, "Unusually high energy", "MANIA"))
            .put(warnJson(warnIrritable, "Very irritable", "BOTH"))

        val root = JSONObject().apply {
            put("version", 1)
            put("moodEntries", moodEntries)
            put("medications", meds)
            put("medicationLogs", medicationLogs)
            put("warningSigns", warnings)
            put("entryWarnings", entryWarnings)
            put("tags", tags)
            put("entryTags", entryTags)
            put("substanceLogs", substanceLogs)
            put("safetyPlan", JSONObject().apply { put("reasonsForLiving", "Family and friends"); put("emergencyNumber", "988") })
            put("settings", JSONObject().apply { put("dailyLogEnabled", false); put("dailyLogMinutes", 1260) })
        }

        Backup.importJson(db, root.toString())
    }

    private fun tagJson(id: Long, name: String, kind: String = "ACTIVITY", unit: String = "") = JSONObject().apply { put("id", id); put("name", name); put("active", true); put("kind", kind); put("unit", unit) }
    private fun warnJson(id: Long, text: String, kind: String) = JSONObject().apply { put("id", id); put("text", text); put("active", true); put("kind", kind) }

    private val NOTES = listOf(
        "Good day.",
        "Slept poorly.",
        "Felt stable.",
        "Went for a walk.",
        "Called a friend.",
        "Rough patch.",
    )

    private fun randomNote(random: Random): String = NOTES[random.nextInt(NOTES.size)]
}
