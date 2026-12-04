package io.github.payne10.mypolar.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.payne10.mypolar.data.MoodDatabase
import io.github.payne10.mypolar.data.MoodEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Receives one-tap mood picks from the home-screen widget. */
class QuickMoodReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val mood = intent.getIntExtra(CheckInWidgetProvider.EXTRA_MOOD, 0)
        if (mood !in -3..3) return
        // goAsync keeps the process alive until the upsert lands; without it the system can
        // kill the receiver mid-write and silently drop the quick check-in.
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = MoodDatabase.get(appContext).moodDao()
                val epochDay = LocalDate.now().toEpochDay()
                val existing = dao.findByDate(epochDay)
                dao.upsert(
                    MoodEntry(
                        date = epochDay,
                        mood = mood,
                        energy = existing?.energy ?: 3,
                        anxiety = existing?.anxiety ?: 1,
                        irritability = existing?.irritability ?: 1,
                        sleepHours = existing?.sleepHours ?: 7.5f,
                        note = existing?.note.orEmpty(),
                    )
                )
                CheckInWidgetProvider.updateAll(appContext)
            } finally {
                pending.finish()
            }
        }
    }
}
