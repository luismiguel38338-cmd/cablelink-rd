package com.example.data

import kotlinx.coroutines.flow.Flow

/**
 * Repositorio del historial de transferencias respaldado por Room.
 */
class HistoryRepository(private val dao: HistoryDao) {
    val historyFlow: Flow<List<HistoryEntity>> = dao.observeHistory()

    suspend fun recordTransfer(
        title: String,
        type: String,
        direction: String,
        sizeBytes: Long,
        completed: Boolean,
        localPathOrUri: String? = null,
        isApk: Boolean = false
    ) {
        dao.insert(
            HistoryEntity(
                title = title,
                type = type,
                direction = direction,
                sizeBytes = sizeBytes,
                status = if (completed) "COMPLETADO" else "CANCELADO",
                localPathOrUri = localPathOrUri,
                isApk = isApk
            )
        )
    }

    suspend fun clearHistory() {
        dao.clearAll()
    }
}
