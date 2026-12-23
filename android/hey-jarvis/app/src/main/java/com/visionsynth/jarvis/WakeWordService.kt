package com.visionsynth.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.openwakeword.OpenWakeWord

class WakeWordService : Service() {
    private var detector: OpenWakeWord? = null
    private var alreadyNotified = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Listening for “Hey Jarvis”"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (detector == null) {
            try {
                detector = OpenWakeWord.Builder(this)
                    .setModel(OpenWakeWord.BuiltInModel.HEY_JARVIS)
                    .setThreshold(0.5f)
                    .build()

                detector?.start { score ->
                    Log.i(TAG, "Wake phrase detected, score=$score")
                    if (!alreadyNotified) {
                        alreadyNotified = true
                        val manager = getSystemService(NotificationManager::class.java)
                        manager.notify(
                            NOTIFICATION_ID,
                            buildNotification("Hey Jarvis detected. Tap to speak.")
                        )
                    }
                }
            } catch (error: Exception) {
                Log.e(TAG, "Could not start wake-word detector", error)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        detector?.stop()
        detector?.release()
        detector = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hey Jarvis listener",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when the on-device wake-word listener is active."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val openApp = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_WAKE_DETECTED, true)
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
