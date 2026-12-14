package com.example.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.VoiceServiceMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AriaVoiceForegroundService : Service() {

    companion object {
        private const val CHANNEL_ID = "aria_voice_listening"
        private const val NOTIFICATION_ID = 4108

        const val ACTION_START = "com.example.aria.VOICE_START"
        const val ACTION_PAUSE = "com.example.aria.VOICE_PAUSE"
        const val ACTION_RESUME = "com.example.aria.VOICE_RESUME"
        const val ACTION_STOP = "com.example.aria.VOICE_STOP"

        private const val EXTRA_STATUS_TEXT = "extra_status_text"
        private const val EXTRA_IS_BN = "extra_is_bn"

        private val _mode = MutableStateFlow(VoiceServiceMode.STOPPED)
        val mode: StateFlow<VoiceServiceMode> = _mode.asStateFlow()

        fun start(context: Context, isBn: Boolean, statusText: String? = null): Boolean {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) return false
            val intent = Intent(context, AriaVoiceForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_IS_BN, isBn)
                statusText?.let { putExtra(EXTRA_STATUS_TEXT, it) }
            }
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)
        }

        fun pause(context: Context, isBn: Boolean) {
            if (_mode.value == VoiceServiceMode.STOPPED) return
            val intent = Intent(context, AriaVoiceForegroundService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_IS_BN, isBn)
            }
            runCatching { context.startService(intent) }
        }

        fun resume(context: Context, isBn: Boolean) {
            if (_mode.value == VoiceServiceMode.STOPPED) {
                start(context, isBn)
                return
            }
            val intent = Intent(context, AriaVoiceForegroundService::class.java).apply {
                action = ACTION_RESUME
                putExtra(EXTRA_IS_BN, isBn)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            _mode.value = VoiceServiceMode.STOPPED
            runCatching {
                context.stopService(Intent(context, AriaVoiceForegroundService::class.java))
            }
        }
    }

    private var isBengali: Boolean = true
    private var statusOverride: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            if (intent.hasExtra(EXTRA_IS_BN)) {
                isBengali = intent.getBooleanExtra(EXTRA_IS_BN, isBengali)
            }
            if (intent.hasExtra(EXTRA_STATUS_TEXT)) {
                statusOverride = intent.getStringExtra(EXTRA_STATUS_TEXT)
            }
        }

        when (intent?.action) {
            ACTION_STOP -> {
                _mode.value = VoiceServiceMode.STOPPED
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                _mode.value = VoiceServiceMode.PAUSED
                ensureChannel()
                updateNotification()
            }
            ACTION_RESUME, ACTION_START, null -> {
                val hasMic = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasMic) {
                    _mode.value = VoiceServiceMode.STOPPED
                    stopSelf()
                    return START_NOT_STICKY
                }
                _mode.value = VoiceServiceMode.LISTENING
                ensureChannel()
                val notification = buildNotification()
                val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    0
                }
                val started = runCatching {
                    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
                    true
                }.getOrDefault(false)
                if (!started) {
                    _mode.value = VoiceServiceMode.STOPPED
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        _mode.value = VoiceServiceMode.STOPPED
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Aegis Live Voice",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Active while Aegis AI user-initiated voice conversation is running."
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun updateNotification() {
        ensureChannel()
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(NOTIFICATION_ID, buildNotification()) }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val currentMode = _mode.value
        val title = if (isBengali) "Aegis AI লাইভ ভয়েস" else "Aegis AI Live Voice"
        val body = statusOverride?.takeIf { it.isNotBlank() } ?: when (currentMode) {
            VoiceServiceMode.LISTENING -> if (isBengali) {
                "সক্রিয়ভাবে শুনছি — সাময়িক বিরতি বা বন্ধ করতে নিচে ট্যাপ করুন।"
            } else {
                "Listening actively — tap below to pause or stop."
            }
            VoiceServiceMode.PAUSED -> if (isBengali) {
                "ভয়েস লিসেনিং বিরতিতে আছে।"
            } else {
                "Voice listening is paused."
            }
            VoiceServiceMode.STOPPED -> if (isBengali) "বন্ধ আছে।" else "Stopped."
        }

        val toggleAction = if (currentMode == VoiceServiceMode.PAUSED) ACTION_RESUME else ACTION_PAUSE
        val toggleLabel = if (currentMode == VoiceServiceMode.PAUSED) {
            if (isBengali) "চালু করুন" else "Resume"
        } else {
            if (isBengali) "বিরতি" else "Pause"
        }
        val toggleReqCode = if (currentMode == VoiceServiceMode.PAUSED) 103 else 101
        val togglePending = serviceActionPendingIntent(toggleAction, toggleReqCode)
        val stopPending = serviceActionPendingIntent(ACTION_STOP, 102)
        val stopLabel = if (isBengali) "বন্ধ করুন" else "Stop"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_aria_mic)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, toggleLabel, togglePending)
            .addAction(0, stopLabel, stopPending)
            .build()
    }

    private fun serviceActionPendingIntent(actionName: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, AriaVoiceForegroundService::class.java).apply {
            action = actionName
            putExtra(EXTRA_IS_BN, isBengali)
        }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
