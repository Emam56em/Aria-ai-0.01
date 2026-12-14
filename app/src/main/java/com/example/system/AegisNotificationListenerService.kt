package com.example.system

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.RemoteInput
import com.example.data.AegisLocalRepository
import com.example.data.local.AegisDatabase
import com.example.model.CapturedNotificationItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class AegisNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        if (sbn.packageName == applicationContext.packageName) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: Bundle.EMPTY
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val appLabel = runCatching {
            val info = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(sbn.packageName.substringAfterLast('.'))

        val replyAction = findReplyAction(notification)
        val key = sbn.key ?: "${sbn.packageName}:${sbn.id}"
        if (replyAction != null) {
            replyRegistry[key] = replyAction
        } else {
            replyRegistry.remove(key)
        }

        val item = CapturedNotificationItem(
            id = key.take(160),
            packageName = sbn.packageName,
            appLabel = appLabel,
            title = title.ifEmpty { appLabel },
            text = text,
            canReply = replyAction != null,
            postedAtMillis = sbn.postTime,
        )

        serviceScope.launch {
            val repo = AegisLocalRepository(AegisDatabase.getInstance(applicationContext).dao())
            repo.recordCapturedNotification(item)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        replyRegistry.remove(key)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun findReplyAction(notification: Notification): ReplyTarget? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            val firstInput = remoteInputs.firstOrNull { it.allowFreeFormInput } ?: remoteInputs.firstOrNull()
            if (firstInput != null && action.actionIntent != null) {
                return ReplyTarget(action.actionIntent, firstInput)
            }
        }
        return null
    }

    private data class ReplyTarget(
        val pendingIntent: PendingIntent,
        val remoteInput: android.app.RemoteInput,
    )

    companion object {
        private val replyRegistry = ConcurrentHashMap<String, ReplyTarget>()

        fun isEnabled(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners",
            ).orEmpty()
            val expected = ComponentName(context, AegisNotificationListenerService::class.java)
            return enabledListeners.contains(expected.flattenToString()) ||
                enabledListeners.contains(expected.flattenToShortString())
        }

        fun sendApprovedReply(context: Context, notificationId: String, replyText: String): Result<Unit> {
            val target = replyRegistry[notificationId]
                ?: return Result.failure(IllegalStateException("Reply action no longer active for this notification."))
            val safeReply = replyText.trim()
            if (safeReply.isEmpty()) {
                return Result.failure(IllegalArgumentException("Reply text cannot be blank."))
            }
            return runCatching {
                val fillIn = Intent()
                val bundle = Bundle().apply {
                    putCharSequence(target.remoteInput.resultKey, safeReply)
                }
                android.app.RemoteInput.addResultsToIntent(arrayOf(target.remoteInput), fillIn, bundle)
                target.pendingIntent.send(context, 0, fillIn)
            }
        }
    }
}
