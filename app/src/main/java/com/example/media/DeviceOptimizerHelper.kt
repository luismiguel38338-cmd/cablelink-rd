package com.example.media

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.model.FileHashResult
import com.example.model.OptimizerStorageBreakdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.random.Random

/**
 * Motor real de diagnóstico, limpieza de caché/temporales, verificación de hashes
 * y medición de velocidad de disco para el Optimizador del Dispositivo.
 * Todas las métricas provienen de APIs oficiales de Android sin limpiadores falsos.
 */
class DeviceOptimizerHelper(private val context: Context) {

    suspend fun scanDeviceHealth(lastBenchmarkMbPerSec: Double = 0.0): OptimizerStorageBreakdown =
        withContext(Dispatchers.IO) {
            val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
            val freeStorage = stat?.availableBytes ?: 0L
            val totalStorage = stat?.totalBytes ?: 0L

            val memInfo = ActivityManager.MemoryInfo()
            runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                am?.getMemoryInfo(memInfo)
            }

            val batteryIntent = runCatching {
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }.getOrNull()
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
            val batteryPct = if (level >= 0) ((level * 100) / scale).coerceIn(0, 100) else 0
            val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val tempC = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
            val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
                ?: BatteryManager.BATTERY_HEALTH_GOOD
            val healthLabel = when (healthCode) {
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Temperatura alta"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Requiere revisión"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Voltaje elevado"
                BatteryManager.BATTERY_HEALTH_COLD -> "Temperatura baja"
                else -> "Óptima"
            }

            val appCacheBytes = dirSize(context.cacheDir) + dirSize(context.externalCacheDir)
            val partialDir = File(context.filesDir, "partial_transfers")
            val partialBytes = dirSize(partialDir)
            val updatesDir = File(context.cacheDir, "updates")
            val logsDir = File(context.filesDir, "logs")
            val vcfDir = File(context.cacheDir, "vcards")
            val logsAndUpdates = dirSize(updatesDir) + dirSize(logsDir) + dirSize(vcfDir)

            val cableStats = scanCableLinkFolderStats()

            OptimizerStorageBreakdown(
                internalFreeBytes = freeStorage,
                internalTotalBytes = totalStorage,
                ramAvailableBytes = memInfo.availMem,
                ramTotalBytes = memInfo.totalMem,
                isLowRam = memInfo.lowMemory,
                batteryPercent = batteryPct,
                batteryTempC = tempC,
                isCharging = isCharging,
                batteryHealthLabel = healthLabel,
                appCacheBytes = appCacheBytes,
                partialTransfersBytes = partialBytes,
                logsAndUpdatesBytes = logsAndUpdates,
                receivedCableLinkFilesCount = cableStats.totalFiles,
                receivedCableLinkBytes = cableStats.totalBytes,
                duplicateFilesCount = cableStats.duplicates,
                largeFilesCount = cableStats.largeFiles,
                storageWriteMbPerSec = lastBenchmarkMbPerSec,
                isScanning = false,
                isBenchmarking = false
            )
        }

    suspend fun cleanAppCacheAndTemps(
        includePartials: Boolean,
        includeLogsAndUpdates: Boolean
    ): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        freed += deleteChildren(context.cacheDir)
        context.externalCacheDir?.let { freed += deleteChildren(it) }
        if (includePartials) {
            freed += deleteChildren(File(context.filesDir, "partial_transfers"))
        }
        if (includeLogsAndUpdates) {
            freed += deleteChildren(File(context.filesDir, "logs"))
        }
        freed
    }

    suspend fun runStorageWriteBenchmark(): Double = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "cablelink_bench_${System.currentTimeMillis()}.tmp")
        val block = ByteArray(256 * 1024)
        Random.nextBytes(block)
        val totalBytes = 8 * 1024 * 1024 // 8 MB reales escritos y sincronizados
        val startNs = System.nanoTime()
        runCatching {
            FileOutputStream(tempFile).use { fos ->
                repeat(32) {
                    fos.write(block)
                }
                fos.fd.sync()
            }
            val elapsedSec = ((System.nanoTime() - startNs).coerceAtLeast(1L)) / 1_000_000_000.0
            (totalBytes / (1024.0 * 1024.0)) / elapsedSec
        }.getOrDefault(0.0).also {
            runCatching { tempFile.delete() }
        }
    }

    suspend fun computeFileHashes(uri: Uri): FileHashResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var fileName = "archivo"
        var size = 0L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) fileName = c.getString(nameIdx) ?: fileName
                if (sizeIdx >= 0) size = c.getLong(sizeIdx)
            }
        }
        val shaDigest = MessageDigest.getInstance("SHA-256")
        val md5Digest = MessageDigest.getInstance("MD5")
        val buf = ByteArray(64 * 1024)
        var counted = 0L
        resolver.openInputStream(uri)?.use { input ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                shaDigest.update(buf, 0, read)
                md5Digest.update(buf, 0, read)
                counted += read
            }
        }
        FileHashResult(
            fileName = fileName,
            sizeBytes = if (size > 0L) size else counted,
            sha256 = shaDigest.digest().joinToString("") { "%02x".format(it) },
            md5 = md5Digest.digest().joinToString("") { "%02x".format(it) },
            isComputing = false
        )
    }

    fun buildSystemIntent(action: String): Intent {
        return Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private data class CableFolderStats(
        val totalFiles: Int,
        val totalBytes: Long,
        val duplicates: Int,
        val largeFiles: Int
    )

    private fun scanCableLinkFolderStats(): CableFolderStats {
        var count = 0
        var bytes = 0L
        var large = 0
        val seenKeys = HashSet<String>()
        var dupes = 0

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.RELATIVE_PATH
            )
            runCatching {
                context.contentResolver.query(
                    uri,
                    projection,
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf("%CableLink%"),
                    null
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    while (cursor.moveToNext()) {
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                        val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                        count++
                        bytes += size
                        if (size >= 50L * 1024L * 1024L) large++
                        val normalized = name.replace(Regex(" \\(\\d+\\)(?=\\.[^.]+$)"), "").lowercase()
                        val key = "$normalized|$size"
                        if (!seenKeys.add(key)) dupes++
                    }
                }
            }
        }

        val appRecvDir = context.getExternalFilesDir("CableLink")
        appRecvDir?.walkTopDown()?.filter { it.isFile }?.forEach { file ->
            count++
            bytes += file.length()
            if (file.length() >= 50L * 1024L * 1024L) large++
            val key = "${file.name.lowercase()}|${file.length()}"
            if (!seenKeys.add(key)) dupes++
        }

        return CableFolderStats(count, bytes, dupes, large)
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var sum = 0L
        dir.listFiles()?.forEach { child ->
            sum += if (child.isDirectory) dirSize(child) else child.length()
        }
        return sum
    }

    private fun deleteChildren(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                freed += deleteChildren(child)
                child.delete()
            } else {
                val len = child.length()
                if (child.delete()) freed += len
            }
        }
        return freed
    }
}
