package io.github.payne10.mypolar.reminders

import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.Data

class ReminderWorker(
    appContext: android.content.Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "MyPolar"
        val text = inputData.getString(KEY_TEXT) ?: ""
        val notifId = inputData.getInt(KEY_NOTIF_ID, 0)
        Notifications.post(applicationContext, notifId, title, text)
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "title"
        const val KEY_TEXT = "text"
        const val KEY_NOTIF_ID = "notif_id"

        fun data(title: String, text: String, notifId: Int): Data =
            Data.Builder()
                .putString(KEY_TITLE, title)
                .putString(KEY_TEXT, text)
                .putInt(KEY_NOTIF_ID, notifId)
                .build()
    }
}
