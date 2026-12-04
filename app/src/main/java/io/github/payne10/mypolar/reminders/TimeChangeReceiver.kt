package io.github.payne10.mypolar.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.payne10.mypolar.data.MoodDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reschedules exact medication alarms when the device clock or timezone changes.
 * RTC_WAKEUP alarms are anchored to wall-clock millis; after a timezone/DST jump
 * they must be recomputed from the local reminder time.
 */
class TimeChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_TIME_TICK // not sent; kept out intentionally
        ) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = MoodDatabase.get(context)
                db.medicationDao().allMedications()
                    .filter { it.active && it.reminderEnabled && it.reminderMinutes != null }
                    .forEach { Reminders.scheduleMedicationAlarm(context, it) }
                val settings = db.settingsDao().get()
                if (settings?.dailyLogEnabled == true) {
                    Reminders.scheduleDailyLog(context, settings.dailyLogMinutes)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
