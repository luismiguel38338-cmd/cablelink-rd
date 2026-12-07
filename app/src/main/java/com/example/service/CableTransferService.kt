package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.CableLinkApp
import com.example.MainActivity
import com.example.R
import com.example.model.formatBytes

/**
 * Servicio en primer plano (dataSync) que mantiene viva la transferencia USB
 * incluso con la pantalla apagada y ofrece botones de Pausar / Reanudar / Cancelar.
 */
class CableTransferService : Service() {

    companion object {
        private const val CHANNEL_ID = "cablelink_transfer_channel"
        private const val NOTIFICATION_ID = 4101
        private const val ACTION_START = "com.lmproduce.cablelink.TRANSFER_START"
        private const val ACTION_UPDATE = "com.lmproduce.cablelink.TRANSFER_UPDATE"
        private const val ACTION_PAUSE = "com.lmproduce.cablelink.TRANSFER_PAUSE"
        private const val ACTION_RESUME = "com.lmproduce.cablelink.TRANSFER_RESUME"
        private const val ACTION_CANCEL = "com.lmproduce.cablelink.TRANSFER_CANCEL"
        private const val ACTION_STOP = "com.lmproduce.cablelink.TRANSFER_STOP"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_PERCENT = "extra_percent"
        private const val EXTRA_SPEED = "extra_speed"
        private const val EXTRA_PAUSED = "extra_paused"

        fun start(context: Context, title: String) {
            val intent = Intent(context, CableTransferService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun updateProgress(context: Context, percent: Int, speedBytesPerSec: Long, paused: Boolean) {
            val intent = Intent(context, CableTransferService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_PERCENT, percent)
                putExtra(EXTRA_SPEED, speedBytesPerSec)
                putExtra(EXTRA_PAUSED, paused)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, CableTransferService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = (application as CableLinkApp).usbLinkManager
        when (intent?.action) {
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Transfiriendo por cable USB"
                val notification = buildNotification(title, 0, 0L, paused = false)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
            ACTION_UPDATE -> {
                val percent = intent.getIntExtra(EXTRA_PERCENT, 0)
                val speed = intent.getLongExtra(EXTRA_SPEED, 0L)
                val paused = intent.getBooleanExtra(EXTRA_PAUSED, false)
                val nm = getSystemService(NotificationManager::class.java)
                val title = if (paused) "Transferencia en pausa ($percent%)" else "Transfiriendo por cable USB ($percent%)"
                nm.notify(NOTIFICATION_ID, buildNotification(title, percent, speed, paused))
            }
            ACTION_PAUSE -> manager.pauseTransfer()
            ACTION_RESUME -> manager.resumeTransfer()
            ACTION_CANCEL -> {
                manager.cancelTransfer()
                stopSelf()
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(
        title: String,
        percent: Int,
        speedBytesPerSec: Long,
        paused: Boolean
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleActionIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CableTransferService::class.java).apply {
                action = if (paused) ACTION_RESUME else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, CableTransferService::class.java).apply {
                action = ACTION_CANCEL
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitle = if (paused) {
            "Pausado · Listo para reanudar"
        } else if (speedBytesPerSec > 0L) {
            "${formatBytes(speedBytesPerSec)}/s por cable USB"
        } else {
            "Conectado directo por USB"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, percent == 0 && !paused)
            .setContentIntent(openAppIntent)
            .addAction(
                0,
                getString(if (paused) R.string.notif_action_resume else R.string.notif_action_pause),
                toggleActionIntent
            )
            .addAction(
                0,
                getString(R.string.notif_action_cancel),
                cancelIntent
            )
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_transfer),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
