package com.lockedin.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lockedin.app.data.Repo
import com.lockedin.app.data.StateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                StateStore.loadIntoMemorySanitized()
                Repo.refreshBlockedIntoMemory()
                Repo.evaluateSchedules()
                ScheduleWorker.enqueue(context)
            } finally {
                result.finish()
            }
        }
    }
}
