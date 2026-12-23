package com.jarvis.app

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import java.util.Locale

/** Phone actions handled on the device. Returns the reply, or null to ask the AI. */
object Commands {
    fun handle(context: Context, spoken: String): String? {
        val text = spoken.lowercase(Locale.US).replace("a.m.", "am").replace("p.m.", "pm").trim()
        return try {
            screenRead(text) ?: torch(context, text) ?: timer(context, text) ?: alarm(context, text)
                ?: dial(context, text) ?: openApp(context, text)
        } catch (e: Exception) {
            "Sorry, your phone would not let me do that."
        }
    }

    private fun screenRead(text: String): String? {
        val asksScreen = listOf("what is on my screen", "read my screen", "describe this screen",
            "what's on the screen", "whats on my screen").any { text.contains(it) }
        return if (asksScreen) JarvisAccessibilityService.readCurrentScreen() else null
    }

    private fun torch(context: Context, text: String): String? {
        if (!Regex("\\b(torch|flashlight)\\b").containsMatchIn(text)) return null
        val on = when {
            Regex("\\boff\\b").containsMatchIn(text) -> false
            Regex("\\bon\\b").containsMatchIn(text) -> true
            else -> return null
        }
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = manager.cameraIdList.firstOrNull {
            manager.getCameraCharacteristics(it)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "This phone has no torch."
        manager.setTorchMode(id, on)
        return if (on) "Torch on." else "Torch off."
    }

    private fun timer(context: Context, text: String): String? {
        val m = Regex("timer.*?(\\d+)\\s*(second|minute|hour)").find(text) ?: return null
        val amount = m.groupValues[1].toIntOrNull() ?: return null
        val unit = m.groupValues[2]
        val seconds = amount * when (unit) { "hour" -> 3600; "minute" -> 60; else -> 1 }
        context.startActivity(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        return "Timer set for $amount $unit${if (amount == 1) "" else "s"}."
    }

    private fun alarm(context: Context, text: String): String? {
        val m = Regex("alarm.*?\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(text) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].toIntOrNull() ?: 0
        val half = m.groupValues[3]
        if (half.isEmpty()) return "Please say the alarm time again with A M or P M."
        if (hour !in 1..12 || minute > 59) return "That is not a valid time."
        hour = hour % 12 + if (half == "pm") 12 else 0
        context.startActivity(
            Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        return "Alarm set for ${m.groupValues[1]}:${"%02d".format(minute)} $half."
    }

    private fun dial(context: Context, text: String): String? {
        val m = Regex("^(?:call|dial) (\\+?[\\d\\s-]{3,})$").find(text) ?: return null
        val number = m.groupValues[1].filter { it.isDigit() || it == '+' }
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        return "Number ready. Press the call button to confirm."
    }

    private fun openApp(context: Context, text: String): String? {
        val m = Regex("^(?:open|launch) (.+)$").find(text) ?: return null
        val wanted = m.groupValues[1].replace(" ", "")
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0).map {
            it.loadLabel(pm).toString() to it.activityInfo.packageName
        }
        fun key(s: String) = s.lowercase(Locale.US).replace(" ", "")
        val app = apps.firstOrNull { key(it.first) == wanted }
            ?: apps.firstOrNull { key(it.first).contains(wanted) }
            ?: return "I could not find that app."
        val intent = pm.getLaunchIntentForPackage(app.second) ?: return "I could not open that app."
        context.startActivity(intent)
        return "Opening ${app.first}."
    }
}
