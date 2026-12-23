package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.InputType
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var wakeWord: WakeWord
    private lateinit var tts: TextToSpeech
    private lateinit var memory: LocalMemory
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var session = 0

    private val prefs by lazy { getSharedPreferences("jarvis", MODE_PRIVATE) }
    private val modelRequestCode = 7104

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        memory = LocalMemory(this)

        status = TextView(this).apply { textSize = 18f; text = "JARVIS Hybrid AI\nPreparing voice system..." }
        val geminiKey = EditText(this).apply {
            hint = "Gemini API key (free tier)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val groqKey = EditText(this).apply {
            hint = "Groq backup API key (free tier)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val save = Button(this).apply {
            text = "Save cloud keys"
            setOnClickListener {
                val gemini = geminiKey.text.toString().trim()
                val groq = groqKey.text.toString().trim()
                if (gemini.isNotEmpty()) prefs.edit().putString("key", gemini).apply()
                if (groq.isNotEmpty()) prefs.edit().putString("groq_key", groq).apply()
                geminiKey.setText("")
                groqKey.setText("")
                status.text = "Cloud keys saved. Keys stay on this phone."
            }
        }
        val getModel = Button(this).apply {
            text = "Get free offline model (about 586 MB)"
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://huggingface.co/litert-community/Qwen3-0.6B"
                )))
            }
        }
        val importModel = Button(this).apply {
            text = "Import downloaded .litertlm model"
            setOnClickListener {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(pick, modelRequestCode)
            }
        }
        val loadModel = Button(this).apply {
            text = "Load offline AI"
            setOnClickListener { loadOfflineModel() }
        }
        val enablePhoneControl = Button(this).apply {
            text = "Enable phone screen access"
            setOnClickListener {
                startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        val readScreen = Button(this).apply {
            text = "Read current screen"
            setOnClickListener {
                status.text = JarvisAccessibilityService.readCurrentScreen()
            }
        }
        val clearMemory = Button(this).apply {
            text = "Clear Jarvis memory"
            setOnClickListener {
                memory.clear()
                status.text = "Local conversation memory cleared."
            }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 64, 40, 40)
            addView(status)
            addView(geminiKey)
            addView(groqKey)
            addView(save)
            addView(getModel)
            addView(importModel)
            addView(loadModel)
            addView(enablePhoneControl)
            addView(readScreen)
            addView(clearMemory)
        })

        wakeWord = WakeWord(this)
        tts = TextToSpeech(this) {}
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { runOnUiThread { resumeAfter(id) } }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { runOnUiThread { resumeAfter(id) } }
        })

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
        if (LocalBrain.isInstalled(this)) loadOfflineModel()
    }

    private fun loadOfflineModel() {
        status.text = "Loading offline AI model. This can take a few seconds..."
        thread {
            val result = LocalBrain.initialize(this)
            runOnUiThread { status.text = result }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != modelRequestCode || resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        status.text = "Importing offline model. Keep Jarvis open..."
        thread {
            val result = try {
                contentResolver.openInputStream(uri)?.use { LocalBrain.install(this, it) }
                    ?: error("Could not read the selected model file.")
                LocalBrain.initialize(this)
            } catch (e: Exception) {
                "Model import failed: ${e.message ?: e.javaClass.simpleName}"
            }
            runOnUiThread { status.text = result }
        }
    }

    override fun onResume() {
        super.onResume()
        active = true
        listenForWakeWord()
    }

    override fun onPause() {
        active = false
        session++
        wakeWord.stop()
        recognizer?.destroy()
        recognizer = null
        tts.stop()
        super.onPause()
    }

    override fun onDestroy() {
        tts.shutdown()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        listenForWakeWord()
    }

    private fun resumeAfter(id: String?) {
        if (id == session.toString()) listenForWakeWord()
    }

    private fun listenForWakeWord() {
        if (!active) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            status.text = "Allow microphone permission to use Hey Jarvis."
            return
        }
        val current = session
        status.text = "Hybrid AI ready. Say: Hey Jarvis"
        wakeWord.start(
            onDetected = { runOnUiThread { if (current == session) listenForCommand() } },
            onError = { message -> runOnUiThread { status.text = message } })
    }

    private fun listenForCommand() {
        wakeWord.stop()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "No speech recognition service. Install or enable the Google app."
            return
        }
        val current = session
        status.text = "Listening..."
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    if (current != session) return
                    val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (heard == null) listenForWakeWord() else answer(heard)
                }
                override fun onError(error: Int) { if (current == session) listenForWakeWord() }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"))
        }
    }

    private fun answer(heard: String) {
        status.text = "You: $heard"
        val local = Commands.handle(this, heard)
        if (local != null) {
            memory.remember(heard, local)
            say(heard, local)
            return
        }
        val current = session
        val gemini = prefs.getString("key", "") ?: ""
        val groq = prefs.getString("groq_key", "") ?: ""
        val context = memory.recentContext()
        val prompt = if (context.isBlank()) heard else
            "Recent conversation for context:\n$context\n\nCurrent request: $heard"
        thread {
            runOnUiThread { if (current == session) status.text = "You: $heard\n\nJarvis: Choosing local or cloud AI..." }
            // Cloud first; the on-device model only answers when the cloud cannot.
            var reply = Brain.ask(gemini, groq, prompt) { stage ->
                runOnUiThread { if (current == session) status.text = "You: $heard\n\nJarvis: $stage" }
            }
            if (reply.startsWith("Gemini ") || reply.startsWith("Groq ") ||
                reply.startsWith("gemini ") || reply.startsWith("No AI provider") ||
                reply.startsWith("Please add")) {
                val offline = LocalBrain.ask(prompt)
                if (!offline.isNullOrBlank() && !offline.startsWith("Offline AI error:")) reply = offline
            }
            memory.remember(heard, reply)
            runOnUiThread { if (current == session) say(heard, reply) }
        }
    }

    private fun say(heard: String, reply: String) {
        status.text = "You: $heard\n\nJarvis: $reply"
        val result = tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, session.toString())
        if (result != TextToSpeech.SUCCESS) listenForWakeWord()
    }
}
