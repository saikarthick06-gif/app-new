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
    private var session = 0 // ignores results that arrive after the app was paused

    private val prefs by lazy { getSharedPreferences("jarvis", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        status = TextView(this).apply { textSize = 22f }
        val key = EditText(this).apply {
            hint = "Paste Gemini API key"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val save = Button(this).apply {
            text = "Save key"
            setOnClickListener {
                val value = key.text.toString().trim()
                if (value.isNotEmpty()) {
                    prefs.edit().putString("key", value).apply()
                    key.setText("")
                    status.text = "Key saved. Say: Hey Jarvis"
                }
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 120, 48, 48)
            addView(status)
            addView(key)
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
        wakeWord.stop() // free the microphone for speech recognition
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
                    val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (heard == null) listenForWakeWord() else answer(heard)
                }
                override fun onError(error: Int) {
                    if (current == session) listenForWakeWord()
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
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
        val apiKey = prefs.getString("key", "") ?: ""
        thread {
            val reply = Brain.ask(apiKey, heard)
            runOnUiThread { if (current == session) say(heard, reply) }
        }
    }

    private fun say(heard: String, reply: String) {
        status.text = "You: $heard\n\nJarvis: $reply"
        // If a command opened another app, this screen pauses and resumes listening on return.
        val result = tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, session.toString())
        if (result != TextToSpeech.SUCCESS) listenForWakeWord()
    }
}
