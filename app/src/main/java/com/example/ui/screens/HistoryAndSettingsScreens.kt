package com.example.ui.screens

import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HistoryEntity
import com.example.model.AppSettings
import com.example.model.ScreenQuality
import com.example.model.formatBytes
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.CableTopBar
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.update.AppUpdateUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pantalla 9 · HISTORIAL
 * Todo lo pasado y recibido, con fecha, tipo (archivo/juego/pantalla), tamaño,
 * estado (Completado/Cancelado) y opción de limpiar el historial.
 */
@Composable
fun HistoryScreen(
    items: List<HistoryEntity>,
    onClearHistory: () -> Unit,
    onBuildOpenIntent: (String, Boolean) -> Intent?,
    onBack: (() -> Unit)?,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var showConfirmClear by remember { mutableStateOf(false) }

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CableTopBar(
                    title = "HISTORIAL",
                    onBack = onBack,
                    onOpenSettings = onOpenSettings
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "TRANSFERENCIAS RECIENTES",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextMuted
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = NavyBorder,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Sin transferencias todavía",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Aquí aparecerán tus archivos, juegos, apps y sesiones de pantalla compartida por cable USB.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(items, key = { it.id }) { entry ->
                            HistoryRowCard(
                                entry = entry,
                                onClick = {
                                    val path = entry.localPathOrUri ?: return@HistoryRowCard
                                    val intent = onBuildOpenIntent(path, entry.isApk)
                                    if (intent != null) {
                                        runCatching { context.startActivity(intent) }
                                    }
                                }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showConfirmClear = true },
                    enabled = items.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (items.isNotEmpty()) CyanAccent else NavyBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("clear_history_button")
                ) {
                    Text(
                        text = "LIMPIAR HISTORIAL",
                        color = if (items.isNotEmpty()) CyanAccent else TextMuted,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }

    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            containerColor = NavySurface,
            title = { Text("¿Limpiar historial?", color = TextPrimary) },
            text = {
                Text(
                    "Se eliminarán los registros mostrados en esta lista. Tus archivos guardados en la carpeta CableLink no se borrarán.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showConfirmClear = false
                    }
                ) {
                    Text("Limpiar", color = CyanAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun HistoryRowCard(
    entry: HistoryEntity,
    onClick: () -> Unit
) {
    val completed = entry.status == "COMPLETADO"
    NavyCard(
        onClick = if (entry.localPathOrUri != null) onClick else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElectricBlue.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (entry.type) {
                        "JUEGO" -> Icons.Rounded.Android
                        "PANTALLA" -> Icons.Rounded.Cast
                        else -> Icons.Rounded.Description
                    },
                    contentDescription = entry.type,
                    tint = CyanAccent
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val sizeLabel = if (entry.sizeBytes > 0L) "${formatBytes(entry.sizeBytes)} · " else ""
                val statusLabel = if (completed) "Completado" else "Cancelado"
                Text(
                    text = "$sizeLabel${formatRelativeTime(entry.timestampMillis)} · ${entry.direction.lowercase().replaceFirstChar { it.uppercase() }} · $statusLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (completed) SuccessGreen else NavySurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (completed) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = entry.status,
                    tint = if (completed) Color.White else TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun formatRelativeTime(timestamp: Long): String {
    val timeText = SimpleDateFormat("h:mm a", Locale("es", "DO")).format(Date(timestamp))
    return if (DateUtils.isToday(timestamp)) {
        "Hoy $timeText"
    } else {
        SimpleDateFormat("dd MMM", Locale("es", "DO")).format(Date(timestamp))
    }
}

/**
 * Pantalla 10 · AJUSTES AMPLIADOS
 * Secciones: CONEXIÓN, ACTUALIZACIONES, TRANSFERENCIAS, PANTALLA COMPARTIDA y SOPORTE.
 * Sin texto ni icono de versión al pie.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    updateState: AppUpdateUiState,
    logEventsCount: Int,
    onUpdateKeepConnectionScreenOff: (Boolean) -> Unit,
    onUpdateAutoReconnectUsb: (Boolean) -> Unit,
    onUpdateKeepAlivePing: (Boolean) -> Unit,
    onUpdateConnectionTimeout: (Int) -> Unit,
    onUpdateAutoCheckUpdates: (Boolean) -> Unit,
    onUpdateWifiOnlyUpdates: (Boolean) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onTriggerUpdate: () -> Unit,
    onCompleteFlexibleUpdate: () -> Unit,
    onUpdateDestinationFolder: (String) -> Unit,
    onUpdateSoundOnComplete: (Boolean) -> Unit,
    onUpdateVibrateOnComplete: (Boolean) -> Unit,
    onUpdateKeepScreenOn: (Boolean) -> Unit,
    onUpdateVerifySha256: (Boolean) -> Unit,
    onUpdateUsbChunkSizeKb: (Int) -> Unit,
    onUpdateDefaultQuality: (ScreenQuality) -> Unit,
    onUpdateAllowRemoteControl: (Boolean) -> Unit,
    onExportConnectionLog: () -> Intent?,
    onOpenRemoteControl: () -> Unit,
    onOpenOptimizer: () -> Unit,
    onOpenTools: () -> Unit,
    onResetDefaults: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showFolderDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showTimeoutDialog by remember { mutableStateOf(false) }
    var showNotifyModeDialog by remember { mutableStateOf(false) }
    var showChunkDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var folderInput by remember(settings.destinationFolderName) { mutableStateOf(settings.destinationFolderName) }

    val notifySummary = when {
        settings.soundOnComplete && settings.vibrateOnComplete -> "Sonido y vibración"
        settings.soundOnComplete -> "Solo sonido"
        settings.vibrateOnComplete -> "Solo vibración"
        else -> "Nada"
    }

    val chunkSummary = if (settings.usbChunkSizeKb <= 0) "Automático" else "${settings.usbChunkSizeKb} KB"

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CableTopBar(
                    title = "AJUSTES",
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    // ---------- 1 · CONEXIÓN ----------
                    SettingsSectionHeader("CONEXIÓN")
                    SettingsSwitchRow(
                        title = "Mantener conexión con pantalla apagada",
                        checked = settings.keepConnectionScreenOff,
                        onCheckedChange = onUpdateKeepConnectionScreenOff,
                        modifier = Modifier.testTag("settings_keep_conn_screen_off_switch")
                    )
                    SettingsSwitchRow(
                        title = "Reconexión automática ante cortes",
                        checked = settings.autoReconnectUsb,
                        onCheckedChange = onUpdateAutoReconnectUsb,
                        modifier = Modifier.testTag("settings_auto_reconnect_switch")
                    )
                    SettingsSwitchRow(
                        title = "Latido de conexión cada 2 s (Keep-alive)",
                        checked = settings.keepAlivePingEnabled,
                        onCheckedChange = onUpdateKeepAlivePing,
                        modifier = Modifier.testTag("settings_keep_alive_switch")
                    )
                    SettingsSwitchRow(
                        title = "Permitir control remoto desde otro teléfono USB",
                        checked = settings.allowRemoteControl,
                        onCheckedChange = onUpdateAllowRemoteControl,
                        modifier = Modifier.testTag("settings_allow_remote_switch")
                    )
                    SettingsClickRow(
                        title = "Tiempo de espera de conexión:",
                        value = "${settings.connectionTimeoutSeconds} s",
                        onClick = { showTimeoutDialog = true },
                        modifier = Modifier.testTag("settings_timeout_row")
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // ---------- 2 · ACTUALIZACIONES ----------
                    SettingsSectionHeader("ACTUALIZACIONES")
                    SettingsSwitchRow(
                        title = "Actualizaciones automáticas",
                        checked = settings.autoCheckUpdates,
                        onCheckedChange = onUpdateAutoCheckUpdates,
                        modifier = Modifier.testTag("settings_auto_updates_switch")
                    )
                    SettingsSwitchRow(
                        title = "Descargar solo con WiFi",
                        checked = settings.wifiOnlyUpdates,
                        onCheckedChange = onUpdateWifiOnlyUpdates,
                        modifier = Modifier.testTag("settings_wifi_updates_switch")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    NavyCard(
                        highlighted = updateState.updateAvailable || updateState.readyToCompleteInstall,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = CyanAccent
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (updateState.updateAvailable && updateState.latestVersionName != null) {
                                            "Nueva versión ${updateState.latestVersionName}"
                                        } else {
                                            "Estado de actualización"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = updateState.statusMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                                if (updateState.isChecking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = CyanAccent
                                    )
                                }
                            }
                            if (!updateState.releaseNotes.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = updateState.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            if (updateState.isDownloading) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { updateState.downloadProgressPercent / 100f },
                                    color = CyanAccent,
                                    trackColor = NavySurfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onCheckUpdatesNow,
                                    enabled = !updateState.isChecking,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_check_updates_button")
                                ) {
                                    Text("Buscar actualizaciones ahora", color = CyanAccent, maxLines = 1)
                                }
                                if (updateState.readyToCompleteInstall) {
                                    GradientPrimaryButton(
                                        text = "INSTALAR",
                                        onClick = onCompleteFlexibleUpdate,
                                        height = 44.dp,
                                        modifier = Modifier.weight(0.75f)
                                    )
                                } else if (updateState.updateAvailable) {
                                    GradientPrimaryButton(
                                        text = "ACTUALIZAR",
                                        onClick = onTriggerUpdate,
                                        height = 44.dp,
                                        modifier = Modifier
                                            .weight(0.75f)
                                            .testTag("settings_trigger_update_button")
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // ---------- 3 · TRANSFERENCIAS ----------
                    SettingsSectionHeader("TRANSFERENCIAS")
                    SettingsClickRow(
                        title = "Carpeta de destino:",
                        value = settings.destinationFolderName,
                        onClick = { showFolderDialog = true },
                        modifier = Modifier.testTag("settings_folder_row")
                    )
                    SettingsClickRow(
                        title = "Avisar al terminar:",
                        value = notifySummary,
                        onClick = { showNotifyModeDialog = true },
                        modifier = Modifier.testTag("settings_notify_mode_row")
                    )
                    SettingsSwitchRow(
                        title = "Mantener pantalla encendida al transferir",
                        checked = settings.keepScreenOn,
                        onCheckedChange = onUpdateKeepScreenOn,
                        modifier = Modifier.testTag("settings_keep_screen_switch")
                    )
                    SettingsSwitchRow(
                        title = "Verificar integridad SHA-256",
                        checked = settings.verifySha256,
                        onCheckedChange = onUpdateVerifySha256,
                        modifier = Modifier.testTag("settings_sha256_switch")
                    )
                    SettingsClickRow(
                        title = "Velocidad (bloque USB):",
                        value = chunkSummary,
                        onClick = { showChunkDialog = true },
                        modifier = Modifier.testTag("settings_chunk_row")
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // ---------- 4 · PANTALLA COMPARTIDA ----------
                    SettingsSectionHeader("PANTALLA COMPARTIDA")
                    SettingsClickRow(
                        title = "Calidad por defecto:",
                        value = settings.defaultScreenQuality.label,
                        onClick = { showQualityDialog = true },
                        modifier = Modifier.testTag("settings_quality_row")
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // ---------- 5 · SOPORTE ----------
                    SettingsSectionHeader("SOPORTE")
                    Spacer(modifier = Modifier.height(6.dp))

                    SettingsActionCard(
                        icon = Icons.Rounded.Share,
                        title = "Exportar registro de conexión",
                        subtitle = "$logEventsCount eventos USB registrados",
                        onClick = {
                            val intent = onExportConnectionLog()
                            if (intent != null) {
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Compartir registro USB"))
                                }
                            }
                        },
                        modifier = Modifier.testTag("settings_export_log_row")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsActionCard(
                        icon = Icons.Rounded.DevicesOther,
                        title = "Panel de control y sincronización",
                        subtitle = "Enlace sin cable, autorización por PIN y control remoto",
                        onClick = onOpenRemoteControl,
                        modifier = Modifier.testTag("settings_open_remote_row")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsActionCard(
                        icon = Icons.Rounded.CleaningServices,
                        title = "Optimizador del dispositivo",
                        subtitle = "Espacio real, memoria RAM, batería y limpieza de caché",
                        onClick = onOpenOptimizer,
                        modifier = Modifier.testTag("settings_open_optimizer_row")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsActionCard(
                        icon = Icons.Rounded.Build,
                        title = "Abrir Centro de Herramientas",
                        subtitle = "Contactos, notas USB, SHA-256, velocidad y diagnóstico",
                        onClick = onOpenTools,
                        modifier = Modifier.testTag("settings_open_tools_row")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsActionCard(
                        icon = Icons.Rounded.RestartAlt,
                        title = "Restablecer ajustes por defecto",
                        subtitle = "Vuelve la configuración recomendada de fábrica",
                        onClick = onResetDefaults,
                        modifier = Modifier.testTag("settings_reset_row")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsActionCard(
                        icon = Icons.Outlined.Info,
                        title = "Acerca de CableLink RD",
                        subtitle = "Información del producto y arquitectura USB",
                        onClick = { showAboutDialog = true },
                        modifier = Modifier.testTag("settings_about_row")
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            containerColor = NavySurface,
            title = { Text("Carpeta de destino", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = folderInput,
                    onValueChange = { folderInput = it },
                    singleLine = true,
                    label = { Text("Nombre de la carpeta", color = TextSecondary) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanAccent,
                        unfocusedBorderColor = NavyBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateDestinationFolder(folderInput)
                        showFolderDialog = false
                    }
                ) { Text("Guardar", color = CyanAccent) }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }

    if (showTimeoutDialog) {
        AlertDialog(
            onDismissRequest = { showTimeoutDialog = false },
            containerColor = NavySurface,
            title = { Text("Tiempo de espera de conexión", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 20).forEach { secs ->
                        NavyCard(
                            highlighted = settings.connectionTimeoutSeconds == secs,
                            onClick = {
                                onUpdateConnectionTimeout(secs)
                                showTimeoutDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "$secs segundos" + if (secs == 10) " (Recomendado)" else "",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimeoutDialog = false }) { Text("Cerrar", color = CyanAccent) }
            }
        )
    }

    if (showNotifyModeDialog) {
        val options = listOf(
            Triple("Sonido y vibración", true, true),
            Triple("Solo sonido", true, false),
            Triple("Solo vibración", false, true),
            Triple("Nada", false, false)
        )
        AlertDialog(
            onDismissRequest = { showNotifyModeDialog = false },
            containerColor = NavySurface,
            title = { Text("Avisar al terminar", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (label, sound, vib) ->
                        val selected = settings.soundOnComplete == sound && settings.vibrateOnComplete == vib
                        NavyCard(
                            highlighted = selected,
                            onClick = {
                                onUpdateSoundOnComplete(sound)
                                onUpdateVibrateOnComplete(vib)
                                showNotifyModeDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = label,
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifyModeDialog = false }) { Text("Cerrar", color = CyanAccent) }
            }
        )
    }

    if (showChunkDialog) {
        val options = listOf(
            0 to "Automático (adapta 64–128 KB)",
            32 to "32 KB (máxima compatibilidad OTG)",
            64 to "64 KB (estándar USB 2.0)",
            128 to "128 KB (alta velocidad USB-C)"
        )
        AlertDialog(
            onDismissRequest = { showChunkDialog = false },
            containerColor = NavySurface,
            title = { Text("Tamaño de bloque USB", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (kb, label) ->
                        NavyCard(
                            highlighted = settings.usbChunkSizeKb == kb,
                            onClick = {
                                onUpdateUsbChunkSizeKb(kb)
                                showChunkDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = label,
                                color = TextPrimary,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChunkDialog = false }) { Text("Cerrar", color = CyanAccent) }
            }
        )
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = NavySurface,
            title = { Text("Calidad por defecto", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ScreenQuality.entries.forEach { quality ->
                        NavyCard(
                            highlighted = quality == settings.defaultScreenQuality,
                            onClick = {
                                onUpdateDefaultQuality(quality)
                                showQualityDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(quality.label, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${quality.width}x${quality.height} · ${quality.fps} fps",
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) { Text("Cerrar", color = CyanAccent) }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = NavySurface,
            title = { Text("CABLELINK RD · LM Produce", color = TextPrimary) },
            text = {
                Text(
                    "Puente directo entre dos teléfonos Android por cable USB-C a USB-C o adaptador OTG, sin internet ni WiFi.\n\n" +
                        "Cuenta con servicio persistente en primer plano, latido USB cada 2 segundos, reconexión automática de 10 segundos, " +
                        "verificación SHA-256 e integración oficial con Google Play Updates.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Cerrar", color = CyanAccent) }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.1.sp,
            fontWeight = FontWeight.Bold
        ),
        color = ElectricBlue
    )
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun SettingsActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavyCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = CyanAccent)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = TextMuted
            )
        }
    }
}

@Composable
private fun SettingsClickRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = CyanAccent
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = TextMuted
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = ElectricBlue,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = NavySurfaceElevated
            )
        )
    }
}
