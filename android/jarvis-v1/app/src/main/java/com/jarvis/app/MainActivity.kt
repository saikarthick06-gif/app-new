package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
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
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var session = 0

    private val prefs by lazy { getSharedPreferences("jarvis", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        status = TextView(this).apply { textSize = 22f }
        val geminiKey = EditText(this).apply {
            hint = "Gemini API key (primary)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val groqKey = EditText(this).apply {
            hint = "Groq API key (free backup, optional)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val save = Button(this).apply {
            text = "Save keys"
            setOnClickListener {
                val gemini = geminiKey.text.toString().trim()
                val groq = groqKey.text.toString().trim()
                if (gemini.isNotEmpty()) prefs.edit().putString("key", gemini).apply()
                if (groq.isNotEmpty()) prefs.edit().putString("groq_key", groq).apply()
                geminiKey.setText("")
                groqKey.setText("")
                status.text = "Keys saved. Say: Hey Jarvis"
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 120, 48, 48)
            addView(status)
            addView(geminiKey)
            addView(groqKey)
            addView(save)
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
            status.text = "Allow the microphone in Settings to use Jarvis."
            return
        }
        val current = session
        status.text = "Say: Hey Jarvis"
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
            say(heard, local)
            return
        }
        val current = session
        val gemini = prefs.getString("key", "") ?: ""
        val groq = prefs.getString("groq_key", "") ?: ""
        thread {
            runOnUiThread { if (current == session) status.text = "You: $heard\n\nJarvis: Thinking (Gemini + backup)..."}
            val reply = Brain.ask(gemini, groq, heard)
            runOnUiThread { if (current == session) say(heard, reply) }
        }
    }

    private fun say(heard: String, reply: String) {
        status.text = "You: $heard\n\nJarvis: $reply"
        val result = tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, session.toString())
        if (result != TextToSpeech.SUCCESS) listenForWakeWord()
    }
}
