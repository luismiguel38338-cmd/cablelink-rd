package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.CableLinkApp
import com.example.MainActivity
import com.example.R
import com.example.model.ScreenQuality

/**
 * Servicio en primer plano (mediaProjection) para capturar y enviar la pantalla en H.264 por USB.
 */
class ScreenShareService : Service() {

    companion object {
        private const val CHANNEL_ID = "cablelink_screenshare_channel"
        private const val NOTIFICATION_ID = 4202
        private const val ACTION_START = "com.lmproduce.cablelink.SCREEN_START"
        private const val ACTION_STOP = "com.lmproduce.cablelink.SCREEN_STOP"
        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_DATA = "extra_data"
        private const val EXTRA_QUALITY = "extra_quality"

        fun start(context: Context, resultCode: Int, data: Intent, quality: ScreenQuality) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
                putExtra(EXTRA_QUALITY, quality.name)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }

    private var mediaProjection: MediaProjection? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as CableLinkApp
        val manager = app.usbLinkManager

        when (intent?.action) {
            ACTION_START -> {
                val notification = buildNotification()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }

                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                } else {
                    intent.getParcelableExtra(EXTRA_DATA)
                }
                val qualityName = intent.getStringExtra(EXTRA_QUALITY) ?: ScreenQuality.HD.name
                val quality = ScreenQuality.entries.firstOrNull { it.name == qualityName } ?: ScreenQuality.HD

                if (resultCode == Activity.RESULT_OK && data != null) {
                    val mpm = getSystemService(MediaProjectionManager::class.java)
                    val projection = mpm.getMediaProjection(resultCode, data)
                    if (projection != null) {
                        mediaProjection = projection
                        projection.registerCallback(object : MediaProjection.Callback() {
                            override fun onStop() {
                                manager.screenCastEngine.stopSenderEncoding()
                                manager.sendScreenShareConfig(false, quality)
                                stopSelf()
                            }
                        }, null)
                        manager.sendScreenShareConfig(true, quality)
                        manager.screenCastEngine.startSenderEncoding(
                            projection = projection,
                            quality = quality,
                            onEncodedFrame = { frameFlags, ptsUs, bytes ->
                                manager.sendEncodedScreenFrame(frameFlags, ptsUs, bytes)
                            },
                            onError = { error ->
                                manager.setScreenStatusNotice(error)
                                manager.sendScreenShareConfig(false, quality)
                                stopSelf()
                            }
                        )
                    } else {
                        manager.setScreenStatusNotice("No se obtuvo sesión de captura del sistema.")
                        stopSelf()
                    }
                } else {
                    stopSelf()
                }
            }

            ACTION_STOP -> {
                manager.screenCastEngine.stopSenderEncoding()
                manager.sendScreenShareConfig(false, manager.screenShareState.value.quality)
                runCatching { mediaProjection?.stop() }
                mediaProjection = null
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, ScreenShareService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Compartiendo pantalla en vivo")
            .setContentText("Transmitiendo video H.264 por cable USB")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.notif_action_stop), stopIntent)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_screen),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
