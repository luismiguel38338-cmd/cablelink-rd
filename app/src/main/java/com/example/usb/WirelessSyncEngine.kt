package com.example.usb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.model.DiscoveredPeerDevice
import com.example.model.WirelessLinkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import kotlin.random.Random

/**
 * Motor real de sincronización inalámbrica entre dos teléfonos ejecutando CABLELINK RD
 * en la misma red Wi-Fi o Zona Wi-Fi portátil (sin internet y sin cable USB).
 * Usa NsdManager (mDNS) para descubrimiento automático + sockets TCP directos para el protocolo CBL1.
 */
class WirelessSyncEngine(
    private val context: Context,
    private val logger: ConnectionLogger
) {
    companion object {
        private const val SERVICE_TYPE = "_cablelink._tcp."
        private const val PREFERRED_PORT = 54821
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nsdManager: NsdManager? =
        runCatching { context.getSystemService(Context.NSD_SERVICE) as? NsdManager }.getOrNull()
    private val wifiManager: WifiManager? =
        runCatching { context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager }.getOrNull()

    private val _wirelessState = MutableStateFlow(
        WirelessLinkState(
            localIp = resolveLocalIpv4(),
            pairingCode = generatePin()
        )
    )
    val wirelessState: StateFlow<WirelessLinkState> = _wirelessState.asStateFlow()

    private val _discoveredPeers = MutableStateFlow<List<DiscoveredPeerDevice>>(emptyList())
    val discoveredPeers: StateFlow<List<DiscoveredPeerDevice>> = _discoveredPeers.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registeredServiceName: String? = null

    fun regeneratePairingCode(): String {
        val next = generatePin()
        _wirelessState.update { it.copy(pairingCode = next) }
        return next
    }

    fun startHosting(
        localModel: String,
        onIncomingSocket: (Socket) -> Unit
    ) {
        if (_wirelessState.value.isHosting && serverSocket?.isClosed == false) {
            refreshLocalIp()
            return
        }
        stopHostingOnly()
        scope.launch {
            val server = runCatching { ServerSocket(PREFERRED_PORT) }
                .recoverCatching { ServerSocket(0) }
                .getOrNull()
            if (server == null) {
                _wirelessState.update {
                    it.copy(
                        isHosting = false,
                        statusMessage = "No se pudo abrir el canal Wi-Fi local en este equipo."
                    )
                }
                return@launch
            }

            serverSocket = server
            val port = server.localPort
            val ip = resolveLocalIpv4()
            val pin = _wirelessState.value.pairingCode.ifBlank { generatePin() }
            _wirelessState.update {
                it.copy(
                    isHosting = true,
                    localIp = ip,
                    localPort = port,
                    pairingCode = pin,
                    statusMessage = if (ip.isNotBlank()) {
                        "Visible sin cable en $ip:$port · Código $pin"
                    } else {
                        "Esperando conexión en puerto $port (activa Wi-Fi o Zona Wi-Fi)"
                    }
                )
            }
            logger.record("WIFI", "Modo sin cable activo en $ip:$port (PIN $pin)")
            registerNsdService(localModel, port)

            acceptJob = scope.launch {
                while (!server.isClosed) {
                    val client = runCatching { server.accept() }.getOrNull() ?: break
                    logger.record("WIFI", "Conexión entrante sin cable desde ${client.inetAddress?.hostAddress}")
                    onIncomingSocket(client)
                }
            }
        }
    }

    fun startDiscovery(localModel: String) {
        stopDiscoveryOnly()
        refreshLocalIp()
        _discoveredPeers.value = emptyList()
        acquireMulticastLock()

        val manager = nsdManager
        if (manager == null) {
            _wirelessState.update {
                it.copy(
                    isScanning = false,
                    statusMessage = "Descubrimiento mDNS no disponible; usa la IP directa del otro teléfono."
                )
            }
            return
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _wirelessState.update {
                    it.copy(
                        isScanning = true,
                        statusMessage = "Buscando teléfonos con CABLELINK RD en tu Wi-Fi..."
                    )
                }
                logger.record("WIFI", "Escaneo mDNS iniciado ($regType)")
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType != SERVICE_TYPE &&
                    !serviceInfo.serviceType.contains("_cablelink")
                ) {
                    return
                }
                if (serviceInfo.serviceName == registeredServiceName) return
                resolvePeerService(manager, serviceInfo, localModel)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _discoveredPeers.update { list ->
                    list.filterNot { it.serviceName == serviceInfo.serviceName }
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _wirelessState.update { it.copy(isScanning = false) }
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _wirelessState.update {
                    it.copy(
                        isScanning = false,
                        statusMessage = "No se pudo escanear Wi-Fi (código $errorCode). Usa IP directa."
                    )
                }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { manager.stopServiceDiscovery(this) }
            }
        }

        discoveryListener = listener
        runCatching {
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure { err ->
            _wirelessState.update {
                it.copy(
                    isScanning = false,
                    statusMessage = "No se pudo iniciar búsqueda Wi-Fi: ${err.message}"
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolvePeerService(
        manager: NsdManager,
        serviceInfo: NsdServiceInfo,
        localModel: String
    ) {
        val resolver = object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                logger.record("WIFI", "No se pudo resolver ${info.serviceName} (err=$errorCode)")
            }

            override fun onServiceResolved(resolved: NsdServiceInfo) {
                val host = resolved.host?.hostAddress ?: return
                val port = resolved.port
                if (port <= 0) return
                val cleanName = resolved.serviceName
                    .removePrefix("CableLink-")
                    .ifBlank { "Teléfono CABLELINK RD" }
                if (cleanName.equals(localModel, ignoreCase = true) && host == resolveLocalIpv4()) {
                    return
                }
                val peer = DiscoveredPeerDevice(
                    serviceName = resolved.serviceName,
                    displayName = cleanName,
                    hostAddress = host,
                    port = port
                )
                _discoveredPeers.update { list ->
                    (list.filterNot { it.serviceName == peer.serviceName || (it.hostAddress == host && it.port == port) } + peer)
                }
                logger.record("WIFI", "Dispositivo cercano encontrado: $cleanName ($host:$port)")
            }
        }
        runCatching { manager.resolveService(serviceInfo, resolver) }
    }

    suspend fun connectToHost(host: String, port: Int): Result<WifiSocketTransport> =
        withContext(Dispatchers.IO) {
            _wirelessState.update {
                it.copy(
                    isConnecting = true,
                    statusMessage = "Conectando sin cable a $host:$port..."
                )
            }
            val result = runCatching {
                val socket = Socket()
                socket.connect(InetSocketAddress(host.trim(), port), 6500)
                WifiSocketTransport(
                    socket = socket,
                    modeDescription = "Wi-Fi Directo ($host:$port)"
                )
            }
            _wirelessState.update {
                it.copy(
                    isConnecting = false,
                    statusMessage = if (result.isSuccess) {
                        "Canal sin cable abierto con $host:$port · esperando autorización"
                    } else {
                        "No se pudo conectar a $host:$port (${result.exceptionOrNull()?.message ?: "tiempo agotado"})"
                    }
                )
            }
            result
        }

    fun refreshLocalIp() {
        val ip = resolveLocalIpv4()
        _wirelessState.update { it.copy(localIp = ip) }
    }

    fun stopAll() {
        stopDiscoveryOnly()
        stopHostingOnly()
        releaseMulticastLock()
        _discoveredPeers.value = emptyList()
        _wirelessState.update {
            it.copy(
                isHosting = false,
                isScanning = false,
                isConnecting = false,
                localPort = 0,
                statusMessage = "Modo sin cable detenido."
            )
        }
    }

    fun stopDiscoveryOnly() {
        val listener = discoveryListener ?: return
        discoveryListener = null
        runCatching { nsdManager?.stopServiceDiscovery(listener) }
        _wirelessState.update { it.copy(isScanning = false) }
    }

    private fun stopHostingOnly() {
        acceptJob?.cancel()
        acceptJob = null
        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null
        registeredServiceName = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _wirelessState.update { it.copy(isHosting = false, localPort = 0) }
    }

    private fun registerNsdService(localModel: String, port: Int) {
        val manager = nsdManager ?: return
        acquireMulticastLock()
        val safeModel = localModel.replace(Regex("[^A-Za-z0-9 _-]"), "").take(22).ifBlank { "Android" }
        val info = NsdServiceInfo().apply {
            serviceName = "CableLink-$safeModel"
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {
                registeredServiceName = nsdServiceInfo.serviceName
                logger.record("WIFI", "Servicio mDNS anunciado: ${nsdServiceInfo.serviceName}")
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                logger.record("WIFI", "Registro mDNS omitido (err=$errorCode)")
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching {
            manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun acquireMulticastLock() {
        runCatching {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("cablelink_nsd")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
    }

    fun resolveLocalIpv4(): String {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }.getOrNull().orEmpty()
        val prioritized = interfaces.sortedBy { iface ->
            val n = iface.name.lowercase()
            when {
                n.startsWith("wlan") || n.startsWith("ap") || n.startsWith("swlan") -> 0
                n.startsWith("eth") -> 1
                else -> 2
            }
        }
        for (iface in prioritized) {
            if (!runCatching { iface.isUp && !iface.isLoopback }.getOrDefault(false)) continue
            for (addr in iface.inetAddresses.toList()) {
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val host = addr.hostAddress.orEmpty()
                    if (host.isNotBlank() && !host.startsWith("169.254.")) {
                        return host
                    }
                }
            }
        }
        return ""
    }

    private fun generatePin(): String = Random.nextInt(1000, 9999).toString()
}
