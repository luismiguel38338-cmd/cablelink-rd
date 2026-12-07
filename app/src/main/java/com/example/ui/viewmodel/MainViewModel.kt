package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.CableLinkApp
import com.example.data.HistoryEntity
import com.example.model.AppSettings
import com.example.model.ConnectionUiState
import com.example.model.DeviceRole
import com.example.model.FileCategory
import com.example.model.InstalledAppInfo
import com.example.model.ScreenQuality
import com.example.model.ScreenShareState
import com.example.model.TransferCandidate
import com.example.model.TransferSessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel principal de CABLELINK RD que expone el estado reactivo único
 * de conexión USB, archivos seleccionados, juegos/apps, transmisión e historial.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CableLinkApp
    private val usbLinkManager = app.usbLinkManager
    private val mediaStorage = app.mediaStorageHelper
    private val installedAppsRepo = app.installedAppsRepository
    private val historyRepo = app.historyRepository
    private val settingsStore = app.settingsDataStore

    val connectionState: StateFlow<ConnectionUiState> = usbLinkManager.connectionState
    val transferState: StateFlow<TransferSessionState> = usbLinkManager.transferState
    val screenShareState: StateFlow<ScreenShareState> = usbLinkManager.screenShareState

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

    init {
        loadInstalledAppsIfNeeded()
    }

    fun refreshUsbHardware() {
        usbLinkManager.requestPendingUsbPermissionOrRefresh()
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

    fun removeCandidate(id: String) {
        _fileCandidates.update { list -> list.filterNot { it.id == id } }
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
}
