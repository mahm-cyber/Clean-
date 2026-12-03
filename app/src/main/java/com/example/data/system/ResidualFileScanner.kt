package com.example.data.system

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.util.Locale

data class FolderScanOutcome(
    val treeUri: String,
    val displayName: String,
    val items: List<ResidualJunkItem>,
    val totalScannedFiles: Int,
    val permissionValid: Boolean
)

data class DeleteOutcome(
    val deletedCount: Int,
    val bytesFreed: Long,
    val failedCount: Int
)

class ResidualFileScanner(private val context: Context) {

    companion object {
        private const val MAX_DEPTH = 6
        private const val MAX_ENTRIES_PER_TREE = 3000
        private const val LARGE_FILE_BYTES = 25L * 1024L * 1024L // 25 MB
        private const val AGING_THRESHOLD_MS = 30L * 24L * 60L * 60L * 1000L // 30 days

        private val APK_EXTENSIONS = setOf("apk", "xapk", "apks", "aab")
        private val TEMP_EXTENSIONS = setOf(
            "tmp", "temp", "log", "bak", "old", "cache", "dmp", "chk", "part", "crdownload"
        )
        private val DUPLICATE_REGEX = Regex(""".+ \(\d+\)(\.[^.]+)?$|.+ - Copy(\.[^.]+)?$""", RegexOption.IGNORE_CASE)
    }

    fun resolveTreeDisplayName(treeUri: Uri): String {
        val resolver = context.contentResolver
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (rootDocId != null) {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            runCatching {
                resolver.query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
            val fallback = rootDocId.substringAfterLast(':').substringAfterLast('/')
            if (fallback.isNotBlank()) return fallback
        }
        return treeUri.lastPathSegment?.substringAfterLast(':') ?: "Selected Folder"
    }

    fun scanFolder(treeUri: Uri, folderDisplayName: String): FolderScanOutcome {
        val resolver = context.contentResolver
        val persistedUris = resolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .map { it.uri }
            .toSet()

        if (!persistedUris.contains(treeUri)) {
            return FolderScanOutcome(
                treeUri = treeUri.toString(),
                displayName = folderDisplayName,
                items = emptyList(),
                totalScannedFiles = 0,
                permissionValid = false
            )
        }

        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return FolderScanOutcome(treeUri.toString(), folderDisplayName, emptyList(), 0, false)

        val now = System.currentTimeMillis()
        val found = mutableListOf<ResidualJunkItem>()
        var scannedCount = 0

        fun traverse(parentDocId: String, relativePrefix: String, depth: Int): Int {
            if (depth > MAX_DEPTH || scannedCount >= MAX_ENTRIES_PER_TREE) return 1
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )

            var childEntriesCount = 0

            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext() && scannedCount < MAX_ENTRIES_PER_TREE) {
                        childEntriesCount++
                        scannedCount++

                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null) ?: "Unnamed"
                        val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: ""
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

                        val currentPath = if (relativePrefix.isEmpty()) name else "$relativePrefix/$name"
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            val subCount = traverse(docId, currentPath, depth + 1)
                            if (subCount == 0) {
                                found.add(
                                    ResidualJunkItem(
                                        documentUri = docUri,
                                        folderTreeUri = treeUri.toString(),
                                        folderDisplayName = folderDisplayName,
                                        name = name,
                                        relativePath = currentPath,
                                        sizeBytes = 0L,
                                        lastModified = lastMod,
                                        category = ResidualCategory.EMPTY_FOLDER,
                                        depth = depth
                                    )
                                )
                            }
                        } else {
                            classifyFile(name, size, lastMod, now)?.let { category ->
                                found.add(
                                    ResidualJunkItem(
                                        documentUri = docUri,
                                        folderTreeUri = treeUri.toString(),
                                        folderDisplayName = folderDisplayName,
                                        name = name,
                                        relativePath = currentPath,
                                        sizeBytes = size.coerceAtLeast(0L),
                                        lastModified = lastMod,
                                        category = category,
                                        depth = depth
                                    )
                                )
                            }
                        }
                    }
                }
            }
            return childEntriesCount
        }

        traverse(rootDocId, "", 0)

        return FolderScanOutcome(
            treeUri = treeUri.toString(),
            displayName = folderDisplayName,
            items = found.sortedWith(
                compareBy<ResidualJunkItem> { it.category.ordinal }
                    .thenByDescending { it.sizeBytes }
            ),
            totalScannedFiles = scannedCount,
            permissionValid = true
        )
    }

    fun deleteItems(items: List<ResidualJunkItem>): DeleteOutcome {
        val resolver = context.contentResolver
        var deletedCount = 0
        var bytesFreed = 0L
        var failedCount = 0

        // Delete files first, then deepest empty folders first
        val ordered = items.sortedWith(
            compareBy<ResidualJunkItem> { it.category == ResidualCategory.EMPTY_FOLDER }
                .thenByDescending { it.depth }
        )

        for (item in ordered) {
            val deleted = runCatching {
                DocumentsContract.deleteDocument(resolver, item.documentUri)
            }.getOrDefault(false)

            if (deleted) {
                deletedCount++
                bytesFreed += item.sizeBytes
            } else {
                failedCount++
            }
        }

        return DeleteOutcome(
            deletedCount = deletedCount,
            bytesFreed = bytesFreed,
            failedCount = failedCount
        )
    }

    private fun classifyFile(
        name: String,
        sizeBytes: Long,
        lastModified: Long,
        nowMillis: Long
    ): ResidualCategory? {
        val lower = name.lowercase(Locale.US)
        val ext = lower.substringAfterLast('.', missingDelimiterValue = "")

        if (ext in APK_EXTENSIONS) return ResidualCategory.STALE_APK
        if (ext in TEMP_EXTENSIONS || lower.startsWith("~$") || lower.endsWith(".log.txt")) {
            return ResidualCategory.TEMP_LOG
        }
        if (DUPLICATE_REGEX.matches(name)) return ResidualCategory.DUPLICATE_COPY
        if (sizeBytes >= LARGE_FILE_BYTES && lastModified > 0L && (nowMillis - lastModified) >= AGING_THRESHOLD_MS) {
            return ResidualCategory.LARGE_AGING
        }
        return null
    }
}
