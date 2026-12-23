package com.jarvis.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.ArrayDeque

/**
 * Native accessibility bridge. Phase 1 is read-only screen inspection.
 * No taps, text entry, gestures, or message sending are exposed in this phase.
 */
class JarvisAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally do not retain screen contents or monitor user activity.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (active === this) active = null
        super.onDestroy()
    }

    fun readVisibleScreen(): String {
        val root = rootInActiveWindow ?: return "I cannot read this screen. Open an app and try again."
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val lines = ArrayList<String>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES && lines.size < MAX_LINES) {
            val node = queue.removeFirst()
            visited++
            if (!node.isPassword) {
                val text = node.text?.toString()?.trim().orEmpty()
                val description = node.contentDescription?.toString()?.trim().orEmpty()
                val value = when {
                    text.isNotBlank() -> text
                    description.isNotBlank() -> description
                    else -> ""
                }
                if (value.isNotBlank() && value !in lines) lines.add(value.take(180))
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let(queue::addLast)
            }
        }
        return if (lines.isEmpty()) {
            "The current app does not expose readable screen text."
        } else {
            lines.joinToString("\n").take(MAX_CHARS)
        }
    }

    companion object {
        private const val MAX_NODES = 180
        private const val MAX_LINES = 35
        private const val MAX_CHARS = 2200

        @Volatile
        private var active: JarvisAccessibilityService? = null

        fun isEnabledAndConnected(): Boolean = active != null

        fun readCurrentScreen(): String =
            active?.readVisibleScreen()
                ?: "Phone screen access is not enabled. Tap Enable phone control in JARVIS settings."
    }
}