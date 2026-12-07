package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.model.ConnectionUiState
import com.example.model.DeviceRole
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.CableTopBar
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

/**
 * Pantalla 3 · ELIGE TU ROL
 * «¿Qué hará este teléfono?» — ESTE TELÉFONO ENVÍA / ESTE TELÉFONO RECIBE.
 * Detecta choques de rol con el otro teléfono y propone el cambio inmediato.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleSelectionScreen(
    connectionState: ConnectionUiState,
    onSelectRole: (DeviceRole) -> Unit,
    onSwapRoleOnConflict: () -> Unit,
    onContinueToConnected: () -> Unit,
    onOpenWirelessSync: () -> Unit = {},
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showHelpSheet by remember { mutableStateOf(false) }

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CableTopBar(
                    title = "Rol del dispositivo",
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
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                    Text(
                        text = "¿Qué hará este teléfono?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Elige el rol para iniciar la transferencia",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    RoleOptionCard(
                        title = "ESTE TELÉFONO ENVÍA",
                        subtitle = "Archivos, juegos y pantalla",
                        icon = Icons.Rounded.ArrowUpward,
                        accentColor = ElectricBlue,
                        selected = connectionState.localRole == DeviceRole.SENDER,
                        onClick = {
                            onSelectRole(DeviceRole.SENDER)
                            if (connectionState.peerRole != DeviceRole.SENDER) {
                                onContinueToConnected()
                            }
                        },
                        modifier = Modifier.testTag("role_sender_card")
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    RoleOptionCard(
                        title = "ESTE TELÉFONO RECIBE",
                        subtitle = "Todo llega a este teléfono",
                        icon = Icons.Rounded.ArrowDownward,
                        accentColor = CyanAccent,
                        selected = connectionState.localRole == DeviceRole.RECEIVER,
                        onClick = {
                            onSelectRole(DeviceRole.RECEIVER)
                            if (connectionState.peerRole != DeviceRole.RECEIVER) {
                                onContinueToConnected()
                            }
                        },
                        modifier = Modifier.testTag("role_receiver_card")
                    )

                    if (connectionState.roleConflict) {
                        Spacer(modifier = Modifier.height(18.dp))
                        NavyCard(highlighted = true) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = "Conflicto de rol",
                                        tint = WarningAmber
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Ambos teléfonos eligieron el mismo rol",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WarningAmber
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "El otro teléfono (${connectionState.peerModel ?: "conectado"}) también está en modo ${roleLabel(connectionState.peerRole)}. Uno debe enviar y el otro recibir.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                GradientPrimaryButton(
                                    text = "CAMBIAR ESTE TELÉFONO AL CONTRARIO",
                                    onClick = {
                                        onSwapRoleOnConflict()
                                        onContinueToConnected()
                                    },
                                    height = 48.dp,
                                    leadingContent = {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = null,
                                            tint = TextPrimary
                                        )
                                    },
                                    modifier = Modifier.testTag("swap_role_button")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    NavyCard(
                        onClick = onOpenWirelessSync,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("role_wireless_sync_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Wifi, contentDescription = null, tint = CyanAccent)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "¿Sin cable USB? Sincroniza sin cable",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Enlaza ambos teléfonos por Wi-Fi o Zona Wi-Fi desde la app",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = CyanAccent
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "El otro teléfono debe elegir la opción contraria",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(onClick = { showHelpSheet = true }) {
                            Text(
                                text = "¿Necesitas ayuda?",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = CyanAccent
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHelpSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHelpSheet = false },
            containerColor = NavySurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Cómo conectar ambos teléfonos por USB",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "1. Usa un cable USB-C a USB-C con soporte de datos (o un adaptador USB OTG en el teléfono que envía + cable USB estándar).\n" +
                        "2. Abre CABLELINK RD en ambos dispositivos.\n" +
                        "3. Cuando Android muestre el diálogo de permiso USB, toca Aceptar.\n" +
                        "4. Si un cable solo carga y no aparecen permisos de datos, prueba otro cable de datos o invierte los extremos USB-C.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun RoleOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavyCard(
        highlighted = selected,
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "— $subtitle",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) CyanAccent else TextSecondary
                )
            }
        }
    }
}

/**
 * Pantalla 4 · CONECTADO
 * Confirmación con los datos de los dos teléfonos (modelo y rol de cada uno)
 * y los tres botones: Enviar archivos · Juegos y Apps · Compartir pantalla.
 */
@Composable
fun ConnectedScreen(
    connectionState: ConnectionUiState,
    onNavigateSendFiles: () -> Unit,
    onNavigateGamesAndApps: () -> Unit,
    onNavigateScreenShare: () -> Unit,
    onNavigateRemoteControl: () -> Unit,
    onNavigateOptimizer: () -> Unit,
    onNavigateTools: () -> Unit,
    onChangeRole: () -> Unit,
    onRefreshUsb: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CableTopBar(
                    title = "Transferencia",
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
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth()) {
                    // Tarjeta superior de estado de enlace
                    NavyCard(highlighted = connectionState.isBothPhonesReady) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp, horizontal = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (connectionState.isDataChannelReady) {
                                            SuccessGreen.copy(alpha = 0.18f)
                                        } else {
                                            WarningAmber.copy(alpha = 0.18f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (connectionState.isDataChannelReady) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.WarningAmber
                                    },
                                    contentDescription = null,
                                    tint = if (connectionState.isDataChannelReady) SuccessGreen else WarningAmber,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = when {
                                    connectionState.isBothPhonesReady -> "CONECTADO"
                                    connectionState.isWirelessConnected -> "ENLACE WI-FI ACTIVO"
                                    connectionState.isDataChannelReady -> "ENLACE USB ACTIVO"
                                    else -> "ESPERANDO ENLACE"
                                },
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = when {
                                    connectionState.roleConflict ->
                                        "Conflicto de roles: cambia el rol en uno de los teléfonos"
                                    connectionState.isBothPhonesReady ->
                                        "Conexión establecida (${connectionState.connectionMode.label}) · Listo para transferir"
                                    connectionState.isDataChannelReady ->
                                        "Esperando confirmación del rol del otro teléfono..."
                                    else ->
                                        connectionState.diagnosticMessage
                                            ?: "Conecta ambos teléfonos por cable USB o sincroniza sin cable por Wi-Fi"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )

                            if (!connectionState.isDataChannelReady || connectionState.roleConflict) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TextButton(onClick = onRefreshUsb) {
                                        Text("Reintentar USB", color = CyanAccent)
                                    }
                                    TextButton(onClick = onNavigateRemoteControl) {
                                        Text("Enlace Wi-Fi", color = SuccessGreen)
                                    }
                                    TextButton(onClick = onChangeRole) {
                                        Text("Cambiar rol", color = ElectricBlue)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Tarjetas lado a lado de ambos teléfonos
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DeviceSummaryCard(
                            header = "Este teléfono",
                            modelName = connectionState.localModel,
                            role = connectionState.localRole,
                            isLocal = true,
                            modifier = Modifier.weight(1f)
                        )
                        DeviceSummaryCard(
                            header = "Otro teléfono",
                            modelName = connectionState.peerModel ?: "Sin detectar",
                            role = connectionState.peerRole,
                            isLocal = false,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Acciones",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ActionRowCard(
                        title = "Enviar archivos",
                        subtitle = "Fotos, videos, música, documentos y carpetas",
                        icon = Icons.Rounded.Send,
                        onClick = onNavigateSendFiles,
                        modifier = Modifier.testTag("connected_send_files_button")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ActionRowCard(
                        title = "Juegos y Apps",
                        subtitle = "Extrae e instala tus aplicaciones por cable",
                        icon = Icons.Rounded.SportsEsports,
                        onClick = onNavigateGamesAndApps,
                        modifier = Modifier.testTag("connected_games_apps_button")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ActionRowCard(
                        title = "Compartir pantalla",
                        subtitle = "Ver la pantalla en vivo con video H.264 por USB",
                        icon = Icons.Rounded.Cast,
                        onClick = onNavigateScreenShare,
                        modifier = Modifier.testTag("connected_screen_share_button")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ActionRowCard(
                        title = "Panel de control y autorización",
                        subtitle = "Enlace sin cable, permisos, multimedia, linterna y registro",
                        icon = Icons.Rounded.DevicesOther,
                        onClick = onNavigateRemoteControl,
                        modifier = Modifier.testTag("connected_remote_control_button")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ActionRowCard(
                        title = "Optimizador del dispositivo",
                        subtitle = "Espacio real, RAM, batería, caché y prueba de disco",
                        icon = Icons.Rounded.CleaningServices,
                        onClick = onNavigateOptimizer,
                        modifier = Modifier.testTag("connected_optimizer_button")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ActionRowCard(
                        title = "Centro de Herramientas",
                        subtitle = "Contactos, portapapeles, notas, SHA-256, velocidad y respaldo",
                        icon = Icons.Rounded.Build,
                        onClick = onNavigateTools,
                        modifier = Modifier.testTag("connected_tools_button")
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Transferencia directa por cable · Verificación SHA-256",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceSummaryCard(
    header: String,
    modelName: String,
    role: DeviceRole,
    isLocal: Boolean,
    modifier: Modifier = Modifier
) {
    NavyCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = Icons.Rounded.Smartphone,
                contentDescription = null,
                tint = if (isLocal) ElectricBlue else CyanAccent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = header,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = modelName,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (role == DeviceRole.SENDER) ElectricBlue.copy(alpha = 0.2f) else NavySurfaceElevated
            ) {
                Text(
                    text = roleLabel(role),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (role == DeviceRole.SENDER) CyanAccent else TextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ActionRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavyCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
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
                    imageVector = icon,
                    contentDescription = title,
                    tint = CyanAccent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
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

private fun roleLabel(role: DeviceRole): String = when (role) {
    DeviceRole.SENDER -> "ENVÍA"
    DeviceRole.RECEIVER -> "RECIBE"
    DeviceRole.NONE -> "SIN ROL"
}
