package com.samuel.tabata

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TimerService : Service() {

    companion object {
        const val ACTION_START = "com.samuel.tabata.START"
        const val ACTION_STOP = "com.samuel.tabata.STOP"
        const val EXTRA_ROUNDS = "rounds"
        const val EXTRA_WORK = "work"
        const val EXTRA_REST = "rest"

        private const val CHANNEL_ID = "tabata_timer"
        private const val NOTIF_ID = 1
        private const val WAKE_TAG = "Tabata::TimerWakeLock"
    }

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var sessionJob: Job? = null
    private val beep = BeepPlayer()
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_TAG).apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val rounds = intent.getIntExtra(EXTRA_ROUNDS, 8).coerceAtLeast(1)
                val work = intent.getIntExtra(EXTRA_WORK, 20).coerceAtLeast(1)
                val rest = intent.getIntExtra(EXTRA_REST, 10).coerceAtLeast(1)
                startSession(rounds, work, rest)
            }
            else -> stopSession()
        }
        return START_NOT_STICKY
    }

    private fun startSession(rounds: Int, workSec: Int, restSec: Int) {
        startInForeground()
        wakeLock?.takeIf { !it.isHeld }?.acquire(60L * 60L * 1000L)

        sessionJob?.cancel()
        sessionJob = scope.launch {
            var naturalFinish = false
            try {
                runSession(rounds, workSec, restSec)
                naturalFinish = true
            } finally {
                // On natural finish, keep the Finished state visible so the user
                // can dismiss the "DONE!" screen at their leisure. On cancel,
                // reset to Idle so the setup screen reappears.
                if (!naturalFinish) {
                    TimerStateHolder.update(TimerPhase.Idle)
                }
                wakeLock?.takeIf { it.isHeld }?.release()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private suspend fun runSession(rounds: Int, workSec: Int, restSec: Int) {
        // Pre-session 5s countdown.
        runPhase(durationSec = 5) { secondsLeft ->
            TimerStateHolder.update(TimerPhase.Countdown(secondsLeft))
            updateNotification("Starting in ${secondsLeft}s")
            playLastFiveBeep(secondsLeft)
        }

        for (round in 1..rounds) {
            // Work.
            runPhase(durationSec = workSec) { secondsLeft ->
                TimerStateHolder.update(
                    TimerPhase.Work(round, rounds, secondsLeft, workSec)
                )
                updateNotification("Work — round $round/$rounds — ${secondsLeft}s")
                playLastFiveBeep(secondsLeft)
            }

            // Rest, but skip after the final work round.
            if (round < rounds) {
                runPhase(durationSec = restSec) { secondsLeft ->
                    TimerStateHolder.update(
                        TimerPhase.Rest(round, rounds, secondsLeft, restSec)
                    )
                    updateNotification("Rest — round $round/$rounds — ${secondsLeft}s")
                    playLastFiveBeep(secondsLeft)
                }
            }
        }

        TimerStateHolder.update(TimerPhase.Finished)
        updateNotification("Workout complete!")
        beep.playFinishMelody()
        // Let the melody finish playing before tearing down.
        delay(2000)
    }

    /**
     * Drives a phase using wall-clock time so each "second" tick fires exactly once
     * even if a coroutine resumption is slightly delayed.
     */
    private suspend fun runPhase(durationSec: Int, onTick: (secondsLeft: Int) -> Unit) {
        val startMs = System.currentTimeMillis()
        var lastShown = -1
        while (true) {
            val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).toInt()
            val remaining = durationSec - elapsedSec
            if (remaining != lastShown) {
                lastShown = remaining
                if (remaining > 0) onTick(remaining)
            }
            if (remaining <= 0) break
            delay(50)
        }
    }

    private fun playLastFiveBeep(secondsLeft: Int) {
        when (secondsLeft) {
            5, 4, 3, 2 -> beep.playShortBeep()
            1 -> beep.playLongBeep()
        }
    }

    private fun stopSession() {
        val hadJob = sessionJob != null
        sessionJob?.cancel()
        sessionJob = null
        if (!hadJob) {
            // Service was started just to stop — clean up immediately.
            TimerStateHolder.update(TimerPhase.Idle)
            wakeLock?.takeIf { it.isHeld }?.release()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        // Otherwise the cancelled job's finally block will release everything.
    }

    override fun onDestroy() {
        super.onDestroy()
        sessionJob?.cancel()
        scope.cancel()
        beep.release()
        wakeLock?.takeIf { it.isHeld }?.release()
    }

    // -- notification plumbing ------------------------------------------------

    private fun createNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Workout timer",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps the Tabata timer running while the screen is off."
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun startInForeground() {
        val notif = buildNotification("Get ready…")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TimerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Tabata")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
