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
import com.example.model.ConnectionUiState
import com.example.model.DeviceRole
import com.example.model.FileItemStatus
import com.example.model.FileTransferProgress
import com.example.model.ScreenQuality
import com.example.model.ScreenShareState
import com.example.model.TransferCandidate
import com.example.model.TransferSessionState
import com.example.model.UsbHardwareStatus
import com.example.service.CableTransferService
import kotlinx.coroutines.CancellationException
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
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Orquestador central del enlace físico USB entre ambos teléfonos Android.
 * Gestiona detección real de hardware, negociación AOA, transferencia por bloques
 * con verificación SHA-256, reanudación ante cortes y flujo H.264 de pantalla.
 */
class UsbLinkManager(
    private val context: Context,
    private val mediaStorage: MediaStorageHelper,
    private val historyRepository: HistoryRepository,
    private val settingsDataStore: SettingsDataStore,
    private val feedbackNotifier: FeedbackNotifier,
    val screenCastEngine: ScreenCastEngine
) {
    companion object {
        const val ACTION_USB_PERMISSION = "com.lmproduce.cablelink.USB_PERMISSION"
        private const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager

    private val _connectionState = MutableStateFlow(ConnectionUiState())
    val connectionState: StateFlow<ConnectionUiState> = _connectionState.asStateFlow()

    private val _transferState = MutableStateFlow(TransferSessionState())
    val transferState: StateFlow<TransferSessionState> = _transferState.asStateFlow()

    private val _screenShareState = MutableStateFlow(
        ScreenShareState(hardwareCodecSupported = screenCastEngine.supportsAvcHardwareOrSoftware())
    )
    val screenShareState: StateFlow<ScreenShareState> = _screenShareState.asStateFlow()

    private var activeTransport: UsbTransport? = null
    private var readerJob: Job? = null
    private var senderJob: Job? = null

    private var lastCandidatesToSend: List<TransferCandidate> = emptyList()
    private val pauseRequested = AtomicBoolean(false)
    private val cancelRequested = AtomicBoolean(false)

    // Estado de recepción incremental para soportar reanudación tras corte del cable
    private data class IncomingFileWriter(
        val meta: CableProtocol.FileMetaPayload,
        val partFile: File,
        var receivedBytes: Long,
        var outputStream: FileOutputStream?
    )

    private val incomingWriters = ConcurrentHashMap<String, IncomingFileWriter>()
    private val ackConfirmations = ConcurrentHashMap<String, CableProtocol.FileAckPayload>()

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
                    refreshHardwareState()
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_ACCESSORY_ATTACHED -> {
                    refreshHardwareState()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED,
                UsbManager.ACTION_USB_ACCESSORY_DETACHED -> {
                    handlePhysicalDisconnect()
                }
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted) {
                        refreshHardwareState()
                    } else {
                        _connectionState.update {
                            it.copy(
                                hardwareStatus = UsbHardwareStatus.PERMISSION_REQUIRED,
                                usbPermissionPending = true,
                                activeUsbModeLabel = "Permiso USB denegado",
                                diagnosticMessage = "Acepta el permiso USB del sistema para abrir el canal de datos."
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
        refreshHardwareState()
    }

    /**
     * Evalúa el estado real de UsbManager (accesorios AOA, dispositivos Host OTG y USB_STATE).
     */
    fun refreshHardwareState() {
        scope.launch {
            val accessories = runCatching { usbManager.accessoryList }.getOrNull().orEmpty()
            val devices = runCatching { usbManager.deviceList.values.toList() }.getOrElse { emptyList() }

            if (activeTransport != null && (accessories.isNotEmpty() || devices.isNotEmpty())) {
                return@launch
            }

            if (accessories.isNotEmpty()) {
                val accessory = accessories.first()
                if (usbManager.hasPermission(accessory)) {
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
                    requestAccessoryPermission(accessory)
                }
                return@launch
            }

            if (devices.isNotEmpty()) {
                val device = devices.first()
                if (usbManager.hasPermission(device)) {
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
                    requestDevicePermission(device)
                }
                return@launch
            }

            if (lastUsbStateConnected || lastUsbHostConnected) {
                _connectionState.update {
                    it.copy(
                        hardwareStatus = UsbHardwareStatus.CABLE_DETECTED_WAITING_MODE,
                        usbPermissionPending = false,
                        activeUsbModeLabel = if (lastUsbStateConfigured) {
                            "Cable conectado · Esperando al otro teléfono"
                        } else {
                            "Cable detectado (modo carga / OTG)"
                        },
                        diagnosticMessage = "El cable está conectado. Asegúrate de abrir CABLELINK RD en el otro teléfono y usar un cable USB con líneas de datos (OTG / USB-C a USB-C)."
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
                        activeUsbModeLabel = "Sin cable",
                        diagnosticMessage = null
                    )
                }
            }
        }
    }

    /**
     * Solicita explícitamente el permiso USB pendiente al sistema si el usuario toca reintentar.
     */
    fun requestPendingUsbPermissionOrRefresh() {
        val accessory = runCatching { usbManager.accessoryList }.getOrNull()?.firstOrNull()
        if (accessory != null && !usbManager.hasPermission(accessory)) {
            requestAccessoryPermission(accessory)
            return
        }
        val device = runCatching { usbManager.deviceList.values.firstOrNull() }.getOrNull()
        if (device != null && !usbManager.hasPermission(device)) {
            requestDevicePermission(device)
            return
        }
        refreshHardwareState()
    }

    private fun requestDevicePermission(device: UsbDevice) {
        val intent = Intent(ACTION_USB_PERMISSION).apply { setPackage(context.packageName) }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pendingIntent = PendingIntent.getBroadcast(context, 1001, intent, flags)
        runCatching { usbManager.requestPermission(device, pendingIntent) }
    }

    private fun requestAccessoryPermission(accessory: UsbAccessory) {
        val intent = Intent(ACTION_USB_PERMISSION).apply { setPackage(context.packageName) }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pendingIntent = PendingIntent.getBroadcast(context, 1002, intent, flags)
        runCatching { usbManager.requestPermission(accessory, pendingIntent) }
    }

    private fun openAccessoryChannel(accessory: UsbAccessory) {
        runCatching {
            val pfd = usbManager.openAccessory(accessory)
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
        val connection = usbManager.openDevice(device)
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
                _connectionState.update {
                    it.copy(
                        hardwareStatus = UsbHardwareStatus.UNSUPPORTED_OR_CHARGE_ONLY,
                        activeUsbModeLabel = "Modo datos no disponible en este enlace",
                        diagnosticMessage = "El teléfono remoto no aceptó el protocolo directo AOA en su configuración USB actual. Cambia el modo USB del otro teléfono o invierte la orientación del cable USB-C."
                    )
                }
            } else {
                // El dispositivo se re-enumerará con VID/PID de AOA y lanzará USB_DEVICE_ATTACHED
                delay(800)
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

        val transport = UsbHostTransport(connection, usbInterface, inEp, outEp)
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
        label: String
    ) {
        closeTransportOnly()
        activeTransport = transport
        _connectionState.update {
            it.copy(
                hardwareStatus = status,
                usbPermissionPending = false,
                activeUsbModeLabel = label,
                diagnosticMessage = null
            )
        }
        startReaderLoop(transport)
        sendHelloAndRole()
    }

    fun setLocalRole(role: DeviceRole) {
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

    private fun sendHelloAndRole() {
        scope.launch {
            val transport = activeTransport ?: return@launch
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
            } catch (_: Exception) {
                handlePhysicalDisconnect()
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
                val meta = CableProtocol.decodeJson<CableProtocol.FileMetaPayload>(packet.payload)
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
                activeTransport?.let { transport ->
                    runCatching {
                        CableProtocol.writePacket(transport.outputStream, CableProtocol.PacketType.PONG, ByteArray(0))
                    }
                }
            }

            CableProtocol.PacketType.PONG -> Unit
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

            val actualSha = writer.partFile.inputStream().use { CableProtocol.computeSha256(it) }
            val verified = actualSha.equals(writer.meta.sha256, ignoreCase = true)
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

                val buffer = ByteArray(CableProtocol.CHUNK_SIZE_BYTES)
                var windowStartMs = System.currentTimeMillis()
                var windowBytes = 0L

                for (candidate in lastCandidatesToSend) {
                    if (cancelRequested.get()) break

                    val existingItem = _transferState.value.items.firstOrNull { it.id == candidate.id }
                    if (resumeFromOffsets && existingItem?.status == FileItemStatus.VERIFIED) {
                        continue
                    }

                    val startOffset = if (resumeFromOffsets) existingItem?.transferredBytes ?: 0L else 0L
                    val sha256 = mediaStorage.openCandidateInputStream(candidate.uriString)?.use {
                        CableProtocol.computeSha256(it)
                    } ?: throw IOException("No se pudo leer el archivo ${candidate.name}")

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

    private fun handlePhysicalDisconnect() {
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
                    errorMessage = "El cable USB se desconectó a mitad de la transferencia. Reconecta el cable y pulsa REANUDAR."
                )
            }
            CableTransferService.updateProgress(context, _transferState.value.percentInt, 0L, paused = true)
        }
        _screenShareState.update {
            it.copy(isSharingLocalScreen = false, isViewingRemoteScreen = false, currentFps = 0)
        }
        _connectionState.update {
            it.copy(
                hardwareStatus = UsbHardwareStatus.DISCONNECTED,
                peerModel = null,
                peerRole = DeviceRole.NONE,
                roleConflict = false,
                activeUsbModeLabel = "Sin cable"
            )
        }
    }

    private fun closeTransportOnly() {
        readerJob?.cancel()
        readerJob = null
        runCatching { activeTransport?.close() }
        activeTransport = null
    }
}
