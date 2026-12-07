package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.CableLinkApp
import com.example.MainActivity
import com.example.R
import com.example.model.formatBytes

/**
 * Servicio en primer plano (dataSync) a nivel de aplicación que:
 * 1) Mantiene vivo el canal USB incluso si se apaga la pantalla o se minimiza la app.
 * 2) Escucha eventos de apagado/encendido de pantalla y reconexión sin cerrar el enlace.
 * 3) Muestra notificación con controles de Pausar / Reanudar / Cancelar durante transferencias.
 */
class CableTransferService : Service() {

    companion object {
        private const val CHANNEL_ID = "cablelink_transfer_channel"
        private const val NOTIFICATION_ID = 4101
        private const val ACTION_KEEP_ALIVE_LINK = "com.lmproduce.cablelink.KEEP_ALIVE_LINK"
        private const val ACTION_RECONNECTING_LINK = "com.lmproduce.cablelink.RECONNECTING_LINK"
        private const val ACTION_START = "com.lmproduce.cablelink.TRANSFER_START"
        private const val ACTION_UPDATE = "com.lmproduce.cablelink.TRANSFER_UPDATE"
        private const val ACTION_PAUSE = "com.lmproduce.cablelink.TRANSFER_PAUSE"
        private const val ACTION_RESUME = "com.lmproduce.cablelink.TRANSFER_RESUME"
        private const val ACTION_CANCEL = "com.lmproduce.cablelink.TRANSFER_CANCEL"
        private const val ACTION_STOP = "com.lmproduce.cablelink.TRANSFER_STOP"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_PERCENT = "extra_percent"
        private const val EXTRA_SPEED = "extra_speed"
        private const val EXTRA_PAUSED = "extra_paused"

        fun keepAliveLink(context: Context, subtitle: String) {
            val intent = Intent(context, CableTransferService::class.java).apply {
                action = ACTION_KEEP_ALIVE_LINK
                putExtra(EXTRA_SUBTITLE, subtitle)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun notifyReconnecting(context: Context, attempt: Int) {
            val intent = Intent(context, CableTransferService::class.java).apply {
                action = ACTION_RECONNECTING_LINK
                putExtra(EXTRA_SUBTITLE, "Reconectando enlace USB (intento $attempt)…")
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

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

    private var wakeLock: PowerManager.WakeLock? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val logger = (application as? CableLinkApp)?.connectionLogger
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    logger?.record("SISTEMA", "Pantalla apagada · manteniendo canal USB en servicio activo")
                }
                Intent.ACTION_SCREEN_ON -> {
                    logger?.record("SISTEMA", "Pantalla encendida · verificando latido USB")
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenReceiver, filter)
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = (application as CableLinkApp).usbLinkManager
        when (intent?.action) {
            ACTION_KEEP_ALIVE_LINK -> {
                acquireWakeLock()
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: getString(R.string.notif_usb_connected_idle)
                startForegroundWithNotification(
                    buildLinkNotification(
                        title = "CABLELINK RD · Conectado",
                        subtitle = subtitle,
                        indeterminate = false
                    )
                )
            }
            ACTION_RECONNECTING_LINK -> {
                acquireWakeLock()
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: getString(R.string.notif_usb_reconnecting)
                startForegroundWithNotification(
                    buildLinkNotification(
                        title = "CABLELINK RD · Reconectando…",
                        subtitle = subtitle,
                        indeterminate = true
                    )
                )
            }
            ACTION_START -> {
                acquireWakeLock()
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Transfiriendo por cable USB"
                startForegroundWithNotification(buildTransferNotification(title, 0, 0L, paused = false))
            }
            ACTION_UPDATE -> {
                val percent = intent.getIntExtra(EXTRA_PERCENT, 0)
                val speed = intent.getLongExtra(EXTRA_SPEED, 0L)
                val paused = intent.getBooleanExtra(EXTRA_PAUSED, false)
                val nm = getSystemService(NotificationManager::class.java)
                val title = if (paused) "Transferencia en pausa ($percent%)" else "Transfiriendo por cable USB ($percent%)"
                nm.notify(NOTIFICATION_ID, buildTransferNotification(title, percent, speed, paused))
            }
            ACTION_PAUSE -> manager.pauseTransfer()
            ACTION_RESUME -> manager.resumeTransfer()
            ACTION_CANCEL -> {
                manager.cancelTransfer()
                if (!manager.connectionState.value.isDataChannelReady) {
                    releaseWakeLock()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            ACTION_STOP -> {
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithNotification(notification: Notification) {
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

    private fun acquireWakeLock() {
        val current = wakeLock
        if (current != null && current.isHeld) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CableLinkRD:UsbKeepAliveLock").apply {
            setReferenceCounted(false)
            acquire(30 * 60 * 1000L) // Máx 30 min por bloque de seguridad
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
    }

    private fun buildLinkNotification(
        title: String,
        subtitle: String,
        indeterminate: Boolean
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)

        if (indeterminate) {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun buildTransferNotification(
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
