package com.example.mypolar.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.mypolar.data.MoodDatabase
import com.example.mypolar.data.MoodEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Receives one-tap mood picks from the home-screen widget. */
class QuickMoodReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val mood = intent.getIntExtra(CheckInWidgetProvider.EXTRA_MOOD, 0)
        if (mood !in -3..3) return
        // Fire-and-forget: the write is a single upsert; the widget re-renders when it lands.
        CoroutineScope(Dispatchers.IO).launch {
            val dao = MoodDatabase.get(context).moodDao()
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
            CheckInWidgetProvider.updateAll(context.applicationContext)
        }
    }
}
