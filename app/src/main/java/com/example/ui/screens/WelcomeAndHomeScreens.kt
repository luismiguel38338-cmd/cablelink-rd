package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.update.AppUpdateUiState
import kotlinx.coroutines.launch

/**
 * Pantalla 1 · BIENVENIDA ANIMADA
 * Anillos de señal USB pulsantes, entrada con resorte del emblema, «CABLELINK RD»,
 * lema «Tu puente directo entre teléfonos» y barra de carga fluida (~1,25 s).
 * Sin texto ni icono de versión al pie.
 */
@Composable
fun WelcomeScreen(
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.82f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(24f) }

    val infiniteTransition = rememberInfiniteTransition(label = "welcome_halo")
    val ringExpand by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_ring"
    )

    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            titleAlpha.animateTo(1f, animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffsetY.animateTo(0f, animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing))
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val statusHint = when {
        progress.value < 0.38f -> "Inicializando enlace USB directo..."
        progress.value < 0.78f -> "Verificando protocolo y control remoto..."
        else -> "Listo para conectar"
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
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(width = 230.dp, height = 180.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = this.center
                        val baseR = size.minDimension * 0.34f
                        val r1 = baseR + (size.minDimension * 0.24f) * ringExpand
                        val r2 = baseR + (size.minDimension * 0.24f) * ((ringExpand + 0.5f) % 1f)
                        drawCircle(
                            color = CyanAccent.copy(alpha = (1f - ringExpand) * 0.30f),
                            radius = r1,
                            center = center,
                            style = Stroke(width = 2.5f)
                        )
                        drawCircle(
                            color = ElectricBlue.copy(alpha = (1f - ((ringExpand + 0.5f) % 1f)) * 0.24f),
                            radius = r2,
                            center = center,
                            style = Stroke(width = 2f)
                        )
                    }

                    DualPhonesCableIllustration(
                        isConnected = true,
                        showArrow = true,
                        modifier = Modifier
                            .size(width = 186.dp, height = 144.dp)
                            .graphicsLayer {
                                scaleX = logoScale.value
                                scaleY = logoScale.value
                            }
                            .testTag("splash_illustration")
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = titleAlpha.value
                        translationY = titleOffsetY.value
                    }
                ) {
                    Text(
                        text = "CABLELINK RD",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 32.sp,
                            letterSpacing = 1.4.sp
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
                }

                Spacer(modifier = Modifier.height(40.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(NavySurfaceElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.value.coerceIn(0.03f, 1f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(listOf(ElectricBlue, CyanAccent))
                            )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = statusHint,
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanAccent.copy(alpha = 0.88f),
                    modifier = Modifier.alpha(0.6f + 0.4f * titleAlpha.value)
                )
            }
        }
    }
}

/**
 * Pantalla 2 · INICIO
 * Ilustración de los dos teléfonos unidos por el cable, estado REAL del cable,
 * tarjeta de actualización automática (cuando haya versión nueva), acceso rápido a
 * Control Remoto, Optimizador y Herramientas USB, más botón EMPEZAR.
 */
@Composable
fun HomeScreen(
    connectionState: ConnectionUiState,
    updateState: AppUpdateUiState,
    onStartClick: () -> Unit,
    onRefreshUsbClick: () -> Unit,
    onOpenRemoteControl: () -> Unit,
    onOpenOptimizer: () -> Unit,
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

            Spacer(modifier = Modifier.height(20.dp))

            // Ilustración central de los teléfonos unidos por el cable USB
            DualPhonesCableIllustration(
                isConnected = connectionState.isCablePhysicallyConnected,
                showArrow = connectionState.isDataChannelReady,
                modifier = Modifier
                    .size(width = 230.dp, height = 174.dp)
                    .testTag("home_phones_illustration")
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Pasa todo entre teléfonos",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Por cable USB o sin cable (Wi-Fi) · Directo en la misma app",
                style = MaterialTheme.typography.bodyMedium,
                color = CyanAccent,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            GradientPrimaryButton(
                text = "EMPEZAR",
                onClick = onStartClick,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .testTag("home_start_button")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onOpenRemoteControl,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CyanAccent.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanAccent),
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("home_wireless_sync_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = CyanAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SINCRONIZAR SIN CABLE",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = CyanAccent
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Fila rápida: Panel de Control (Sin cable / Autorización / Remoto) + Optimizador
            Row(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomeQuickTile(
                    title = "Panel de control",
                    subtitle = when {
                        connectionState.isWirelessConnected -> "Sin cable activo"
                        connectionState.isDataChannelReady -> "Enlace autorizado"
                        else -> "Sin cable y remoto"
                    },
                    icon = Icons.Rounded.DevicesOther,
                    accent = CyanAccent,
                    onClick = onOpenRemoteControl,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_remote_control_card")
                )
                HomeQuickTile(
                    title = "Optimizador",
                    subtitle = "Espacio y salud",
                    icon = Icons.Rounded.CleaningServices,
                    accent = SuccessGreen,
                    onClick = onOpenOptimizer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_optimizer_card")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Acceso rápido a Pantalla 11 · Centro de Herramientas Pro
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
                            text = "Centro de Herramientas",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Contactos, notas USB, SHA-256, velocidad, solo lo nuevo y respaldo",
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

@Composable
private fun HomeQuickTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavyCard(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}
