package com.example.myapplication

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Foreground service that keeps the shake detector alive in the background.
 * Even when the user locks the screen, shaking the device 3× will trigger
 * the SOS flow via a broadcast to MainActivity.
 */
class SosService : Service(), ShakeDetector.OnShakeListener {

    private lateinit var sensorManager: SensorManager
    private lateinit var shakeDetector: ShakeDetector
    private lateinit var firebaseHelper: FirebaseHelper


    companion object {
        const val CHANNEL_ID = "sos_service_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_SOS_TRIGGERED = "com.example.myapplication.ACTION_SOS_TRIGGERED"
    }

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        shakeDetector = ShakeDetector(this)
        firebaseHelper = FirebaseHelper()

        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accelerometer != null) {
            sensorManager.registerListener(shakeDetector, accelerometer, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // For Android 10+, we specify the foreground service type
                // Note: The manifest already has foregroundServiceType="location"
                startForeground(NOTIFICATION_ID, buildNotification())
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // If it fails to start as foreground, we should probably stop the service
            // to avoid "Background execution not allowed" errors.
            stopSelf()
        }
        
        return START_STICKY   // Restart service if killed by system
    }

    override fun onDestroy() {
        super.onDestroy()
        sensorManager.unregisterListener(shakeDetector)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ShakeDetector callback – broadcast so MainActivity / any receiver can act
    override fun onShake() {
        val intent = Intent(ACTION_SOS_TRIGGERED).apply {
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    // -------------------------------------------------------------------------
    // Notification helpers
    // -------------------------------------------------------------------------

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SOS Protection Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps shake-to-SOS active in the background"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Women Safety – Protected")
            .setContentText("Shake device 3× to trigger SOS")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(pendingIntent)
            .setOngoing(true)   // Cannot be dismissed by swipe
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
