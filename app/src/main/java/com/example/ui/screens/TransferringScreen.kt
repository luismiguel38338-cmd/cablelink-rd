package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FileItemStatus
import com.example.model.FileTransferProgress
import com.example.model.TransferSessionState
import com.example.model.formatBytes
import com.example.model.formatEta
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.CableTopBar
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

/**
 * Pantalla 7 · TRANSFIRIENDO
 * Anillo de progreso grande, porcentaje, velocidad real en MB/s, tiempo restante,
 * progreso por archivo, PAUSAR / REANUDAR / Cancelar y resumen final «Todo llegó bien».
 */
@Composable
fun TransferringScreen(
    transferState: TransferSessionState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDoneNavigateHome: () -> Unit,
    onBuildOpenIntent: (String, Boolean) -> Intent?,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var installHelpMessage by remember { mutableStateOf<String?>(null) }

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CableTopBar(
                    title = if (transferState.isCompleted) "COMPLETADO" else "TRANSFIRIENDO",
                    onBack = onBack,
                    onOpenSettings = onOpenSettings
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (transferState.isCompleted) {
                    // Resumen final de éxito con verificación SHA-256
                    NavyCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Todo llegó bien",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${transferState.items.size} archivos verificados con suma SHA-256 · ${formatBytes(transferState.totalBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                } else {
                    // Anillo circular de progreso
                    TransferRingIndicator(
                        progress = transferState.overallFraction,
                        percentInt = transferState.percentInt,
                        modifier = Modifier.size(168.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Velocidad real y tiempo restante
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                tint = CyanAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "${formatBytes(transferState.speedBytesPerSec)}/s",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "por segundo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = formatEta(transferState.etaSeconds),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "restante",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }

                    if (transferState.cableInterrupted || transferState.errorMessage != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        NavyCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Aviso",
                                    tint = WarningAmber
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = transferState.errorMessage
                                        ?: "Cable USB desconectado. Reconéctalo y pulsa REANUDAR para continuar sin perder lo ya enviado.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Text(
                    text = if (transferState.isReceiving) "ARCHIVOS RECIBIDOS" else "ARCHIVOS ENVIÁNDOSE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextMuted,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(transferState.items, key = { it.id }) { item ->
                        TransferFileProgressRow(
                            item = item,
                            canOpenOrInstall = transferState.isCompleted && transferState.isReceiving && item.savedDisplayPath != null,
                            onOpenOrInstall = {
                                val path = item.savedDisplayPath ?: return@TransferFileProgressRow
                                val intent = onBuildOpenIntent(path, item.isApk)
                                if (intent != null) {
                                    runCatching { context.startActivity(intent) }.onFailure {
                                        installHelpMessage = "El archivo se guardó en Download/CableLink/Apps. Ábrelo desde la app oficial Archivos del sistema para completar la instalación."
                                    }
                                } else {
                                    installHelpMessage = "Archivo disponible en tu carpeta CableLink."
                                }
                            }
                        )
                    }
                }

                if (transferState.isCompleted) {
                    GradientPrimaryButton(
                        text = "LISTO",
                        onClick = onDoneNavigateHome,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_done_button")
                    )
                } else {
                    if (transferState.isPaused || transferState.cableInterrupted) {
                        GradientPrimaryButton(
                            text = "REANUDAR",
                            onClick = onResume,
                            leadingContent = {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = TextPrimary)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_resume_button")
                        )
                    } else {
                        GradientPrimaryButton(
                            text = "PAUSAR",
                            onClick = onPause,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_pause_button")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("transfer_cancel_button")
                    ) {
                        Text("Cancelar", color = TextSecondary)
                    }
                }
            }
        }
    }

    if (installHelpMessage != null) {
        AlertDialog(
            onDismissRequest = { installHelpMessage = null },
            containerColor = NavySurface,
            title = { Text("Instalación con el sistema", color = TextPrimary) },
            text = { Text(installHelpMessage!!, color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = { installHelpMessage = null }) {
                    Text("Entendido", color = CyanAccent)
                }
            }
        )
    }
}

@Composable
private fun TransferRingIndicator(
    progress: Float,
    percentInt: Int,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            drawArc(
                color = NavySurfaceElevated,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(ElectricBlue, CyanAccent, ElectricBlue)),
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$percentInt%",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontSize = 36.sp
                ),
                color = TextPrimary
            )
            Text(
                text = "completado",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun TransferFileProgressRow(
    item: FileTransferProgress,
    canOpenOrInstall: Boolean,
    onOpenOrInstall: () -> Unit
) {
    NavyCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        item.isApk -> Icons.Rounded.Android
                        item.categoryLabel == "Fotos" -> Icons.Rounded.Image
                        else -> Icons.Rounded.Description
                    },
                    contentDescription = null,
                    tint = if (item.status == FileItemStatus.ERROR) ErrorRed else CyanAccent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (item.checksumVerified) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "SHA-256 verificado",
                        tint = SuccessGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${(item.progressFraction * 100).toInt()}% · ${formatBytes(item.transferredBytes)} de ${formatBytes(item.totalBytes)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                    color = TextSecondary
                )
                Text(
                    text = item.status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = when (item.status) {
                        FileItemStatus.VERIFIED -> SuccessGreen
                        FileItemStatus.ERROR -> ErrorRed
                        FileItemStatus.PAUSED -> WarningAmber
                        else -> CyanAccent
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { item.progressFraction },
                color = ElectricBlue,
                trackColor = NavySurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )

            if (canOpenOrInstall) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onOpenOrInstall,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (item.isApk) "Instalar con el sistema" else "Abrir archivo",
                        color = CyanAccent
                    )
                }
            }
        }
    }
}
