package com.lockedin.app.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.lockedin.app.data.Repo
import java.util.concurrent.TimeUnit

/** Keeps schedule windows (and the in-memory block set) fresh every 15 min. */
class ScheduleWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        Repo.evaluateSchedules()
        Repo.refreshBlockedIntoMemory()
        return Result.success()
    }

    companion object {
        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<ScheduleWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "schedule_eval", ExistingPeriodicWorkPolicy.KEEP, request
            )
        }
    }
}
