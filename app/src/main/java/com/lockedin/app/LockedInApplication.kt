package com.lockedin.app

import android.app.Application
import com.lockedin.app.data.Repo
import com.lockedin.app.data.StateStore
import com.lockedin.app.service.Notify
import com.lockedin.app.service.ScheduleWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LockedInApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        StateStore.init(this)
        Repo.init(this)
        Notify.create(this)

        // Restore the tiny persisted state synchronously so the accessibility
        // service can make correct decisions even before the UI is opened.
        kotlinx.coroutines.runBlocking { StateStore.loadIntoMemorySanitized() }
        appScope.launch {
            Repo.refreshBlockedIntoMemory()
            Repo.evaluateSchedules()
        }
        ScheduleWorker.enqueue(this)
    }
}
