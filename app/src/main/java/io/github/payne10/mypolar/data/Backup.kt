package io.github.payne10.mypolar.data

import android.util.Base64
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val BACKUP_VERSION = 3
private const val PBKDF2_ITERATIONS = 120_000
private const val KEY_BITS = 256
private const val GCM_TAG_BITS = 128
private const val SALT_BYTES = 16
private const val IV_BYTES = 12

object Backup {

    suspend fun exportJson(db: MoodDatabase, passphrase: String? = null): String {
        val plain = exportPlainJson(db)
        val pw = passphrase?.takeIf { it.isNotBlank() } ?: return plain
        return encryptEnvelope(plain, pw)
    }

    suspend fun importJson(db: MoodDatabase, json: String, passphrase: String? = null) {
        val root = JSONObject(json)
        val plain = if (root.optBoolean("encrypted", false)) {
            val pw = passphrase?.takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("This backup is encrypted. Enter the passphrase to restore it.")
            decryptEnvelope(root, pw)
        } else {
            json
        }
        importPlainJson(db, plain)
    }

    fun isEncrypted(json: String): Boolean = try {
        JSONObject(json).optBoolean("encrypted", false)
    } catch (_: Throwable) { false }

    private fun encryptEnvelope(plain: String, passphrase: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return JSONObject().apply {
            put("version", BACKUP_VERSION)
            put("encrypted", true)
            put("kdf", "PBKDF2WithHmacSHA256")
            put("iterations", PBKDF2_ITERATIONS)
            put("cipher", "AES/GCM/NoPadding")
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
        }.toString(2)
    }

    private fun decryptEnvelope(root: JSONObject, passphrase: String): String {
        val salt = Base64.decode(root.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(root.getString("iv"), Base64.NO_WRAP)
        val data = Base64.decode(root.getString("data"), Base64.NO_WRAP)
        val iterations = root.optInt("iterations", PBKDF2_ITERATIONS)
        val key = deriveKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plain = try {
            cipher.doFinal(data)
        } catch (_: Throwable) {
            throw IllegalArgumentException("Wrong passphrase or damaged backup.")
        }
        return plain.toString(Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private suspend fun exportPlainJson(db: MoodDatabase): String {
        val root = JSONObject()
        root.put("version", BACKUP_VERSION)

        val mood = JSONArray()
        db.moodDao().allEntries().forEach { e ->
            mood.put(JSONObject().apply {
                put("id", e.id); put("date", e.date); put("mood", e.mood); put("energy", e.energy)
                put("anxiety", e.anxiety); put("irritability", e.irritability)
                put("sleepHours", e.sleepHours.toDouble()); put("note", e.note)
            })
        }
        root.put("moodEntries", mood)

        val meds = JSONArray()
        db.medicationDao().allMedications().forEach { m ->
            meds.put(JSONObject().apply {
                put("id", m.id); put("name", m.name); put("dose", m.dose); put("schedule", m.schedule)
                put("active", m.active); put("reminderEnabled", m.reminderEnabled)
                put("reminderMinutes", m.reminderMinutes ?: JSONObject.NULL)
                put("startedOn", m.startedOn ?: JSONObject.NULL)
                put("stoppedOn", m.stoppedOn ?: JSONObject.NULL)
            })
        }
        root.put("medications", meds)

        val medLogs = JSONArray()
        db.medicationDao().allLogs().forEach { l ->
            medLogs.put(JSONObject().apply { put("medicationId", l.medicationId); put("date", l.date); put("taken", l.taken) })
        }
        root.put("medicationLogs", medLogs)

        val warnings = JSONArray()
        db.warningSignDao().allWarnings().forEach { w ->
            warnings.put(JSONObject().apply { put("id", w.id); put("text", w.text); put("active", w.active); put("kind", w.kind) })
        }
        root.put("warningSigns", warnings)

        val entryWarnings = JSONArray()
        db.warningSignDao().allEntryWarnings().forEach { w ->
            entryWarnings.put(JSONObject().apply { put("date", w.date); put("warningId", w.warningId) })
        }
        root.put("entryWarnings", entryWarnings)

        val tags = JSONArray()
        db.tagDao().allTags().forEach { t ->
            tags.put(JSONObject().apply { put("id", t.id); put("name", t.name); put("active", t.active); put("kind", t.kind); put("unit", t.unit) })
        }
        root.put("tags", tags)

        val entryTags = JSONArray()
        db.tagDao().allEntryTags().forEach { t -> entryTags.put(JSONObject().apply { put("date", t.date); put("tagId", t.tagId) }) }
        root.put("entryTags", entryTags)

        val substanceLogs = JSONArray()
        db.substanceDao().allLogs().forEach { l ->
            substanceLogs.put(JSONObject().apply { put("date", l.date); put("tagId", l.tagId); put("amount", l.amount) })
        }
        root.put("substanceLogs", substanceLogs)

        val healthMetrics = JSONArray()
        db.healthDao().all().forEach { h ->
            healthMetrics.put(JSONObject().apply {
                put("date", h.date); put("sleepMinutes", h.sleepMinutes ?: JSONObject.NULL); put("steps", h.steps ?: JSONObject.NULL)
            })
        }
        root.put("healthMetrics", healthMetrics)

        db.safetyPlanDao().get()?.let { p ->
            root.put("safetyPlan", JSONObject().apply {
                put("reasonsForLiving", p.reasonsForLiving); put("personalWarningSigns", p.personalWarningSigns)
                put("copingStrategies", p.copingStrategies); put("peopleToContact", p.peopleToContact)
                put("professionalContact", p.professionalContact); put("emergencyNumber", p.emergencyNumber); put("hospital", p.hospital)
            })
        }

        db.settingsDao().get()?.let { s ->
            root.put("settings", JSONObject().apply { put("dailyLogEnabled", s.dailyLogEnabled); put("dailyLogMinutes", s.dailyLogMinutes) })
        }

        return root.toString(2)
    }

    private suspend fun importPlainJson(db: MoodDatabase, json: String) {
        val root = JSONObject(json)
        val version = root.optInt("version", 1)
        require(version in 1..BACKUP_VERSION) {
            "Backup version $version is not supported by this app. Update the app and try again."
        }

        val mood = root.optJSONArray("moodEntries") ?: JSONArray()
        val meds = root.optJSONArray("medications") ?: JSONArray()
        val medLogs = root.optJSONArray("medicationLogs") ?: JSONArray()
        val warnings = root.optJSONArray("warningSigns") ?: JSONArray()
        val entryWarnings = root.optJSONArray("entryWarnings") ?: JSONArray()
        val tags = root.optJSONArray("tags") ?: JSONArray()
        val entryTags = root.optJSONArray("entryTags") ?: JSONArray()

        db.withTransaction {
            db.clearAllTables()

            for (i in 0 until mood.length()) {
                val o = mood.optJSONObject(i) ?: continue
                val date = o.optLong("date", Long.MIN_VALUE)
                if (date == Long.MIN_VALUE) continue
                db.moodDao().upsert(
                    MoodEntry(
                        id = o.optLong("id", 0),
                        date = date,
                        mood = o.optInt("mood", 0).coerceIn(-3, 3),
                        energy = o.optInt("energy", 3).coerceIn(1, 5),
                        anxiety = o.optInt("anxiety", 1).coerceIn(0, 4),
                        irritability = o.optInt("irritability", 1).coerceIn(0, 4),
                        sleepHours = o.optDouble("sleepHours", 7.5).toFloat().coerceIn(0f, 24f),
                        note = o.optString("note", "").take(2000),
                    )
                )
            }

            val medList = (0 until meds.length()).mapNotNull { i ->
                val o = meds.optJSONObject(i) ?: return@mapNotNull null
                val name = o.optString("name", "").trim()
                if (name.isBlank()) return@mapNotNull null
                Medication(
                    id = o.optLong("id", 0),
                    name = name.take(120),
                    dose = o.optString("dose", "").take(120),
                    schedule = o.optString("schedule", "").take(120),
                    active = o.optBoolean("active", true),
                    reminderEnabled = o.optBoolean("reminderEnabled", false),
                    reminderMinutes = if (o.isNull("reminderMinutes")) null else o.optInt("reminderMinutes").coerceIn(0, 24 * 60 - 1),
                    startedOn = if (o.has("startedOn") && !o.isNull("startedOn")) o.optLong("startedOn") else null,
                    stoppedOn = if (o.has("stoppedOn") && !o.isNull("stoppedOn")) o.optLong("stoppedOn") else null,
                )
            }
            db.medicationDao().insertAll(medList)
            val knownMedIds = medList.map { it.id }.toSet()

            val logList = (0 until medLogs.length()).mapNotNull { i ->
                val o = medLogs.optJSONObject(i) ?: return@mapNotNull null
                val medId = o.optLong("medicationId", -1)
                val date = o.optLong("date", Long.MIN_VALUE)
                if (medId !in knownMedIds || date == Long.MIN_VALUE) return@mapNotNull null
                MedicationLog(medicationId = medId, date = date, taken = o.optBoolean("taken", false))
            }
            db.medicationDao().insertAllLogs(logList)

            val warningList = (0 until warnings.length()).mapNotNull { i ->
                val o = warnings.optJSONObject(i) ?: return@mapNotNull null
                val text = o.optString("text", "").trim()
                if (text.isBlank()) return@mapNotNull null
                WarningSign(
                    id = o.optLong("id", 0),
                    text = text.take(200),
                    active = o.optBoolean("active", true),
                    kind = o.optString("kind", "BOTH").takeIf { it in setOf("BOTH", "MANIA", "DEPRESSION") } ?: "BOTH",
                )
            }
            db.warningSignDao().insertAll(warningList)
            val knownWarningIds = warningList.map { it.id }.toSet()

            for (i in 0 until entryWarnings.length()) {
                val o = entryWarnings.optJSONObject(i) ?: continue
                val date = o.optLong("date", Long.MIN_VALUE)
                val wid = o.optLong("warningId", -1)
                if (date == Long.MIN_VALUE || wid !in knownWarningIds) continue
                db.warningSignDao().addWarning(date, wid)
            }

            val tagList = (0 until tags.length()).mapNotNull { i ->
                val o = tags.optJSONObject(i) ?: return@mapNotNull null
                val name = o.optString("name", "").trim()
                if (name.isBlank()) return@mapNotNull null
                ActivityTag(
                    id = o.optLong("id", 0),
                    name = name.take(80),
                    active = o.optBoolean("active", true),
                    kind = o.optString("kind", ActivityTag.KIND_ACTIVITY).takeIf { it == ActivityTag.KIND_SUBSTANCE } ?: ActivityTag.KIND_ACTIVITY,
                    unit = o.optString("unit", "").take(40),
                )
            }
            db.tagDao().insertAll(tagList)
            val knownTagIds = tagList.map { it.id }.toSet()

            for (i in 0 until entryTags.length()) {
                val o = entryTags.optJSONObject(i) ?: continue
                val date = o.optLong("date", Long.MIN_VALUE)
                val tid = o.optLong("tagId", -1)
                if (date == Long.MIN_VALUE || tid !in knownTagIds) continue
                db.tagDao().addTag(date, tid)
            }
            val substanceArr = root.optJSONArray("substanceLogs") ?: JSONArray()
            for (i in 0 until substanceArr.length()) {
                val o = substanceArr.optJSONObject(i) ?: continue
                val date = o.optLong("date", Long.MIN_VALUE)
                val tid = o.optLong("tagId", -1)
                val amount = o.optDouble("amount", 0.0)
                if (date == Long.MIN_VALUE || tid !in knownTagIds || amount <= 0.0) continue
                db.substanceDao().upsert(SubstanceLog(date = date, tagId = tid, amount = amount))
            }

            val healthArr = root.optJSONArray("healthMetrics") ?: JSONArray()
            for (i in 0 until healthArr.length()) {
                val o = healthArr.optJSONObject(i) ?: continue
                val date = o.optLong("date", Long.MIN_VALUE)
                if (date == Long.MIN_VALUE) continue
                db.healthDao().upsert(
                    HealthMetric(
                        date = date,
                        sleepMinutes = if (o.isNull("sleepMinutes")) null else o.optInt("sleepMinutes").takeIf { it in 0..24 * 60 },
                        steps = if (o.isNull("steps")) null else o.optInt("steps").takeIf { it in 0..1_000_000 },
                    )
                )
            }

            root.optJSONObject("safetyPlan")?.let { p ->
                db.safetyPlanDao().upsert(
                    SafetyPlan(
                        reasonsForLiving = p.optString("reasonsForLiving", "").take(4000),
                        personalWarningSigns = p.optString("personalWarningSigns", "").take(4000),
                        copingStrategies = p.optString("copingStrategies", "").take(4000),
                        peopleToContact = p.optString("peopleToContact", "").take(4000),
                        professionalContact = p.optString("professionalContact", "").take(4000),
                        emergencyNumber = p.optString("emergencyNumber", "").take(120),
                        hospital = p.optString("hospital", "").take(4000),
                    )
                )
            }

            root.optJSONObject("settings")?.let { s ->
                db.settingsDao().upsert(
                    ReminderSettings(
                        dailyLogEnabled = s.optBoolean("dailyLogEnabled", false),
                        dailyLogMinutes = s.optInt("dailyLogMinutes", 21 * 60).coerceIn(0, 24 * 60 - 1),
                    )
                )
            }
        }
    }
}
