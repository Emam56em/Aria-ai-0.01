package com.example.system

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AegisAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // On-demand screen inspection only; no background keylogging or scraping.
    }

    override fun onInterrupt() {
        // No persistent background state to tear down.
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    fun readVisibleScreenText(
        maxNodes: Int = 120,
        maxChars: Int = 3500,
    ): String {
        val root = rootInActiveWindow ?: return ""
        val lines = LinkedHashSet<String>()
        var totalChars = 0
        var visited = 0

        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || visited >= maxNodes || totalChars >= maxChars) return
            visited++
            if (node.isPassword) return

            val primary = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val candidate = when {
                primary.isNotEmpty() -> primary
                desc.isNotEmpty() -> desc
                else -> ""
            }
            if (candidate.length >= 2 && lines.add(candidate)) {
                totalChars += candidate.length + 1
            }

            val childCount = node.childCount
            for (i in 0 until childCount) {
                if (visited >= maxNodes || totalChars >= maxChars) break
                val child = node.getChild(i) ?: continue
                walk(child)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    @Suppress("DEPRECATION")
                    child.recycle()
                }
            }
        }

        val pkg = root.packageName?.toString()?.takeIf { it.isNotBlank() }
        walk(root)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION")
            root.recycle()
        }
        val header = if (pkg != null) "Active package: $pkg\n" else ""
        return (header + lines.joinToString("\n")).take(maxChars)
    }

    companion object {
        @Volatile
        private var activeInstance: AegisAccessibilityService? = null

        fun isConnected(): Boolean = activeInstance != null

        fun isEnabledInSettings(context: Context): Boolean {
            if (activeInstance != null) return true
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            val component = ComponentName(context, AegisAccessibilityService::class.java)
            return enabled.contains(component.flattenToString()) ||
                enabled.contains(component.flattenToShortString())
        }

        fun captureActiveScreenSummary(): String? =
            activeInstance?.readVisibleScreenText()?.takeIf { it.isNotBlank() }
    }
}
