package com.example.model

import com.example.update.AutoUpdateMode
import kotlinx.serialization.Serializable

/**
 * Rol operativo de cada teléfono durante una sesión USB.
 */
@Serializable
enum class DeviceRole {
    NONE,
    SENDER,
    RECEIVER
}

/**
 * Estado físico y de enlace real del cable USB en el dispositivo.
 */
enum class UsbHardwareStatus {
    DISCONNECTED,
    CABLE_DETECTED_WAITING_MODE,
    PERMISSION_REQUIRED,
    CONNECTING_AOA,
    RECONNECTING,
    CONNECTED_HOST,
    CONNECTED_ACCESSORY,
    CONNECTED_WIRELESS,
    UNSUPPORTED_OR_CHARGE_ONLY
}

/**
 * Canal físico o inalámbrico actualmente en uso entre ambos teléfonos.
 */
enum class ConnectionMode(val label: String) {
    NONE("Sin enlace"),
    USB_CABLE("Cable USB"),
    WIRELESS_LINK("Sin cable (Wi-Fi)")
}

/**
 * Estado del flujo de autorización mutua de sesión entre dos teléfonos.
 */
enum class AuthorizationStatus(val label: String) {
    NONE("Sin autorizar"),
    WAITING_PEER_APPROVAL("Esperando autorización del otro equipo"),
    PENDING_LOCAL_APPROVAL("Solicitud de autorización recibida"),
    AUTHORIZED("Autorizado"),
    REJECTED("Autorización rechazada")
}

/**
 * Permisos granulares activos para la sesión enlazada.
 */
@Serializable
data class SessionPermissions(
    val allowFiles: Boolean = true,
    val allowScreenShare: Boolean = true,
    val allowRemoteControl: Boolean = true
) {
    val activeCount: Int
        get() = listOf(allowFiles, allowScreenShare, allowRemoteControl).count { it }
}

/**
 * Estado completo de la conexión entre ambos teléfonos (por cable USB o sin cable).
 */
data class ConnectionUiState(
    val hardwareStatus: UsbHardwareStatus = UsbHardwareStatus.DISCONNECTED,
    val connectionMode: ConnectionMode = ConnectionMode.NONE,
    val localModel: String = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim(),
    val localRole: DeviceRole = DeviceRole.NONE,
    val peerModel: String? = null,
    val peerRole: DeviceRole = DeviceRole.NONE,
    val roleConflict: Boolean = false,
    val diagnosticMessage: String? = null,
    val activeUsbModeLabel: String = "Sin enlace",
    val usbPermissionPending: Boolean = false,
    val lastPingLatencyMs: Long? = null,
    val reconnectAttempt: Int = 0,
    val isChargeOnlyCable: Boolean = false,
    val authorizationStatus: AuthorizationStatus = AuthorizationStatus.NONE,
    val grantedPermissions: SessionPermissions = SessionPermissions()
) {
    val isCablePhysicallyConnected: Boolean
        get() = hardwareStatus != UsbHardwareStatus.DISCONNECTED

    val isWirelessConnected: Boolean
        get() = hardwareStatus == UsbHardwareStatus.CONNECTED_WIRELESS

    val isReconnecting: Boolean
        get() = hardwareStatus == UsbHardwareStatus.RECONNECTING

    val isDataChannelReady: Boolean
        get() = hardwareStatus == UsbHardwareStatus.CONNECTED_HOST ||
            hardwareStatus == UsbHardwareStatus.CONNECTED_ACCESSORY ||
            hardwareStatus == UsbHardwareStatus.CONNECTED_WIRELESS

    val isAuthorizedSession: Boolean
        get() = isDataChannelReady && authorizationStatus == AuthorizationStatus.AUTHORIZED

    val isBothPhonesReady: Boolean
        get() = isDataChannelReady &&
            authorizationStatus == AuthorizationStatus.AUTHORIZED &&
            peerModel != null &&
            localRole != DeviceRole.NONE &&
            peerRole != DeviceRole.NONE &&
            !roleConflict
}

/**
 * Categorías de archivos visibles en la pantalla Enviar Archivos.
 */
enum class FileCategory(val label: String) {
    FOTOS("Fotos"),
    VIDEOS("Videos"),
    MUSICA("Música"),
    DOCUMENTOS("Documentos"),
    CARPETAS("Carpetas")
}

/**
 * Elemento seleccionado por el usuario para transferir por USB.
 */
data class TransferCandidate(
    val id: String,
    val name: String,
    val uriString: String,
    val sizeBytes: Long,
    val category: FileCategory,
    val mimeType: String = "application/octet-stream",
    val relativeSubPath: String = "",
    val isApk: Boolean = false,
    val packageName: String? = null,
    val hasSplitApks: Boolean = false,
    val splitPaths: List<String> = emptyList(),
    val selected: Boolean = true
)

/**
 * Aplicación o juego instalado detectado mediante consultas de lanzador.
 */
data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val sourceDir: String,
    val splitSourceDirs: List<String>,
    val totalSizeBytes: Long,
    val hasSplitApks: Boolean,
    val isGame: Boolean,
    val selected: Boolean = false
)

/**
 * Estado de transferencia individual por archivo.
 */
enum class FileItemStatus(val label: String) {
    PENDING("En cola"),
    TRANSFERRING("Enviando"),
    PAUSED("Pausado"),
    VERIFIED("Verificado"),
    ERROR("Error")
}

data class FileTransferProgress(
    val id: String,
    val name: String,
    val categoryLabel: String,
    val totalBytes: Long,
    val transferredBytes: Long = 0L,
    val checksumSha256: String = "",
    val checksumVerified: Boolean = false,
    val savedDisplayPath: String? = null,
    val isApk: Boolean = false,
    val status: FileItemStatus = FileItemStatus.PENDING
) {
    val progressFraction: Float
        get() = if (totalBytes <= 0L) 0f else (transferredBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

/**
 * Estado agregado de una transferencia activa o recién finalizada.
 */
data class TransferSessionState(
    val isActive: Boolean = false,
    val isReceiving: Boolean = false,
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false,
    val isCancelled: Boolean = false,
    val cableInterrupted: Boolean = false,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = 0L,
    val items: List<FileTransferProgress> = emptyList(),
    val errorMessage: String? = null
) {
    val totalBytes: Long
        get() = items.sumOf { it.totalBytes }

    val transferredBytes: Long
        get() = items.sumOf { it.transferredBytes }

    val overallFraction: Float
        get() = if (totalBytes <= 0L) 0f else (transferredBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    val percentInt: Int
        get() = (overallFraction * 100f).toInt().coerceIn(0, 100)
}

/**
 * Calidad seleccionable para compartir pantalla en vivo por USB.
 */
enum class ScreenQuality(
    val label: String,
    val width: Int,
    val height: Int,
    val bitrateBps: Int,
    val fps: Int
) {
    AHORRO("Ahorro (480p)", 480, 854, 1_200_000, 24),
    FLUIDA("Fluida (720p)", 720, 1280, 2_500_000, 30),
    HD("Calidad HD (1080p)", 1080, 1920, 5_000_000, 60)
}

/**
 * Estado en tiempo real de la pantalla compartida.
 */
data class ScreenShareState(
    val isSharingLocalScreen: Boolean = false,
    val isViewingRemoteScreen: Boolean = false,
    val quality: ScreenQuality = ScreenQuality.HD,
    val isFullscreen: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val currentFps: Int = 0,
    val peerDeviceName: String = "",
    val hardwareCodecSupported: Boolean = true,
    val statusNotice: String? = null
)

/**
 * Preferencias persistentes completas de CABLELINK RD.
 */
data class AppSettings(
    val destinationFolderName: String = "CableLink",
    val defaultScreenQuality: ScreenQuality = ScreenQuality.HD,
    val keepScreenOn: Boolean = true,
    val soundOnComplete: Boolean = true,
    val vibrateOnComplete: Boolean = false,
    val keepConnectionScreenOff: Boolean = true,
    val autoReconnectUsb: Boolean = true,
    val keepAlivePingEnabled: Boolean = true,
    val connectionTimeoutSeconds: Int = 10,
    val usbChunkSizeKb: Int = 0, // 0 = Automático (ajusta 64–128 KB según cable)
    val verifySha256: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val wifiOnlyUpdates: Boolean = false,
    val autoUpdateMode: AutoUpdateMode = AutoUpdateMode.FLEXIBLE,
    val lastUpdateCheckMillis: Long = 0L,
    val allowRemoteControl: Boolean = true
)

/**
 * Diagnóstico real de hardware USB y capacidades del teléfono para la sección Herramientas.
 */
data class UsbDiagnosticSnapshot(
    val supportsUsbHost: Boolean = false,
    val supportsUsbAccessory: Boolean = false,
    val supportsAvcCodec: Boolean = false,
    val attachedDeviceSummary: String = "Ningún dispositivo USB Host detectado",
    val attachedAccessorySummary: String = "Ningún accesorio AOA detectado",
    val transportMode: String = "Inactivo",
    val lastPingMs: Long? = null,
    val freeStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val partialTempBytes: Long = 0L
)

/**
 * Resultado real de la inspección de cable USB («Revisar el cable»).
 */
data class CableInspectionResult(
    val statusTitle: String = "Pulsa para analizar el cable conectado",
    val detail: String = "Comprueba si el cable USB tiene líneas de datos reales o es solo de carga.",
    val isDataCapable: Boolean = false,
    val isChargeOnly: Boolean = false
)

/**
 * Estado en tiempo real de la prueba de velocidad por el cable USB.
 */
data class SpeedTestResult(
    val isRunning: Boolean = false,
    val mbPerSec: Double = 0.0,
    val bytesTransferred: Long = 0L,
    val durationMs: Long = 0L,
    val rttMs: Long? = null,
    val verdict: String = "Mide la velocidad real de tu cable USB actual."
)

/**
 * Estado del portapapeles compartido bidireccional por USB.
 */
data class SharedClipboardState(
    val lastSentText: String? = null,
    val lastReceivedText: String? = null,
    val lastReceivedAtMillis: Long? = null
)

/**
 * Resultado de la herramienta «Solo lo nuevo» (comparación de archivos con el otro teléfono).
 */
data class SmartSyncSummary(
    val isComparing: Boolean = false,
    val scannedCount: Int = 0,
    val alreadyOnPeerCount: Int = 0,
    val newCandidates: List<TransferCandidate> = emptyList(),
    val statusMessage: String = "Elige una carpeta o selección para comparar con el otro teléfono."
)

/**
 * Entrada del registro interno de conexión exportable desde Ajustes.
 */
data class ConnectionLogEntry(
    val timestampMillis: Long,
    val timeLabel: String,
    val category: String,
    val message: String
)

/**
 * Comandos soportados por el Centro de Control Remoto entre dos dispositivos USB.
 */
@Serializable
enum class RemoteCommandType(val label: String) {
    VOLUME_UP("Subir volumen"),
    VOLUME_DOWN("Bajar volumen"),
    VOLUME_MUTE("Silenciar / Sonido"),
    MEDIA_PLAY_PAUSE("Reproducir / Pausar"),
    MEDIA_NEXT("Siguiente pista"),
    MEDIA_PREVIOUS("Pista anterior"),
    TOGGLE_TORCH("Linterna remota"),
    RING_FIND_PHONE("Hacer sonar teléfono"),
    STOP_RING("Detener timbre"),
    VIBRATE_PULSE("Pulso de vibración"),
    REQUEST_DEVICE_TELEMETRY("Actualizar estado del equipo"),
    OPEN_URL("Abrir enlace en navegador"),
    OPEN_SYSTEM_DISPLAY_SETTINGS("Abrir ajustes de pantalla")
}

/**
 * Registro auditable de cada acción ejecutada en el Centro de Control Remoto.
 */
data class RemoteControlLogEntry(
    val id: String,
    val command: RemoteCommandType,
    val direction: String, // "ENVIADO" o "RECIBIDO"
    val peerName: String,
    val timeLabel: String,
    val statusLabel: String, // "PENDIENTE", "EJECUTADO", "RECHAZADO", "ERROR"
    val detail: String
)

/**
 * Telemetría en vivo reportada por el otro teléfono conectado por USB.
 */
data class PeerDeviceTelemetry(
    val deviceModel: String = "",
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val freeStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val mediaVolumePercent: Int = 0,
    val torchOn: Boolean = false,
    val updatedAtMillis: Long = 0L
)

/**
 * Nota o mensaje rápido enviado directamente por cable USB sin internet.
 */
data class QuickNoteMessage(
    val id: String,
    val text: String,
    val fromLocal: Boolean,
    val senderName: String,
    val timeLabel: String
)

/**
 * Diagnóstico real para el Optimizador del Dispositivo (almacenamiento, RAM, batería, caché).
 */
data class OptimizerStorageBreakdown(
    val internalFreeBytes: Long = 0L,
    val internalTotalBytes: Long = 0L,
    val ramAvailableBytes: Long = 0L,
    val ramTotalBytes: Long = 0L,
    val isLowRam: Boolean = false,
    val batteryPercent: Int = 0,
    val batteryTempC: Float = 0f,
    val isCharging: Boolean = false,
    val batteryHealthLabel: String = "Óptima",
    val appCacheBytes: Long = 0L,
    val partialTransfersBytes: Long = 0L,
    val logsAndUpdatesBytes: Long = 0L,
    val receivedCableLinkFilesCount: Int = 0,
    val receivedCableLinkBytes: Long = 0L,
    val duplicateFilesCount: Int = 0,
    val largeFilesCount: Int = 0,
    val storageWriteMbPerSec: Double = 0.0,
    val isScanning: Boolean = false,
    val isBenchmarking: Boolean = false
) {
    val totalCleanableBytes: Long
        get() = appCacheBytes + partialTransfersBytes + logsAndUpdatesBytes

    val internalUsedBytes: Long
        get() = (internalTotalBytes - internalFreeBytes).coerceAtLeast(0L)
}

/**
 * Resultado real de verificación SHA-256 y MD5 para cualquier archivo elegido.
 */
data class FileHashResult(
    val fileName: String = "",
    val sizeBytes: Long = 0L,
    val sha256: String = "",
    val md5: String = "",
    val isComputing: Boolean = false
)

/**
 * Solicitud entrante de autorización mutua para enlazar dos dispositivos.
 */
data class PendingAuthorizationRequest(
    val requestId: String,
    val peerModel: String,
    val transportLabel: String,
    val pairingCode: String,
    val requestedPermissions: SessionPermissions,
    val codeMatched: Boolean
)

/**
 * Teléfono cercano detectado en la misma red Wi-Fi o Zona Wi-Fi ejecutando CABLELINK RD.
 */
data class DiscoveredPeerDevice(
    val serviceName: String,
    val displayName: String,
    val hostAddress: String,
    val port: Int,
    val discoveredAtMillis: Long = System.currentTimeMillis()
)

/**
 * Estado del motor inalámbrico local sin cable (Wi-Fi / Hotspot / NSD).
 */
data class WirelessLinkState(
    val isHosting: Boolean = false,
    val isScanning: Boolean = false,
    val isConnecting: Boolean = false,
    val localIp: String = "",
    val localPort: Int = 0,
    val pairingCode: String = "4829",
    val statusMessage: String = "Listo para sincronizar dos teléfonos sin cable en la misma red Wi-Fi o Zona Wi-Fi."
)

/**
 * Formatea bytes en texto legible (MB, GB, KB) en español.
 */
fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(java.util.Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(java.util.Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(java.util.Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

/**
 * Formatea duración restante en minutos y segundos.
 */
fun formatEta(seconds: Long): String {
    if (seconds <= 0L) return "Calculando..."
    val mins = seconds / 60
    val secs = seconds % 60
    return if (mins > 0) "$mins min $secs s" else "$secs s"
}
