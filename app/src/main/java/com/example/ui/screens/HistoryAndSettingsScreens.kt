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
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
 * Pantalla 10 · AJUSTES
 * Carpeta de destino, calidad de pantalla por defecto, mantener pantalla encendida al transferir,
 * aviso al terminar (sonido/vibración), tema fijo y «Acerca de CableLink RD».
 * Sin texto ni icono de versión en pantalla.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateDestinationFolder: (String) -> Unit,
    onUpdateDefaultQuality: (ScreenQuality) -> Unit,
    onUpdateKeepScreenOn: (Boolean) -> Unit,
    onUpdateSoundOnComplete: (Boolean) -> Unit,
    onUpdateVibrateOnComplete: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    var showFolderDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var folderInput by remember(settings.destinationFolderName) { mutableStateOf(settings.destinationFolderName) }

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
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "GENERAL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(10.dp))

                SettingsClickRow(
                    title = "Carpeta de destino:",
                    value = settings.destinationFolderName,
                    onClick = { showFolderDialog = true },
                    modifier = Modifier.testTag("settings_folder_row")
                )

                SettingsClickRow(
                    title = "Calidad de pantalla:",
                    value = if (settings.defaultScreenQuality == ScreenQuality.HD) "HD" else "Fluida",
                    onClick = { showQualityDialog = true },
                    modifier = Modifier.testTag("settings_quality_row")
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "TRANSFERENCIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(10.dp))

                SettingsSwitchRow(
                    title = "Mantener pantalla encendida al transferir",
                    checked = settings.keepScreenOn,
                    onCheckedChange = onUpdateKeepScreenOn,
                    modifier = Modifier.testTag("settings_keep_screen_switch")
                )

                SettingsSwitchRow(
                    title = "Avisar al terminar con sonido",
                    checked = settings.soundOnComplete,
                    onCheckedChange = onUpdateSoundOnComplete,
                    modifier = Modifier.testTag("settings_sound_switch")
                )

                SettingsSwitchRow(
                    title = "Vibración al terminar",
                    checked = settings.vibrateOnComplete,
                    onCheckedChange = onUpdateVibrateOnComplete,
                    modifier = Modifier.testTag("settings_vibrate_switch")
                )

                Spacer(modifier = Modifier.height(20.dp))

                NavyCard(
                    onClick = { showAboutDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_about_row")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = CyanAccent
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Acerca de CableLink RD",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = TextMuted
                        )
                    }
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
                ) {
                    Text("Guardar", color = CyanAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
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
                TextButton(onClick = { showQualityDialog = false }) {
                    Text("Cerrar", color = CyanAccent)
                }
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
                        "Tema visual fijo azul marino optimizado para transferencias largas y baja fatiga visual. " +
                        "Los archivos recibidos se guardan verificados con SHA-256 en la carpeta seleccionada.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Cerrar", color = CyanAccent)
                }
            }
        )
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
            .padding(vertical = 14.dp, horizontal = 4.dp),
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
            .padding(vertical = 8.dp, horizontal = 4.dp),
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
