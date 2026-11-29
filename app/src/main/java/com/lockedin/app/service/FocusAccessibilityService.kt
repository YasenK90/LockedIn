package com.lockedin.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.lockedin.app.blocking.BlockOverlayActivity
import com.lockedin.app.core.BlockingState
import com.lockedin.app.data.Repo
import com.lockedin.app.data.StateStore
import com.lockedin.app.util.AppNames
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Watches window changes; when a blocked app comes to the foreground during a
 * lock window (session work phase / schedule / always-blocked) it immediately
 * covers it with the block overlay. It never reads window content.
 */
class FocusAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastShown = HashMap<String, Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        StateStore.loadIntoMemorySync()
        scope.launch {
            Repo.refreshBlockedIntoMemory()
            Repo.evaluateSchedules()
        }
        scope.launch { safetyLoop() }
    }

    /**
     * Catches cases the event stream can miss: a grace period expiring while
     * the user is still inside a blocked app, or events dropped by the system.
     */
    private suspend fun safetyLoop() {
        while (coroutineContext.isActive) {
            delay(5000)
            val now = System.currentTimeMillis()
            val pkg = BlockingState.lastForegroundPkg ?: continue
            if (isIgnorable(pkg)) continue
            if (BlockingState.shouldBlock(pkg, now) && (lastShown[pkg] ?: 0L) < now - 4000) {
                lastShown[pkg] = now
                BlockOverlayActivity.show(applicationContext, pkg, AppNames.name(this@FocusAccessibilityService, pkg))
            }
        }
    }

    private fun isIgnorable(pkg: String): Boolean =
        pkg == packageName ||
            pkg.startsWith("com.android.systemui") ||
            pkg.contains("launcher")

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (isIgnorable(pkg)) return

        BlockingState.lastForegroundPkg = pkg
        val now = System.currentTimeMillis()
        if (!BlockingState.shouldBlock(pkg, now)) return

        val last = lastShown[pkg] ?: 0L
        if (now - last < 3000) return
        lastShown[pkg] = now

        val appName = AppNames.name(this, pkg)
        scope.launch { Repo.recordAttempt(pkg, appName) }
        BlockOverlayActivity.show(applicationContext, pkg, appName)
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        BlockingState.lastForegroundPkg = null
        return super.onUnbind(intent)
    }
}
