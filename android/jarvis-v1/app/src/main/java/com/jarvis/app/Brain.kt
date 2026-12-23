package com.jarvis.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import javax.net.ssl.SSLException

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
        var connection: HttpURLConnection? = null
        return try {
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 45000
                doOutput = true
                doInput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val responseText = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val detail = try {
                    val root = JSONObject(responseText)
                    root.optJSONObject("error")?.optString("message").orEmpty()
                } catch (_: Exception) { "" }
                return when (code) {
                    400 -> "Gemini rejected the request (400). Check the API key and request. $detail"
                    401, 403 -> "Gemini denied access ($code). Check that your API key is valid and enabled. $detail"
                    404 -> "Gemini model or API endpoint was not found (404). $detail"
                    429 -> "Gemini usage limit reached (429). Check your AI Studio quota. $detail"
                    else -> "Gemini server error $code. $detail"
                }.take(350)
            }

            val reply = JSONObject(responseText)
            val candidates = reply.optJSONArray("candidates")
                ?: return "Gemini returned no answer. Check API key access and safety settings."
            if (candidates.length() == 0) return "Gemini returned no answer. Try asking another question."
            val answer = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
                ?: return "Gemini returned an empty answer."
            (0 until answer.length())
                .map { answer.getJSONObject(it) }
                .filter { !it.optBoolean("thought") }
                .joinToString("") { it.optString("text") }
                .ifBlank { "I have no answer for that." }
        } catch (_: UnknownHostException) {
            "Jarvis cannot find Google's server. Check your internet or DNS connection."
        } catch (_: SocketTimeoutException) {
            "Google's AI server took too long to respond. Please try again."
        } catch (_: SSLException) {
            "Jarvis could not make a secure connection to Google. Check your phone's date and time."
        } catch (e: IOException) {
            "Network error: ${e.message ?: "connection failed"}"
        } catch (e: Exception) {
            "Jarvis error: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            connection?.disconnect()
        }
    }
}
