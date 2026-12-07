package com.example.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import android.view.Surface
import com.example.data.FeedbackNotifier
import com.example.data.HistoryRepository
import com.example.data.SettingsDataStore
import com.example.media.MediaStorageHelper
import com.example.media.ScreenCastEngine
import com.example.model.AppSettings
import com.example.model.AuthorizationStatus
import com.example.model.CableInspectionResult
import com.example.model.ConnectionMode
import com.example.model.ConnectionUiState
import com.example.model.DeviceRole
import com.example.model.DiscoveredPeerDevice
import com.example.model.FileItemStatus
import com.example.model.FileTransferProgress
import com.example.model.PeerDeviceTelemetry
import com.example.model.PendingAuthorizationRequest
import com.example.model.QuickNoteMessage
import com.example.model.RemoteCommandType
import com.example.model.RemoteControlLogEntry
import com.example.model.ScreenQuality
import com.example.model.ScreenShareState
import com.example.model.SessionPermissions
import com.example.model.SharedClipboardState
import com.example.model.SpeedTestResult
import com.example.model.TransferCandidate
import com.example.model.TransferSessionState
import com.example.model.UsbHardwareStatus
import com.example.model.WirelessLinkState
import com.example.service.CableTransferService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Orquestador central único a nivel de aplicación para el enlace directo entre teléfonos
 * (por cable USB Host/AOA o sincronización inalámbrica sin cable en red local Wi-Fi).
 * Gestiona la autorización mutua, permisos por sesión, latido cada 2 s y todas las herramientas.
 */
class UsbLinkManager(
    private val context: Context,
    private val mediaStorage: MediaStorageHelper,
    private val historyRepository: HistoryRepository,
    private val settingsDataStore: SettingsDataStore,
    private val feedbackNotifier: FeedbackNotifier,
    val screenCastEngine: ScreenCastEngine,
    private val logger: ConnectionLogger,
    private val remoteDeviceExecutor: RemoteDeviceExecutor,
    private val wirelessSyncEngine: WirelessSyncEngine = WirelessSyncEngine(context, logger)
) {
    companion object {
        const val ACTION_USB_PERMISSION = "com.lmproduce.cablelink.USB_PERMISSION"
        private const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val usbManager: UsbManager? = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _connectionState = MutableStateFlow(ConnectionUiState())
    val connectionState: StateFlow<ConnectionUiState> = _connectionState.asStateFlow()

    val wirelessState: StateFlow<WirelessLinkState> = wirelessSyncEngine.wirelessState
    val discoveredPeers: StateFlow<List<DiscoveredPeerDevice>> = wirelessSyncEngine.discoveredPeers

    private val _pendingAuthRequest = MutableStateFlow<PendingAuthorizationRequest?>(null)
    val pendingAuthRequest: StateFlow<PendingAuthorizationRequest?> = _pendingAuthRequest.asStateFlow()

    private val _transferState = MutableStateFlow(TransferSessionState())
    val transferState: StateFlow<TransferSessionState> = _transferState.asStateFlow()

    private val _screenShareState = MutableStateFlow(
        ScreenShareState(hardwareCodecSupported = screenCastEngine.supportsAvcHardwareOrSoftware())
    )
    val screenShareState: StateFlow<ScreenShareState> = _screenShareState.asStateFlow()

    private val _clipboardState = MutableStateFlow(SharedClipboardState())
    val clipboardState: StateFlow<SharedClipboardState> = _clipboardState.asStateFlow()

    private val _speedTestState = MutableStateFlow(SpeedTestResult())
    val speedTestState: StateFlow<SpeedTestResult> = _speedTestState.asStateFlow()

    private val _peerTelemetry = MutableStateFlow<PeerDeviceTelemetry?>(null)
    val peerTelemetry: StateFlow<PeerDeviceTelemetry?> = _peerTelemetry.asStateFlow()

    private val _remoteControlLogs = MutableStateFlow<List<RemoteControlLogEntry>>(emptyList())
    val remoteControlLogs: StateFlow<List<RemoteControlLogEntry>> = _remoteControlLogs.asStateFlow()

    private val _quickNotes = MutableStateFlow<List<QuickNoteMessage>>(emptyList())
    val quickNotes: StateFlow<List<QuickNoteMessage>> = _quickNotes.asStateFlow()

    private var activeTransport: UsbTransport? = null
    private var readerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var senderJob: Job? = null

    private var lastCandidatesToSend: List<TransferCandidate> = emptyList()
    private val pauseRequested = AtomicBoolean(false)
    private val cancelRequested = AtomicBoolean(false)
    private val isNegotiatingAoa = AtomicBoolean(false)
    @Volatile private var aoaGraceUntilMs: Long = 0L
    @Volatile private var lastPingSentMs: Long = 0L
    @Volatile private var lastPongReceivedMs: Long = 0L

    // Memoria de permisos USB ya solicitados: evita el bucle infinito de diálogos al conectar
    private val askedDeviceKeys = ConcurrentHashMap.newKeySet<String>()
    private val askedAccessoryKeys = ConcurrentHashMap.newKeySet<String>()

    // Estado de recepción incremental para soportar reanudación tras corte del cable
    private data class IncomingFileWriter(
        val meta: CableProtocol.FileMetaPayload,
        val partFile: File,
        var receivedBytes: Long,
        var outputStream: FileOutputStream?
    )

    private val incomingWriters = ConcurrentHashMap<String, IncomingFileWriter>()
    private val ackConfirmations = ConcurrentHashMap<String, CableProtocol.FileAckPayload>()
    private var pendingSyncIndexDeferred: CompletableDeferred<List<CableProtocol.SyncIndexItem>>? = null
    private val speedTestAcks = ConcurrentHashMap<Int, CompletableDeferred<CableProtocol.SpeedTestAckPayload>>()

    private var remoteSurface: Surface? = null
    private var remoteWidth: Int = 720
    private var remoteHeight: Int = 1280

    private var lastUsbStateConnected = false
    private var lastUsbStateConfigured = false
    private var lastUsbHostConnected = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                ACTION_USB_STATE -> {
                    lastUsbStateConnected = intent.getBooleanExtra("connected", false)
                    lastUsbStateConfigured = intent.getBooleanExtra("configured", false)
                    lastUsbHostConnected = intent.getBooleanExtra("host_connected", false)
                    logger.record(
                        "USB_STATE",
                        "connected=$lastUsbStateConnected configured=$lastUsbStateConfigured host=$lastUsbHostConnected"
                    )
                    // Nunca tumbar un canal abierto ni re-disparar diálogo por eventos transitorios de USB_STATE
                    if (activeTransport?.isOpen == true || System.currentTimeMillis() < aoaGraceUntilMs) {
                        return
                    }
                    refreshHardwareState()
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    isNegotiatingAoa.set(false)
                    logger.record("HARDWARE", "Dispositivo USB Host conectado físicamente")
                    refreshHardwareState()
                }
                UsbManager.ACTION_USB_ACCESSORY_ATTACHED -> {
                    isNegotiatingAoa.set(false)
                    logger.record("HARDWARE", "Accesorio USB AOA conectado físicamente")
                    refreshHardwareState()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED,
                UsbManager.ACTION_USB_ACCESSORY_DETACHED -> {
                    val now = System.currentTimeMillis()
                    if (activeTransport == null && (isNegotiatingAoa.get() || now < aoaGraceUntilMs)) {
                        logger.record("AOA", "Re-enumeración AOA en curso · ignorando desconexión transitoria")
                        return
                    }
                    val stillHasAccessories = runCatching { usbManager?.accessoryList }.getOrNull().orEmpty().isNotEmpty()
                    val stillHasDevices = runCatching { usbManager?.deviceList }.getOrNull().orEmpty().isNotEmpty()
                    if (!stillHasAccessories && !stillHasDevices) {
                        askedDeviceKeys.clear()
                        askedAccessoryKeys.clear()
                        logger.record("HARDWARE", "Cable USB retirado físicamente")
                        handleFinalDisconnect("Cable desconectado")
                    } else {
                        refreshHardwareState()
                    }
                }
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    logger.record("PERMISO", "Respuesta permiso USB del sistema: concedido=$granted")
                    if (granted) {
                        refreshHardwareState()
                    } else {
                        _connectionState.update {
                            it.copy(
                                hardwareStatus = UsbHardwareStatus.PERMISSION_REQUIRED,
                                usbPermissionPending = true,
                                activeUsbModeLabel = "Permiso USB denegado",
                                diagnosticMessage = "Toca aquí para volver a solicitar el permiso USB del sistema."
                            )
                        }
                    }
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_STATE)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(UsbManager.ACTION_USB_ACCESSORY_ATTACHED)
            addAction(UsbManager.ACTION_USB_ACCESSORY_DETACHED)
            addAction(ACTION_USB_PERMISSION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(usbReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(usbReceiver, filter)
        }
        logger.record("INICIO", "Gestor USB global inicializado")
        refreshHardwareState()
    }

    /**
     * Evalúa el estado real de UsbManager (accesorios AOA, dispositivos Host OTG y USB_STATE).
     */
    fun refreshHardwareState() {
        scope.launch {
            val manager = usbManager
            val accessories = runCatching { manager?.accessoryList }.getOrNull().orEmpty()
            val devices = runCatching { manager?.deviceList?.values?.toList() }.getOrNull().orEmpty()

            if (activeTransport?.isOpen == true && (accessories.isNotEmpty() || devices.isNotEmpty())) {
                return@launch
            }

            if (System.currentTimeMillis() < aoaGraceUntilMs && accessories.isEmpty() && devices.isEmpty()) {
                return@launch
            }

            if (manager != null && accessories.isNotEmpty()) {
                val accessory = accessories.first()
                if (manager.hasPermission(accessory)) {
                    openAccessoryChannel(accessory)
                } else {
                    _connectionState.update {
                        it.copy(
                            hardwareStatus = UsbHardwareStatus.PERMISSION_REQUIRED,
                            usbPermissionPending = true,
                            activeUsbModeLabel = "Cable detectado · Permiso pendiente",
                            diagnosticMessage = "Pulsa para conceder permiso de accesorio USB."
                        )
                    }
                    requestAccessoryPermissionOnce(accessory, forcePrompt = false)
                }
                return@launch
            }

            if (manager != null && devices.isNotEmpty()) {
                val device = devices.first()
                if (manager.hasPermission(device)) {
                    openHostDeviceChannel(device)
                } else {
                    _connectionState.update {
                        it.copy(
                            hardwareStatus = UsbHardwareStatus.PERMISSION_REQUIRED,
                            usbPermissionPending = true,
                            activeUsbModeLabel = "Cable detectado · Permiso pendiente",
                            diagnosticMessage = "Concede el permiso USB del sistema para enlazar el otro teléfono."
                        )
                    }
                    requestDevicePermissionOnce(device, forcePrompt = false)
                }
                return@launch
            }

            if (lastUsbStateConnected || lastUsbHostConnected) {
                val chargeOnlyLikely = lastUsbStateConnected && !lastUsbStateConfigured && !lastUsbHostConnected
                _connectionState.update {
                    it.copy(
                        hardwareStatus = UsbHardwareStatus.CABLE_DETECTED_WAITING_MODE,
                        usbPermissionPending = false,
                        isChargeOnlyCable = chargeOnlyLikely,
                        activeUsbModeLabel = if (lastUsbStateConfigured) {
                            "Cable conectado · Esperando al otro teléfono"
                        } else {
                            "Cable detectado (verifica si es de datos)"
                        },
                        diagnosticMessage = if (chargeOnlyLikely) {
                            "El cable suministra energía pero no configuró datos USB. Asegúrate de abrir CABLELINK RD en ambos teléfonos o usa otro cable USB con líneas de datos."
                        } else {
                            "Cable detectado. Asegúrate de abrir CABLELINK RD en ambos teléfonos."
                        }
                    )
                }
            } else {
                _connectionState.update {
                    it.copy(
                        hardwareStatus = UsbHardwareStatus.DISCONNECTED,
                        peerModel = null,
                        peerRole = DeviceRole.NONE,
                        roleConflict = false,
                        usbPermissionPending = false,
                        lastPingLatencyMs = null,
                        reconnectAttempt = 0,
                        isChargeOnlyCable = false,
                        activeUsbModeLabel = "Sin cable",
                        diagnosticMessage = null
                    )
                }
            }
        }
    }

    /**
     * Solicita explícitamente el permiso USB pendiente solo cuando el usuario pulsa reintentar.
     */
    fun requestPendingUsbPermissionOrRefresh() {
        val manager = usbManager ?: return
        askedDeviceKeys.clear()
        askedAccessoryKeys.clear()
        val accessory = runCatching { manager.accessoryList }.getOrNull()?.firstOrNull()
        if (accessory != null && !manager.hasPermission(accessory)) {
            requestAccessoryPermissionOnce(accessory, forcePrompt = true)
            return
        }
        val device = runCatching { manager.deviceList.values.firstOrNull() }.getOrNull()
        if (device != null && !manager.hasPermission(device)) {
            requestDevicePermissionOnce(device, forcePrompt = true)
            return
        }
        refreshHardwareState()
    }

    private fun requestDevicePermissionOnce(device: UsbDevice, forcePrompt: Boolean) {
        val key = "${device.vendorId}:${device.productId}:${device.deviceName}"
        if (!forcePrompt && !askedDeviceKeys.add(key)) return
        if (forcePrompt) askedDeviceKeys.add(key)

        logger.record("PERMISO", "Solicitando permiso USB único para dispositivo $key")
        val intent = Intent(ACTION_USB_PERMISSION).apply { setPackage(context.packageName) }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pendingIntent = PendingIntent.getBroadcast(context, 1001, intent, flags)
        runCatching { usbManager?.requestPermission(device, pendingIntent) }
    }

    private fun requestAccessoryPermissionOnce(accessory: UsbAccessory, forcePrompt: Boolean) {
        val key = "${accessory.manufacturer}:${accessory.model}:${accessory.serial}"
        if (!forcePrompt && !askedAccessoryKeys.add(key)) return
        if (forcePrompt) askedAccessoryKeys.add(key)

        logger.record("PERMISO", "Solicitando permiso USB único para accesorio $key")
        val intent = Intent(ACTION_USB_PERMISSION).apply { setPackage(context.packageName) }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pendingIntent = PendingIntent.getBroadcast(context, 1002, intent, flags)
        runCatching { usbManager?.requestPermission(accessory, pendingIntent) }
    }

    private fun openAccessoryChannel(accessory: UsbAccessory) {
        runCatching {
            val pfd = usbManager?.openAccessory(accessory)
                ?: throw IOException("El sistema no permitió abrir el descriptor de accesorio USB.")
            val transport = UsbAccessoryTransport(pfd)
            attachTransport(transport, UsbHardwareStatus.CONNECTED_ACCESSORY, "Conectado (Accesorio USB)")
        }.onFailure { err ->
            _connectionState.update {
                it.copy(
                    hardwareStatus = UsbHardwareStatus.UNSUPPORTED_OR_CHARGE_ONLY,
                    activeUsbModeLabel = "Error de enlace USB",
                    diagnosticMessage = "No se pudo abrir el canal de accesorio USB: ${err.message}"
                )
            }
        }
    }

    private suspend fun openHostDeviceChannel(device: UsbDevice) {
        val connection = usbManager?.openDevice(device)
        if (connection == null) {
            _connectionState.update {
                it.copy(
                    hardwareStatus = UsbHardwareStatus.UNSUPPORTED_OR_CHARGE_ONLY,
                    activeUsbModeLabel = "Sin acceso al dispositivo USB",
                    diagnosticMessage = "No fue posible abrir el puerto USB del otro teléfono."
                )
            }
            return
        }

        if (!AoaHandshake.isAoaDevice(device)) {
            isNegotiatingAoa.set(true)
            aoaGraceUntilMs = System.currentTimeMillis() + 4000L
            _connectionState.update {
                it.copy(
                    hardwareStatus = UsbHardwareStatus.CONNECTING_AOA,
                    activeUsbModeLabel = "Negociando enlace directo USB...",
                    diagnosticMessage = "Solicitando modo de datos directo (AOA) al otro teléfono."
                )
            }
            val switched = AoaHandshake.initiateAccessoryMode(connection)
            runCatching { connection.close() }
            if (!switched) {
                isNegotiatingAoa.set(false)
                aoaGraceUntilMs = 0L
                _connectionState.update {
                    it.copy(
                        hardwareStatus = UsbHardwareStatus.UNSUPPORTED_OR_CHARGE_ONLY,
                        activeUsbModeLabel = "Modo datos no disponible en este enlace",
                        diagnosticMessage = "El teléfono remoto no aceptó el protocolo directo AOA en su configuración USB actual. Cambia el modo USB del otro teléfono o invierte la orientación del cable USB-C."
                    )
                }
            } else {
                // Esperar re-enumeración AOA sin soltar el estado de conexión
                delay(1200)
                isNegotiatingAoa.set(false)
                refreshHardwareState()
            }
            return
        }

        val endpoints = findBulkEndpoints(device)
        if (endpoints == null) {
            runCatching { connection.close() }
            _connectionState.update {
                it.copy(
                    hardwareStatus = UsbHardwareStatus.UNSUPPORTED_OR_CHARGE_ONLY,
                    activeUsbModeLabel = "Sin canales Bulk USB",
                    diagnosticMessage = "El equipo conectado no expone canales de transferencia de alta velocidad."
                )
            }
            return
        }

        val (usbInterface, inEp, outEp) = endpoints
        if (!connection.claimInterface(usbInterface, true)) {
            runCatching { connection.close() }
            _connectionState.update {
                it.copy(
                    hardwareStatus = UsbHardwareStatus.UNSUPPORTED_OR_CHARGE_ONLY,
                    activeUsbModeLabel = "Interfaz USB ocupada",
                    diagnosticMessage = "Otra aplicación o servicio del sistema mantiene ocupado el puerto USB."
                )
            }
            return
        }

        val targetDeviceId = device.deviceId
        val transport = UsbHostTransport(
            connection = connection,
            usbInterface = usbInterface,
            inEndpoint = inEp,
            outEndpoint = outEp,
            isDeviceStillPresent = {
                usbManager?.deviceList?.values?.any { it.deviceId == targetDeviceId } == true
            }
        )
        attachTransport(transport, UsbHardwareStatus.CONNECTED_HOST, "Conectado (Host USB)")
    }

    private fun findBulkEndpoints(device: UsbDevice): Triple<UsbInterface, UsbEndpoint, UsbEndpoint>? {
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            var inEp: UsbEndpoint? = null
            var outEp: UsbEndpoint? = null
            for (j in 0 until iface.endpointCount) {
                val ep = iface.getEndpoint(j)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.direction == UsbConstants.USB_DIR_IN) inEp = ep
                    else if (ep.direction == UsbConstants.USB_DIR_OUT) outEp = ep
                }
            }
            if (inEp != null && outEp != null) {
                return Triple(iface, inEp, outEp)
            }
        }
        return null
    }

    private fun attachTransport(
        transport: UsbTransport,
        status: UsbHardwareStatus,
        label: String,
        initialAuthStatus: AuthorizationStatus? = null
    ) {
        reconnectJob?.cancel()
        reconnectJob = null
        closeTransportOnly()
        isNegotiatingAoa.set(false)
        aoaGraceUntilMs = 0L
        lastPongReceivedMs = System.currentTimeMillis()
        activeTransport = transport
        val mode = if (status == UsbHardwareStatus.CONNECTED_WIRELESS) {
            ConnectionMode.WIRELESS_LINK
        } else {
            ConnectionMode.USB_CABLE
        }
        val resolvedAuth = initialAuthStatus ?: if (mode == ConnectionMode.USB_CABLE) {
            AuthorizationStatus.AUTHORIZED
        } else {
            AuthorizationStatus.PENDING_LOCAL_APPROVAL
        }
        logger.record("ENLACE", "Canal abierto correctamente: $label (${transport.modeDescription})")

        _connectionState.update {
            it.copy(
                hardwareStatus = status,
                connectionMode = mode,
                usbPermissionPending = false,
                reconnectAttempt = 0,
                isChargeOnlyCable = false,
                activeUsbModeLabel = label,
                diagnosticMessage = null,
                authorizationStatus = resolvedAuth
            )
        }
        startReaderLoop(transport)
        startHeartbeatLoop(transport)
        sendHelloAndRoleWithRetry(transport)

        scope.launch {
            val settings = settingsDataStore.settingsFlow.first()
            if (mode == ConnectionMode.USB_CABLE) {
                _connectionState.update {
                    it.copy(
                        grantedPermissions = SessionPermissions(
                            allowFiles = true,
                            allowScreenShare = true,
                            allowRemoteControl = settings.allowRemoteControl
                        )
                    )
                }
            }
            if (settings.keepConnectionScreenOff && !_transferState.value.isActive) {
                CableTransferService.keepAliveLink(context, label)
            }
            if (settings.autoReconnectUsb && _transferState.value.cableInterrupted && _transferState.value.isActive) {
                delay(600)
                resumeTransfer()
            }
        }
    }

    /**
     * Latido de conexión cada 2 segundos; ante fallo intenta reconectar durante hasta 10 s antes de desconectar.
     */
    private fun startHeartbeatLoop(transport: UsbTransport) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (transport.isOpen && activeTransport === transport) {
                delay(2000L)
                val settings = runCatching { settingsDataStore.settingsFlow.first() }.getOrNull()
                if (settings?.keepAlivePingEnabled != true) continue
                if (_transferState.value.isActive) {
                    lastPongReceivedMs = System.currentTimeMillis()
                    continue
                }
                lastPingSentMs = System.currentTimeMillis()
                val writeOk = runCatching {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.PING,
                        ByteArray(0)
                    )
                }.isSuccess
                if (!writeOk) {
                    logger.record("LATIDO", "Fallo al enviar latido PING USB · iniciando reconexión")
                    handleConnectionLossDetected()
                    return@launch
                }
                val silenceMs = System.currentTimeMillis() - lastPongReceivedMs
                val timeoutMs = (settings.connectionTimeoutSeconds.coerceIn(5, 30)) * 1000L
                if (lastPongReceivedMs > 0L && silenceMs > timeoutMs) {
                    logger.record("LATIDO", "Tiempo de espera de latido excedido (${silenceMs}ms) · iniciando reconexión")
                    handleConnectionLossDetected()
                    return@launch
                }
            }
        }
    }

    fun sendManualPing() {
        val transport = activeTransport ?: return
        scope.launch {
            lastPingSentMs = System.currentTimeMillis()
            runCatching {
                CableProtocol.writePacket(
                    transport.outputStream,
                    CableProtocol.PacketType.PING,
                    ByteArray(0)
                )
            }
        }
    }

    fun setLocalRole(role: DeviceRole) {
        logger.record("ROL", "Rol local seleccionado: $role")
        _connectionState.update { current ->
            val conflict = current.peerRole != DeviceRole.NONE &&
                role != DeviceRole.NONE &&
                current.peerRole == role
            current.copy(localRole = role, roleConflict = conflict)
        }
        scope.launch {
            val transport = activeTransport ?: return@launch
            runCatching {
                CableProtocol.writePacket(
                    transport.outputStream,
                    CableProtocol.PacketType.ROLE_SYNC,
                    CableProtocol.encodeJson(CableProtocol.RolePayload(role))
                )
            }
        }
    }

    fun swapRoleOnConflict() {
        val opposite = when (_connectionState.value.localRole) {
            DeviceRole.SENDER -> DeviceRole.RECEIVER
            DeviceRole.RECEIVER -> DeviceRole.SENDER
            DeviceRole.NONE -> DeviceRole.SENDER
        }
        setLocalRole(opposite)
    }

    /**
     * Negociación inicial de modelo y rol con reintentos automáticos (hasta 5 intentos cada 1 s).
     */
    private fun sendHelloAndRoleWithRetry(transport: UsbTransport) {
        scope.launch {
            for (attempt in 1..5) {
                if (activeTransport !== transport || !transport.isOpen) return@launch
                val state = _connectionState.value
                val hello = CableProtocol.HelloPayload(
                    deviceModel = state.localModel,
                    role = state.localRole,
                    supportsAvc = screenCastEngine.supportsAvcHardwareOrSoftware()
                )
                runCatching {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.HELLO,
                        CableProtocol.encodeJson(hello)
                    )
                }
                if (_connectionState.value.peerModel != null) return@launch
                delay(1000L)
            }
        }
    }

    private fun startReaderLoop(transport: UsbTransport) {
        readerJob?.cancel()
        readerJob = scope.launch {
            try {
                while (true) {
                    val packet = CableProtocol.readPacket(transport.inputStream)
                    handleIncomingPacket(packet)
                }
            } catch (_: CancellationException) {
                // Cierre controlado
            } catch (err: Exception) {
                logger.record("LECTURA", "Lectura USB interrumpida: ${err.message}")
                handleConnectionLossDetected()
            }
        }
    }

    private suspend fun handleIncomingPacket(packet: CableProtocol.Packet) {
        when (packet.type) {
            CableProtocol.PacketType.HELLO -> {
                val hello = CableProtocol.decodeJson<CableProtocol.HelloPayload>(packet.payload)
                _connectionState.update { current ->
                    val conflict = current.localRole != DeviceRole.NONE &&
                        hello.role != DeviceRole.NONE &&
                        current.localRole == hello.role
                    current.copy(
                        peerModel = hello.deviceModel,
                        peerRole = hello.role,
                        roleConflict = conflict
                    )
                }
                _screenShareState.update { it.copy(peerDeviceName = hello.deviceModel) }
                // Responder con nuestro estado actual
                activeTransport?.let { transport ->
                    val local = _connectionState.value
                    runCatching {
                        CableProtocol.writePacket(
                            transport.outputStream,
                            CableProtocol.PacketType.ROLE_SYNC,
                            CableProtocol.encodeJson(CableProtocol.RolePayload(local.localRole))
                        )
                    }
                }
            }

            CableProtocol.PacketType.ROLE_SYNC -> {
                val rolePayload = CableProtocol.decodeJson<CableProtocol.RolePayload>(packet.payload)
                _connectionState.update { current ->
                    val conflict = current.localRole != DeviceRole.NONE &&
                        rolePayload.role != DeviceRole.NONE &&
                        current.localRole == rolePayload.role
                    current.copy(
                        peerRole = rolePayload.role,
                        roleConflict = conflict
                    )
                }
            }

            CableProtocol.PacketType.TRANSFER_CONTROL -> {
                val control = CableProtocol.decodeJson<CableProtocol.ControlPayload>(packet.payload)
                when (control.action) {
                    CableProtocol.ControlAction.PAUSE -> {
                        pauseRequested.set(true)
                        _transferState.update { it.copy(isPaused = true, speedBytesPerSec = 0L) }
                    }
                    CableProtocol.ControlAction.RESUME -> {
                        pauseRequested.set(false)
                        _transferState.update { it.copy(isPaused = false, cableInterrupted = false) }
                    }
                    CableProtocol.ControlAction.CANCEL -> {
                        cancelRequested.set(true)
                        handleIncomingCancel()
                    }
                    CableProtocol.ControlAction.SESSION_START -> {
                        _transferState.value = TransferSessionState(
                            isActive = true,
                            isReceiving = true,
                            isPaused = false,
                            isCompleted = false,
                            isCancelled = false,
                            items = emptyList()
                        )
                        CableTransferService.start(context, "Recibiendo archivos por cable USB...")
                    }
                    CableProtocol.ControlAction.SESSION_COMPLETE -> {
                        val currentItems = _transferState.value.items
                        _transferState.update {
                            it.copy(
                                isActive = false,
                                isCompleted = true,
                                speedBytesPerSec = 0L,
                                etaSeconds = 0L
                            )
                        }
                        CableTransferService.stop(context)
                        val settings = settingsDataStore.settingsFlow.first()
                        feedbackNotifier.notifyTransferCompleted(settings)
                        if (currentItems.isNotEmpty()) {
                            historyRepository.recordTransfer(
                                title = if (currentItems.size == 1) currentItems.first().name else "${currentItems.size} elementos recibidos",
                                type = if (currentItems.any { it.isApk }) "JUEGO" else "ARCHIVO",
                                direction = "RECIBIDO",
                                sizeBytes = currentItems.sumOf { it.totalBytes },
                                completed = true,
                                localPathOrUri = currentItems.firstOrNull()?.savedDisplayPath,
                                isApk = currentItems.any { it.isApk }
                            )
                        }
                    }
                }
            }

            CableProtocol.PacketType.FILE_META -> {
                val state = _connectionState.value
                val meta = CableProtocol.decodeJson<CableProtocol.FileMetaPayload>(packet.payload)
                if (!state.isAuthorizedSession || !state.grantedPermissions.allowFiles) {
                    activeTransport?.let { transport ->
                        val rejectAck = CableProtocol.FileAckPayload(
                            fileId = meta.fileId,
                            receivedBytes = 0L,
                            verified = false,
                            errorMessage = "Recepción de archivos no autorizada en esta sesión."
                        )
                        runCatching {
                            CableProtocol.writePacket(
                                transport.outputStream,
                                CableProtocol.PacketType.FILE_ACK,
                                CableProtocol.encodeJson(rejectAck)
                            )
                        }
                    }
                    logger.record("AUTORIZACION", "Archivo rechazado por falta de autorización: ${meta.fileName}")
                    return
                }
                prepareIncomingFile(meta)
            }

            CableProtocol.PacketType.FILE_CHUNK -> {
                val chunk = CableProtocol.decodeFileChunk(packet.payload)
                processIncomingChunk(chunk)
            }

            CableProtocol.PacketType.FILE_ACK -> {
                val ack = CableProtocol.decodeJson<CableProtocol.FileAckPayload>(packet.payload)
                ackConfirmations[ack.fileId] = ack
            }

            CableProtocol.PacketType.SCREEN_CONFIG -> {
                val state = _connectionState.value
                if (!state.isAuthorizedSession || !state.grantedPermissions.allowScreenShare) {
                    logger.record("AUTORIZACION", "Compartir pantalla bloqueado por permisos de sesión.")
                    return
                }
                val config = CableProtocol.decodeJson<CableProtocol.ScreenConfigPayload>(packet.payload)
                remoteWidth = config.width
                remoteHeight = config.height
                if (config.active) {
                    _screenShareState.update {
                        it.copy(
                            isViewingRemoteScreen = true,
                            isSharingLocalScreen = false,
                            statusNotice = null
                        )
                    }
                    remoteSurface?.let { surface ->
                        screenCastEngine.startReceiverDecoder(surface, remoteWidth, remoteHeight) { err ->
                            _screenShareState.update { it.copy(statusNotice = err) }
                        }
                    }
                } else {
                    screenCastEngine.stopReceiverDecoder()
                    _screenShareState.update {
                        it.copy(isViewingRemoteScreen = false, currentFps = 0)
                    }
                }
            }

            CableProtocol.PacketType.SCREEN_FRAME -> {
                val frame = CableProtocol.decodeScreenFrame(packet.payload)
                screenCastEngine.feedEncodedFrame(frame.flags, frame.ptsUs, frame.data)
            }

            CableProtocol.PacketType.PING -> {
                lastPongReceivedMs = System.currentTimeMillis()
                activeTransport?.let { transport ->
                    runCatching {
                        CableProtocol.writePacket(transport.outputStream, CableProtocol.PacketType.PONG, ByteArray(0))
                    }
                }
            }

            CableProtocol.PacketType.PONG -> {
                lastPongReceivedMs = System.currentTimeMillis()
                if (lastPingSentMs > 0L) {
                    val rtt = (System.currentTimeMillis() - lastPingSentMs).coerceAtLeast(1L)
                    _connectionState.update { it.copy(lastPingLatencyMs = rtt) }
                }
            }

            CableProtocol.PacketType.CLIPBOARD_SYNC -> {
                val clip = CableProtocol.decodeJson<CableProtocol.ClipboardPayload>(packet.payload)
                withContext(Dispatchers.Main) {
                    runCatching {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("CableLink RD", clip.text))
                    }
                }
                _clipboardState.update {
                    it.copy(lastReceivedText = clip.text, lastReceivedAtMillis = clip.timestampMillis)
                }
                logger.record("HERRAMIENTAS", "Portapapeles recibido por USB (${clip.text.length} caracteres)")
            }

            CableProtocol.PacketType.SYNC_INDEX_REQUEST -> {
                val items = mediaStorage.listExistingReceivedIndex()
                val response = CableProtocol.SyncIndexPayload(items)
                activeTransport?.let { transport ->
                    runCatching {
                        CableProtocol.writePacket(
                            transport.outputStream,
                            CableProtocol.PacketType.SYNC_INDEX_RESPONSE,
                            CableProtocol.encodeJson(response)
                        )
                    }
                }
            }

            CableProtocol.PacketType.SYNC_INDEX_RESPONSE -> {
                val payload = CableProtocol.decodeJson<CableProtocol.SyncIndexPayload>(packet.payload)
                pendingSyncIndexDeferred?.complete(payload.items)
            }

            CableProtocol.PacketType.SPEED_TEST_DATA -> {
                // Paquete de prueba de velocidad: leer secuencia (primeros 4B) y responder ACK inmediato
                val seq = if (packet.payload.size >= 4) {
                    java.nio.ByteBuffer.wrap(packet.payload, 0, 4).int
                } else 0
                val ack = CableProtocol.SpeedTestAckPayload(sequenceId = seq, bytesReceived = packet.payload.size)
                activeTransport?.let { transport ->
                    runCatching {
                        CableProtocol.writePacket(
                            transport.outputStream,
                            CableProtocol.PacketType.SPEED_TEST_ACK,
                            CableProtocol.encodeJson(ack)
                        )
                    }
                }
            }

            CableProtocol.PacketType.SPEED_TEST_ACK -> {
                val ack = CableProtocol.decodeJson<CableProtocol.SpeedTestAckPayload>(packet.payload)
                speedTestAcks.remove(ack.sequenceId)?.complete(ack)
            }

            CableProtocol.PacketType.REMOTE_COMMAND -> {
                val cmdPayload = CableProtocol.decodeJson<CableProtocol.RemoteCommandPayload>(packet.payload)
                val settings = settingsDataStore.settingsFlow.first()
                val conn = _connectionState.value
                val allowExec = settings.allowRemoteControl &&
                    conn.isAuthorizedSession &&
                    conn.grantedPermissions.allowRemoteControl
                val ack = withContext(Dispatchers.Main) {
                    remoteDeviceExecutor.execute(cmdPayload, allowExec)
                }
                val peerName = conn.peerModel ?: "Otro dispositivo"
                appendRemoteControlLog(
                    RemoteControlLogEntry(
                        id = cmdPayload.commandId,
                        command = cmdPayload.command,
                        direction = "RECIBIDO",
                        peerName = peerName,
                        timeLabel = currentTimeLabel(),
                        statusLabel = if (ack.executed) "EJECUTADO" else if (!allowExec) "BLOQUEADO" else "ERROR",
                        detail = ack.message
                    )
                )
                activeTransport?.let { transport ->
                    runCatching {
                        CableProtocol.writePacket(
                            transport.outputStream,
                            CableProtocol.PacketType.REMOTE_COMMAND_ACK,
                            CableProtocol.encodeJson(ack)
                        )
                    }
                }
            }

            CableProtocol.PacketType.REMOTE_COMMAND_ACK -> {
                val ack = CableProtocol.decodeJson<CableProtocol.RemoteCommandAckPayload>(packet.payload)
                ack.telemetry?.let { t ->
                    _peerTelemetry.value = PeerDeviceTelemetry(
                        deviceModel = t.deviceModel,
                        batteryPercent = t.batteryPercent,
                        isCharging = t.isCharging,
                        batteryTempC = t.batteryTempC,
                        freeStorageBytes = t.freeStorageBytes,
                        totalStorageBytes = t.totalStorageBytes,
                        mediaVolumePercent = t.mediaVolumePercent,
                        torchOn = t.torchOn,
                        updatedAtMillis = t.updatedAtMillis
                    )
                }
                _remoteControlLogs.update { list ->
                    list.map { entry ->
                        if (entry.id == ack.commandId) {
                            entry.copy(
                                statusLabel = if (ack.executed) "EJECUTADO" else "ERROR",
                                detail = ack.message
                            )
                        } else entry
                    }
                }
                logger.record("CONTROL", "Confirmación ACK (${ack.command.label}): ${ack.message}")
            }

            CableProtocol.PacketType.REMOTE_TELEMETRY -> {
                val t = CableProtocol.decodeJson<CableProtocol.RemoteTelemetryPayload>(packet.payload)
                _peerTelemetry.value = PeerDeviceTelemetry(
                    deviceModel = t.deviceModel,
                    batteryPercent = t.batteryPercent,
                    isCharging = t.isCharging,
                    batteryTempC = t.batteryTempC,
                    freeStorageBytes = t.freeStorageBytes,
                    totalStorageBytes = t.totalStorageBytes,
                    mediaVolumePercent = t.mediaVolumePercent,
                    torchOn = t.torchOn,
                    updatedAtMillis = t.updatedAtMillis
                )
            }

            CableProtocol.PacketType.QUICK_NOTE -> {
                val note = CableProtocol.decodeJson<CableProtocol.QuickNotePayload>(packet.payload)
                _quickNotes.update { list ->
                    (list + QuickNoteMessage(
                        id = note.id,
                        text = note.text,
                        fromLocal = false,
                        senderName = note.senderModel.ifBlank { _connectionState.value.peerModel ?: "Otro teléfono" },
                        timeLabel = currentTimeLabel()
                    )).takeLast(60)
                }
                logger.record("NOTAS", "Nota rápida recibida (${note.text.length} caracteres)")
            }

            CableProtocol.PacketType.PAIR_AUTH_REQUEST -> {
                val req = CableProtocol.decodeJson<CableProtocol.PairAuthRequestPayload>(packet.payload)
                val localPin = wirelessSyncEngine.wirelessState.value.pairingCode
                val pinMatches = req.pairingCode.isNotBlank() && req.pairingCode == localPin
                val requestedPerms = SessionPermissions(
                    allowFiles = req.requestFiles,
                    allowScreenShare = req.requestScreen,
                    allowRemoteControl = req.requestRemote
                )
                _pendingAuthRequest.value = PendingAuthorizationRequest(
                    requestId = req.requestId,
                    peerModel = req.deviceModel,
                    transportLabel = req.transportKind,
                    pairingCode = req.pairingCode,
                    requestedPermissions = requestedPerms,
                    codeMatched = pinMatches
                )
                _connectionState.update {
                    it.copy(
                        peerModel = req.deviceModel,
                        authorizationStatus = AuthorizationStatus.PENDING_LOCAL_APPROVAL
                    )
                }
                logger.record("AUTORIZACION", "Solicitud de enlace de ${req.deviceModel} (código ${req.pairingCode}, coincide=$pinMatches)")
            }

            CableProtocol.PacketType.PAIR_AUTH_RESPONSE -> {
                val resp = CableProtocol.decodeJson<CableProtocol.PairAuthResponsePayload>(packet.payload)
                if (resp.approved) {
                    val granted = SessionPermissions(
                        allowFiles = resp.grantedFiles,
                        allowScreenShare = resp.grantedScreen,
                        allowRemoteControl = resp.grantedRemote
                    )
                    _connectionState.update {
                        it.copy(
                            peerModel = resp.deviceModel.ifBlank { it.peerModel },
                            authorizationStatus = AuthorizationStatus.AUTHORIZED,
                            grantedPermissions = granted
                        )
                    }
                    logger.record("AUTORIZACION", "Sesión autorizada con ${resp.deviceModel} (${granted.activeCount} permisos)")
                } else {
                    _connectionState.update {
                        it.copy(authorizationStatus = AuthorizationStatus.REJECTED)
                    }
                    logger.record("AUTORIZACION", "Autorización rechazada: ${resp.reason}")
                    handleFinalDisconnect(resp.reason.ifBlank { "Autorización rechazada por el otro dispositivo" })
                }
            }
        }
    }

    private fun prepareIncomingFile(meta: CableProtocol.FileMetaPayload) {
        val partFile = mediaStorage.getTempPartFile(meta.fileId)
        val existingOffset = if (partFile.exists() && meta.resumeOffset > 0L) {
            minOf(partFile.length(), meta.resumeOffset)
        } else {
            if (partFile.exists()) partFile.delete()
            0L
        }
        val stream = FileOutputStream(partFile, existingOffset > 0L)
        incomingWriters[meta.fileId] = IncomingFileWriter(
            meta = meta,
            partFile = partFile,
            receivedBytes = existingOffset,
            outputStream = stream
        )
        _transferState.update { state ->
            val updated = state.items.filterNot { it.id == meta.fileId } + FileTransferProgress(
                id = meta.fileId,
                name = meta.fileName,
                categoryLabel = meta.categoryName,
                totalBytes = meta.totalBytes,
                transferredBytes = existingOffset,
                checksumSha256 = meta.sha256,
                isApk = meta.isApk,
                status = FileItemStatus.TRANSFERRING
            )
            state.copy(isActive = true, isReceiving = true, items = updated)
        }
    }

    private suspend fun processIncomingChunk(chunk: CableProtocol.DecodedFileChunk) {
        val writer = incomingWriters[chunk.fileId] ?: return
        writer.outputStream?.write(chunk.data)
        writer.receivedBytes += chunk.data.size

        _transferState.update { state ->
            val newItems = state.items.map { item ->
                if (item.id == chunk.fileId) {
                    item.copy(
                        transferredBytes = writer.receivedBytes,
                        status = FileItemStatus.TRANSFERRING
                    )
                } else item
            }
            state.copy(items = newItems)
        }

        if (writer.receivedBytes >= writer.meta.totalBytes) {
            runCatching { writer.outputStream?.flush() }
            runCatching { writer.outputStream?.close() }
            writer.outputStream = null

            val verified = if (writer.meta.sha256 == "SKIP") {
                true
            } else {
                val actualSha = writer.partFile.inputStream().use { CableProtocol.computeSha256(it) }
                actualSha.equals(writer.meta.sha256, ignoreCase = true)
            }
            var savedPath: String? = null
            if (verified) {
                val settings = settingsDataStore.settingsFlow.first()
                savedPath = mediaStorage.finalizeReceivedFile(
                    partFile = writer.partFile,
                    fileName = writer.meta.fileName,
                    mimeType = writer.meta.mimeType,
                    relativeSubPath = writer.meta.relativeSubPath,
                    destinationFolder = settings.destinationFolderName,
                    isApk = writer.meta.isApk
                )
            }

            _transferState.update { state ->
                val newItems = state.items.map { item ->
                    if (item.id == chunk.fileId) {
                        item.copy(
                            transferredBytes = writer.meta.totalBytes,
                            checksumVerified = verified,
                            savedDisplayPath = savedPath,
                            status = if (verified) FileItemStatus.VERIFIED else FileItemStatus.ERROR
                        )
                    } else item
                }
                state.copy(items = newItems)
            }

            activeTransport?.let { transport ->
                val ack = CableProtocol.FileAckPayload(
                    fileId = chunk.fileId,
                    receivedBytes = writer.receivedBytes,
                    verified = verified,
                    errorMessage = if (verified) null else "La suma de comprobación SHA-256 no coincide"
                )
                runCatching {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.FILE_ACK,
                        CableProtocol.encodeJson(ack)
                    )
                }
            }
            incomingWriters.remove(chunk.fileId)
        }
    }

    /**
     * Inicia el envío real por bloques de 64 KB con verificación SHA-256 hacia el otro teléfono.
     */
    fun startTransfer(candidates: List<TransferCandidate>) {
        if (candidates.isEmpty()) return
        lastCandidatesToSend = candidates
        pauseRequested.set(false)
        cancelRequested.set(false)
        ackConfirmations.clear()

        val initialProgress = candidates.map { item ->
            FileTransferProgress(
                id = item.id,
                name = item.name,
                categoryLabel = item.category.label,
                totalBytes = item.sizeBytes,
                transferredBytes = 0L,
                isApk = item.isApk,
                status = FileItemStatus.PENDING
            )
        }

        _transferState.value = TransferSessionState(
            isActive = true,
            isReceiving = false,
            isPaused = false,
            isCompleted = false,
            isCancelled = false,
            cableInterrupted = false,
            items = initialProgress
        )

        CableTransferService.start(context, "Preparando transferencia por cable USB...")
        launchTransferCoroutine(resumeFromOffsets = false)
    }

    fun pauseTransfer() {
        pauseRequested.set(true)
        _transferState.update { it.copy(isPaused = true, speedBytesPerSec = 0L) }
        CableTransferService.updateProgress(
            context,
            _transferState.value.percentInt,
            0L,
            paused = true
        )
        scope.launch {
            activeTransport?.let { transport ->
                runCatching {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.TRANSFER_CONTROL,
                        CableProtocol.encodeJson(CableProtocol.ControlPayload(CableProtocol.ControlAction.PAUSE))
                    )
                }
            }
        }
    }

    fun resumeTransfer() {
        if (!_connectionState.value.isDataChannelReady) {
            _transferState.update {
                it.copy(errorMessage = "Conecta el cable USB entre ambos teléfonos antes de reanudar.")
            }
            return
        }
        pauseRequested.set(false)
        _transferState.update {
            it.copy(isPaused = false, cableInterrupted = false, errorMessage = null)
        }
        if (senderJob?.isActive != true && lastCandidatesToSend.isNotEmpty()) {
            launchTransferCoroutine(resumeFromOffsets = true)
        }
        scope.launch {
            activeTransport?.let { transport ->
                runCatching {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.TRANSFER_CONTROL,
                        CableProtocol.encodeJson(CableProtocol.ControlPayload(CableProtocol.ControlAction.RESUME))
                    )
                }
            }
        }
    }

    fun cancelTransfer() {
        cancelRequested.set(true)
        pauseRequested.set(false)
        senderJob?.cancel()
        CableTransferService.stop(context)

        val currentItems = _transferState.value.items
        _transferState.update {
            it.copy(
                isActive = false,
                isPaused = false,
                isCancelled = true,
                speedBytesPerSec = 0L,
                etaSeconds = 0L
            )
        }

        scope.launch {
            activeTransport?.let { transport ->
                runCatching {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.TRANSFER_CONTROL,
                        CableProtocol.encodeJson(CableProtocol.ControlPayload(CableProtocol.ControlAction.CANCEL))
                    )
                }
            }
            if (currentItems.isNotEmpty()) {
                historyRepository.recordTransfer(
                    title = if (currentItems.size == 1) currentItems.first().name else "${currentItems.size} elementos",
                    type = if (currentItems.any { it.isApk }) "JUEGO" else "ARCHIVO",
                    direction = if (_transferState.value.isReceiving) "RECIBIDO" else "ENVIADO",
                    sizeBytes = currentItems.sumOf { it.totalBytes },
                    completed = false
                )
            }
        }
    }

    private fun launchTransferCoroutine(resumeFromOffsets: Boolean) {
        senderJob?.cancel()
        senderJob = scope.launch {
            val transport = activeTransport
            if (transport == null) {
                _transferState.update {
                    it.copy(
                        isPaused = true,
                        cableInterrupted = true,
                        errorMessage = "No hay enlace USB activo entre los teléfonos. Conecta el cable y pulsa Reanudar."
                    )
                }
                return@launch
            }

            try {
                CableProtocol.writePacket(
                    transport.outputStream,
                    CableProtocol.PacketType.TRANSFER_CONTROL,
                    CableProtocol.encodeJson(
                        CableProtocol.ControlPayload(
                            action = CableProtocol.ControlAction.SESSION_START,
                            totalFiles = lastCandidatesToSend.size,
                            totalBytes = lastCandidatesToSend.sumOf { it.sizeBytes }
                        )
                    )
                )

                val currentSettings = settingsDataStore.settingsFlow.first()
                val resolvedKb = if (currentSettings.usbChunkSizeKb <= 0) {
                    if (_connectionState.value.hardwareStatus == UsbHardwareStatus.CONNECTED_HOST) 128 else 64
                } else {
                    currentSettings.usbChunkSizeKb
                }
                val chunkSize = (resolvedKb * 1024).coerceIn(32 * 1024, 128 * 1024)
                val buffer = ByteArray(chunkSize)
                var windowStartMs = System.currentTimeMillis()
                var windowBytes = 0L

                for (candidate in lastCandidatesToSend) {
                    if (cancelRequested.get()) break

                    val existingItem = _transferState.value.items.firstOrNull { it.id == candidate.id }
                    if (resumeFromOffsets && existingItem?.status == FileItemStatus.VERIFIED) {
                        continue
                    }

                    val startOffset = if (resumeFromOffsets) existingItem?.transferredBytes ?: 0L else 0L
                    val sha256 = if (currentSettings.verifySha256) {
                        mediaStorage.openCandidateInputStream(candidate.uriString)?.use {
                            CableProtocol.computeSha256(it)
                        } ?: throw IOException("No se pudo leer el archivo ${candidate.name}")
                    } else {
                        "SKIP"
                    }

                    val meta = CableProtocol.FileMetaPayload(
                        fileId = candidate.id,
                        fileName = candidate.name,
                        categoryName = candidate.category.label,
                        relativeSubPath = candidate.relativeSubPath,
                        mimeType = candidate.mimeType,
                        totalBytes = candidate.sizeBytes,
                        sha256 = sha256,
                        isApk = candidate.isApk,
                        resumeOffset = startOffset
                    )

                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.FILE_META,
                        CableProtocol.encodeJson(meta)
                    )

                    var sentBytes = startOffset
                    mediaStorage.openCandidateInputStream(candidate.uriString)?.use { input ->
                        if (startOffset > 0L) {
                            var toSkip = startOffset
                            while (toSkip > 0L) {
                                val skipped = input.skip(toSkip)
                                if (skipped <= 0L) break
                                toSkip -= skipped
                            }
                        }

                        while (true) {
                            if (cancelRequested.get()) break
                            while (pauseRequested.get() && !cancelRequested.get()) {
                                _transferState.update { state ->
                                    state.copy(
                                        isPaused = true,
                                        items = state.items.map {
                                            if (it.id == candidate.id) it.copy(status = FileItemStatus.PAUSED) else it
                                        }
                                    )
                                }
                                delay(200)
                            }
                            if (cancelRequested.get()) break

                            val read = input.read(buffer)
                            if (read <= 0) break

                            val chunkPayload = CableProtocol.encodeFileChunk(candidate.id, sentBytes, buffer, read)
                            CableProtocol.writePacket(
                                transport.outputStream,
                                CableProtocol.PacketType.FILE_CHUNK,
                                chunkPayload
                            )

                            sentBytes += read
                            windowBytes += read

                            val now = System.currentTimeMillis()
                            val elapsedMs = (now - windowStartMs).coerceAtLeast(1L)
                            val speed = if (elapsedMs >= 450L) {
                                val bps = (windowBytes * 1000L) / elapsedMs
                                windowStartMs = now
                                windowBytes = 0L
                                bps
                            } else {
                                _transferState.value.speedBytesPerSec
                            }

                            val remainingBytes = (_transferState.value.totalBytes - (_transferState.value.transferredBytes + read)).coerceAtLeast(0L)
                            val eta = if (speed > 0L) remainingBytes / speed else 0L

                            _transferState.update { state ->
                                state.copy(
                                    isPaused = false,
                                    speedBytesPerSec = speed,
                                    etaSeconds = eta,
                                    items = state.items.map { item ->
                                        if (item.id == candidate.id) {
                                            item.copy(
                                                transferredBytes = sentBytes,
                                                checksumSha256 = sha256,
                                                status = FileItemStatus.TRANSFERRING
                                            )
                                        } else item
                                    }
                                )
                            }
                            CableTransferService.updateProgress(
                                context,
                                _transferState.value.percentInt,
                                speed,
                                paused = false
                            )
                        }
                    }

                    if (cancelRequested.get()) break

                    // Esperar confirmación de llegada SHA-256 desde el teléfono receptor (máx 10s)
                    var ack: CableProtocol.FileAckPayload? = null
                    repeat(100) {
                        ack = ackConfirmations[candidate.id]
                        if (ack != null) return@repeat
                        delay(100)
                    }

                    val confirmed = ack?.verified == true
                    _transferState.update { state ->
                        state.copy(
                            items = state.items.map { item ->
                                if (item.id == candidate.id) {
                                    item.copy(
                                        transferredBytes = candidate.sizeBytes,
                                        checksumVerified = confirmed,
                                        status = if (confirmed) FileItemStatus.VERIFIED else FileItemStatus.ERROR
                                    )
                                } else item
                            }
                        )
                    }
                }

                if (!cancelRequested.get()) {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.TRANSFER_CONTROL,
                        CableProtocol.encodeJson(CableProtocol.ControlPayload(CableProtocol.ControlAction.SESSION_COMPLETE))
                    )
                    _transferState.update {
                        it.copy(
                            isActive = false,
                            isCompleted = true,
                            speedBytesPerSec = 0L,
                            etaSeconds = 0L
                        )
                    }
                    CableTransferService.stop(context)
                    val settings = settingsDataStore.settingsFlow.first()
                    feedbackNotifier.notifyTransferCompleted(settings)
                    historyRepository.recordTransfer(
                        title = if (lastCandidatesToSend.size == 1) lastCandidatesToSend.first().name else "${lastCandidatesToSend.size} elementos",
                        type = if (lastCandidatesToSend.any { it.isApk }) "JUEGO" else "ARCHIVO",
                        direction = "ENVIADO",
                        sizeBytes = lastCandidatesToSend.sumOf { it.sizeBytes },
                        completed = true
                    )
                }
            } catch (_: CancellationException) {
                // Cancelado por usuario
            } catch (io: Exception) {
                pauseRequested.set(true)
                _transferState.update {
                    it.copy(
                        isPaused = true,
                        cableInterrupted = true,
                        speedBytesPerSec = 0L,
                        errorMessage = "Cable desconectado o enlace interrumpido: ${io.message ?: "se pausó para no perder el progreso"}"
                    )
                }
                CableTransferService.updateProgress(context, _transferState.value.percentInt, 0L, paused = true)
            }
        }
    }

    private fun handleIncomingCancel() {
        incomingWriters.values.forEach { writer ->
            runCatching { writer.outputStream?.close() }
        }
        incomingWriters.clear()
        CableTransferService.stop(context)
        _transferState.update {
            it.copy(
                isActive = false,
                isCancelled = true,
                speedBytesPerSec = 0L,
                etaSeconds = 0L
            )
        }
    }

    /**
     * Asocia la superficie de video H.264 del receptor cuando el usuario abre la pantalla Compartir Pantalla.
     */
    fun attachRemoteVideoSurface(surface: Surface?) {
        remoteSurface = surface
        if (surface != null && _screenShareState.value.isViewingRemoteScreen) {
            screenCastEngine.startReceiverDecoder(surface, remoteWidth, remoteHeight) { err ->
                _screenShareState.update { it.copy(statusNotice = err) }
            }
        } else if (surface == null) {
            screenCastEngine.stopReceiverDecoder()
        }
    }

    fun sendScreenShareConfig(active: Boolean, quality: ScreenQuality) {
        _screenShareState.update {
            it.copy(
                isSharingLocalScreen = active,
                quality = quality,
                currentFps = if (active) quality.fps else 0,
                statusNotice = null
            )
        }
        scope.launch {
            activeTransport?.let { transport ->
                val cfg = CableProtocol.ScreenConfigPayload(
                    active = active,
                    width = quality.width,
                    height = quality.height,
                    qualityName = quality.label
                )
                runCatching {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.SCREEN_CONFIG,
                        CableProtocol.encodeJson(cfg)
                    )
                }
            }
            if (!active) {
                historyRepository.recordTransfer(
                    title = "Pantalla en vivo (${quality.label})",
                    type = "PANTALLA",
                    direction = "ENVIADO",
                    sizeBytes = 0L,
                    completed = true
                )
            }
        }
    }

    fun sendEncodedScreenFrame(flags: Int, ptsUs: Long, data: ByteArray) {
        val transport = activeTransport ?: return
        scope.launch {
            runCatching {
                val payload = CableProtocol.encodeScreenFrame(flags, ptsUs, data)
                CableProtocol.writePacket(
                    transport.outputStream,
                    CableProtocol.PacketType.SCREEN_FRAME,
                    payload
                )
            }.onFailure {
                _screenShareState.update {
                    it.copy(
                        isSharingLocalScreen = false,
                        statusNotice = "Se interrumpió el cable durante la transmisión de pantalla."
                    )
                }
                screenCastEngine.stopSenderEncoding()
            }
        }
    }

    fun setScreenQuality(quality: ScreenQuality) {
        _screenShareState.update { it.copy(quality = quality) }
    }

    fun toggleScreenFullscreen() {
        _screenShareState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun updateScreenElapsedSeconds(seconds: Long) {
        _screenShareState.update { it.copy(elapsedSeconds = seconds) }
    }

    fun setScreenStatusNotice(notice: String?) {
        _screenShareState.update { it.copy(statusNotice = notice) }
    }

    fun clearTransferCompletedFlag() {
        _transferState.value = TransferSessionState()
    }

    /**
     * Cuando falla un latido o lectura, intenta reconectar durante 10 s mostrando «Reconectando…»
     * antes de declarar desconexión definitiva.
     */
    private fun handleConnectionLossDetected() {
        if (reconnectJob?.isActive == true) return
        closeTransportOnly()
        screenCastEngine.stopSenderEncoding()
        screenCastEngine.stopReceiverDecoder()

        if (_transferState.value.isActive) {
            pauseRequested.set(true)
            _transferState.update {
                it.copy(
                    isPaused = true,
                    cableInterrupted = true,
                    speedBytesPerSec = 0L,
                    errorMessage = "Enlace USB interrumpido: intentando reconectar automáticamente…"
                )
            }
            CableTransferService.updateProgress(context, _transferState.value.percentInt, 0L, paused = true)
        }

        if (_connectionState.value.connectionMode == ConnectionMode.WIRELESS_LINK) {
            handleFinalDisconnect("Enlace inalámbrico desconectado")
            return
        }

        reconnectJob = scope.launch {
            val settings = runCatching { settingsDataStore.settingsFlow.first() }.getOrNull()
            val shouldReconnect = settings?.autoReconnectUsb != false
            val maxWindowMs = ((settings?.connectionTimeoutSeconds ?: 10).coerceIn(5, 30)) * 1000L

            if (!shouldReconnect) {
                handleFinalDisconnect("Cable desconectado")
                return@launch
            }

            val startMs = System.currentTimeMillis()
            var attempt = 0
            while (System.currentTimeMillis() - startMs < maxWindowMs) {
                attempt++
                _connectionState.update {
                    it.copy(
                        hardwareStatus = UsbHardwareStatus.RECONNECTING,
                        reconnectAttempt = attempt,
                        activeUsbModeLabel = "Reconectando…",
                        diagnosticMessage = "Intentando recuperar el canal USB ($attempt)…"
                    )
                }
                if (!_transferState.value.isActive) {
                    CableTransferService.notifyReconnecting(context, attempt)
                }

                val manager = usbManager
                val acc = runCatching { manager?.accessoryList?.firstOrNull() }.getOrNull()
                if (manager != null && acc != null && manager.hasPermission(acc)) {
                    openAccessoryChannel(acc)
                    if (activeTransport?.isOpen == true) return@launch
                }
                val dev = runCatching { manager?.deviceList?.values?.firstOrNull() }.getOrNull()
                if (manager != null && dev != null && manager.hasPermission(dev) && AoaHandshake.isAoaDevice(dev)) {
                    openHostDeviceChannel(dev)
                    if (activeTransport?.isOpen == true) return@launch
                }
                delay(700L)
            }
            handleFinalDisconnect("Cable desconectado")
        }
    }

    private fun handleFinalDisconnect(reasonLabel: String) {
        reconnectJob?.cancel()
        reconnectJob = null
        closeTransportOnly()
        screenCastEngine.stopSenderEncoding()
        screenCastEngine.stopReceiverDecoder()
        _pendingAuthRequest.value = null
        if (_transferState.value.isActive) {
            pauseRequested.set(true)
            _transferState.update {
                it.copy(
                    isPaused = true,
                    cableInterrupted = true,
                    speedBytesPerSec = 0L,
                    errorMessage = "Enlace interrumpido. Vuelve a enlazar por USB o Wi-Fi para reanudar sin empezar de cero."
                )
            }
            CableTransferService.updateProgress(context, _transferState.value.percentInt, 0L, paused = true)
        } else {
            CableTransferService.stop(context)
        }
        _screenShareState.update {
            it.copy(isSharingLocalScreen = false, isViewingRemoteScreen = false, currentFps = 0)
        }
        _connectionState.update {
            it.copy(
                hardwareStatus = UsbHardwareStatus.DISCONNECTED,
                connectionMode = ConnectionMode.NONE,
                peerModel = null,
                peerRole = DeviceRole.NONE,
                roleConflict = false,
                reconnectAttempt = 0,
                lastPingLatencyMs = null,
                authorizationStatus = AuthorizationStatus.NONE,
                activeUsbModeLabel = reasonLabel,
                diagnosticMessage = "Sin enlace activo. Conecta un cable USB-C o sincroniza ambos teléfonos por Wi-Fi."
            )
        }
    }

    private fun closeTransportOnly() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        readerJob?.cancel()
        readerJob = null
        runCatching { activeTransport?.close() }
        activeTransport = null
    }

    /**
     * Envía texto o enlace del portapapeles al otro teléfono por el mismo canal USB.
     */
    suspend fun sendSharedClipboard(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return false
        val transport = activeTransport ?: return false
        val payload = CableProtocol.ClipboardPayload(clean, System.currentTimeMillis())
        return runCatching {
            CableProtocol.writePacket(
                transport.outputStream,
                CableProtocol.PacketType.CLIPBOARD_SYNC,
                CableProtocol.encodeJson(payload)
            )
            _clipboardState.update { it.copy(lastSentText = clean) }
            logger.record("HERRAMIENTAS", "Portapapeles enviado por USB (${clean.length} caracteres)")
            true
        }.getOrDefault(false)
    }

    /**
     * Solicita al teléfono receptor el índice de archivos existentes para filtrar «Solo lo nuevo».
     */
    suspend fun fetchPeerSyncIndex(timeoutMs: Long = 8000L): List<CableProtocol.SyncIndexItem>? {
        val transport = activeTransport ?: return null
        val deferred = CompletableDeferred<List<CableProtocol.SyncIndexItem>>()
        pendingSyncIndexDeferred = deferred
        val sent = runCatching {
            CableProtocol.writePacket(
                transport.outputStream,
                CableProtocol.PacketType.SYNC_INDEX_REQUEST,
                ByteArray(0)
            )
        }.isSuccess
        if (!sent) {
            pendingSyncIndexDeferred = null
            return null
        }
        return withTimeoutOrNull(timeoutMs) { deferred.await() }.also {
            pendingSyncIndexDeferred = null
        }
    }

    /**
     * Ejecuta una prueba real de rendimiento (4 MB) sobre el canal USB ya conectado.
     */
    suspend fun runCableSpeedTest(): SpeedTestResult {
        val transport = activeTransport ?: return SpeedTestResult(
            verdict = "Conecta el cable USB entre ambos teléfonos para medir la velocidad real."
        ).also { _speedTestState.value = it }

        _speedTestState.value = SpeedTestResult(
            isRunning = true,
            verdict = "Transfiriendo bloques de prueba por el cable…"
        )
        logger.record("VELOCIDAD", "Iniciando prueba de velocidad USB (4 MB)")

        val totalPackets = 64
        val blockSize = 64 * 1024
        val startMs = System.currentTimeMillis()
        var totalSent = 0L

        for (seq in 1..totalPackets) {
            val payload = ByteArray(blockSize)
            java.nio.ByteBuffer.wrap(payload, 0, 4).putInt(seq)
            val ackDeferred = CompletableDeferred<CableProtocol.SpeedTestAckPayload>()
            speedTestAcks[seq] = ackDeferred

            val writeOk = runCatching {
                CableProtocol.writePacket(
                    transport.outputStream,
                    CableProtocol.PacketType.SPEED_TEST_DATA,
                    payload
                )
            }.isSuccess

            if (!writeOk) {
                speedTestAcks.remove(seq)
                val fail = SpeedTestResult(
                    isRunning = false,
                    verdict = "Error de escritura USB durante la prueba. Revisa el conector o cambia de cable."
                )
                _speedTestState.value = fail
                return fail
            }

            val ack = withTimeoutOrNull(4000L) { ackDeferred.await() }
            speedTestAcks.remove(seq)
            if (ack == null) {
                val timeoutResult = SpeedTestResult(
                    isRunning = false,
                    verdict = "El otro teléfono no confirmó el paquete de prueba a tiempo."
                )
                _speedTestState.value = timeoutResult
                return timeoutResult
            }
            totalSent += blockSize
        }

        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        val mbPerSec = (totalSent.toDouble() / (1024.0 * 1024.0)) / (elapsedMs.toDouble() / 1000.0)
        val rtt = _connectionState.value.lastPingLatencyMs
        val verdict = when {
            mbPerSec >= 35.0 -> "Excelente (USB 3.x de alta velocidad · ideal para videos 4K y apps)"
            mbPerSec >= 12.0 -> "Buena (USB 2.0 rápido · estable para archivos y pantalla)"
            mbPerSec >= 4.0 -> "Aceptable (cable USB estándar · funciona sin cortes)"
            else -> "Lenta · prueba con otro cable USB-C de datos más corto"
        }

        val finalResult = SpeedTestResult(
            isRunning = false,
            mbPerSec = mbPerSec,
            bytesTransferred = totalSent,
            durationMs = elapsedMs,
            rttMs = rtt,
            verdict = verdict
        )
        _speedTestState.value = finalResult
        logger.record("VELOCIDAD", "Resultado prueba USB: %.1f MB/s en ${elapsedMs}ms".format(mbPerSec))
        return finalResult
    }

    /**
     * Comprueba de forma real si el cable conectado soporta líneas de datos o es solo de carga.
     */
    fun inspectCable(): CableInspectionResult {
        val devices = runCatching { usbManager?.deviceList?.values?.toList() }.getOrNull().orEmpty()
        val accessories = runCatching { usbManager?.accessoryList?.toList() }.getOrNull().orEmpty()

        return when {
            activeTransport?.isOpen == true -> CableInspectionResult(
                statusTitle = "Cable apto para datos · Enlace activo",
                detail = "Modo actual: ${activeTransport?.modeDescription}. Transferencia bidireccional verificada.",
                isDataCapable = true,
                isChargeOnly = false
            )
            accessories.isNotEmpty() || devices.isNotEmpty() -> CableInspectionResult(
                statusTitle = "Cable de datos detectado",
                detail = "El sistema detectó enumeración USB real (${devices.size} Host, ${accessories.size} Accesorio). Concede el permiso si aparece en pantalla.",
                isDataCapable = true,
                isChargeOnly = false
            )
            lastUsbStateConnected && !lastUsbStateConfigured && !lastUsbHostConnected -> CableInspectionResult(
                statusTitle = "Este cable solo carga: cambia de cable para pasar archivos",
                detail = "Se detectó alimentación eléctrica USB, pero no hay configuración de líneas de datos ni enumeración OTG.",
                isDataCapable = false,
                isChargeOnly = true
            )
            lastUsbStateConnected || lastUsbHostConnected -> CableInspectionResult(
                statusTitle = "Cable conectado · esperando respuesta del otro teléfono",
                detail = "Hay señal física USB. Abre CABLELINK RD en el otro teléfono y confirma que esté en modo transferencia de datos.",
                isDataCapable = true,
                isChargeOnly = false
            )
            else -> CableInspectionResult(
                statusTitle = "No hay ningún cable USB conectado",
                detail = "Conecta ambos teléfonos con un cable USB-C a USB-C o adaptador OTG y pulsa de nuevo.",
                isDataCapable = false,
                isChargeOnly = false
            )
        }
    }

    /**
     * Recopila información real del hardware USB y almacenamiento para la pantalla Herramientas.
     */
    fun collectUsbDiagnostics(): com.example.model.UsbDiagnosticSnapshot {
        val pm = context.packageManager
        val supportsHost = pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_USB_HOST)
        val supportsAccessory = pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_USB_ACCESSORY)
        val devices = runCatching { usbManager?.deviceList?.values?.toList() }.getOrNull().orEmpty()
        val accessories = runCatching { usbManager?.accessoryList?.toList() }.getOrNull().orEmpty()

        val devSummary = if (devices.isEmpty()) {
            "Ningún dispositivo USB Host detectado"
        } else {
            devices.joinToString("\n") { d ->
                "VID:0x${d.vendorId.toString(16)} PID:0x${d.productId.toString(16)} · Interfaces: ${d.interfaceCount}"
            }
        }
        val accSummary = if (accessories.isEmpty()) {
            "Ningún accesorio AOA detectado"
        } else {
            accessories.joinToString("\n") { a ->
                "${a.manufacturer ?: "Android"} ${a.model ?: "Accesorio"}"
            }
        }

        val stat = android.os.StatFs(android.os.Environment.getDataDirectory().path)
        val freeBytes = stat.availableBytes
        val totalBytes = stat.totalBytes

        val tempDir = File(context.filesDir, "partial_transfers")
        val partialBytes = tempDir.listFiles()?.sumOf { it.length() } ?: 0L

        return com.example.model.UsbDiagnosticSnapshot(
            supportsUsbHost = supportsHost,
            supportsUsbAccessory = supportsAccessory,
            supportsAvcCodec = screenCastEngine.supportsAvcHardwareOrSoftware(),
            attachedDeviceSummary = devSummary,
            attachedAccessorySummary = accSummary,
            transportMode = activeTransport?.modeDescription ?: "Inactivo",
            lastPingMs = _connectionState.value.lastPingLatencyMs,
            freeStorageBytes = freeBytes,
            totalStorageBytes = totalBytes,
            partialTempBytes = partialBytes
        )
    }

    fun clearPartialTempFiles(): Long {
        val tempDir = File(context.filesDir, "partial_transfers")
        val freed = tempDir.listFiles()?.sumOf { file ->
            val len = file.length()
            if (file.delete()) len else 0L
        } ?: 0L
        val cacheFreed = context.cacheDir.listFiles()?.sumOf { file ->
            val len = if (file.isFile) file.length() else 0L
            if (file.isFile && file.delete()) len else 0L
        } ?: 0L
        return freed + cacheFreed
    }

    /**
     * Envía un comando real y auditable al otro teléfono conectado por USB y registra el ACK.
     */
    suspend fun sendRemoteCommand(
        command: RemoteCommandType,
        argument: String = ""
    ): Boolean {
        val transport = activeTransport ?: return false
        val commandId = UUID.randomUUID().toString().take(8)
        val peerName = _connectionState.value.peerModel ?: "Otro dispositivo"
        val payload = CableProtocol.RemoteCommandPayload(
            commandId = commandId,
            command = command,
            argument = argument,
            sentAtMillis = System.currentTimeMillis()
        )
        appendRemoteControlLog(
            RemoteControlLogEntry(
                id = commandId,
                command = command,
                direction = "ENVIADO",
                peerName = peerName,
                timeLabel = currentTimeLabel(),
                statusLabel = "PENDIENTE",
                detail = if (argument.isNotBlank()) "Argumento: $argument" else "Esperando confirmación del dispositivo..."
            )
        )
        val ok = runCatching {
            CableProtocol.writePacket(
                transport.outputStream,
                CableProtocol.PacketType.REMOTE_COMMAND,
                CableProtocol.encodeJson(payload)
            )
            true
        }.getOrDefault(false)

        if (!ok) {
            _remoteControlLogs.update { list ->
                list.map {
                    if (it.id == commandId) it.copy(statusLabel = "ERROR", detail = "No se pudo escribir en el canal USB.")
                    else it
                }
            }
        }
        logger.record("CONTROL", "Comando enviado [${command.label}] id=$commandId ok=$ok")
        return ok
    }

    /**
     * Envía una nota o mensaje rápido por el enlace USB directo (sin internet).
     */
    suspend fun sendQuickNote(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return false
        val transport = activeTransport ?: return false
        val id = UUID.randomUUID().toString().take(8)
        val localModel = _connectionState.value.localModel
        val payload = CableProtocol.QuickNotePayload(
            id = id,
            text = clean,
            senderModel = localModel,
            sentAtMillis = System.currentTimeMillis()
        )
        val ok = runCatching {
            CableProtocol.writePacket(
                transport.outputStream,
                CableProtocol.PacketType.QUICK_NOTE,
                CableProtocol.encodeJson(payload)
            )
            true
        }.getOrDefault(false)

        if (ok) {
            _quickNotes.update { list ->
                (list + QuickNoteMessage(
                    id = id,
                    text = clean,
                    fromLocal = true,
                    senderName = localModel,
                    timeLabel = currentTimeLabel()
                )).takeLast(60)
            }
            logger.record("NOTAS", "Nota rápida enviada por USB (${clean.length} caracteres)")
        }
        return ok
    }

    fun clearRemoteControlLogs() {
        _remoteControlLogs.value = emptyList()
    }

    fun clearQuickNotes() {
        _quickNotes.value = emptyList()
    }

    /**
     * Activa el modo visible sin cable (Wi-Fi / Zona Wi-Fi) para recibir solicitud de sincronización.
     */
    fun startWirelessHosting() {
        val localModel = _connectionState.value.localModel
        wirelessSyncEngine.startHosting(localModel) { incomingSocket ->
            val remoteIp = incomingSocket.inetAddress?.hostAddress ?: "Wi-Fi"
            val transport = WifiSocketTransport(
                socket = incomingSocket,
                modeDescription = "Wi-Fi Directo ($remoteIp)"
            )
            attachTransport(
                transport = transport,
                status = UsbHardwareStatus.CONNECTED_WIRELESS,
                label = "Sin cable · Wi-Fi ($remoteIp)",
                initialAuthStatus = AuthorizationStatus.PENDING_LOCAL_APPROVAL
            )
        }
    }

    fun startWirelessDiscovery() {
        wirelessSyncEngine.startDiscovery(_connectionState.value.localModel)
    }

    fun regenerateWirelessPin(): String = wirelessSyncEngine.regeneratePairingCode()

    fun refreshWirelessIp() {
        wirelessSyncEngine.refreshLocalIp()
    }

    /**
     * Conecta por Wi-Fi local al otro teléfono ejecutando CABLELINK RD y solicita autorización mutua.
     */
    fun connectWirelessPeer(
        host: String,
        port: Int,
        pairingCode: String,
        requestedPermissions: SessionPermissions = SessionPermissions()
    ) {
        scope.launch {
            val result = wirelessSyncEngine.connectToHost(host, port)
            val transport = result.getOrNull() ?: return@launch
            attachTransport(
                transport = transport,
                status = UsbHardwareStatus.CONNECTED_WIRELESS,
                label = "Sin cable · Wi-Fi ($host)",
                initialAuthStatus = AuthorizationStatus.WAITING_PEER_APPROVAL
            )
            val req = CableProtocol.PairAuthRequestPayload(
                requestId = UUID.randomUUID().toString().take(8),
                deviceModel = _connectionState.value.localModel,
                pairingCode = pairingCode.trim(),
                transportKind = "Sin cable · Wi-Fi Local",
                requestFiles = requestedPermissions.allowFiles,
                requestScreen = requestedPermissions.allowScreenShare,
                requestRemote = requestedPermissions.allowRemoteControl
            )
            runCatching {
                CableProtocol.writePacket(
                    transport.outputStream,
                    CableProtocol.PacketType.PAIR_AUTH_REQUEST,
                    CableProtocol.encodeJson(req)
                )
            }
            logger.record("AUTORIZACION", "Solicitud de autorización enviada a $host:$port (PIN $pairingCode)")
        }
    }

    /**
     * Responde a una solicitud de autorización entrante aprobando o rechazando los permisos elegidos.
     */
    fun respondToAuthorization(
        approved: Boolean,
        granted: SessionPermissions = SessionPermissions()
    ) {
        val pending = _pendingAuthRequest.value ?: return
        _pendingAuthRequest.value = null
        val transport = activeTransport

        scope.launch {
            val resp = CableProtocol.PairAuthResponsePayload(
                requestId = pending.requestId,
                approved = approved,
                deviceModel = _connectionState.value.localModel,
                grantedFiles = approved && granted.allowFiles,
                grantedScreen = approved && granted.allowScreenShare,
                grantedRemote = approved && granted.allowRemoteControl,
                reason = if (approved) "Autorizado por el usuario" else "Solicitud rechazada por el usuario"
            )
            if (transport != null) {
                runCatching {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.PAIR_AUTH_RESPONSE,
                        CableProtocol.encodeJson(resp)
                    )
                }
            }
            if (approved) {
                _connectionState.update {
                    it.copy(
                        peerModel = pending.peerModel,
                        authorizationStatus = AuthorizationStatus.AUTHORIZED,
                        grantedPermissions = granted
                    )
                }
                logger.record("AUTORIZACION", "Autorización concedida a ${pending.peerModel}")
            } else {
                logger.record("AUTORIZACION", "Autorización denegada a ${pending.peerModel}")
                delay(150)
                handleFinalDisconnect("Solicitud rechazada")
            }
        }
    }

    fun updateSessionPermissions(permissions: SessionPermissions) {
        _connectionState.update { it.copy(grantedPermissions = permissions) }
        logger.record("AUTORIZACION", "Permisos de sesión actualizados (${permissions.activeCount} activos)")
    }

    fun revokeSessionAndDisconnect() {
        val transport = activeTransport
        scope.launch {
            if (transport != null) {
                val resp = CableProtocol.PairAuthResponsePayload(
                    requestId = "revoke",
                    approved = false,
                    deviceModel = _connectionState.value.localModel,
                    grantedFiles = false,
                    grantedScreen = false,
                    grantedRemote = false,
                    reason = "Sesión revocada desde el Panel de Control"
                )
                runCatching {
                    CableProtocol.writePacket(
                        transport.outputStream,
                        CableProtocol.PacketType.PAIR_AUTH_RESPONSE,
                        CableProtocol.encodeJson(resp)
                    )
                }
                delay(120)
            }
            wirelessSyncEngine.stopAll()
            handleFinalDisconnect("Sesión cerrada y revocada")
        }
    }

    fun stopWirelessMode() {
        wirelessSyncEngine.stopAll()
        if (_connectionState.value.connectionMode == ConnectionMode.WIRELESS_LINK) {
            handleFinalDisconnect("Modo sin cable detenido")
        }
    }

    private fun appendRemoteControlLog(entry: RemoteControlLogEntry) {
        _remoteControlLogs.update { list ->
            (listOf(entry) + list).take(80)
        }
    }

    private fun currentTimeLabel(): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
}
