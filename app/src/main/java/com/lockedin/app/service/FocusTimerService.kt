package com.lockedin.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.app.ServiceCompat
import com.lockedin.app.MainActivity
import com.lockedin.app.R
import com.lockedin.app.core.BlockingState
import com.lockedin.app.data.Repo
import com.lockedin.app.data.SessionAward
import com.lockedin.app.data.StateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

/**
 * Foreground service that drives the focus countdown: advances pomodoro
 * phases, keeps the persistent notification in sync, ends the session at the
 * finish line and handles the face-down ("wall timer") proximity alert.
 */
class FocusTimerService : Service() {

    companion object {
        const val NOTIF_ID = 41
        const val ALERT_ID = 42
        const val ACTION_END = "com.lockedin.app.action.END_SESSION"

        @Volatile private var running = false
        fun isRunning(): Boolean = running

        fun startIfSessionActive(context: Context) {
            if (BlockingState.sessionActive) {
                context.startForegroundService(Intent(context, FocusTimerService::class.java))
            }
        }

        fun requestEnd(context: Context) {
            context.startService(
                Intent(context, FocusTimerService::class.java).setAction(ACTION_END)
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lastPickupAlertMs = 0L
    private var proximityListener: SensorEventListener? = null

    override fun onCreate() {
        super.onCreate()
        Notify.create(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_END) {
            scope.launch { endSession(natural = false) }
            return START_NOT_STICKY
        }
        if (!BlockingState.sessionActive) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIF_ID, buildNotification(currentTitle(), currentText()))
        running = true
        registerFlipSensorIfEnabled()
        scope.launch { tickLoop() }
        return START_STICKY
    }

    // ---------- core loop ----------

    private suspend fun tickLoop() {
        var lastTickMs = System.currentTimeMillis()
        var lastPersistMs = 0L
        while (BlockingState.sessionActive && coroutineContext.isActive) {
            val now = System.currentTimeMillis()
            val delta = (now - lastTickMs).coerceIn(0L, 2000L)
            lastTickMs = now

            if (BlockingState.phase == BlockingState.PHASE_WORK && now < BlockingState.phaseEndMs) {
                BlockingState.accumulatedWorkMs += delta
            }

            if (now >= BlockingState.phaseEndMs) {
                onPhaseElapsed(now)
                lastTickMs = System.currentTimeMillis()
                continue
            }
            if (BlockingState.sessionEndMs != 0L && now >= BlockingState.sessionEndMs) {
                endSession(natural = true)
                return
            }
            if (now - lastPersistMs >= 60_000) {
                lastPersistMs = now
                StateStore.persistAccumWork(BlockingState.accumulatedWorkMs)
            }
            pushNotification()
            delay(1000)
        }
    }

    private suspend fun onPhaseElapsed(now: Long) {
        val settings = StateStore.currentSettings()
        if (BlockingState.sessionType == BlockingState.TYPE_QUICK) {
            endSession(natural = true)
            return
        }
        when (BlockingState.phase) {
            BlockingState.PHASE_WORK -> {
                val lastRound = BlockingState.pomodoroRound >= settings.roundsPerCycle
                if (lastRound) {
                    enterPhase(BlockingState.PHASE_LONG_BREAK, now + settings.longBreakMinutes * 60_000L)
                } else {
                    enterPhase(BlockingState.PHASE_SHORT_BREAK, now + settings.shortBreakMinutes * 60_000L)
                }
            }
            BlockingState.PHASE_SHORT_BREAK -> {
                enterPhase(
                    BlockingState.PHASE_WORK,
                    now + settings.workMinutes * 60_000L,
                    round = BlockingState.pomodoroRound + 1,
                )
            }
            BlockingState.PHASE_LONG_BREAK -> {
                enterPhase(
                    BlockingState.PHASE_WORK,
                    now + settings.workMinutes * 60_000L,
                    round = 1,
                )
            }
        }
    }

    private suspend fun enterPhase(phase: String, phaseEndMs: Long, round: Int = BlockingState.pomodoroRound) {
        BlockingState.phase = phase
        BlockingState.phaseEndMs = phaseEndMs
        BlockingState.phaseStartMs = System.currentTimeMillis()
        if (phase == BlockingState.PHASE_WORK) BlockingState.pomodoroRound = round
        StateStore.persistPhase(phase, phaseEndMs, BlockingState.phaseStartMs, BlockingState.pomodoroRound)
        pushNotification()
    }

    private suspend fun endSession(natural: Boolean) {
        val settings = StateStore.currentSettings()
        val workMs =
            (if (BlockingState.sessionType == BlockingState.TYPE_QUICK) {
                BlockingState.plannedMinutes
            } else {
                settings.workMinutes
            }) * 60_000L
        val completed = natural || BlockingState.accumulatedWorkMs >= workMs
        val award: SessionAward = Repo.finishSession(completed)
        running = false
        unregisterFlipSensor()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        notifyCompletion(award, completed)
        stopSelf()
    }

    // ---------- flip mode (wall timer) ----------

    private fun registerFlipSensorIfEnabled() {
        scope.launch {
            val settings = StateStore.currentSettings()
            if (!settings.flipMode) return@launch
            val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensor = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY) ?: return@launch
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val near = event.values.firstOrNull() ?: return
                    val covered = near < event.sensor.maximumRange * 0.5f
                    val now = System.currentTimeMillis()
                    if (!covered && BlockingState.phase == BlockingState.PHASE_WORK &&
                        BlockingState.workActive(now) && now - lastPickupAlertMs > 15_000
                    ) {
                        lastPickupAlertMs = now
                        showPickupAlert()
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            proximityListener = listener
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun unregisterFlipSensor() {
        proximityListener?.let {
            (getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.unregisterListener(it)
        }
        proximityListener = null
    }

    private fun showPickupAlert() {
        val overlay = PendingIntent.getActivity(
            this, 7,
            Intent(this, com.lockedin.app.blocking.BlockOverlayActivity::class.java)
                .putExtra(com.lockedin.app.blocking.BlockOverlayActivity.EXTRA_PICKUP, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = androidx.core.app.NotificationCompat.Builder(this, Notify.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle("Phone up — stay locked in")
            .setContentText("Face the phone down and get back to work.")
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(overlay, true)
            .setAutoCancel(true)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(this).notify(ALERT_ID, notif)
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS not granted; the overlay may still appear via full-screen intent
        }
    }

    // ---------- notification ----------

    private fun currentTitle(): String = when (BlockingState.phase) {
        BlockingState.PHASE_WORK ->
            if (BlockingState.sessionType == BlockingState.TYPE_POMODORO)
                "Locked in · Round ${BlockingState.pomodoroRound}"
            else "Locked in"
        BlockingState.PHASE_SHORT_BREAK -> "Short break"
        BlockingState.PHASE_LONG_BREAK -> "Long break"
        else -> "Locked in"
    }

    private fun currentText(): String {
        val remaining = com.lockedin.app.util.TimeUtils.fmtCountdown(BlockingState.remainingPhaseMs())
        return when (BlockingState.phase) {
            BlockingState.PHASE_WORK -> "$remaining of deep work · blocked apps are locked"
            else -> "$remaining · blocked apps are free"
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val end = PendingIntent.getService(
            this, 1,
            Intent(this, FocusTimerService::class.java).setAction(ACTION_END),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return androidx.core.app.NotificationCompat.Builder(this, Notify.CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "End session", end)
            .build()
    }

    private fun pushNotification() {
        androidx.core.app.NotificationManagerCompat.from(this)
            .notify(NOTIF_ID, buildNotification(currentTitle(), currentText()))
    }

    private fun notifyCompletion(award: SessionAward, completed: Boolean) {
        val text = if (completed) {
            "Session complete — +${award.xpEarned} XP · Level ${award.level}"
        } else {
            "Session ended early — +${award.xpEarned} XP"
        }
        val notif = androidx.core.app.NotificationCompat.Builder(this, Notify.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(if (completed) "You did it 🏁" else "Session ended")
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(this).notify(ALERT_ID + 1, notif)
        } catch (e: SecurityException) {
            // notifications not permitted
        }
    }

    override fun onDestroy() {
        running = false
        unregisterFlipSensor()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null
}
