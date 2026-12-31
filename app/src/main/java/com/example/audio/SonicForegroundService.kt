package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.SonicApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground Audio Service keeping Sonic 31 Pro's system-wide DSP & 8D Audio Engine
 * alive reliably across background apps (Spotify, YouTube, Games).
 */
class SonicForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "sonic_engine_channel"
        const val REMINDER_CHANNEL_ID = "sonic_reminder_channel"
        const val NOTIFICATION_ID = 3101
        const val REMINDER_NOTIFICATION_ID = 3102

        const val ACTION_START = "com.aistudio.sonic31pro.START"
        const val ACTION_TOGGLE_MASTER = "com.aistudio.sonic31pro.SERVICE_TOGGLE_MASTER"
        const val ACTION_TOGGLE_8D = "com.aistudio.sonic31pro.SERVICE_TOGGLE_8D"
        const val ACTION_TOGGLE_BYPASS = "com.aistudio.sonic31pro.SERVICE_TOGGLE_BYPASS"

        fun start(context: Context) {
            val intent = Intent(context, SonicForegroundService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var stateObserverJob: Job? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val app = applicationContext as? SonicApplication ?: return
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> app.container.dspEngine.setScreenOn(false)
                Intent.ACTION_SCREEN_ON -> app.container.dspEngine.setScreenOn(true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter)

        val notification = buildNotification(
            masterOn = true,
            eightDOn = false,
            bypass = false,
            presetName = "Studio Reference"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val app = applicationContext as SonicApplication
        stateObserverJob = serviceScope.launch {
            app.container.effectState.collectLatest { state ->
                val nm = getSystemService(NotificationManager::class.java)
                nm.notify(
                    NOTIFICATION_ID,
                    buildNotification(
                        masterOn = state.masterEnabled,
                        eightDOn = state.eightDEnabled,
                        bypass = state.bypassOriginal,
                        presetName = state.activePresetName
                    )
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as SonicApplication
        when (intent?.action) {
            ACTION_TOGGLE_MASTER -> app.container.toggleMasterPower()
            ACTION_TOGGLE_8D -> app.container.toggleEightD()
            ACTION_TOGGLE_BYPASS -> app.container.toggleBypass()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        stateObserverJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val engineChannel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.service_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.service_notification_channel_desc)
                setShowBadge(false)
            }
            val reminderChannel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                getString(R.string.reminder_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.reminder_notification_channel_desc)
            }
            nm.createNotificationChannel(engineChannel)
            nm.createNotificationChannel(reminderChannel)
        }
    }

    private fun buildNotification(
        masterOn: Boolean,
        eightDOn: Boolean,
        bypass: Boolean,
        presetName: String
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleMasterIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SonicForegroundService::class.java).apply { action = ACTION_TOGGLE_MASTER },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggle8DIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, SonicForegroundService::class.java).apply { action = ACTION_TOGGLE_8D },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val status = buildString {
            append(if (!masterOn) "Bypassed (Off)" else if (bypass) "A/B Original" else presetName)
            if (eightDOn && masterOn) append(" • 8D Orbit")
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sonic_tile)
            .setContentTitle("Sonic 31 Pro Engine")
            .setContentText(status)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, if (masterOn) "Power Off" else "Power On", toggleMasterIntent)
            .addAction(0, if (eightDOn) "8D: ON" else "8D: OFF", toggle8DIntent)
            .build()
    }
}
