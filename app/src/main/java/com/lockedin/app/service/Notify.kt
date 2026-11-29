package com.lockedin.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object Notify {
    const val CHANNEL_SESSION = "session"
    const val CHANNEL_ALERTS = "alerts"

    fun create(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SESSION, "Focus sessions", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ongoing countdown for your focus session"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS, "Alerts", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Session complete, streaks and distraction warnings"
            }
        )
    }
}
