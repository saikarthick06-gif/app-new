package com.jarvis.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** The AI brain: Google's Gemini API. Call ask() off the main thread. */
object Brain {
    private const val MODEL = "gemini-3.8-flash"

    private fun parts(text: String) = JSONArray().put(JSONObject().put("text", text))

    fun ask(apiKey: String, question: String): String {
        if (apiKey.isBlank()) return "Please add your Gemini A P I key first."
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", parts(
                "You are Jarvis, a voice assistant. Answer in one to three short " +
                    "spoken sentences, with no markdown. You cannot control the phone, " +
                    "so never claim that you did.")))
            .put("contents", JSONArray().put(
                JSONObject().put("role", "user").put("parts", parts(question))))
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent")
        val connection = url.openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 45000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = connection.responseCode
            if (code != 200) return "The AI service returned error $code."
            val reply = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val answer = reply.getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
            (0 until answer.length())
                .map { answer.getJSONObject(it) }
                .filter { !it.optBoolean("thought") }
                .joinToString("") { it.optString("text") }
                .ifBlank { "I have no answer for that." }
        } catch (e: Exception) {
            "I could not reach the AI. Check your internet connection."
        } finally {
            connection.disconnect()
        }
    }
}
