package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ConnectionLogEntry
import com.example.model.FileHashResult
import com.example.model.QuickNoteMessage
import com.example.model.formatBytes
import com.example.ui.components.NavyCard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun ToolCardFrame(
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

@Composable
fun QuickNotesToolCard(
    isChannelReady: Boolean,
    notes: List<QuickNoteMessage>,
    onSendNote: (String) -> Unit,
    onClearNotes: () -> Unit
) {
    val context = LocalContext.current
    var noteInput by remember { mutableStateOf("") }

    ToolCardFrame(
        title = "NOTAS Y CHAT DIRECTO USB",
        subtitle = "Envía mensajes o instrucciones rápidas sin internet ni WiFi",
        icon = Icons.Rounded.ChatBubbleOutline
    ) {
        if (notes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                notes.takeLast(6).forEach { note ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (note.fromLocal) ElectricBlue.copy(alpha = 0.18f) else NavySurfaceElevated,
                        border = BorderStroke(1.dp, if (note.fromLocal) CyanAccent.copy(alpha = 0.4f) else NavyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (note.fromLocal) "Este teléfono" else note.senderName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CyanAccent
                                )
                                Text(
                                    text = note.timeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = TextMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = note.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            TextButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("CableLink Nota", note.text))
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copiar", color = CyanAccent, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            placeholder = { Text("Escribe una nota o mensaje para el otro equipo...", color = TextMuted) },
            maxLines = 3,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanAccent,
                unfocusedBorderColor = NavyBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tool_quick_note_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    onSendNote(noteInput)
                    noteInput = ""
                },
                enabled = isChannelReady && noteInput.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("tool_quick_note_send")
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Enviar por cable", color = TextPrimary)
            }
            if (notes.isNotEmpty()) {
                OutlinedButton(onClick = onClearNotes) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Limpiar notas", tint = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun FileHashVerifierToolCard(
    hashResult: FileHashResult,
    onPickFileToHash: (android.net.Uri?) -> Unit
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        onPickFileToHash(uri)
    }

    ToolCardFrame(
        title = "VERIFICADOR SHA-256 Y MD5",
        subtitle = "Calcula la huella criptográfica real de cualquier APK o archivo para comprobar su integridad",
        icon = Icons.Rounded.Fingerprint
    ) {
        if (hashResult.isComputing) {
            LinearProgressIndicator(
                color = CyanAccent,
                trackColor = NavySurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (hashResult.sha256.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = NavySurfaceElevated,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${hashResult.fileName} · ${formatBytes(hashResult.sizeBytes)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "SHA-256: ${hashResult.sha256}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = CyanAccent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "MD5: ${hashResult.md5}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = TextSecondary
                    )
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("SHA-256", hashResult.sha256))
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copiar SHA-256", color = CyanAccent)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        OutlinedButton(
            onClick = { picker.launch(arrayOf("*/*")) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tool_hash_pick_button")
        ) {
            Text("ELEGIR ARCHIVO Y CALCULAR HUELLA", color = CyanAccent)
        }
    }
}

@Composable
fun LiveConnectionLogToolCard(
    logs: List<ConnectionLogEntry>,
    onExportLog: () -> Intent?
) {
    val context = LocalContext.current

    ToolCardFrame(
        title = "VISOR DE EVENTOS USB EN VIVO",
        subtitle = "Monitor interno de conexión, latidos y transferencias (${logs.size} eventos)",
        icon = Icons.Rounded.ListAlt
    ) {
        if (logs.isEmpty()) {
            Text(
                text = "Aún no hay eventos registrados en esta sesión.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                logs.take(8).forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NavySurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.timeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = CyanAccent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "[${item.category}] ${item.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                val intent = onExportLog()
                if (intent != null) {
                    runCatching { context.startActivity(Intent.createChooser(intent, "Compartir registro USB")) }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Share, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("EXPORTAR REGISTRO COMPLETO (.TXT)", color = CyanAccent)
        }
    }
}
