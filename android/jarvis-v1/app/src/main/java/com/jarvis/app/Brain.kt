package com.jarvis.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import javax.net.ssl.SSLException

/** Multi-provider AI brain with bounded retries and a Groq fallback. */
object Brain {
    // Tried in order: if one Gemini model is busy or out of quota, the next one answers.
    private val GEMINI_MODELS = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite")
    private const val GROQ_MODEL = "openai/gpt-oss-20b"

    private fun parts(text: String) = JSONArray().put(JSONObject().put("text", text))

    fun ask(geminiKey: String, groqKey: String, question: String, onStatus: ((String) -> Unit)? = null): String {
        if (geminiKey.isBlank() && groqKey.isBlank()) {
            return "Please add a Gemini key or a Groq backup key in Jarvis settings."
        }

        val prompt = "You are Jarvis, a voice assistant. Answer in one to three short spoken sentences, with no markdown. You cannot control the phone, so never claim that you did.\n\nUser: $question"

        var geminiFailure = ""
        if (geminiKey.isNotBlank()) {
            val body = JSONObject()
                .put("systemInstruction", JSONObject().put("parts", parts(
                    "You are Jarvis, a voice assistant. Answer in one to three short spoken sentences, with no markdown. You cannot control the phone, so never claim that you did.")))
                .put("contents", JSONArray().put(
                    JSONObject().put("role", "user").put("parts", parts(question))))
            for (model in GEMINI_MODELS) {
                onStatus?.invoke("Trying Gemini: $model...")
                val result = request(
                    "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent",
                    geminiKey, body, "gemini"
                )
                if (result.first != null) return result.first!!
                geminiFailure = result.second
                // A bad key or no internet would fail the same way on every model.
                if (geminiFailure.contains("(401)") || geminiFailure.contains("(403)") ||
                    geminiFailure.contains("cannot find its server")) break
            }
            // Try the independent Groq provider even when Gemini rejects the key or request.
        }

        if (groqKey.isNotBlank()) {
            onStatus?.invoke("Gemini unavailable. Trying Groq backup...")
            val body = JSONObject()
                .put("model", GROQ_MODEL)
                .put("messages", JSONArray().put(
                    JSONObject().put("role", "system").put("content",
                        "You are Jarvis, a voice assistant. Answer in one to three short spoken sentences, no markdown."))
                    .put(JSONObject().put("role", "user").put("content", question)))
                .put("temperature", 0.4)
                .put("max_tokens", 180)
            val result = request(
                "https://api.groq.com/openai/v1/chat/completions",
                groqKey, body, "groq"
            )
            if (result.first != null) return result.first!!
            return "Gemini is temporarily busy and the Groq backup also failed: ${result.second}"
        }

        return if (geminiFailure.isNotBlank())
            "Gemini is temporarily busy. Add a free Groq backup key to keep Jarvis answering when Google is overloaded. Details: $geminiFailure"
        else "No AI provider is configured. Add a Gemini or Groq API key."
    }

    private fun isTemporary(message: String): Boolean =
        message.contains("(429)") || message.contains("(500)") ||
        message.contains("(502)") || message.contains("(503)") ||
        message.contains("(504)") || message.contains("timed out") ||
        message.contains("Network error")

    private fun request(endpoint: String, apiKey: String, body: JSONObject, provider: String): Pair<String?, String> {
        var lastError = "Unknown $provider error"
        for (attempt in 0..1) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12000
                    readTimeout = 15000
                    doOutput = true
                    doInput = true
                    useCaches = false
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    if (provider == "gemini") setRequestProperty("x-goog-api-key", apiKey)
                    else setRequestProperty("Authorization", "Bearer $apiKey")
                }
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val responseText = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (code in 200..299) {
                    val root = JSONObject(responseText)
                    val answer = if (provider == "gemini") {
                        val candidates = root.optJSONArray("candidates")
                        val content = candidates?.optJSONObject(0)?.optJSONObject("content")
                        val responseParts = content?.optJSONArray("parts")
                        (0 until (responseParts?.length() ?: 0))
                            .mapNotNull { responseParts?.optJSONObject(it)?.optString("text") }
                            .joinToString("")
                    } else {
                        root.optJSONArray("choices")?.optJSONObject(0)
                            ?.optJSONObject("message")?.optString("content").orEmpty()
                    }
                    return Pair(answer.ifBlank { "The AI returned an empty answer." }, "")
                }

                val detail = try {
                    JSONObject(responseText).optJSONObject("error")?.optString("message").orEmpty()
                } catch (_: Exception) { "" }
                lastError = when (code) {
                    400 -> "$provider request rejected (400). $detail"
                    401, 403 -> "$provider access denied ($code). Check that API key. $detail"
                    404 -> "$provider model or endpoint not found (404). $detail"
                    429 -> "$provider rate limit reached (429). $detail"
                    else -> "$provider server error ($code). $detail"
                }.take(300)

                if (code !in listOf(408, 429, 500, 502, 503, 504) || attempt == 1) break
            } catch (e: UnknownHostException) {
                lastError = "$provider cannot find its server. Check internet or DNS."
                break
            } catch (_: SocketTimeoutException) {
                lastError = "$provider request timed out."
                if (attempt == 1) break
            } catch (_: SSLException) {
                lastError = "$provider secure connection failed. Check phone date and time."
                break
            } catch (e: IOException) {
                lastError = "$provider network error: ${e.message ?: "connection failed"}"
                if (attempt == 1) break
            } catch (e: Exception) {
                lastError = "$provider error: ${e.message ?: e.javaClass.simpleName}"
                break
            } finally {
                connection?.disconnect()
            }
            // Exponential backoff with a short cap for a voice-assistant interaction.
            try { Thread.sleep(1000L shl attempt) } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return Pair(null, "Request was interrupted.")
            }
        }
        return Pair(null, lastError)
    }
}
