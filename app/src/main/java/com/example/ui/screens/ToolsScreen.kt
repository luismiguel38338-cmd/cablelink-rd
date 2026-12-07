package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.CableInspectionResult
import com.example.model.ConnectionLogEntry
import com.example.model.ConnectionUiState
import com.example.model.FileHashResult
import com.example.model.QuickNoteMessage
import com.example.model.SharedClipboardState
import com.example.model.SmartSyncSummary
import com.example.model.SpeedTestResult
import com.example.model.UsbDiagnosticSnapshot
import com.example.model.formatBytes
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.CableTopBar
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.components.UsbStatusPill
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

private enum class ToolsFilter(val label: String) {
    ALL("Todas"),
    CONTROL_SYSTEM("Control y Optimizador"),
    USB_NET("USB y Comunicación"),
    FILES_DIAG("Archivos y Diagnóstico")
}

/**
 * Pantalla 11 · CENTRO DE HERRAMIENTAS PRO
 * Reúne 10+ utilidades reales sobre el enlace USB y diagnóstico local,
 * además de accesos directos al Centro de Control Remoto y Optimizador del Dispositivo.
 * Sin texto ni icono de versión al pie.
 */
@Composable
fun ToolsScreen(
    connectionState: ConnectionUiState,
    diagnostics: UsbDiagnosticSnapshot,
    cableInspection: CableInspectionResult,
    speedTestState: SpeedTestResult,
    clipboardState: SharedClipboardState,
    smartSyncSummary: SmartSyncSummary,
    quickNotes: List<QuickNoteMessage>,
    fileHashResult: FileHashResult,
    connectionLogs: List<ConnectionLogEntry>,
    feedbackMessage: String?,
    onClearFeedback: () -> Unit,
    onRefreshUsb: () -> Unit,
    onExportAndSendContacts: () -> Unit,
    onSendClipboardText: (String) -> Unit,
    onCompareOnlyNewFolder: (Uri?) -> Unit,
    onCompareOnlyNewMedia: (List<Uri>) -> Unit,
    onSendOnlyNewFiles: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onInspectCable: () -> Unit,
    onStartBackupFolder: (Uri?, String) -> Unit,
    onClearTempFiles: () -> Unit,
    onSendQuickNote: (String) -> Unit,
    onClearQuickNotes: () -> Unit,
    onPickFileToHash: (Uri?) -> Unit,
    onExportConnectionLog: () -> Intent?,
    onOpenRemoteControl: () -> Unit,
    onOpenOptimizer: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var clipboardInput by remember { mutableStateOf("") }
    var contactsDeniedNotice by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf(ToolsFilter.ALL) }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            snackbarHostState.showSnackbar(feedbackMessage)
            onClearFeedback()
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            contactsDeniedNotice = false
            onExportAndSendContacts()
        } else {
            contactsDeniedNotice = true
        }
    }

    val smartSyncFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        onCompareOnlyNewFolder(uri)
    }

    val smartSyncMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 60)
    ) { uris ->
        if (uris.isNotEmpty()) onCompareOnlyNewMedia(uris)
    }

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onStartBackupFolder(uri, "Carpeta")
        }
    }

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CableTopBar(
                    title = "HERRAMIENTAS",
                    onBack = onBack,
                    onOpenSettings = onOpenSettings
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UsbStatusPill(
                            status = connectionState.hardwareStatus,
                            label = connectionState.activeUsbModeLabel,
                            onClick = onRefreshUsb
                        )
                        if (connectionState.lastPingLatencyMs != null) {
                            Text(
                                text = "Latido ${connectionState.lastPingLatencyMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanAccent
                            )
                        }
                    }

                    // Filtros de categoría para navegar todas las herramientas
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToolsFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue.copy(alpha = 0.25f),
                                    selectedLabelColor = CyanAccent,
                                    containerColor = NavySurfaceElevated,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }

                    if (activeFilter == ToolsFilter.ALL || activeFilter == ToolsFilter.CONTROL_SYSTEM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NavyCard(
                                onClick = onOpenRemoteControl,
                                highlighted = connectionState.isDataChannelReady,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tools_open_remote_card")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Icon(Icons.Rounded.DevicesOther, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Control remoto", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                                    Text("Audio, linterna y timbre", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                            NavyCard(
                                onClick = onOpenOptimizer,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tools_open_optimizer_card")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Optimizador", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                                    Text("Espacio, RAM y caché", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }

                    if (activeFilter == ToolsFilter.ALL || activeFilter == ToolsFilter.USB_NET) {
                        // NOTAS Y CHAT DIRECTO USB
                        QuickNotesToolCard(
                            isChannelReady = connectionState.isDataChannelReady,
                            notes = quickNotes,
                            onSendNote = onSendQuickNote,
                            onClearNotes = onClearQuickNotes
                        )

                        // PORTAPAPELES COMPARTIDO
                        ToolSectionCard(
                            title = "PORTAPAPELES COMPARTIDO",
                            subtitle = "Envía un texto o enlace al instante y pégalo en el otro teléfono",
                            icon = Icons.Rounded.ContentPaste
                        ) {
                            OutlinedTextField(
                                value = clipboardInput,
                                onValueChange = { clipboardInput = it },
                                placeholder = { Text("Escribe o pega texto o enlace...", color = TextMuted) },
                                singleLine = false,
                                maxLines = 3,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyanAccent,
                                    unfocusedBorderColor = NavyBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tool_clipboard_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                        if (clipText.isNotEmpty()) clipboardInput = clipText
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pegar de aquí", color = CyanAccent, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onSendClipboardText(clipboardInput) },
                                    enabled = clipboardInput.isNotBlank() && connectionState.isDataChannelReady,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_clipboard_send_button")
                                ) {
                                    Icon(Icons.Rounded.Send, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Enviar USB", color = TextPrimary, maxLines = 1)
                                }
                            }

                            clipboardState.lastReceivedText?.let { received ->
                                Spacer(modifier = Modifier.height(10.dp))
                                NavyCard(highlighted = true) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Recibido desde el otro teléfono:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanAccent
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = received,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            maxLines = 3
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cm.setPrimaryClip(ClipData.newPlainText("CableLink RD", received))
                                                }
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Copiar", color = CyanAccent)
                                            }
                                            if (received.startsWith("http://") || received.startsWith("https://")) {
                                                TextButton(
                                                    onClick = {
                                                        runCatching {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(received)))
                                                        }
                                                    }
                                                ) {
                                                    Text("Abrir enlace", color = ElectricBlue)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // PASAR CONTACTOS
                        ToolSectionCard(
                            title = "PASAR CONTACTOS",
                            subtitle = "Exporta tu agenda en vCard (.vcf) y envíala por el cable lista para importar",
                            icon = Icons.Rounded.Contacts
                        ) {
                            if (contactsDeniedNotice) {
                                Text(
                                    text = "Necesitas conceder el permiso de Contactos para leer tu agenda y enviarla por USB.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarningAmber
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            GradientPrimaryButton(
                                text = "ENVIAR AGENDA POR CABLE",
                                onClick = {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.READ_CONTACTS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        contactsDeniedNotice = false
                                        onExportAndSendContacts()
                                    } else {
                                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    }
                                },
                                height = 48.dp,
                                modifier = Modifier.testTag("tool_contacts_button")
                            )
                        }
                    }

                    if (activeFilter == ToolsFilter.ALL || activeFilter == ToolsFilter.FILES_DIAG) {
                        // SOLO LO NUEVO
                        ToolSectionCard(
                            title = "SOLO LO NUEVO",
                            subtitle = "Compara con el otro teléfono y pasa únicamente los archivos que no tenga",
                            icon = Icons.Rounded.CompareArrows
                        ) {
                            Text(
                                text = smartSyncSummary.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            if (smartSyncSummary.isComparing) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    color = CyanAccent,
                                    trackColor = NavySurfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        smartSyncMediaLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_smart_sync_media")
                                ) {
                                    Text("Fotos / Videos", color = CyanAccent, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { smartSyncFolderLauncher.launch(null) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_smart_sync_folder")
                                ) {
                                    Text("Elegir carpeta", color = TextPrimary, maxLines = 1)
                                }
                            }
                            if (smartSyncSummary.newCandidates.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                GradientPrimaryButton(
                                    text = "PASAR SOLO LOS ${smartSyncSummary.newCandidates.size} NUEVOS",
                                    onClick = onSendOnlyNewFiles,
                                    enabled = connectionState.isDataChannelReady,
                                    height = 48.dp,
                                    modifier = Modifier.testTag("tool_smart_sync_send_button")
                                )
                            }
                        }

                        // VERIFICADOR SHA-256 Y MD5
                        FileHashVerifierToolCard(
                            hashResult = fileHashResult,
                            onPickFileToHash = onPickFileToHash
                        )

                        // COPIA DE SEGURIDAD
                        ToolSectionCard(
                            title = "COPIA DE SEGURIDAD",
                            subtitle = "Respalda tus carpetas (Fotos, Documentos, Descargas) con fecha en el otro teléfono",
                            icon = Icons.Rounded.Backup
                        ) {
                            Text(
                                text = "Almacenamiento libre aquí: ${formatBytes(diagnostics.freeStorageBytes)} de ${formatBytes(diagnostics.totalStorageBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            GradientPrimaryButton(
                                text = "ELEGIR CARPETA PARA RESPALDAR",
                                onClick = { backupFolderLauncher.launch(null) },
                                enabled = connectionState.isDataChannelReady,
                                height = 48.dp,
                                modifier = Modifier.testTag("tool_backup_button")
                            )
                        }
                    }

                    if (activeFilter == ToolsFilter.ALL || activeFilter == ToolsFilter.USB_NET || activeFilter == ToolsFilter.CONTROL_SYSTEM) {
                        // PRUEBA DE VELOCIDAD DEL CABLE
                        ToolSectionCard(
                            title = "PRUEBA DE VELOCIDAD DEL CABLE",
                            subtitle = "Mide los MB/s reales de tu cable y verifica si soporta alta velocidad",
                            icon = Icons.Rounded.Speed
                        ) {
                            if (speedTestState.mbPerSec > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = String.format(java.util.Locale.US, "%.1f MB/s", speedTestState.mbPerSec),
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CyanAccent
                                    )
                                    Text(
                                        text = "Tiempo: ${speedTestState.durationMs} ms" +
                                            (speedTestState.rttMs?.let { " · Latido ${it}ms" } ?: ""),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = speedTestState.verdict,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            if (speedTestState.isRunning) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    color = CyanAccent,
                                    trackColor = NavySurfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onRunSpeedTest,
                                enabled = !speedTestState.isRunning && connectionState.isDataChannelReady,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tool_speed_test_button")
                            ) {
                                Text(
                                    text = if (speedTestState.isRunning) "MIDIÉNDOSE..." else "PROBAR VELOCIDAD REAL (4 MB)",
                                    color = if (connectionState.isDataChannelReady) CyanAccent else TextMuted
                                )
                            }
                        }

                        // REVISAR EL CABLE Y HARDWARE
                        ToolSectionCard(
                            title = "REVISAR EL CABLE",
                            subtitle = "Comprueba si el cable sirve para datos o si es solo de carga",
                            icon = Icons.Rounded.Cable
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (cableInspection.isDataCapable) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.WarningAmber
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        cableInspection.isDataCapable -> SuccessGreen
                                        cableInspection.isChargeOnly -> WarningAmber
                                        else -> CyanAccent
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = cableInspection.statusTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (cableInspection.isChargeOnly) WarningAmber else TextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = cableInspection.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Host USB: ${if (diagnostics.supportsUsbHost) "Sí" else "No"} · Accesorio AOA: ${if (diagnostics.supportsUsbAccessory) "Sí" else "No"} · Video H.264: ${if (diagnostics.supportsAvcCodec) "Sí" else "No"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onInspectCable,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_inspect_cable_button")
                                ) {
                                    Text("REVISAR AHORA", color = CyanAccent)
                                }
                                OutlinedButton(
                                    onClick = onClearTempFiles,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_clean_temp_button")
                                ) {
                                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (diagnostics.partialTempBytes > 0L) {
                                            "Limpiar ${formatBytes(diagnostics.partialTempBytes)}"
                                        } else {
                                            "Cache limpia"
                                        },
                                        color = TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (activeFilter == ToolsFilter.ALL || activeFilter == ToolsFilter.FILES_DIAG || activeFilter == ToolsFilter.CONTROL_SYSTEM) {
                        // VISOR DE EVENTOS USB EN VIVO
                        LiveConnectionLogToolCard(
                            logs = connectionLogs,
                            onExportLog = onExportConnectionLog
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun ToolSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    NavyCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElectricBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = CyanAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}
