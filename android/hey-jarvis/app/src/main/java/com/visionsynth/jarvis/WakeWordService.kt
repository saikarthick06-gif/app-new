package com.visionsynth.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.openwakeword.OpenWakeWord

class WakeWordService : Service() {
    private var detector: OpenWakeWord? = null
    private var alreadyNotified = false
    private val handler = Handler(Looper.getMainLooper())

    private val noDetectionCheck = Runnable {
        if (!alreadyNotified && detector != null) {
            updateNotification("Still waiting for “Hey Jarvis”. No detection yet.")
            Log.w(TAG, "Detector was launched but no wake phrase has been detected after 15 seconds.")
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Starting wake-word detector…", false))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (detector == null) {
            try {
                updateNotification("Loading on-device Hey Jarvis model…")
                detector = OpenWakeWord.Builder(this)
                    .setModel(OpenWakeWord.BuiltInModel.HEY_JARVIS)
                    .setThreshold(0.35f)
                    .build()

                detector?.start { score ->
                    Log.i(TAG, "Wake phrase detected, score=$score")
                    if (!alreadyNotified) {
                        alreadyNotified = true
                        handler.removeCallbacks(noDetectionCheck)
                        updateNotification("Hey Jarvis detected. Tap to open the app.")
                    }
                }

                Log.i(TAG, "OpenWakeWord.start() was called; its audio/model work runs on an internal thread.")
                updateNotification("Detector launched. Say “Hey Jarvis” clearly.")
                handler.removeCallbacks(noDetectionCheck)
                handler.postDelayed(noDetectionCheck, 15_000L)
            } catch (error: Exception) {
                Log.e(TAG, "Could not create or start wake-word detector", error)
                updateNotification("Startup error: ${error.javaClass.simpleName}")
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(noDetectionCheck)
        try {
            detector?.stop()
            detector?.release()
        } catch (error: Exception) {
            Log.e(TAG, "Error while stopping detector", error)
        }
        detector = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(message, message.startsWith("Hey Jarvis detected")))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hey Jarvis listener",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows the state of the on-device wake-word listener."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String, wakeDetected: Boolean): Notification {
        val openApp = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (wakeDetected) putExtra(MainActivity.EXTRA_WAKE_DETECTED, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("Hey Jarvis")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val TAG = "HeyJarvis"
        private const val CHANNEL_ID = "hey_jarvis_listener"
        private const val NOTIFICATION_ID = 4101
    }
}
