package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small private conversation memory stored only in this app's SharedPreferences. */
class LocalMemory(context: Context) {
    private val prefs = context.getSharedPreferences("jarvis_memory", Context.MODE_PRIVATE)

    @Synchronized
    fun remember(user: String, assistant: String) {
        val turns = try { JSONArray(prefs.getString("turns", "[]")) } catch (_: Exception) { JSONArray() }
        turns.put(JSONObject().put("user", user.take(1000)).put("assistant", assistant.take(1500)))
        val trimmed = JSONArray()
        val start = (turns.length() - 8).coerceAtLeast(0)
        for (i in start until turns.length()) trimmed.put(turns.getJSONObject(i))
        prefs.edit().putString("turns", trimmed.toString()).apply()
    }

    @Synchronized
    fun recentContext(): String {
        val turns = try { JSONArray(prefs.getString("turns", "[]")) } catch (_: Exception) { JSONArray() }
        if (turns.length() == 0) return ""
        val lines = mutableListOf<String>()
        for (i in 0 until turns.length()) {
            val item = turns.optJSONObject(i) ?: continue
            lines.add("User: ${item.optString("user")}\nJarvis: ${item.optString("assistant")}")
        }
        return lines.joinToString("\n").takeLast(6000)
    }

    fun clear() { prefs.edit().remove("turns").apply() }
}
