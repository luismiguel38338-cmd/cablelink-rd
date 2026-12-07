package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ConnectionUiState
import com.example.model.PeerDeviceTelemetry
import com.example.model.RemoteCommandType
import com.example.model.RemoteControlLogEntry
import com.example.model.formatBytes
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.CableTopBar
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.components.UsbStatusPill
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

/**
 * Pantalla 12 · CENTRO DE CONTROL REMOTO
 * Permite controlar funciones reales del otro teléfono conectado por cable USB
 * (audio/multimedia, linterna, timbre de localización, vibración, enlaces, ajustes y telemetría)
 * manteniendo un registro auditable en vivo de cada comando enviado o recibido.
 */
@Composable
fun RemoteControlScreen(
    connectionState: ConnectionUiState,
    peerTelemetry: PeerDeviceTelemetry?,
    controlLogs: List<RemoteControlLogEntry>,
    allowRemoteControl: Boolean,
    onToggleAllowRemote: (Boolean) -> Unit,
    onRefreshUsb: () -> Unit,
    onSendCommand: (RemoteCommandType, String) -> Unit,
    onOpenLiveScreen: () -> Unit,
    onClearLogs: () -> Unit,
    onExportLog: () -> Intent?,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember { mutableStateOf("") }

    LaunchedEffect(connectionState.isDataChannelReady) {
        if (connectionState.isDataChannelReady) {
            onSendCommand(RemoteCommandType.REQUEST_DEVICE_TELEMETRY, "")
        }
    }

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CableTopBar(
                    title = "CONTROL REMOTO",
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
                        if (connectionState.peerModel != null) {
                            Text(
                                text = connectionState.peerModel,
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Permiso local transparente de recepción remota
                    NavyCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DevicesOther,
                                contentDescription = null,
                                tint = CyanAccent
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Permitir control en este teléfono",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Autoriza órdenes entrantes desde el otro teléfono por USB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = allowRemoteControl,
                                onCheckedChange = onToggleAllowRemote,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TextPrimary,
                                    checkedTrackColor = ElectricBlue,
                                    uncheckedThumbColor = TextMuted,
                                    uncheckedTrackColor = NavySurfaceElevated
                                ),
                                modifier = Modifier.testTag("remote_allow_switch")
                            )
                        }
                    }

                    // 1 · ESTADO EN VIVO DEL DISPOSITIVO CONTROLADO
                    NavyCard(
                        highlighted = connectionState.isDataChannelReady,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DISPOSITIVO CONTROLADO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.1.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = CyanAccent
                                )
                                TextButton(
                                    onClick = { onSendCommand(RemoteCommandType.REQUEST_DEVICE_TELEMETRY, "") },
                                    enabled = connectionState.isDataChannelReady
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Actualizar", color = CyanAccent)
                                }
                            }

                            Text(
                                text = peerTelemetry?.deviceModel?.ifBlank { null }
                                    ?: connectionState.peerModel
                                    ?: "Conecta el otro teléfono por cable USB",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            if (peerTelemetry != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TelemetryChip(
                                        icon = Icons.Rounded.BatteryChargingFull,
                                        label = "${peerTelemetry.batteryPercent}% · ${String.format(java.util.Locale.US, "%.1f°C", peerTelemetry.batteryTempC)}",
                                        sublabel = if (peerTelemetry.isCharging) "Cargando" else "Batería",
                                        modifier = Modifier.weight(1f)
                                    )
                                    TelemetryChip(
                                        icon = Icons.Rounded.Storage,
                                        label = formatBytes(peerTelemetry.freeStorageBytes),
                                        sublabel = "Libre de ${formatBytes(peerTelemetry.totalStorageBytes)}",
                                        modifier = Modifier.weight(1f)
                                    )
                                    TelemetryChip(
                                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                        label = "${peerTelemetry.mediaVolumePercent}%",
                                        sublabel = if (peerTelemetry.torchOn) "Linterna ON" else "Multimedia",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Text(
                                    text = if (connectionState.isDataChannelReady) {
                                        "Pulsa «Actualizar» para leer batería, temperatura, volumen y espacio libre del otro teléfono."
                                    } else {
                                        "Todos los comandos y confirmaciones quedan registrados aquí al conectar el cable USB."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    // 2 · CONTROL DE AUDIO Y MULTIMEDIA
                    NavyCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "AUDIO Y MULTIMEDIA DEL OTRO TELÉFONO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.0.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ElectricBlue
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RemoteActionButton(
                                    label = "Subir vol.",
                                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.VOLUME_UP, "") },
                                    modifier = Modifier.weight(1f).testTag("remote_vol_up")
                                )
                                RemoteActionButton(
                                    label = "Bajar vol.",
                                    icon = Icons.AutoMirrored.Rounded.VolumeDown,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.VOLUME_DOWN, "") },
                                    modifier = Modifier.weight(1f).testTag("remote_vol_down")
                                )
                                RemoteActionButton(
                                    label = "Silenciar",
                                    icon = Icons.AutoMirrored.Rounded.VolumeOff,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.VOLUME_MUTE, "") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RemoteActionButton(
                                    label = "Anterior",
                                    icon = Icons.Rounded.SkipPrevious,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.MEDIA_PREVIOUS, "") },
                                    modifier = Modifier.weight(1f)
                                )
                                RemoteActionButton(
                                    label = "Play / Pausa",
                                    icon = Icons.Rounded.PlayArrow,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.MEDIA_PLAY_PAUSE, "") },
                                    modifier = Modifier.weight(1f).testTag("remote_play_pause")
                                )
                                RemoteActionButton(
                                    label = "Siguiente",
                                    icon = Icons.Rounded.SkipNext,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.MEDIA_NEXT, "") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // 3 · HARDWARE, LOCALIZACIÓN Y PANTALLA
                    NavyCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "HARDWARE Y LOCALIZACIÓN",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.0.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ElectricBlue
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RemoteActionButton(
                                    label = if (peerTelemetry?.torchOn == true) "Apagar luz" else "Linterna",
                                    icon = Icons.Rounded.FlashlightOn,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.TOGGLE_TORCH, "") },
                                    modifier = Modifier.weight(1f).testTag("remote_torch_button")
                                )
                                RemoteActionButton(
                                    label = "Hacer sonar",
                                    icon = Icons.Rounded.NotificationsActive,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.RING_FIND_PHONE, "") },
                                    modifier = Modifier.weight(1f).testTag("remote_ring_button")
                                )
                                RemoteActionButton(
                                    label = "Silenciar",
                                    icon = Icons.Rounded.NotificationsOff,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.STOP_RING, "") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RemoteActionButton(
                                    label = "Vibrar",
                                    icon = Icons.Rounded.Vibration,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.VIBRATE_PULSE, "") },
                                    modifier = Modifier.weight(1f).testTag("remote_vibrate_button")
                                )
                                RemoteActionButton(
                                    label = "Pantalla",
                                    icon = Icons.Rounded.Brightness6,
                                    enabled = connectionState.isDataChannelReady,
                                    onClick = { onSendCommand(RemoteCommandType.OPEN_SYSTEM_DISPLAY_SETTINGS, "") },
                                    modifier = Modifier.weight(1f)
                                )
                                RemoteActionButton(
                                    label = "Ver en vivo",
                                    icon = Icons.Rounded.Cast,
                                    enabled = true,
                                    onClick = onOpenLiveScreen,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // 4 · ABRIR ENLACE EN EL OTRO DISPOSITIVO
                    NavyCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "ABRIR ENLACE EN EL OTRO TELÉFONO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.0.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ElectricBlue
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                placeholder = { Text("https://ejemplo.com", color = TextMuted) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyanAccent,
                                    unfocusedBorderColor = NavyBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            GradientPrimaryButton(
                                text = "ENVIAR Y ABRIR ENLACE",
                                enabled = connectionState.isDataChannelReady && urlInput.isNotBlank(),
                                height = 46.dp,
                                onClick = {
                                    onSendCommand(RemoteCommandType.OPEN_URL, urlInput)
                                    urlInput = ""
                                },
                                leadingContent = {
                                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = TextPrimary)
                                }
                            )
                        }
                    }

                    // 5 · REGISTRO AUDITABLE DE CONTROL REMOTO
                    NavyCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "REGISTRO DE CONTROL (${controlLogs.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.0.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = CyanAccent
                                )
                                Row {
                                    TextButton(
                                        onClick = {
                                            val intent = onExportLog()
                                            if (intent != null) {
                                                runCatching {
                                                    context.startActivity(Intent.createChooser(intent, "Exportar registro USB"))
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Exportar", color = CyanAccent)
                                    }
                                    if (controlLogs.isNotEmpty()) {
                                        TextButton(onClick = onClearLogs) {
                                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            if (controlLogs.isEmpty()) {
                                Text(
                                    text = "Cada orden enviada o recibida por cable USB quedará registrada aquí con hora exacta, dispositivo y confirmación real.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    controlLogs.take(25).forEach { log ->
                                        ControlLogRow(log)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: ImageVector,
    label: String,
    sublabel: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = NavySurfaceElevated,
        border = BorderStroke(1.dp, NavyBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Icon(icon, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RemoteActionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (enabled) CyanAccent.copy(alpha = 0.45f) else NavyBorder),
        modifier = modifier.height(64.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) CyanAccent else TextMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) TextPrimary else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ControlLogRow(entry: RemoteControlLogEntry) {
    val badgeColor = when (entry.statusLabel) {
        "EJECUTADO" -> SuccessGreen
        "PENDIENTE" -> WarningAmber
        else -> ErrorRed
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = NavySurfaceElevated,
        border = BorderStroke(1.dp, NavyBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.statusLabel == "EJECUTADO") Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = entry.statusLabel,
                    tint = badgeColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${entry.direction} · ${entry.command.label}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = entry.timeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = CyanAccent
                )
                Text(
                    text = entry.statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeColor
                )
            }
        }
    }
}
