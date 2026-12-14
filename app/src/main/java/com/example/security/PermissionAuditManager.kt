package com.example.security

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.model.PendingAgentApproval
import com.example.model.PermissionHealthSnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class PermissionAuditManager(
    context: Context,
    private val auditLogger: suspend (eventType: String, target: String, decision: String, detail: String) -> Unit = { _, _, _, _ -> },
) {
    private val appContext = context.applicationContext
    private val approvalMutex = Mutex()
    @Volatile
    private var activeDeferred: CompletableDeferred<Boolean>? = null

    private val _pendingApproval = MutableStateFlow<PendingAgentApproval?>(null)
    val pendingApproval: StateFlow<PendingAgentApproval?> = _pendingApproval.asStateFlow()

    private val _permissionHealth = MutableStateFlow(readSnapshot())
    val permissionHealth: StateFlow<PermissionHealthSnapshot> = _permissionHealth.asStateFlow()

    fun refreshSnapshot(): PermissionHealthSnapshot {
        val snap = readSnapshot()
        _permissionHealth.value = snap
        return snap
    }

    fun readSnapshot(): PermissionHealthSnapshot {
        val mic = ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val camera = ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val location = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val listenerEnabled = isComponentEnabledInSecureSetting(
            settingKey = "enabled_notification_listeners",
            className = "com.example.system.AegisNotificationListenerService",
        )
        val accessibilityEnabled = isAccessibilityServiceEnabled(
            className = "com.example.system.AegisAccessibilityService",
        )
        return PermissionHealthSnapshot(
            micGranted = mic,
            cameraGranted = camera,
            locationGranted = location,
            notificationsGranted = notif,
            notificationListenerEnabled = listenerEnabled,
            accessibilityEnabled = accessibilityEnabled,
        )
    }

    suspend fun requestApproval(
        toolName: String,
        title: String,
        summary: String,
        riskLevel: String = "SENSITIVE",
    ): Boolean = approvalMutex.withLock {
        val deferred = CompletableDeferred<Boolean>()
        val request = PendingAgentApproval(
            id = UUID.randomUUID().toString(),
            toolName = toolName,
            title = title,
            summary = summary,
            riskLevel = riskLevel,
        )
        activeDeferred = deferred
        _pendingApproval.value = request
        val approved = try {
            deferred.await()
        } finally {
            activeDeferred = null
            _pendingApproval.value = null
        }
        logAudit(
            eventType = "APPROVAL_GATE",
            target = toolName,
            decision = if (approved) "APPROVED" else "DENIED",
            detail = "$title: $summary",
        )
        approved
    }

    fun resolveApproval(approved: Boolean) {
        activeDeferred?.complete(approved)
    }

    suspend fun logAudit(
        eventType: String,
        target: String,
        decision: String,
        detail: String,
    ) {
        runCatching { auditLogger(eventType, target, decision, detail) }
    }

    private fun isComponentEnabledInSecureSetting(settingKey: String, className: String): Boolean {
        val flat = runCatching {
            Settings.Secure.getString(appContext.contentResolver, settingKey)
        }.getOrNull().orEmpty()
        if (flat.isBlank()) return false
        val expected = ComponentName(appContext.packageName, className).flattenToString()
        val expectedShort = ComponentName(appContext.packageName, className).flattenToShortString()
        return flat.split(':').any { token ->
            token.equals(expected, ignoreCase = true) ||
                token.equals(expectedShort, ignoreCase = true) ||
                token.endsWith(className, ignoreCase = true)
        }
    }

    private fun isAccessibilityServiceEnabled(className: String): Boolean {
        val enabledFlag = runCatching {
            Settings.Secure.getInt(appContext.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
        }.getOrDefault(0)
        if (enabledFlag != 1) return false
        return isComponentEnabledInSecureSetting(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, className)
    }
}
