package io.github.payne10.mypolar.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.payne10.mypolar.data.MoodDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MedicationAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getLongExtra(EXTRA_MED_ID, -1L)
        if (medId <= 0L) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = MoodDatabase.get(context)
                val med = db.medicationDao().allMedications().firstOrNull { it.id == medId }
                if (med != null && med.active && med.reminderEnabled && med.reminderMinutes != null) {
                    Notifications.post(
                        context,
                        1000 + med.id.toInt(),
                        med.name.ifBlank { "Medication" },
                        "Don't forget your dose${if (med.dose.isNotBlank()) " (${med.dose})" else ""}.",
                    )
                    Reminders.scheduleMedicationAlarm(context, med)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_MED_ID = "med_id"
    }
}
