package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import com.example.model.OptimizerStorageBreakdown
import com.example.model.formatBytes
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.CableTopBar
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

/**
 * Pantalla 13 · OPTIMIZADOR Y DIAGNÓSTICO DEL DISPOSITIVO
 * Muestra telemetría real del sistema (almacenamiento StatFs, RAM ActivityManager, batería y temperatura),
 * limpieza verificada de caché/temporales de la app, auditoría de carpeta CableLink,
 * prueba real de escritura en disco (8 MB) y accesos directos oficiales de Android.
 */
@Composable
fun OptimizerScreen(
    state: OptimizerStorageBreakdown,
    feedbackMessage: String?,
    onClearFeedback: () -> Unit,
    onRefreshScan: () -> Unit,
    onCleanStorage: (includePartials: Boolean, includeLogsAndUpdates: Boolean) -> Unit,
    onRunBenchmark: () -> Unit,
    onBuildSystemIntent: (String) -> Intent,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var includePartials by remember { mutableStateOf(true) }
    var includeLogs by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        onRefreshScan()
    }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            snackbarHostState.showSnackbar(feedbackMessage)
            onClearFeedback()
        }
    }

    val storageUsedFrac = if (state.internalTotalBytes > 0L) {
        (state.internalUsedBytes.toFloat() / state.internalTotalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val ramUsedBytes = (state.ramTotalBytes - state.ramAvailableBytes).coerceAtLeast(0L)
    val ramUsedFrac = if (state.ramTotalBytes > 0L) {
        (ramUsedBytes.toFloat() / state.ramTotalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CableTopBar(
                    title = "OPTIMIZADOR",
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
                    // 1 · RESUMEN REAL DE HARDWARE DEL TELÉFONO
                    NavyCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SALUD REAL DEL DISPOSITIVO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.1.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = CyanAccent
                                )
                                TextButton(onClick = onRefreshScan) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Analizar", color = CyanAccent)
                                }
                            }

                            if (state.isScanning) {
                                LinearProgressIndicator(
                                    color = CyanAccent,
                                    trackColor = NavySurfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            // Almacenamiento interno
                            MetricProgressRow(
                                icon = Icons.Rounded.Storage,
                                title = "Almacenamiento interno",
                                detail = "${formatBytes(state.internalFreeBytes)} libres de ${formatBytes(state.internalTotalBytes)}",
                                fraction = storageUsedFrac,
                                barColor = if (storageUsedFrac > 0.9f) WarningAmber else CyanAccent
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // RAM real
                            MetricProgressRow(
                                icon = Icons.Rounded.Memory,
                                title = "Memoria RAM del sistema",
                                detail = "${formatBytes(state.ramAvailableBytes)} disponibles de ${formatBytes(state.ramTotalBytes)}" +
                                    if (state.isLowRam) " · Memoria baja" else "",
                                fraction = ramUsedFrac,
                                barColor = if (state.isLowRam) WarningAmber else ElectricBlue
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Batería y temperatura
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Batería ${state.batteryPercent}% · ${String.format(java.util.Locale.US, "%.1f°C", state.batteryTempC)} · Salud: ${state.batteryHealthLabel}" +
                                        if (state.isCharging) " (Cargando)" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    // 2 · LIMPIEZA REAL DE ESPACIO TEMPORAL Y CACHÉ
                    NavyCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SuccessGreen.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CleaningServices,
                                        contentDescription = null,
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "LIMPIEZA DE ARCHIVOS TEMPORALES",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Espacio recuperable ahora: ${formatBytes(state.totalCleanableBytes)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CyanAccent
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            CleanupOptionRow(
                                title = "Caché interna de imágenes y temporales",
                                sizeText = formatBytes(state.appCacheBytes),
                                checked = true,
                                enabled = false,
                                onCheckedChange = {}
                            )
                            CleanupOptionRow(
                                title = "Fragmentos de transferencias interrumpidas (.part)",
                                sizeText = formatBytes(state.partialTransfersBytes),
                                checked = includePartials,
                                enabled = true,
                                onCheckedChange = { includePartials = it }
                            )
                            CleanupOptionRow(
                                title = "Registros USB antiguos y copias temporales",
                                sizeText = formatBytes(state.logsAndUpdatesBytes),
                                checked = includeLogs,
                                enabled = true,
                                onCheckedChange = { includeLogs = it }
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            GradientPrimaryButton(
                                text = if (state.totalCleanableBytes > 0L) {
                                    "LIBERAR ${formatBytes(state.totalCleanableBytes)}"
                                } else {
                                    "OPTIMIZAR Y LIMPIAR CACHÉ"
                                },
                                onClick = { onCleanStorage(includePartials, includeLogs) },
                                height = 48.dp,
                                modifier = Modifier.testTag("optimizer_clean_button")
                            )
                        }
                    }

                    // 3 · AUDITORÍA DE CARPETA CABLELINK Y RENDIMIENTO DE DISCO
                    NavyCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.FolderCopy, contentDescription = null, tint = CyanAccent)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "AUDITORÍA DE ARCHIVOS RECIBIDOS",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Carpeta CableLink: ${state.receivedCableLinkFilesCount} archivos (${formatBytes(state.receivedCableLinkBytes)}) · " +
                                    "Posibles duplicados: ${state.duplicateFilesCount} · Archivos >50 MB: ${state.largeFilesCount}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = ElectricBlue)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Velocidad de escritura del almacenamiento",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = if (state.storageWriteMbPerSec > 0.0) {
                                            String.format(java.util.Locale.US, "%.1f MB/s reales verificados (bloque 8 MB)", state.storageWriteMbPerSec)
                                        } else {
                                            "Mide la velocidad real de tu memoria interna antes de recibir videos o apps grandes"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (state.storageWriteMbPerSec > 0.0) CyanAccent else TextSecondary
                                    )
                                }
                            }

                            if (state.isBenchmarking) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    color = CyanAccent,
                                    trackColor = NavySurfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onRunBenchmark,
                                enabled = !state.isBenchmarking,
                                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("optimizer_benchmark_button")
                            ) {
                                Text(
                                    text = if (state.isBenchmarking) "MIDIÉNDOSE..." else "PROBAR VELOCIDAD DEL DISCO (8 MB)",
                                    color = CyanAccent
                                )
                            }
                        }
                    }

                    // 4 · ACCESOS DIRECTOS OFICIALES DEL SISTEMA ANDROID
                    NavyCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "AJUSTES OFICIALES DE OPTIMIZACIÓN ANDROID",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.0.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ElectricBlue
                            )

                            SystemShortcutRow(
                                icon = Icons.Rounded.Storage,
                                title = "Almacenamiento del sistema",
                                subtitle = "Libera caché de otras apps desde Android",
                                onClick = {
                                    val intent = onBuildSystemIntent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                                    runCatching { context.startActivity(intent) }
                                        .onFailure {
                                            runCatching { context.startActivity(onBuildSystemIntent(Settings.ACTION_SETTINGS)) }
                                        }
                                }
                            )

                            SystemShortcutRow(
                                icon = Icons.Rounded.BatteryChargingFull,
                                title = "Optimización de batería",
                                subtitle = "Evita que Android pause transferencias USB largas",
                                onClick = {
                                    val intent = onBuildSystemIntent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    runCatching { context.startActivity(intent) }
                                        .onFailure {
                                            runCatching { context.startActivity(onBuildSystemIntent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
                                        }
                                }
                            )

                            SystemShortcutRow(
                                icon = Icons.Rounded.Apps,
                                title = "Administrar aplicaciones instaladas",
                                subtitle = "Revisa peso y memoria de tus aplicaciones",
                                onClick = {
                                    val intent = onBuildSystemIntent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)
                                    runCatching { context.startActivity(intent) }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun MetricProgressRow(
    icon: ImageVector,
    title: String,
    detail: String,
    fraction: Float,
    barColor: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = barColor, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${(fraction * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = barColor
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { fraction },
            color = barColor,
            trackColor = NavySurfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun CleanupOptionRow(
    title: String,
    sizeText: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = CyanAccent,
                uncheckedColor = TextMuted
            )
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = sizeText,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = CyanAccent
        )
    }
}

@Composable
private fun SystemShortcutRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = NavySurfaceElevated,
        border = BorderStroke(1.dp, NavyBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Icon(Icons.Rounded.Tune, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
        }
    }
}
