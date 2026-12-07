package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Registro persistente de cada transferencia o sesión de pantalla compartida.
 */
@Entity(tableName = "transfer_history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val type: String, // "ARCHIVO", "JUEGO", "PANTALLA"
    val direction: String, // "ENVIADO", "RECIBIDO"
    val sizeBytes: Long,
    val status: String, // "COMPLETADO", "CANCELADO"
    val timestampMillis: Long = System.currentTimeMillis(),
    val localPathOrUri: String? = null,
    val isApk: Boolean = false
)
