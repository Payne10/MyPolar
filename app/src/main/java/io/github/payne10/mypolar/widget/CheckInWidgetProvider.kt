package io.github.payne10.mypolar.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import io.github.payne10.mypolar.MainActivity
import io.github.payne10.mypolar.R
import io.github.payne10.mypolar.data.MoodDatabase
import io.github.payne10.mypolar.data.MoodEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Home-screen widget: today's mood, streak, and one-tap quick check-in. */
class CheckInWidgetProvider : AppWidgetProvider() {

    /**
     * Widget updates read the database, and Room forbids that on the main thread — yet
     * [AppWidgetProvider.onUpdate] is delivered on the main thread. So the UPDATE broadcast is
     * intercepted here: [goAsync] keeps the process alive while the read and render run on
     * [Dispatchers.IO]. Other widget actions (deleted/enabled/options) fall through to the base.
     */
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            super.onReceive(context, intent)
            return
        }
        val pending = goAsync()
        val manager = AppWidgetManager.getInstance(context)
        val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
            ?: manager.getAppWidgetIds(ComponentName(context, CheckInWidgetProvider::class.java))
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refresh(context, manager, ids)
            } finally {
                pending.finish()
            }
        }
    }

    private fun buildViews(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_check_in)
        val today = LocalDate.now()
        val epochDay = today.toEpochDay()
        val moodDao = MoodDatabase.get(context).moodDao()
        val entry = moodDao.findByDateBlocking(epochDay)
        val streak = computeStreak(moodDao.recentDatesBlocking(), epochDay)

        views.setTextViewText(R.id.widget_date, today.format(DATE_FMT))
        if (entry == null) {
            views.setTextViewText(R.id.widget_mood_label, "Not checked in")
            views.setTextColor(R.id.widget_mood_label, Color.parseColor("#E6E1E5"))
            views.setTextColor(R.id.widget_mood_dot, Color.parseColor("#938F99"))
            views.setTextViewText(R.id.widget_streak, if (streak > 0) "$streak-day streak" else "Start today")
        } else {
            val argb = moodArgb(entry.mood)
            views.setTextViewText(R.id.widget_mood_label, MoodEntry.MOOD_LABELS[entry.mood])
            views.setTextColor(R.id.widget_mood_label, argb)
            views.setTextColor(R.id.widget_mood_dot, argb)
            views.setTextViewText(R.id.widget_streak, if (streak > 1) "$streak-day streak" else "Logged today")
        }

        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)

        for (mood in -3..3) {
            val intent = Intent(context, QuickMoodReceiver::class.java).apply {
                action = ACTION_QUICK_MOOD
                putExtra(EXTRA_MOOD, mood)
            }
            val pi = PendingIntent.getBroadcast(
                context, mood, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(buttonResId(mood), pi)
        }
        return views
    }

    /** Consecutive logged days ending today (or yesterday if today isn't logged yet). */
    private fun computeStreak(recent: List<Long>, today: Long): Int {
        val set = recent.toHashSet()
        var d = if (set.contains(today)) today else today - 1
        var streak = 0
        while (set.contains(d)) {
            streak++
            d--
        }
        return streak
    }

    companion object {
        const val ACTION_QUICK_MOOD = "io.github.payne10.mypolar.ACTION_QUICK_MOOD"
        const val EXTRA_MOOD = "mood"

        private val DATE_FMT = DateTimeFormatter.ofPattern("EEE, d MMM")

        /** Mirrors MoodPalette accents for RemoteViews (which can't use Compose colors). */
        fun moodArgb(mood: Int): Int = when {
            mood <= -2 -> 0xFF5C6BC0.toInt()
            mood == -1 -> 0xFF7E8CD8.toInt()
            mood == 0 -> 0xFF2A9D8F.toInt()
            mood == 1 -> 0xFFF4A261.toInt()
            else -> 0xFFE9C46A.toInt()
        }

        private fun buttonResId(mood: Int): Int = when (mood) {
            -3 -> R.id.btn_mood_minus_3
            -2 -> R.id.btn_mood_minus_2
            -1 -> R.id.btn_mood_minus_1
            0 -> R.id.btn_mood_zero
            1 -> R.id.btn_mood_plus_1
            2 -> R.id.btn_mood_plus_2
            else -> R.id.btn_mood_plus_3
        }

        /** Re-render every bound instance (called after saves and quick check-ins). */
        fun updateAll(context: Context) {
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(ComponentName(appContext, CheckInWidgetProvider::class.java))
                refresh(appContext, manager, ids)
            }
        }

        /** Reads the DB and pushes fresh RemoteViews; must run off the main thread. */
        private fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            try {
                val views = CheckInWidgetProvider().buildViews(context)
                for (id in ids) manager.updateAppWidget(id, views)
            } catch (_: Exception) {
                // A failed widget refresh is non-critical and must never crash the host app.
            }
        }
    }
}