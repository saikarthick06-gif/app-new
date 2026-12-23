package com.visionsynth.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var status: TextView
    private lateinit var transcript: TextView

    private val speechLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val words = result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                transcript.text = words ?: "No speech recognized."
            } else {
                transcript.text = "Speech input cancelled or unavailable."
            }
        }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (micGranted) startWakeService()
            else status.text = "Microphone permission is required."
        }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_WAKE_DETECTED, false)) {
            status.text = "Wake phrase detected. Tap Speak to Jarvis."
            intent.removeExtra(EXTRA_WAKE_DETECTED)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
        }

        val heading = TextView(this).apply {
            text = "HEY JARVIS"
            textSize = 28f
        }
        status = TextView(this).apply {
            text = "Your on-device wake-word assistant"
            textSize = 16f
            setPadding(0, 24, 0, 24)
        }
        transcript = TextView(this).apply {
            text = "Say “Hey Jarvis” after starting the listener."
            textSize = 16f
            setPadding(0, 16, 0, 24)
        }

        val start = Button(this).apply {
            text = "Start listening"
            setOnClickListener { requestPermissionsAndStart() }
        }
        val stop = Button(this).apply {
            text = "Stop listening"
            setOnClickListener {
                stopService(Intent(this@MainActivity, WakeWordService::class.java))
                status.text = "Listener stopped."
            }
        }
        val speak = Button(this).apply {
            text = "Speak to Jarvis"
            setOnClickListener { launchSpeechRecognition() }
        }

        layout.addView(heading)
        layout.addView(status)
        layout.addView(start)
        layout.addView(stop)
        layout.addView(speak)
        layout.addView(transcript)
        setContentView(layout)

        if (intent.getBooleanExtra(EXTRA_WAKE_DETECTED, false)) {
            status.text = "Wake phrase detected. Tap Speak to Jarvis."
            intent.removeExtra(EXTRA_WAKE_DETECTED)
        }
    }

    private fun requestPermissionsAndStart() {
        val requested = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requested.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startWakeService()
        } else {
            permissionLauncher.launch(requested.toTypedArray())
        }
    }

    private fun startWakeService() {
        val serviceIntent = Intent(this, WakeWordService::class.java)
        ContextCompat.startForegroundService(this, serviceIntent)
        status.text = "Listening for “Hey Jarvis”. Keep the notification visible."
    }

    private fun launchSpeechRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "What can I help you with?")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            transcript.text = "No speech recognition service is available on this device."
        }
    }

    companion object {
        const val EXTRA_WAKE_DETECTED = "com.visionsynth.jarvis.WAKE_DETECTED"
    }
}
