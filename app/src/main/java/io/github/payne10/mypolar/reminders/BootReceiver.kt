package io.github.payne10.mypolar.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.payne10.mypolar.data.MoodDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = MoodDatabase.get(context)
                db.medicationDao().allMedications()
                    .filter { it.active && it.reminderEnabled && it.reminderMinutes != null }
                    .forEach { Reminders.scheduleMedicationAlarm(context, it) }
            } finally {
                pending.finish()
            }
        }
    }
}
