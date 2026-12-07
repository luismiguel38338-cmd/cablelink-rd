package com.example.usb

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.KeyEvent
import com.example.model.RemoteCommandType

/**
 * Ejecutor real y seguro de comandos recibidos por el enlace USB para el Centro de Control Remoto.
 * Cumple políticas de Google Play usando exclusivamente APIs estándar del sistema (sin Accesibilidad ni DCL).
 */
class RemoteDeviceExecutor(
    private val context: Context,
    private val logger: ConnectionLogger
) {
    @Volatile
    private var torchEnabled: Boolean = false

    @Volatile
    private var activeRingtone: Ringtone? = null

    fun isTorchEnabled(): Boolean = torchEnabled

    fun execute(
        payload: CableProtocol.RemoteCommandPayload,
        allowRemoteControl: Boolean
    ): CableProtocol.RemoteCommandAckPayload {
        if (!allowRemoteControl) {
            logger.record("CONTROL", "Comando remoto bloqueado por privacidad: ${payload.command.label}")
            return CableProtocol.RemoteCommandAckPayload(
                commandId = payload.commandId,
                command = payload.command,
                executed = false,
                message = "Control remoto desactivado en los ajustes del dispositivo receptor.",
                telemetry = collectTelemetry()
            )
        }

        return when (payload.command) {
            RemoteCommandType.VOLUME_UP -> adjustMediaVolume(AudioManager.ADJUST_RAISE, "Volumen subido", payload)
            RemoteCommandType.VOLUME_DOWN -> adjustMediaVolume(AudioManager.ADJUST_LOWER, "Volumen bajado", payload)
            RemoteCommandType.VOLUME_MUTE -> adjustMediaVolume(AudioManager.ADJUST_TOGGLE_MUTE, "Silencio alternado", payload)
            RemoteCommandType.MEDIA_PLAY_PAUSE -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Reproducir / Pausar enviado", payload)
            RemoteCommandType.MEDIA_NEXT -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Siguiente pista enviada", payload)
            RemoteCommandType.MEDIA_PREVIOUS -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Pista anterior enviada", payload)
            RemoteCommandType.TOGGLE_TORCH -> toggleTorch(payload)
            RemoteCommandType.RING_FIND_PHONE -> startFindPhoneRing(payload)
            RemoteCommandType.STOP_RING -> stopFindPhoneRing(payload)
            RemoteCommandType.VIBRATE_PULSE -> triggerVibration(payload)
            RemoteCommandType.OPEN_URL -> openUrlOnDevice(payload)
            RemoteCommandType.OPEN_SYSTEM_DISPLAY_SETTINGS -> openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS, "Ajustes de pantalla abiertos", payload)
            RemoteCommandType.REQUEST_DEVICE_TELEMETRY -> {
                logger.record("CONTROL", "Telemetría en vivo enviada al otro teléfono")
                CableProtocol.RemoteCommandAckPayload(
                    commandId = payload.commandId,
                    command = payload.command,
                    executed = true,
                    message = "Estado real del dispositivo actualizado.",
                    telemetry = collectTelemetry()
                )
            }
        }
    }

    private fun adjustMediaVolume(
        direction: Int,
        successLabel: String,
        payload: CableProtocol.RemoteCommandPayload
    ): CableProtocol.RemoteCommandAckPayload {
        val result = runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return@runCatching false
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            true
        }.getOrDefault(false)

        logger.record("CONTROL", "$successLabel (resultado=$result)")
        return CableProtocol.RemoteCommandAckPayload(
            commandId = payload.commandId,
            command = payload.command,
            executed = result,
            message = if (result) successLabel else "No se pudo ajustar el audio en este equipo.",
            telemetry = collectTelemetry()
        )
    }

    private fun dispatchMediaKey(
        keyCode: Int,
        successLabel: String,
        payload: CableProtocol.RemoteCommandPayload
    ): CableProtocol.RemoteCommandAckPayload {
        val result = runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return@runCatching false
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            true
        }.getOrDefault(false)

        logger.record("CONTROL", "$successLabel (resultado=$result)")
        return CableProtocol.RemoteCommandAckPayload(
            commandId = payload.commandId,
            command = payload.command,
            executed = result,
            message = if (result) successLabel else "No se pudo enviar la tecla multimedia.",
            telemetry = collectTelemetry()
        )
    }

    private fun toggleTorch(payload: CableProtocol.RemoteCommandPayload): CableProtocol.RemoteCommandAckPayload {
        val hasFlash = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
        if (!hasFlash) {
            return CableProtocol.RemoteCommandAckPayload(
                commandId = payload.commandId,
                command = payload.command,
                executed = false,
                message = "Este dispositivo no tiene flash de cámara disponible.",
                telemetry = collectTelemetry()
            )
        }
        val toggled = runCatching {
            val camManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return@runCatching false
            val backCameraId = camManager.cameraIdList.firstOrNull { id ->
                val chars = camManager.getCameraCharacteristics(id)
                val hasFlashUnit = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlashUnit && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: camManager.cameraIdList.firstOrNull { id ->
                camManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return@runCatching false

            val next = !torchEnabled
            camManager.setTorchMode(backCameraId, next)
            torchEnabled = next
            true
        }.getOrDefault(false)

        val msg = if (!toggled) {
            "La linterna está ocupada por otra app o no está disponible."
        } else if (torchEnabled) {
            "Linterna encendida remotamente."
        } else {
            "Linterna apagada remotamente."
        }
        logger.record("CONTROL", msg)
        return CableProtocol.RemoteCommandAckPayload(
            commandId = payload.commandId,
            command = payload.command,
            executed = toggled,
            message = msg,
            telemetry = collectTelemetry()
        )
    }

    private fun startFindPhoneRing(payload: CableProtocol.RemoteCommandPayload): CableProtocol.RemoteCommandAckPayload {
        val ok = runCatching {
            activeRingtone?.stop()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(context, uri)
            activeRingtone = ringtone
            ringtone?.play()
            vibrateOnce(450L)
            true
        }.getOrDefault(false)

        logger.record("CONTROL", "Timbre de localización activado (ok=$ok)")
        return CableProtocol.RemoteCommandAckPayload(
            commandId = payload.commandId,
            command = payload.command,
            executed = ok,
            message = if (ok) "Teléfono sonando para localizarlo." else "No se pudo reproducir el tono.",
            telemetry = collectTelemetry()
        )
    }

    private fun stopFindPhoneRing(payload: CableProtocol.RemoteCommandPayload): CableProtocol.RemoteCommandAckPayload {
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
        logger.record("CONTROL", "Timbre de localización detenido")
        return CableProtocol.RemoteCommandAckPayload(
            commandId = payload.commandId,
            command = payload.command,
            executed = true,
            message = "Timbre detenido.",
            telemetry = collectTelemetry()
        )
    }

    private fun triggerVibration(payload: CableProtocol.RemoteCommandPayload): CableProtocol.RemoteCommandAckPayload {
        val ok = vibrateOnce(280L)
        logger.record("CONTROL", "Pulso háptico de identificación ejecutado (ok=$ok)")
        return CableProtocol.RemoteCommandAckPayload(
            commandId = payload.commandId,
            command = payload.command,
            executed = ok,
            message = if (ok) "Pulso de vibración ejecutado en el otro teléfono." else "Vibrador no disponible.",
            telemetry = collectTelemetry()
        )
    }

    private fun vibrateOnce(durationMs: Long): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            val vib = vm?.defaultVibrator ?: return@runCatching false
            if (!vib.hasVibrator()) return@runCatching false
            vib.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return@runCatching false
            if (!vib.hasVibrator()) return@runCatching false
            vib.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        }
        true
    }.getOrDefault(false)

    private fun openUrlOnDevice(payload: CableProtocol.RemoteCommandPayload): CableProtocol.RemoteCommandAckPayload {
        val raw = payload.argument.trim()
        val normalized = when {
            raw.startsWith("https://", ignoreCase = true) -> raw
            raw.startsWith("http://", ignoreCase = true) -> raw
            raw.contains(".") && !raw.contains(" ") -> "https://$raw"
            else -> ""
        }
        if (normalized.isEmpty()) {
            return CableProtocol.RemoteCommandAckPayload(
                commandId = payload.commandId,
                command = payload.command,
                executed = false,
                message = "Enlace inválido para abrir en el navegador.",
                telemetry = collectTelemetry()
            )
        }
        val ok = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)

        logger.record("CONTROL", "Abrir URL remota ($normalized): ok=$ok")
        return CableProtocol.RemoteCommandAckPayload(
            commandId = payload.commandId,
            command = payload.command,
            executed = ok,
            message = if (ok) "Enlace abierto en el otro teléfono." else "No se encontró navegador para abrir el enlace.",
            telemetry = collectTelemetry()
        )
    }

    private fun openSystemSettings(
        action: String,
        label: String,
        payload: CableProtocol.RemoteCommandPayload
    ): CableProtocol.RemoteCommandAckPayload {
        val ok = runCatching {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        logger.record("CONTROL", "$label (ok=$ok)")
        return CableProtocol.RemoteCommandAckPayload(
            commandId = payload.commandId,
            command = payload.command,
            executed = ok,
            message = if (ok) label else "No se pudo abrir la pantalla del sistema.",
            telemetry = collectTelemetry()
        )
    }

    fun collectTelemetry(): CableProtocol.RemoteTelemetryPayload {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val batteryPct = if (level >= 0) ((level * 100) / scale).coerceIn(0, 100) else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val freeBytes = stat?.availableBytes ?: 0L
        val totalBytes = stat?.totalBytes ?: 0L

        val volPct = runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val cur = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
            val max = am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
            ((cur * 100) / max).coerceIn(0, 100)
        }.getOrDefault(0)

        return CableProtocol.RemoteTelemetryPayload(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempC = tempC,
            freeStorageBytes = freeBytes,
            totalStorageBytes = totalBytes,
            mediaVolumePercent = volPct,
            torchOn = torchEnabled,
            updatedAtMillis = System.currentTimeMillis()
        )
    }
}
