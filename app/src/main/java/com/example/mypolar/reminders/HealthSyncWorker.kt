package com.example.mypolar.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.mypolar.data.health.HealthConnectService
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** Periodic pull of sleep/steps from Health Connect into the local database. */
class HealthSyncWorker(app: Context, params: WorkerParameters) : CoroutineWorker(app, params) {

    override suspend fun doWork(): Result {
        if (HealthConnectService.status(applicationContext) != HealthConnectService.Status.GRANTED) {
            return Result.success()
        }
        val today = LocalDate.now()
        // Yesterday + today: today's row is incomplete until the day ends and is replaced on the next run.
        HealthConnectService.syncIntoDb(applicationContext, today.minusDays(1), today)
        return if (runAttemptCount < 3) Result.retry() else Result.success()
    }

    companion object {
        const val WORK_NAME = "mypolar_health_sync"

        fun ensureDailySchedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<HealthSyncWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
