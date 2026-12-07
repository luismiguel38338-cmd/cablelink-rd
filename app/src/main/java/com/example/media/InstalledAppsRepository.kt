package com.example.media

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.model.FileCategory
import com.example.model.InstalledAppInfo
import com.example.model.TransferCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Consulta las aplicaciones y juegos instalados usando filtros <queries> de lanzador
 * (cumple con Google Play sin requerir QUERY_ALL_PACKAGES).
 */
class InstalledAppsRepository(private val context: Context) {

    suspend fun loadInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val seenPackages = HashSet<String>()
        val result = mutableListOf<InstalledAppInfo>()

        for (resolveInfo in resolveList) {
            val pkg = resolveInfo.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val appInfo = resolveInfo.activityInfo.applicationInfo ?: continue
            // Excluir apps del sistema no actualizadas para priorizar juegos y apps del usuario
            val isSystemOnly = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (isSystemOnly) continue

            val sourcePath = appInfo.sourceDir ?: continue
            val baseFile = File(sourcePath)
            if (!baseFile.exists()) continue

            val splits = appInfo.splitSourceDirs?.filter { File(it).exists() } ?: emptyList()
            val totalBytes = baseFile.length() + splits.sumOf { File(it).length() }
            val label = resolveInfo.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
            val versionName = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L)).versionName
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0).versionName
                }
            }.getOrNull() ?: "1.0"

            val isGame = (appInfo.category == ApplicationInfo.CATEGORY_GAME) ||
                @Suppress("DEPRECATION")
                ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0)

            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    appName = label,
                    versionName = versionName,
                    sourceDir = sourcePath,
                    splitSourceDirs = splits,
                    totalSizeBytes = totalBytes,
                    hasSplitApks = splits.isNotEmpty(),
                    isGame = isGame,
                    selected = false
                )
            )
        }

        result.sortedWith(compareByDescending<InstalledAppInfo> { it.isGame }.thenBy { it.appName.lowercase() })
    }

    /**
     * Convierte las apps seleccionadas en elementos transferibles (APK base y partes divididas si existen).
     */
    fun toTransferCandidates(apps: List<InstalledAppInfo>): List<TransferCandidate> {
        val candidates = mutableListOf<TransferCandidate>()
        for (app in apps) {
            val safeName = app.appName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val baseFile = File(app.sourceDir)
            if (baseFile.exists()) {
                candidates.add(
                    TransferCandidate(
                        id = UUID.randomUUID().toString(),
                        name = if (app.hasSplitApks) "$safeName (base).apk" else "$safeName.apk",
                        uriString = app.sourceDir,
                        sizeBytes = baseFile.length(),
                        category = FileCategory.DOCUMENTOS,
                        mimeType = "application/vnd.android.package-archive",
                        relativeSubPath = "Apps",
                        isApk = true,
                        packageName = app.packageName,
                        hasSplitApks = app.hasSplitApks,
                        splitPaths = app.splitSourceDirs,
                        selected = true
                    )
                )
            }
            app.splitSourceDirs.forEachIndexed { index, splitPath ->
                val splitFile = File(splitPath)
                if (splitFile.exists()) {
                    candidates.add(
                        TransferCandidate(
                            id = UUID.randomUUID().toString(),
                            name = "$safeName (parte_${index + 1}_${splitFile.name})",
                            uriString = splitPath,
                            sizeBytes = splitFile.length(),
                            category = FileCategory.DOCUMENTOS,
                            mimeType = "application/vnd.android.package-archive",
                            relativeSubPath = "Apps",
                            isApk = true,
                            packageName = app.packageName,
                            hasSplitApks = true,
                            selected = true
                        )
                    )
                }
            }
        }
        return candidates
    }
}
