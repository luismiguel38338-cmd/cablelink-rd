package com.example.usb

import android.content.Context
import android.os.Build
import com.example.model.ConnectionLogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registro interno cronológico de eventos USB, permisos, latidos y transferencias
 * exportable desde Ajustes para diagnosticar compatibilidad en cualquier teléfono.
 */
class ConnectionLogger(private val context: Context) {

    private val lock = Any()
    private val entries = ArrayDeque<ConnectionLogEntry>(MAX_ENTRIES)
    private val _logsFlow = MutableStateFlow<List<ConnectionLogEntry>>(emptyList())
    val logsFlow: StateFlow<List<ConnectionLogEntry>> = _logsFlow.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun record(category: String, message: String) {
        val now = System.currentTimeMillis()
        val entry = ConnectionLogEntry(
            timestampMillis = now,
            timeLabel = synchronized(timeFormat) { timeFormat.format(Date(now)) },
            category = category,
            message = message
        )
        synchronized(lock) {
            if (entries.size >= MAX_ENTRIES) {
                entries.removeFirst()
            }
            entries.addLast(entry)
            _logsFlow.value = entries.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
            _logsFlow.value = emptyList()
        }
    }

    fun buildShareableReportText(): String {
        val snapshot = synchronized(lock) { entries.toList() }
        val sb = StringBuilder()
        sb.appendLine("=== CABLELINK RD · REGISTRO DE CONEXIÓN USB ===")
        sb.appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL}")
        sb.appendLine("Android API: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
        sb.appendLine("Eventos registrados: ${snapshot.size}")
        sb.appendLine("----------------------------------------------")
        if (snapshot.isEmpty()) {
            sb.appendLine("(Sin eventos registrados en esta sesión)")
        } else {
            snapshot.forEach { e ->
                sb.appendLine("[${e.timeLabel}] [${e.category}] ${e.message}")
            }
        }
        return sb.toString()
    }

    fun exportLogToFile(): File {
        val outFile = File(context.cacheDir, "cablelink_registro_usb.txt")
        outFile.writeText(buildShareableReportText(), Charsets.UTF_8)
        return outFile
    }

    companion object {
        private const val MAX_ENTRIES = 350
    }
}
