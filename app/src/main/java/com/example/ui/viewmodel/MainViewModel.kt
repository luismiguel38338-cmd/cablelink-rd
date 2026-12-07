package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.CableLinkApp
import com.example.data.HistoryEntity
import com.example.model.AppSettings
import com.example.model.CableInspectionResult
import com.example.model.ConnectionLogEntry
import com.example.model.ConnectionUiState
import com.example.model.DeviceRole
import com.example.model.DiscoveredPeerDevice
import com.example.model.FileCategory
import com.example.model.FileHashResult
import com.example.model.InstalledAppInfo
import com.example.model.OptimizerStorageBreakdown
import com.example.model.PeerDeviceTelemetry
import com.example.model.PendingAuthorizationRequest
import com.example.model.QuickNoteMessage
import com.example.model.RemoteCommandType
import com.example.model.RemoteControlLogEntry
import com.example.model.ScreenQuality
import com.example.model.ScreenShareState
import com.example.model.SessionPermissions
import com.example.model.SharedClipboardState
import com.example.model.SmartSyncSummary
import com.example.model.SpeedTestResult
import com.example.model.TransferCandidate
import com.example.model.TransferSessionState
import com.example.model.UsbDiagnosticSnapshot
import com.example.model.WirelessLinkState
import com.example.model.formatBytes
import com.example.update.AppUpdateUiState
import com.example.update.AutoUpdateMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ViewModel principal de CABLELINK RD que expone el estado reactivo único
 * de conexión USB, archivos, juegos/apps, control remoto, optimizador, herramientas y ajustes.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CableLinkApp
    private val usbLinkManager = app.usbLinkManager
    private val mediaStorage = app.mediaStorageHelper
    private val installedAppsRepo = app.installedAppsRepository
    private val contactsVcfHelper = app.contactsVcfHelper
    private val deviceOptimizer = app.deviceOptimizerHelper
    private val historyRepo = app.historyRepository
    private val settingsStore = app.settingsDataStore
    private val playUpdateManager = app.playUpdateManager
    private val connectionLogger = app.connectionLogger

    val connectionState: StateFlow<ConnectionUiState> = usbLinkManager.connectionState
    val wirelessState: StateFlow<WirelessLinkState> = usbLinkManager.wirelessState
    val discoveredPeers: StateFlow<List<DiscoveredPeerDevice>> = usbLinkManager.discoveredPeers
    val pendingAuthRequest: StateFlow<PendingAuthorizationRequest?> = usbLinkManager.pendingAuthRequest
    val transferState: StateFlow<TransferSessionState> = usbLinkManager.transferState
    val screenShareState: StateFlow<ScreenShareState> = usbLinkManager.screenShareState
    val clipboardState: StateFlow<SharedClipboardState> = usbLinkManager.clipboardState
    val speedTestState: StateFlow<SpeedTestResult> = usbLinkManager.speedTestState
    val peerTelemetry: StateFlow<PeerDeviceTelemetry?> = usbLinkManager.peerTelemetry
    val remoteControlLogs: StateFlow<List<RemoteControlLogEntry>> = usbLinkManager.remoteControlLogs
    val quickNotes: StateFlow<List<QuickNoteMessage>> = usbLinkManager.quickNotes
    val appUpdateState: StateFlow<AppUpdateUiState> = playUpdateManager.state
    val connectionLogs: StateFlow<List<ConnectionLogEntry>> = connectionLogger.logsFlow

    val historyItems: StateFlow<List<HistoryEntity>> = historyRepo.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _activeFileCategory = MutableStateFlow(FileCategory.FOTOS)
    val activeFileCategory: StateFlow<FileCategory> = _activeFileCategory.asStateFlow()

    private val _fileCandidates = MutableStateFlow<List<TransferCandidate>>(emptyList())
    val fileCandidates: StateFlow<List<TransferCandidate>> = _fileCandidates.asStateFlow()

    private val _fileSearchQuery = MutableStateFlow("")
    val fileSearchQuery: StateFlow<String> = _fileSearchQuery.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _appsSearchQuery = MutableStateFlow("")
    val appsSearchQuery: StateFlow<String> = _appsSearchQuery.asStateFlow()

    private val _gamesOnlyFilter = MutableStateFlow(false)
    val gamesOnlyFilter: StateFlow<Boolean> = _gamesOnlyFilter.asStateFlow()

    private val _diagnostics = MutableStateFlow(UsbDiagnosticSnapshot())
    val diagnostics: StateFlow<UsbDiagnosticSnapshot> = _diagnostics.asStateFlow()

    private val _cableInspection = MutableStateFlow(CableInspectionResult())
    val cableInspection: StateFlow<CableInspectionResult> = _cableInspection.asStateFlow()

    private val _smartSyncSummary = MutableStateFlow(SmartSyncSummary())
    val smartSyncSummary: StateFlow<SmartSyncSummary> = _smartSyncSummary.asStateFlow()

    private val _toolsFeedbackMessage = MutableStateFlow<String?>(null)
    val toolsFeedbackMessage: StateFlow<String?> = _toolsFeedbackMessage.asStateFlow()

    private val _optimizerState = MutableStateFlow(OptimizerStorageBreakdown())
    val optimizerState: StateFlow<OptimizerStorageBreakdown> = _optimizerState.asStateFlow()

    private val _fileHashResult = MutableStateFlow(FileHashResult())
    val fileHashResult: StateFlow<FileHashResult> = _fileHashResult.asStateFlow()

    private var didRunStartupUpdateCheck = false

    init {
        loadInstalledAppsIfNeeded()
        refreshDiagnostics()
    }

    fun refreshUsbHardware() {
        usbLinkManager.requestPendingUsbPermissionOrRefresh()
        refreshDiagnostics()
    }

    fun selectRole(role: DeviceRole) {
        usbLinkManager.setLocalRole(role)
    }

    fun swapRoleOnConflict() {
        usbLinkManager.swapRoleOnConflict()
    }

    fun setActiveFileCategory(category: FileCategory) {
        _activeFileCategory.value = category
    }

    fun updateFileSearchQuery(query: String) {
        _fileSearchQuery.value = query
    }

    fun addPickedUris(uris: List<Uri>, category: FileCategory) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = mediaStorage.resolvePickedUris(uris, category)
            _fileCandidates.update { existing ->
                val existingUris = existing.map { it.uriString }.toSet()
                existing + resolved.filterNot { it.uriString in existingUris }
            }
        }
    }

    fun addPickedFolderTree(treeUri: Uri?) {
        if (treeUri == null) return
        viewModelScope.launch {
            val resolved = mediaStorage.resolveDocumentTree(treeUri)
            _fileCandidates.update { existing ->
                val existingUris = existing.map { it.uriString }.toSet()
                existing + resolved.filterNot { it.uriString in existingUris }
            }
        }
    }

    fun toggleCandidateSelection(id: String) {
        _fileCandidates.update { list ->
            list.map { if (it.id == id) it.copy(selected = !it.selected) else it }
        }
    }

    fun toggleSelectAllInCategory(category: FileCategory) {
        _fileCandidates.update { list ->
            val inCategory = list.filter { it.category == category }
            val allSelected = inCategory.isNotEmpty() && inCategory.all { it.selected }
            list.map {
                if (it.category == category) it.copy(selected = !allSelected) else it
            }
        }
    }

    fun loadInstalledAppsIfNeeded(force: Boolean = false) {
        if (_isLoadingApps.value || (!force && _installedApps.value.isNotEmpty())) return
        viewModelScope.launch {
            _isLoadingApps.value = true
            val apps = installedAppsRepo.loadInstalledApps()
            _installedApps.value = apps
            _isLoadingApps.value = false
        }
    }

    fun updateAppsSearchQuery(query: String) {
        _appsSearchQuery.value = query
    }

    fun toggleGamesOnlyFilter() {
        _gamesOnlyFilter.update { !it }
    }

    fun toggleAppSelection(packageName: String) {
        _installedApps.update { list ->
            list.map { if (it.packageName == packageName) it.copy(selected = !it.selected) else it }
        }
    }

    fun startSendingSelectedFiles() {
        val selected = _fileCandidates.value.filter { it.selected }
        if (selected.isEmpty()) return
        usbLinkManager.startTransfer(selected)
    }

    fun startSendingSelectedApps() {
        val selectedApps = _installedApps.value.filter { it.selected }
        if (selectedApps.isEmpty()) return
        val candidates = installedAppsRepo.toTransferCandidates(selectedApps)
        usbLinkManager.startTransfer(candidates)
    }

    fun pauseTransfer() = usbLinkManager.pauseTransfer()
    fun resumeTransfer() = usbLinkManager.resumeTransfer()
    fun cancelTransfer() = usbLinkManager.cancelTransfer()
    fun clearCompletedSession() = usbLinkManager.clearTransferCompletedFlag()

    fun attachRemoteVideoSurface(surface: android.view.Surface?) {
        usbLinkManager.attachRemoteVideoSurface(surface)
    }

    fun setScreenQuality(quality: ScreenQuality) {
        usbLinkManager.setScreenQuality(quality)
    }

    fun toggleScreenFullscreen() {
        usbLinkManager.toggleScreenFullscreen()
    }

    fun updateScreenElapsedSeconds(seconds: Long) {
        usbLinkManager.updateScreenElapsedSeconds(seconds)
    }

    fun buildOpenFileIntent(pathOrUri: String, isApk: Boolean): Intent? =
        mediaStorage.buildOpenOrInstallIntent(pathOrUri, isApk)

    fun clearHistory() {
        viewModelScope.launch { historyRepo.clearHistory() }
    }

    // ---------- HERRAMIENTAS USB (PANTALLA 11) ----------

    fun refreshDiagnostics() {
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) { usbLinkManager.collectUsbDiagnostics() }
            _diagnostics.value = snap
            _cableInspection.value = usbLinkManager.inspectCable()
        }
    }

    fun inspectCableNow() {
        viewModelScope.launch {
            _cableInspection.value = withContext(Dispatchers.IO) { usbLinkManager.inspectCable() }
        }
    }

    fun runCableSpeedTest() {
        viewModelScope.launch(Dispatchers.IO) {
            usbLinkManager.runCableSpeedTest()
            refreshDiagnostics()
        }
    }

    fun sendClipboardText(text: String) {
        if (text.isBlank()) {
            _toolsFeedbackMessage.value = "Escribe o pega un texto antes de enviarlo por el cable."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (!connectionState.value.isDataChannelReady) {
                _toolsFeedbackMessage.value = "Conecta ambos teléfonos por cable USB para compartir el portapapeles."
                return@launch
            }
            val ok = usbLinkManager.sendSharedClipboard(text)
            _toolsFeedbackMessage.value = if (ok) {
                "Texto enviado al portapapeles del otro teléfono."
            } else {
                "No se pudo enviar el texto por el canal USB."
            }
        }
    }

    fun exportAndSendContacts(onTransferStarted: () -> Unit) {
        viewModelScope.launch {
            if (!connectionState.value.isDataChannelReady) {
                _toolsFeedbackMessage.value = "Conecta primero ambos teléfonos por cable USB para pasar la agenda."
                return@launch
            }
            val result = contactsVcfHelper.exportContactsToVcf()
            val candidate = result.candidate
            if (candidate == null) {
                _toolsFeedbackMessage.value = result.errorMessage ?: "No se pudieron preparar los contactos."
                return@launch
            }
            _toolsFeedbackMessage.value = "Enviando ${result.contactCount} contactos en vCard (.vcf)…"
            usbLinkManager.startTransfer(listOf(candidate))
            onTransferStarted()
        }
    }

    fun compareOnlyNewFolder(treeUri: Uri?) {
        if (treeUri == null) return
        viewModelScope.launch {
            val resolved = mediaStorage.resolveDocumentTree(treeUri)
            compareAgainstPeer(resolved)
        }
    }

    fun compareOnlyNewUris(uris: List<Uri>, category: FileCategory) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = mediaStorage.resolvePickedUris(uris, category)
            compareAgainstPeer(resolved)
        }
    }

    private suspend fun compareAgainstPeer(candidates: List<TransferCandidate>) {
        if (candidates.isEmpty()) {
            _smartSyncSummary.value = SmartSyncSummary(
                isComparing = false,
                statusMessage = "La carpeta o selección elegida no contiene archivos."
            )
            return
        }
        if (!connectionState.value.isDataChannelReady) {
            _smartSyncSummary.value = SmartSyncSummary(
                isComparing = false,
                scannedCount = candidates.size,
                statusMessage = "Conecta el cable USB entre ambos teléfonos para consultar qué archivos faltan en el otro equipo."
            )
            return
        }

        _smartSyncSummary.value = SmartSyncSummary(
            isComparing = true,
            scannedCount = candidates.size,
            statusMessage = "Consultando archivos existentes en el otro teléfono…"
        )

        val peerIndex = usbLinkManager.fetchPeerSyncIndex()
        if (peerIndex == null) {
            _smartSyncSummary.value = SmartSyncSummary(
                isComparing = false,
                scannedCount = candidates.size,
                statusMessage = "El otro teléfono no respondió la consulta a tiempo. Verifica que tenga CABLELINK RD abierto."
            )
            return
        }

        val peerSet = peerIndex.map { it.fileName.lowercase() to it.sizeBytes }.toSet()
        val onlyNew = candidates.filterNot { (it.name.lowercase() to it.sizeBytes) in peerSet }
        val alreadyCount = candidates.size - onlyNew.size
        _smartSyncSummary.value = SmartSyncSummary(
            isComparing = false,
            scannedCount = candidates.size,
            alreadyOnPeerCount = alreadyCount,
            newCandidates = onlyNew,
            statusMessage = if (onlyNew.isEmpty()) {
                "Los $alreadyCount archivos ya existen en el otro teléfono."
            } else {
                "Listos ${onlyNew.size} archivos nuevos (${formatBytes(onlyNew.sumOf { it.sizeBytes })}) · $alreadyCount repetidos omitidos."
            }
        )
    }

    fun sendOnlyNewFiles(onTransferStarted: () -> Unit) {
        val list = _smartSyncSummary.value.newCandidates
        if (list.isEmpty()) return
        usbLinkManager.startTransfer(list)
        onTransferStarted()
    }

    fun startDatedFolderBackup(treeUri: Uri?, label: String, onTransferStarted: () -> Unit) {
        if (treeUri == null) return
        viewModelScope.launch {
            if (!connectionState.value.isDataChannelReady) {
                _toolsFeedbackMessage.value = "Conecta el cable USB entre ambos teléfonos antes de respaldar."
                return@launch
            }
            val raw = mediaStorage.resolveDocumentTree(treeUri)
            if (raw.isEmpty()) {
                _toolsFeedbackMessage.value = "La carpeta seleccionada está vacía."
                return@launch
            }
            val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val tagged = raw.map { item ->
                val sub = item.relativeSubPath.ifBlank { label }
                item.copy(relativeSubPath = "Respaldos/Respaldo_$dateStamp/$sub")
            }
            _toolsFeedbackMessage.value = "Enviando copia de seguridad (${tagged.size} archivos)…"
            usbLinkManager.startTransfer(tagged)
            onTransferStarted()
        }
    }

    fun clearTempFiles() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) { usbLinkManager.clearPartialTempFiles() }
            _toolsFeedbackMessage.value = if (freed > 0L) {
                "Se liberaron ${formatBytes(freed)} en archivos temporales."
            } else {
                "No había archivos temporales pendientes."
            }
            refreshDiagnostics()
        }
    }

    fun clearToolsFeedback() {
        _toolsFeedbackMessage.value = null
    }

    fun buildShareConnectionLogIntent(): Intent? {
        val logFile = connectionLogger.exportLogToFile()
        return mediaStorage.buildShareFileIntent(logFile, "text/plain")
    }

    // ---------- ACTUALIZACIONES AUTOMÁTICAS ----------

    fun maybeRunStartupUpdateCheck(launcher: ActivityResultLauncher<IntentSenderRequest>?) {
        if (didRunStartupUpdateCheck) return
        didRunStartupUpdateCheck = true
        viewModelScope.launch {
            val s = settingsStore.settingsFlow.first()
            if (!s.autoCheckUpdates) return@launch
            if (!playUpdateManager.shouldRunDailyAutoCheck(s.lastUpdateCheckMillis)) return@launch
            playUpdateManager.checkForUpdates(
                autoTriggerLauncher = launcher,
                mode = s.autoUpdateMode,
                wifiOnly = s.wifiOnlyUpdates,
                manualCheck = false,
                onCheckedTimestamp = { ts -> settingsStore.updateLastUpdateCheckMillis(ts) }
            )
        }
    }

    fun checkUpdatesManually(launcher: ActivityResultLauncher<IntentSenderRequest>?) {
        viewModelScope.launch {
            val s = settings.value
            playUpdateManager.checkForUpdates(
                autoTriggerLauncher = launcher,
                mode = s.autoUpdateMode,
                wifiOnly = false,
                manualCheck = true,
                onCheckedTimestamp = { ts -> settingsStore.updateLastUpdateCheckMillis(ts) }
            )
        }
    }

    fun startPendingUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        playUpdateManager.startPendingUpdate(launcher, settings.value.autoUpdateMode)
    }

    fun completeFlexibleUpdate() {
        playUpdateManager.completeFlexibleUpdate()
    }

    fun resumeImmediateUpdateIfInProgress(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ) {
        playUpdateManager.resumeImmediateUpdateIfInProgress(activity, launcher)
    }

    // ---------- AJUSTES AMPLIADOS ----------

    fun updateDestinationFolder(folder: String) {
        viewModelScope.launch { settingsStore.updateDestinationFolder(folder) }
    }

    fun updateDefaultScreenQuality(quality: ScreenQuality) {
        viewModelScope.launch {
            settingsStore.updateDefaultScreenQuality(quality)
            usbLinkManager.setScreenQuality(quality)
        }
    }

    fun updateKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateKeepScreenOn(enabled) }
    }

    fun updateSoundOnComplete(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateSoundOnComplete(enabled) }
    }

    fun updateVibrateOnComplete(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateVibrateOnComplete(enabled) }
    }

    fun updateKeepConnectionScreenOff(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateKeepConnectionScreenOff(enabled) }
    }

    fun updateAutoReconnectUsb(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateAutoReconnectUsb(enabled) }
    }

    fun updateKeepAlivePing(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateKeepAlivePing(enabled) }
    }

    fun updateConnectionTimeoutSeconds(seconds: Int) {
        viewModelScope.launch { settingsStore.updateConnectionTimeoutSeconds(seconds) }
    }

    fun updateUsbChunkSizeKb(sizeKb: Int) {
        viewModelScope.launch { settingsStore.updateUsbChunkSizeKb(sizeKb) }
    }

    fun updateVerifySha256(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateVerifySha256(enabled) }
    }

    fun updateAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateAutoCheckUpdates(enabled) }
    }

    fun updateWifiOnlyUpdates(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateWifiOnlyUpdates(enabled) }
    }

    fun updateAutoUpdateMode(mode: AutoUpdateMode) {
        viewModelScope.launch { settingsStore.updateAutoUpdateMode(mode) }
    }

    fun updateAllowRemoteControl(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateAllowRemoteControl(enabled) }
    }

    fun resetSettingsDefaults() {
        viewModelScope.launch { settingsStore.resetDefaults() }
    }

    // ---------- SINCRONIZACIÓN INALÁMBRICA Y AUTORIZACIÓN ----------

    fun startWirelessHosting() = usbLinkManager.startWirelessHosting()
    fun startWirelessDiscovery() = usbLinkManager.startWirelessDiscovery()
    fun regenerateWirelessPin() = usbLinkManager.regenerateWirelessPin()
    fun refreshWirelessIp() = usbLinkManager.refreshWirelessIp()

    fun connectWirelessPeer(
        host: String,
        port: Int,
        pairingCode: String,
        requestedPermissions: SessionPermissions = SessionPermissions()
    ) = usbLinkManager.connectWirelessPeer(host, port, pairingCode, requestedPermissions)

    fun respondToAuthorization(
        approved: Boolean,
        granted: SessionPermissions = SessionPermissions()
    ) = usbLinkManager.respondToAuthorization(approved, granted)

    fun updateSessionPermissions(permissions: SessionPermissions) =
        usbLinkManager.updateSessionPermissions(permissions)

    fun revokeSessionAndDisconnect() = usbLinkManager.revokeSessionAndDisconnect()
    fun stopWirelessMode() = usbLinkManager.stopWirelessMode()

    // ---------- CENTRO DE CONTROL REMOTO Y NOTAS ----------

    fun sendRemoteCommand(command: RemoteCommandType, argument: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            if (!connectionState.value.isAuthorizedSession) {
                _toolsFeedbackMessage.value = "Enlaza y autoriza ambos teléfonos (por cable USB o sin cable) primero."
                return@launch
            }
            val ok = usbLinkManager.sendRemoteCommand(command, argument)
            if (!ok) {
                _toolsFeedbackMessage.value = "No se pudo enviar «${command.label}»."
            }
        }
    }

    fun clearRemoteControlLogs() {
        usbLinkManager.clearRemoteControlLogs()
    }

    fun sendQuickNote(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            if (!connectionState.value.isAuthorizedSession) {
                _toolsFeedbackMessage.value = "Enlaza y autoriza ambos teléfonos antes de enviar notas."
                return@launch
            }
            val ok = usbLinkManager.sendQuickNote(text)
            if (!ok) {
                _toolsFeedbackMessage.value = "No se pudo enviar la nota."
            }
        }
    }

    fun clearQuickNotes() {
        usbLinkManager.clearQuickNotes()
    }

    // ---------- OPTIMIZADOR DEL DISPOSITIVO Y VERIFICADOR SHA-256 ----------

    fun refreshOptimizerScan() {
        viewModelScope.launch {
            _optimizerState.update { it.copy(isScanning = true) }
            val lastSpeed = _optimizerState.value.storageWriteMbPerSec
            val fresh = deviceOptimizer.scanDeviceHealth(lastBenchmarkMbPerSec = lastSpeed)
            _optimizerState.value = fresh
        }
    }

    fun cleanDeviceStorage(includePartials: Boolean, includeLogsAndUpdates: Boolean) {
        viewModelScope.launch {
            _optimizerState.update { it.copy(isScanning = true) }
            val freed = deviceOptimizer.cleanAppCacheAndTemps(includePartials, includeLogsAndUpdates)
            val fresh = deviceOptimizer.scanDeviceHealth(_optimizerState.value.storageWriteMbPerSec)
            _optimizerState.value = fresh
            _toolsFeedbackMessage.value = if (freed > 0L) {
                "Optimización completada: ${formatBytes(freed)} liberados."
            } else {
                "El almacenamiento temporal de la app ya está limpio."
            }
            refreshDiagnostics()
        }
    }

    fun runStorageBenchmark() {
        viewModelScope.launch {
            _optimizerState.update { it.copy(isBenchmarking = true) }
            val mbPerSec = deviceOptimizer.runStorageWriteBenchmark()
            val fresh = deviceOptimizer.scanDeviceHealth(lastBenchmarkMbPerSec = mbPerSec)
            _optimizerState.value = fresh.copy(isBenchmarking = false, storageWriteMbPerSec = mbPerSec)
        }
    }

    fun computeFileHash(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            _fileHashResult.value = FileHashResult(isComputing = true)
            _fileHashResult.value = deviceOptimizer.computeFileHashes(uri)
        }
    }

    fun buildSystemOptimizerIntent(action: String): Intent =
        deviceOptimizer.buildSystemIntent(action)
}
