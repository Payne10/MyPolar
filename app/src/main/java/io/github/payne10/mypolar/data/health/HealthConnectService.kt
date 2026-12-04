package io.github.payne10.mypolar.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import io.github.payne10.mypolar.data.HealthMetric
import io.github.payne10.mypolar.data.MoodDatabase
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Thin wrapper over Health Connect: permission state + per-day sleep/steps aggregation. */
object HealthConnectService {

    enum class Status { UNAVAILABLE, NOT_GRANTED, GRANTED }
    // Platform permission names (same strings as the manifest); the SDK's constants are internal.
    private val REQUIRED = setOf("android.permission.health.READ_SLEEP", "android.permission.health.READ_STEPS")

    private val NON_SLEEP_STAGES = setOf(
        SleepSessionRecord.STAGE_TYPE_AWAKE,
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED,
        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
        SleepSessionRecord.STAGE_TYPE_UNKNOWN,
    )

    fun sdkAvailable(context: Context): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun status(context: Context): Status {
        if (!sdkAvailable(context)) return Status.UNAVAILABLE
        val granted = HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
        return if (isRequiredGranted(granted)) Status.GRANTED else Status.NOT_GRANTED
    }

    /** Permissions to pass to the permission-request ActivityResult contract. */
    fun requiredPermissions(): Set<String> = REQUIRED

    /** Whether the granted set from the permission dialog covers everything the app needs. */
    fun isRequiredGranted(granted: Set<String>): Boolean = REQUIRED.all { it in granted }

    /** Aggregates sleep minutes (non-awake stage time) and steps per calendar day in [from]..[to]. */
    suspend fun fetchDaily(context: Context, from: LocalDate, to: LocalDate): List<HealthMetric> {
        if (!sdkAvailable(context)) return emptyList()
        val zone = ZoneId.systemDefault()
        val range = TimeRangeFilter.between(
            from.atStartOfDay(zone).toInstant(),
            to.plusDays(1).atStartOfDay(zone).toInstant(),
        )
        val hc = HealthConnectClient.getOrCreate(context)

        val sleepMinutes = HashMap<Long, Long>()
        try {
            hc.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range)).records.forEach { rec ->
                rec.stages.forEach { stage ->
                    if (stage.stage in NON_SLEEP_STAGES) return@forEach
                    val day = stage.startTime.atZone(zone).toLocalDate().toEpochDay()
                    sleepMinutes[day] = (sleepMinutes[day] ?: 0L) + ChronoUnit.SECONDS.between(stage.startTime, stage.endTime) / 60
                }
            }
        } catch (_: Exception) {
            // Sleep records unreadable (denied/unsupported); steps may still work.
        }

        val steps = HashMap<Long, Long>()
        try {
            hc.readRecords(ReadRecordsRequest(StepsRecord::class, range)).records.forEach { rec ->
                val day = rec.startTime.atZone(zone).toLocalDate().toEpochDay()
                steps[day] = (steps[day] ?: 0L) + rec.count
            }
        } catch (_: Exception) {
            // Step records unreadable; ignore.
        }

        return (from.toEpochDay()..to.toEpochDay()).mapNotNull { day ->
            val s = sleepMinutes[day]?.toInt()
            val st = steps[day]?.toInt()
            if (s == null && st == null) null else HealthMetric(date = day, sleepMinutes = s, steps = st)
        }
    }

    /** Pulls [from]..[to] from Health Connect and upserts into the local database. */
    suspend fun syncIntoDb(context: Context, from: LocalDate, to: LocalDate) {
        val metrics = fetchDaily(context, from, to)
        if (metrics.isEmpty()) return
        val dao = MoodDatabase.get(context).healthDao()
        metrics.forEach { dao.upsert(it) }
    }
}
