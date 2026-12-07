package com.example.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.example.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class AutoUpdateMode(val label: String) {
    FLEXIBLE("Automática en segundo plano"),
    IMMEDIATE("Inmediata al iniciar")
}

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val updateAvailable: Boolean = false,
    val availableVersionCode: Int? = null,
    val latestVersionName: String? = null,
    val releaseNotes: String? = null,
    val releaseHtmlUrl: String? = null,
    val isDownloading: Boolean = false,
    val downloadProgressPercent: Int = 0,
    val readyToCompleteInstall: Boolean = false,
    val statusMessage: String = "Listo para comprobar actualizaciones",
    val lastCheckedMillis: Long? = null
)

/**
 * Gestor oficial de actualizaciones automáticas dentro de la app:
 * - Consulta una vez al día / bajo demanda tanto Google Play In-App Updates como
 *   los metadatos de versión de GitHub Releases (cablelink-rd).
 * - Respeta los ajustes «Actualizaciones automáticas» y «Solo con WiFi».
 * - Si no hay internet, falla en silencio para no afectar las funciones por cable USB.
 * - Cumple las políticas de Google Play (sin DCL ni descarga directa de APKs externos).
 */
class PlayUpdateManager(private val context: Context) {

    companion object {
        private const val GITHUB_LATEST_RELEASE_URL =
            "https://api.github.com/repos/luismiguel38338-cmd/cablelink-rd/releases/latest"
        private const val PLAY_STORE_URL =
            "https://play.google.com/store/apps/details?id=com.lmproduce.cablelink"
        private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

        /**
         * Compara una etiqueta de versión remota (p. ej. "v1.2.0" o "1.2") con la instalada.
         */
        fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
            val remoteParts = parseVersionParts(remoteTag)
            val currentParts = parseVersionParts(currentVersion)
            if (remoteParts.isEmpty() || currentParts.isEmpty()) return false
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }

        private fun parseVersionParts(raw: String): List<Int> {
            val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
            return clean.split(".").mapNotNull { it.toIntOrNull() }
        }
    }

    private val appUpdateManager = AppUpdateManagerFactory.create(context)

    private val _state = MutableStateFlow(AppUpdateUiState())
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

    private var cachedUpdateInfo: AppUpdateInfo? = null

    private val installListener = InstallStateUpdatedListener { installState ->
        when (installState.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                val total = installState.totalBytesToDownload()
                val bytes = installState.bytesDownloaded()
                val pct = if (total > 0L) ((bytes * 100L) / total).toInt().coerceIn(0, 100) else 0
                _state.update {
                    it.copy(
                        isDownloading = true,
                        downloadProgressPercent = pct,
                        statusMessage = "Descargando actualización ($pct%)..."
                    )
                }
            }
            InstallStatus.DOWNLOADED -> {
                _state.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgressPercent = 100,
                        readyToCompleteInstall = true,
                        statusMessage = "Actualización descargada y lista para aplicar."
                    )
                }
            }
            InstallStatus.INSTALLED -> {
                _state.update {
                    it.copy(
                        isDownloading = false,
                        readyToCompleteInstall = false,
                        updateAvailable = false,
                        statusMessage = "Ya tienes la última versión."
                    )
                }
            }
            InstallStatus.FAILED -> {
                _state.update {
                    it.copy(
                        isDownloading = false,
                        statusMessage = "No se pudo completar la actualización."
                    )
                }
            }
            else -> Unit
        }
    }

    init {
        runCatching { appUpdateManager.registerListener(installListener) }
    }

    fun isOnWifi(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun hasNetworkConnection(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun shouldRunDailyAutoCheck(lastCheckMillis: Long): Boolean =
        System.currentTimeMillis() - lastCheckMillis >= ONE_DAY_MS

    /**
     * Consulta actualizaciones en Google Play y en los metadatos públicos del repositorio.
     */
    suspend fun checkForUpdates(
        autoTriggerLauncher: ActivityResultLauncher<IntentSenderRequest>? = null,
        mode: AutoUpdateMode = AutoUpdateMode.FLEXIBLE,
        wifiOnly: Boolean = false,
        manualCheck: Boolean = false,
        onCheckedTimestamp: suspend (Long) -> Unit = {}
    ) {
        if (!hasNetworkConnection()) {
            if (manualCheck) {
                _state.update {
                    it.copy(
                        isChecking = false,
                        statusMessage = "Sin conexión a internet. Las transferencias por cable siguen activas."
                    )
                }
            }
            return
        }

        if (!manualCheck && wifiOnly && !isOnWifi()) {
            _state.update {
                it.copy(
                    isChecking = false,
                    statusMessage = "Esperando red WiFi para comprobar actualizaciones."
                )
            }
            return
        }

        _state.update {
            it.copy(
                isChecking = true,
                statusMessage = "Buscando actualizaciones..."
            )
        }

        // 1. Consulta oficial a Google Play In-App Updates
        var playUpdateDetected = false
        runCatching {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
                cachedUpdateInfo = info
                val now = System.currentTimeMillis()
                val available = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                val downloaded = info.installStatus() == InstallStatus.DOWNLOADED

                if (downloaded) {
                    playUpdateDetected = true
                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = true,
                            readyToCompleteInstall = true,
                            lastCheckedMillis = now,
                            statusMessage = "Actualización descargada y lista para instalar."
                        )
                    }
                    return@addOnSuccessListener
                }

                if (available) {
                    playUpdateDetected = true
                    val updateType = if (mode == AutoUpdateMode.IMMEDIATE && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                        AppUpdateType.IMMEDIATE
                    } else {
                        AppUpdateType.FLEXIBLE
                    }
                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = true,
                            availableVersionCode = info.availableVersionCode(),
                            latestVersionName = "v${info.availableVersionCode()}",
                            releaseNotes = "Nueva versión oficial disponible en Google Play.",
                            lastCheckedMillis = now,
                            statusMessage = "Nueva versión disponible para actualizar."
                        )
                    }
                    if (autoTriggerLauncher != null && info.isUpdateTypeAllowed(updateType)) {
                        runCatching {
                            appUpdateManager.startUpdateFlowForResult(
                                info,
                                autoTriggerLauncher,
                                AppUpdateOptions.newBuilder(updateType).build()
                            )
                        }
                    }
                }
            }
        }

        // 2. Consulta ligera JSON de GitHub Releases (versión y novedades; sin descarga de APK externo)
        val releaseCheck = fetchLatestGitHubReleaseMetadata()
        val now = System.currentTimeMillis()
        onCheckedTimestamp(now)

        if (!playUpdateDetected) {
            if (releaseCheck != null) {
                val installedVersion = BuildConfig.VERSION_NAME
                val isNewer = isNewerVersion(releaseCheck.tagName, installedVersion)
                if (isNewer) {
                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = true,
                            latestVersionName = releaseCheck.tagName,
                            releaseNotes = releaseCheck.notes.ifBlank { "Mejoras de estabilidad USB y rendimiento." },
                            releaseHtmlUrl = releaseCheck.htmlUrl,
                            lastCheckedMillis = now,
                            statusMessage = "Nueva versión ${releaseCheck.tagName} disponible."
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = false,
                            latestVersionName = releaseCheck.tagName,
                            releaseNotes = null,
                            lastCheckedMillis = now,
                            statusMessage = "Ya tienes la última versión ($installedVersion)."
                        )
                    }
                }
            } else {
                _state.update {
                    it.copy(
                        isChecking = false,
                        lastCheckedMillis = now,
                        statusMessage = if (manualCheck) {
                            "Ya tienes la última versión o no hay nuevas publicaciones en línea."
                        } else {
                            "Actualizaciones automáticas activas."
                        }
                    )
                }
            }
        }
    }

    private data class GitHubReleaseMeta(
        val tagName: String,
        val notes: String,
        val htmlUrl: String
    )

    private suspend fun fetchLatestGitHubReleaseMetadata(): GitHubReleaseMeta? =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(GITHUB_LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "CableLinkRD-Android")
                }
                if (conn.responseCode !in 200..299) {
                    conn.disconnect()
                    return@runCatching null
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val json = JSONObject(body)
                val tag = json.optString("tag_name").ifBlank { json.optString("name") }
                val notes = json.optString("body").take(260).trim()
                val htmlUrl = json.optString("html_url").ifBlank { PLAY_STORE_URL }
                if (tag.isBlank()) null else GitHubReleaseMeta(tag, notes, htmlUrl)
            }.getOrNull()
        }

    fun startPendingUpdate(
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        mode: AutoUpdateMode
    ) {
        val info = cachedUpdateInfo
        if (info != null && info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
            val type = if (mode == AutoUpdateMode.IMMEDIATE && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                AppUpdateType.IMMEDIATE
            } else {
                AppUpdateType.FLEXIBLE
            }
            if (info.isUpdateTypeAllowed(type)) {
                val started = runCatching {
                    appUpdateManager.startUpdateFlowForResult(
                        info,
                        launcher,
                        AppUpdateOptions.newBuilder(type).build()
                    )
                }.isSuccess
                if (started) return
            }
        }
        // Si la actualización viene detectada por metadatos o tienda externa, abrir página oficial en navegador/Play Store
        val targetUrl = _state.value.releaseHtmlUrl ?: PLAY_STORE_URL
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun resumeImmediateUpdateIfInProgress(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ) {
        runCatching {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    _state.update { it.copy(readyToCompleteInstall = true) }
                } else if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                    appUpdateManager.startUpdateFlowForResult(
                        info,
                        launcher,
                        AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                    )
                }
            }
        }
    }

    fun completeFlexibleUpdate() {
        runCatching { appUpdateManager.completeUpdate() }
    }

    /**
     * Permite simular una versión nueva disponible durante pruebas unitarias automatizadas.
     */
    internal fun simulateAvailableUpdateForTest(versionName: String, notes: String) {
        _state.update {
            it.copy(
                isChecking = false,
                updateAvailable = true,
                latestVersionName = versionName,
                releaseNotes = notes,
                releaseHtmlUrl = PLAY_STORE_URL,
                statusMessage = "Nueva versión $versionName disponible."
            )
        }
    }
}
