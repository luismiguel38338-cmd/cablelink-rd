package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.ConnectionUiState
import com.example.model.DeviceRole
import com.example.model.ScreenQuality
import com.example.model.ScreenShareState
import com.example.service.ScreenShareService
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.CableTopBar
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.LiveRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay

/**
 * Pantalla 8 · COMPARTIR PANTALLA
 * Vista en vivo de la pantalla del otro teléfono (MediaCodec H.264 sobre USB),
 * indicador EN VIVO, botones Detener, Calidad y Pantalla completa.
 */
@Composable
fun ScreenShareScreen(
    connectionState: ConnectionUiState,
    screenShareState: ScreenShareState,
    onAttachRemoteSurface: (android.view.Surface?) -> Unit,
    onSelectQuality: (ScreenQuality) -> Unit,
    onToggleFullscreen: () -> Unit,
    onUpdateElapsedSeconds: (Long) -> Unit,
    onBack: (() -> Unit)?,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var showQualityDialog by remember { mutableStateOf(false) }
    var showNoCableDialog by remember { mutableStateOf(false) }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenShareService.start(
                context = context,
                resultCode = result.resultCode,
                data = result.data!!,
                quality = screenShareState.quality
            )
        }
    }

    LaunchedEffect(screenShareState.isSharingLocalScreen, screenShareState.isViewingRemoteScreen) {
        if (screenShareState.isSharingLocalScreen || screenShareState.isViewingRemoteScreen) {
            var secs = 0L
            while (true) {
                delay(1000)
                secs++
                onUpdateElapsedSeconds(secs)
            }
        } else {
            onUpdateElapsedSeconds(0L)
        }
    }

    val isLive = screenShareState.isSharingLocalScreen || screenShareState.isViewingRemoteScreen

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                if (!screenShareState.isFullscreen) {
                    CableTopBar(
                        title = "COMPARTIR PANTALLA",
                        onBack = onBack,
                        onOpenSettings = onOpenSettings
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = if (screenShareState.isFullscreen) 0.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!screenShareState.isFullscreen) {
                    // Indicador EN VIVO y contador
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isLive) LiveRed.copy(alpha = 0.2f) else NavySurfaceElevated,
                            border = BorderStroke(1.dp, if (isLive) LiveRed else NavyBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isLive) LiveRed else TextSecondary)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isLive) "EN VIVO" else "EN ESPERA",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                        }

                        Text(
                            text = formatTimer(screenShareState.elapsedSeconds),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            color = TextSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val peerText = connectionState.peerModel?.let { "Dispositivo: $it" }
                        ?: "Conecta el otro teléfono para ver o enviar pantalla"
                    Text(
                        text = peerText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CyanAccent,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Lienzo central: SurfaceView real si recibe video H.264, o estado honesto / inicio de captura
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(if (screenShareState.isFullscreen) 0.dp else 20.dp))
                        .background(NavyDeep),
                    contentAlignment = Alignment.Center
                ) {
                    if (screenShareState.isViewingRemoteScreen) {
                        RemoteVideoSurface(
                            onAttachSurface = onAttachRemoteSurface,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (screenShareState.isSharingLocalScreen) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = null,
                                tint = CyanAccent,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Transmitiendo tu pantalla en H.264",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${screenShareState.quality.label} · ${screenShareState.quality.fps} fps por cable USB",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = null,
                                tint = NavyBorder,
                                modifier = Modifier.size(72.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (connectionState.localRole == DeviceRole.RECEIVER) {
                                    "Esperando video del teléfono emisor"
                                } else {
                                    "Listo para compartir tu pantalla en vivo"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (!screenShareState.hardwareCodecSupported) {
                                    "Aviso real: este dispositivo no reporta soporte para codificación H.264."
                                } else {
                                    "Captura real del sistema con MediaProjection y codificación H.264 directa por cable USB."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            if (connectionState.localRole != DeviceRole.RECEIVER) {
                                Spacer(modifier = Modifier.height(20.dp))
                                GradientPrimaryButton(
                                    text = "INICIAR COMPARTIR PANTALLA",
                                    enabled = screenShareState.hardwareCodecSupported,
                                    onClick = {
                                        if (!connectionState.isDataChannelReady) {
                                            showNoCableDialog = true
                                        } else {
                                            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                            projectionLauncher.launch(mpm.createScreenCaptureIntent())
                                        }
                                    },
                                    leadingContent = {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = TextPrimary)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth(0.9f)
                                        .testTag("start_screen_share_button")
                                )
                            }
                        }
                    }

                    if (screenShareState.isFullscreen) {
                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                                .clip(CircleShape)
                                .background(NavyDeep.copy(alpha = 0.7f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FullscreenExit,
                                contentDescription = "Salir de pantalla completa",
                                tint = TextPrimary
                            )
                        }
                    }
                }

                if (screenShareState.statusNotice != null && !screenShareState.isFullscreen) {
                    Spacer(modifier = Modifier.height(10.dp))
                    NavyCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = WarningAmber
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = screenShareState.statusNotice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }

                if (!screenShareState.isFullscreen) {
                    Spacer(modifier = Modifier.height(12.dp))
                    // Barra de controles inferior idéntica al PDF: Detener · Calidad · Pantalla completa
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { ScreenShareService.stop(context) },
                            enabled = isLive,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LiveRed,
                                disabledContainerColor = NavySurfaceElevated
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("stop_screen_share_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Detener", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { showQualityDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("screen_quality_button")
                        ) {
                            Icon(Icons.Rounded.Hd, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (screenShareState.quality == ScreenQuality.HD) "Calidad HD" else "Fluida",
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onToggleFullscreen,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("screen_fullscreen_button")
                        ) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Completa", color = TextPrimary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = NavySurface,
            title = { Text("Calidad de video USB", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ScreenQuality.entries.forEach { q ->
                        NavyCard(
                            highlighted = q == screenShareState.quality,
                            onClick = {
                                onSelectQuality(q)
                                showQualityDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(q.label, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${q.width}x${q.height} · ${q.fps} fps",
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

    if (showNoCableDialog) {
        AlertDialog(
            onDismissRequest = { showNoCableDialog = false },
            containerColor = NavySurface,
            title = { Text("Enlace USB requerido", color = TextPrimary) },
            text = {
                Text(
                    "Conecta ambos teléfonos por cable USB-C / OTG para transmitir tu pantalla en vivo sin internet ni WiFi.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showNoCableDialog = false }) {
                    Text("Entendido", color = CyanAccent)
                }
            }
        )
    }
}

@Composable
private fun RemoteVideoSurface(
    onAttachSurface: (android.view.Surface?) -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) {
        onDispose { onAttachSurface(null) }
    }
    AndroidView(
        factory = { ctx ->
            SurfaceView(ctx).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        onAttachSurface(holder.surface)
                    }

                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                        onAttachSurface(holder.surface)
                    }

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        onAttachSurface(null)
                    }
                })
            }
        },
        modifier = modifier
    )
}

private fun formatTimer(totalSeconds: Long): String {
    val hrs = totalSeconds / 3600
    val mins = (totalSeconds % 3600) / 60
    val secs = totalSeconds % 60
    return String.format(java.util.Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
}
