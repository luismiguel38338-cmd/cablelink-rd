package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ConnectionUiState
import com.example.model.UsbHardwareStatus
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.DualPhonesCableIllustration
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.components.UsbStatusPill
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.update.AppUpdateUiState

/**
 * Pantalla 1 · BIENVENIDA
 * Logo, «CABLELINK RD», lema «Tu puente directo entre teléfonos» y barra de carga fina (~1,1 s).
 * Sin texto ni icono de versión al pie.
 */
@Composable
fun WelcomeScreen(
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1050, easing = LinearEasing)
        )
        onFinished()
    }

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DualPhonesCableIllustration(
                    isConnected = true,
                    showArrow = true,
                    modifier = Modifier
                        .size(width = 180.dp, height = 140.dp)
                        .testTag("splash_illustration")
                )

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = "CABLELINK RD",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 32.sp,
                        letterSpacing = 1.2.sp
                    ),
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Tu puente directo entre teléfonos",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(48.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(NavySurfaceElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.value)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(listOf(ElectricBlue, CyanAccent))
                            )
                    )
                }
            }
        }
    }
}

/**
 * Pantalla 2 · INICIO
 * Ilustración de los dos teléfonos unidos por el cable, estado REAL del cable,
 * tarjeta de actualización automática (cuando haya versión nueva), acceso rápido a Herramientas
 * y botón EMPEZAR.
 */
@Composable
fun HomeScreen(
    connectionState: ConnectionUiState,
    updateState: AppUpdateUiState,
    onStartClick: () -> Unit,
    onRefreshUsbClick: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSettings: () -> Unit,
    onTriggerUpdate: () -> Unit,
    onCompleteFlexibleUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    CableLinkBackground(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Encabezado comercial superior
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Cable,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "CABLELINK RD",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenTools,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_tools_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = "Herramientas USB",
                            tint = CyanAccent
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Ajustes",
                            tint = TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tarjeta automática de nueva actualización disponible (solo si hay versión nueva o lista)
            if (updateState.updateAvailable || updateState.readyToCompleteInstall) {
                NavyCard(
                    highlighted = true,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .testTag("home_update_banner")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = "Actualización disponible",
                                tint = CyanAccent
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (updateState.readyToCompleteInstall) {
                                        "Actualización lista para instalar"
                                    } else {
                                        "Nueva actualización ${updateState.latestVersionName ?: ""}".trim()
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                if (!updateState.releaseNotes.isNullOrBlank()) {
                                    Text(
                                        text = updateState.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        GradientPrimaryButton(
                            text = if (updateState.readyToCompleteInstall) "APLICAR AHORA" else "ACTUALIZAR",
                            onClick = if (updateState.readyToCompleteInstall) onCompleteFlexibleUpdate else onTriggerUpdate,
                            height = 42.dp,
                            modifier = Modifier.testTag("home_update_action_button")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Pastilla de estado físico real del cable
            UsbStatusPill(
                status = connectionState.hardwareStatus,
                label = connectionState.activeUsbModeLabel,
                onClick = onRefreshUsbClick
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Ilustración central de los teléfonos unidos por el cable USB
            DualPhonesCableIllustration(
                isConnected = connectionState.isCablePhysicallyConnected,
                showArrow = connectionState.isDataChannelReady,
                modifier = Modifier
                    .size(width = 230.dp, height = 180.dp)
                    .testTag("home_phones_illustration")
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Pasa todo por cable",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Sin internet · Sin WiFi · Directo entre teléfonos",
                style = MaterialTheme.typography.bodyMedium,
                color = CyanAccent,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            GradientPrimaryButton(
                text = "EMPEZAR",
                onClick = onStartClick,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .testTag("home_start_button")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Acceso rápido a Pantalla 11 · Herramientas USB
            NavyCard(
                onClick = onOpenTools,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .testTag("home_tools_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElectricBlue.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = "Herramientas USB",
                            tint = CyanAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Herramientas USB",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Contactos, portapapeles, solo lo nuevo, velocidad y respaldo",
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

            if (connectionState.diagnosticMessage != null ||
                connectionState.hardwareStatus == UsbHardwareStatus.DISCONNECTED
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                NavyCard(
                    onClick = onRefreshUsbClick,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (connectionState.hardwareStatus == UsbHardwareStatus.DISCONNECTED) {
                                Icons.Outlined.Info
                            } else {
                                Icons.Rounded.Refresh
                            },
                            contentDescription = "Estado USB",
                            tint = CyanAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = connectionState.diagnosticMessage
                                ?: "Conecta ambos teléfonos con un cable USB-C a USB-C o adaptador OTG con líneas de datos y pulsa para comprobar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
