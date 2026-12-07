package com.example.media

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.model.FileCategory
import com.example.model.TransferCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Maneja la lectura segura mediante Photo Picker / SAF (sin permisos invasivos)
 * y el guardado de archivos recibidos en la carpeta configurada visible en galería y archivos.
 */
class MediaStorageHelper(private val context: Context) {

    /**
     * Convierte una lista de URIs seleccionados con Photo Picker o OpenDocument en candidatos de envío.
     */
    suspend fun resolvePickedUris(
        uris: List<Uri>,
        category: FileCategory
    ): List<TransferCandidate> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        uris.mapNotNull { uri ->
            runCatching {
                resolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val meta = queryUriMetadata(resolver, uri)
            val mime = resolver.getType(uri) ?: defaultMimeForCategory(category)
            TransferCandidate(
                id = UUID.randomUUID().toString(),
                name = meta.first,
                uriString = uri.toString(),
                sizeBytes = meta.second,
                category = category,
                mimeType = mime,
                selected = true
            )
        }
    }

    /**
     * Recorre una carpeta elegida con SAF (OpenDocumentTree) sin requerir permisos de almacenamiento total.
     */
    suspend fun resolveDocumentTree(treeUri: Uri): List<TransferCandidate> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        runCatching {
            resolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val results = mutableListOf<TransferCandidate>()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootName = queryTreeRootName(resolver, treeUri, rootDocId) ?: "Carpeta"
        traverseDocumentFolder(
            resolver = resolver,
            treeUri = treeUri,
            parentDocId = rootDocId,
            relativePath = rootName,
            out = results,
            maxItems = 250
        )
        results
    }

    private fun queryTreeRootName(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String
    ): String? {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        resolver.query(
            docUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getString(0)
            }
        }
        return null
    }

    private fun traverseDocumentFolder(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        relativePath: String,
        out: MutableList<TransferCandidate>,
        maxItems: Int
    ) {
        if (out.size >= maxItems) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext() && out.size < maxItems) {
                val childId = cursor.getString(0)
                val name = cursor.getString(1) ?: "archivo"
                val mime = cursor.getString(2) ?: "application/octet-stream"
                val size = cursor.getLong(3)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    traverseDocumentFolder(
                        resolver = resolver,
                        treeUri = treeUri,
                        parentDocId = childId,
                        relativePath = "$relativePath/$name",
                        out = out,
                        maxItems = maxItems
                    )
                } else {
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    out.add(
                        TransferCandidate(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            uriString = fileUri.toString(),
                            sizeBytes = size.coerceAtLeast(0L),
                            category = FileCategory.CARPETAS,
                            mimeType = mime,
                            relativeSubPath = relativePath,
                            selected = true
                        )
                    )
                }
            }
        }
    }

    private fun queryUriMetadata(resolver: ContentResolver, uri: Uri): Pair<String, Long> {
        var name = "archivo_${System.currentTimeMillis()}"
        var size = 0L
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    name = cursor.getString(nameIdx)
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }

    fun openCandidateInputStream(uriString: String): InputStream? {
        return if (uriString.startsWith("file://")) {
            FileInputStream(File(Uri.parse(uriString).path ?: return null))
        } else if (uriString.startsWith("/")) {
            FileInputStream(File(uriString))
        } else {
            context.contentResolver.openInputStream(Uri.parse(uriString))
        }
    }

    /**
     * Archivo temporal parcial (.part) para soportar pausa y reanudación si el cable se desconecta.
     */
    fun getTempPartFile(fileId: String): File {
        val dir = File(context.filesDir, "partial_transfers")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${fileId.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.part")
    }

    /**
     * Mueve un archivo verificado desde .part hacia la carpeta visible del usuario (CableLink).
     * Devuelve la ruta o URI legible para mostrar o abrir con el sistema.
     */
    fun finalizeReceivedFile(
        partFile: File,
        fileName: String,
        mimeType: String,
        relativeSubPath: String,
        destinationFolder: String,
        isApk: Boolean
    ): String {
        val safeFolder = destinationFolder.ifBlank { "CableLink" }
        val cleanName = fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "archivo_recibido" }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collectionAndBasePath = when {
                isApk -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/$safeFolder/Apps"
                mimeType.startsWith("image/") -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/$safeFolder"
                mimeType.startsWith("video/") -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/$safeFolder"
                mimeType.startsWith("audio/") -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MUSIC}/$safeFolder"
                else -> {
                    val sub = relativeSubPath.trim('/').takeIf { it.isNotEmpty() }?.let { "/$it" } ?: ""
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/$safeFolder$sub"
                }
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, cleanName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, collectionAndBasePath.second)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val insertedUri = resolver.insert(collectionAndBasePath.first, values)
            if (insertedUri != null) {
                resolver.openOutputStream(insertedUri)?.use { out ->
                    FileInputStream(partFile).use { input ->
                        copyStream(input, out)
                    }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(insertedUri, values, null, null)
                partFile.delete()
                return insertedUri.toString()
            }
        }

        // Respaldo para Android 8.0–9 (API 26–28) en almacenamiento externo propio de la app
        val subDirName = if (isApk) "$safeFolder/Apps" else safeFolder
        val targetDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), subDirName)
        if (!targetDir.exists()) targetDir.mkdirs()
        val finalFile = File(targetDir, cleanName)
        FileInputStream(partFile).use { input ->
            FileOutputStream(finalFile).use { output ->
                copyStream(input, output)
            }
        }
        partFile.delete()
        return finalFile.absolutePath
    }

    /**
     * Abre un archivo o APK recibido mediante Intent del sistema y FileProvider.
     */
    fun buildOpenOrInstallIntent(pathOrUri: String, isApk: Boolean): Intent? {
        return runCatching {
            val contentUri = when {
                pathOrUri.startsWith("content://") -> Uri.parse(pathOrUri)
                else -> {
                    val file = File(pathOrUri)
                    if (!file.exists()) return null
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
            }
            val mime = if (isApk) {
                "application/vnd.android.package-archive"
            } else {
                context.contentResolver.getType(contentUri) ?: "*/*"
            }
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }.getOrNull()
    }

    /**
     * Lista nombres y tamaños de archivos ya presentes en almacenamiento compartido/CableLink
     * para la herramienta inteligente «Solo lo nuevo».
     */
    suspend fun listExistingReceivedIndex(): List<com.example.usb.CableProtocol.SyncIndexItem> =
        withContext(Dispatchers.IO) {
            val result = mutableListOf<com.example.usb.CableProtocol.SyncIndexItem>()
            val resolver = context.contentResolver
            val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                listOf(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
                )
            } else {
                emptyList()
            }

            uris.forEach { collection ->
                runCatching {
                    resolver.query(
                        collection,
                        arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                        while (cursor.moveToNext() && result.size < 4000) {
                            val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                            val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                            if (!name.isNullOrBlank()) {
                                result.add(com.example.usb.CableProtocol.SyncIndexItem(name, size))
                            }
                        }
                    }
                }
            }

            // Incluir también carpeta externa propia en equipos API 26–28
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.walkTopDown()
                ?.filter { it.isFile }
                ?.take(1000)
                ?.forEach { file ->
                    result.add(com.example.usb.CableProtocol.SyncIndexItem(file.name, file.length()))
                }

            result
        }

    fun buildShareFileIntent(file: File, mimeType: String = "text/plain"): Intent? {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }.getOrNull()
    }

    private fun copyStream(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count <= 0) break
            output.write(buffer, 0, count)
        }
        output.flush()
    }

    private fun defaultMimeForCategory(category: FileCategory): String = when (category) {
        FileCategory.FOTOS -> "image/*"
        FileCategory.VIDEOS -> "video/*"
        FileCategory.MUSICA -> "audio/*"
        FileCategory.DOCUMENTOS -> "application/pdf"
        FileCategory.CARPETAS -> "application/octet-stream"
    }
}
