package com.jarvis.app

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File

/** On-device text model. The user imports a compatible .litertlm file once. */
object LocalBrain {
    private const val MODEL_FILE = "jarvis-local-model.litertlm"
    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loading = false

    @Synchronized
    fun isInstalled(context: Context): Boolean =
        File(context.filesDir, MODEL_FILE).let { it.exists() && it.length() > 50_000_000L }

    @Synchronized
    fun install(context: Context, source: java.io.InputStream) {
        close()
        val target = File(context.filesDir, MODEL_FILE)
        val temp = File(context.filesDir, "$MODEL_FILE.part")
        source.use { input ->
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        require(temp.length() > 50_000_000L) { "Model file is too small or incomplete." }
        val magic = ByteArray(8)
        temp.inputStream().use { it.read(magic) }
        if (String(magic) != "LITERTLM") {
            temp.delete()
            error("That is not a .litertlm model. Pick the file ending in .litertlm, not a zip.")
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    @Synchronized
    fun initialize(context: Context): String {
        if (conversation != null) return "Offline AI is ready."
        if (loading) return "Offline AI is still loading."
        val file = File(context.filesDir, MODEL_FILE)
        if (!file.exists()) return "Offline model not installed. Import a .litertlm model first."
        loading = true
        try {
            val newEngine = Engine(EngineConfig(
                modelPath = file.absolutePath,
                backend = Backend.CPU(),
                cacheDir = context.cacheDir.absolutePath
            ))
            newEngine.initialize()
            val newConversation = newEngine.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(
                        "You are Jarvis, a concise and helpful Android voice assistant. " +
                        "Answer in short spoken sentences. Never claim to perform a phone action unless the app confirms it."
                    )
                )
            )
            engine = newEngine
            conversation = newConversation
            return "Offline AI is ready."
        } catch (e: Exception) {
            engine?.close()
            engine = null
            conversation = null
            return "Offline AI could not load this model: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            loading = false
        }
    }

    @Synchronized
    fun ask(question: String): String? {
        val active = conversation ?: return null
        return try {
            active.sendMessage(question).toString().ifBlank { "The offline model returned an empty answer." }
        } catch (e: Exception) {
            "Offline AI error: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    @Synchronized
    fun close() {
        try { conversation?.close() } catch (_: Exception) {}
        try { engine?.close() } catch (_: Exception) {}
        conversation = null
        engine = null
    }
}
