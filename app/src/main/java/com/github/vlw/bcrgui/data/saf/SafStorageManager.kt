package com.github.vlw.bcrgui.data.saf

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.charset.StandardCharsets

data class SafFileEntry(
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
)

class SafStorageManager(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun persistTreePermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            resolver.takePersistableUriPermission(uri, flags)
        }
    }

    fun hasValidTreeAccess(directoryUriStr: String): Boolean {
        if (directoryUriStr.isBlank()) return false
        return runCatching {
            val uri = Uri.parse(directoryUriStr)
            val doc = DocumentFile.fromTreeUri(context, uri)
            doc != null && doc.exists() && doc.canRead()
        }.getOrDefault(false)
    }

    /**
     * Ultra-fast single-query directory listing using DocumentsContract cursor directly.
     */
    suspend fun listFiles(directoryUriStr: String): List<SafFileEntry> = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(directoryUriStr)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        val entries = ArrayList<SafFileEntry>(256)
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0) ?: continue
                val displayName = cursor.getString(1) ?: continue
                val mimeType = cursor.getString(2) ?: ""
                val size = cursor.getLong(3)
                val lastModified = cursor.getLong(4)
                val isDir = mimeType == DocumentsContract.Document.MIME_TYPE_DIR
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
                entries.add(
                    SafFileEntry(
                        uri = docUri,
                        displayName = displayName,
                        mimeType = mimeType,
                        isDirectory = isDir,
                        size = size,
                        lastModified = lastModified,
                    )
                )
            }
        }
        entries
    }

    suspend fun getDirectoryLastModified(directoryUriStr: String): Long = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(directoryUriStr)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri)
            )
            resolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }

    suspend fun findFileUri(directoryUriStr: String, filename: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(directoryUriStr)
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)
            resolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(1) == filename) {
                        val docId = cursor.getString(0)
                        return@withContext DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
                    }
                }
            }
            null
        }.getOrNull()
    }

    suspend fun readText(fileUriStr: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            resolver.openInputStream(Uri.parse(fileUriStr))?.bufferedReader(StandardCharsets.UTF_8)?.use {
                it.readText()
            }
        }.getOrNull()
    }

    suspend fun writeOrCreateTextFile(
        directoryUriStr: String,
        existingFileUriStr: String?,
        filename: String,
        content: String,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            var targetUri = existingFileUriStr?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
            if (targetUri != null) {
                val exists = runCatching {
                    DocumentFile.fromSingleUri(context, targetUri)?.exists() == true
                }.getOrDefault(false)
                if (!exists) targetUri = null
            }

            if (targetUri == null) {
                val found = findFileUri(directoryUriStr, filename)
                if (found != null) {
                    targetUri = Uri.parse(found)
                }
            }

            if (targetUri == null) {
                val dir = DocumentFile.fromTreeUri(context, Uri.parse(directoryUriStr))
                    ?: throw IOException("Invalid directory URI")
                val mime = MimeTypeMap.getFileExtensionFromUrl(filename)
                    ?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
                    ?: "application/json"
                val created = dir.createFile(mime, filename)
                    ?: throw IOException("Cannot create $filename")
                targetUri = created.uri
            }

            resolver.openOutputStream(targetUri, "wt")?.bufferedWriter(StandardCharsets.UTF_8)?.use {
                it.write(content)
                it.flush()
            } ?: throw IOException("Cannot open output stream for $targetUri")

            targetUri.toString()
        }.getOrNull()
    }

    suspend fun deleteFile(fileUriStr: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            DocumentsContract.deleteDocument(resolver, Uri.parse(fileUriStr))
        }.getOrElse {
            runCatching {
                DocumentFile.fromSingleUri(context, Uri.parse(fileUriStr))?.delete() == true
            }.getOrDefault(false)
        }
    }

    fun formatReadableDirectoryName(directoryUriStr: String): String {
        if (directoryUriStr.isBlank()) return ""
        return runCatching {
            val treeId = DocumentsContract.getTreeDocumentId(Uri.parse(directoryUriStr))
            val parts = treeId.split(':', limit = 2)
            val volume = when (parts[0]) {
                "primary" -> "Internal Storage"
                else -> parts[0]
            }
            val subPath = parts.getOrNull(1)?.trim('/')
            if (subPath.isNullOrEmpty()) volume else "$volume / $subPath"
        }.getOrElse { directoryUriStr }
    }
}
