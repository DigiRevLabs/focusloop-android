package com.digirevlabs.focusloop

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
import androidx.core.app.NotificationCompat

class TimerForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "focusloop_timer_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_UPDATE = "com.digirevlabs.focusloop.ACTION_UPDATE"
        const val ACTION_STOP = "com.digirevlabs.focusloop.ACTION_STOP"
        const val ACTION_TOGGLE_PAUSE = "com.digirevlabs.focusloop.ACTION_TOGGLE_PAUSE"
        const val ACTION_RESET = "com.digirevlabs.focusloop.ACTION_RESET"

        const val EXTRA_PHASE = "extra_phase"
        const val EXTRA_TIME = "extra_time"
        const val EXTRA_PROGRESS = "extra_progress"
        const val EXTRA_RUNNING = "extra_running"

        var onTogglePauseRequested: (() -> Unit)? = null
        var onResetRequested: (() -> Unit)? = null

        fun update(
            context: Context,
            phaseLabel: String,
            formattedTime: String,
            progressPercent: Int,
            isRunning: Boolean
        ) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_PHASE, phaseLabel)
                putExtra(EXTRA_TIME, formattedTime)
                putExtra(EXTRA_PROGRESS, progressPercent)
                putExtra(EXTRA_RUNNING, isRunning)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                onTogglePauseRequested?.invoke()
                return START_NOT_STICKY
            }
            ACTION_RESET -> {
                onResetRequested?.invoke()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                val phase = intent.getStringExtra(EXTRA_PHASE) ?: "Focus"
                val time = intent.getStringExtra(EXTRA_TIME) ?: "25:00"
                val progress = intent.getIntExtra(EXTRA_PROGRESS, 0).coerceIn(0, 100)
                val running = intent.getBooleanExtra(EXTRA_RUNNING, true)
                val notification = buildNotification(phase, time, progress, running)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "FocusLoop Active Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows the live FocusLoop countdown in your status bar"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        phaseLabel: String,
        formattedTime: String,
        progressPercent: Int,
        isRunning: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, TimerForegroundService::class.java).apply {
            action = ACTION_TOGGLE_PAUSE
        }
        val togglePending = PendingIntent.getService(
            this,
            1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resetIntent = Intent(this, TimerForegroundService::class.java).apply {
            action = ACTION_RESET
        }
        val resetPending = PendingIntent.getService(
            this,
            2,
            resetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (isRunning) "$phaseLabel • $formattedTime" else "$phaseLabel Paused • $formattedTime"
        val toggleTitle = if (isRunning) "Pause" else "Resume"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_focusloop)
            .setContentTitle(statusText)
            .setContentText("FocusLoop by DigiRevLabs")
            .setContentIntent(openPending)
            .setOngoing(isRunning)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setProgress(100, progressPercent, false)
            .addAction(0, toggleTitle, togglePending)
            .addAction(0, "Reset", resetPending)
            .build()
    }
}
