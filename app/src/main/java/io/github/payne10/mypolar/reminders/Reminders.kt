package io.github.payne10.mypolar.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import io.github.payne10.mypolar.data.Medication
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object Reminders {

    const val DAILY_WORK = "daily_log_reminder"
    private const val MED_PREFIX = "med_reminder_"

    private fun workManager(context: Context): WorkManager = WorkManager.getInstance(context)

    /** Milliseconds until the next occurrence of [minutesAfterMidnight] (today if still ahead, else tomorrow). */
    fun delayToNext(minutesAfterMidnight: Int): Long {
        val zone = ZoneId.systemDefault()
        val target = LocalTime.of(minutesAfterMidnight / 60, minutesAfterMidnight % 60)
        val now = ZonedDateTime.now(zone)
        var at = ZonedDateTime.of(LocalDate.now(zone), target, zone)
        if (!at.isAfter(now)) at = at.plusDays(1)
        return Duration.between(now, at).toMillis().coerceAtLeast(0L)
    }

    fun scheduleDailyLog(context: Context, minutesAfterMidnight: Int) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayToNext(minutesAfterMidnight), TimeUnit.MILLISECONDS)
            .setInputData(ReminderWorker.data("MyPolar", "Time to log how you're feeling.", 1))
            .build()
        workManager(context).enqueueUniquePeriodicWork(
            DAILY_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancelDailyLog(context: Context) {
        workManager(context).cancelUniqueWork(DAILY_WORK)
    }

    // ---- Medication reminders: exact AlarmManager alarms ----

    private fun medRequestCode(medicationId: Long): Int = 2000 + medicationId.toInt()

    private fun medPendingIntent(context: Context, medId: Long): PendingIntent {
        val intent = Intent(context, MedicationAlarmReceiver::class.java).apply {
            putExtra(MedicationAlarmReceiver.EXTRA_MED_ID, medId)
        }
        return PendingIntent.getBroadcast(
            context,
            medRequestCode(medId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun scheduleMedication(context: Context, med: Medication) {
        // Clean up legacy WorkManager schedule from older app versions.
        workManager(context).cancelUniqueWork(MED_PREFIX + med.id)
        scheduleMedicationAlarm(context, med)
    }

    fun scheduleMedicationAlarm(context: Context, med: Medication) {
        val minutes = med.reminderMinutes ?: return
        if (!med.reminderEnabled || !med.active) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + delayToNext(minutes)
        val pi = medPendingIntent(context, med.id)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancelMedication(context: Context, medicationId: Long) {
        workManager(context).cancelUniqueWork(MED_PREFIX + medicationId)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(medPendingIntent(context, medicationId))
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    }
}
