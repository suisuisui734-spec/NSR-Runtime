package com.suisuisui.nsr

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.ArrayDeque
import java.util.HashSet

internal data class GameFolderInfo(
    val executableRelativePath: String,
    val totalBytes: Long,
    val fileCount: Int
)

internal data class ImportProgress(
    val filesCopied: Int,
    val totalFiles: Int,
    val bytesCopied: Long,
    val totalBytes: Long,
    val currentFile: String
)

internal data class ImportedGame(
    val gameDirectory: File,
    val executable: File,
    val fileCount: Int,
    val bytesCopied: Long
)

/**
 * Materializes a SAF-selected game tree into an app-owned POSIX directory.
 * Linux/Wine cannot treat content:// URIs as normal filesystem paths.
 */
internal class GameImportManager(context: Context) {
    private val resolver: ContentResolver = context.contentResolver
    private val storageBase: File =
        context.getExternalFilesDir(null) ?: context.filesDir
    private val gameDirectory = File(storageBase, "nsr-runtime/game")

    private data class PendingDirectory(
        val documentId: String,
        val relativePath: String,
        val depth: Int
    )

    private data class Entry(
        val documentId: String,
        val name: String,
        val relativePath: String,
        val isDirectory: Boolean,
        val size: Long
    )

    fun inspect(treeUri: Uri): GameFolderInfo {
        val entries = scanTree(treeUri)
        val executable = entries.firstOrNull {
            !it.isDirectory && it.name.equals(EXECUTABLE_NAME, ignoreCase = true)
        } ?: throw IOException("$EXECUTABLE_NAME tidak ditemukan di folder yang dipilih.")

        val totalBytes = entries.asSequence()
            .filterNot { it.isDirectory }
            .fold(0L) { total, entry -> safeAdd(total, entry.size.coerceAtLeast(0L)) }

        return GameFolderInfo(
            executableRelativePath = executable.relativePath,
            totalBytes = totalBytes,
            fileCount = entries.count { !it.isDirectory }
        )
    }

    @Throws(IOException::class)
    fun importTree(treeUri: Uri, onProgress: (ImportProgress) -> Unit): ImportedGame {
        val entries = scanTree(treeUri)
        val executableEntry = entries.firstOrNull {
            !it.isDirectory && it.name.equals(EXECUTABLE_NAME, ignoreCase = true)
        } ?: throw IOException("$EXECUTABLE_NAME tidak ditemukan di folder yang dipilih.")

        val totalBytes = entries.asSequence()
            .filterNot { it.isDirectory }
            .fold(0L) { total, entry -> safeAdd(total, entry.size.coerceAtLeast(0L)) }

        if (!storageBase.exists() && !storageBase.mkdirs()) {
            throw IOException("Penyimpanan aplikasi tidak dapat dibuat.")
        }
        val reserveBytes = 128L * 1024L * 1024L
        val availableBytes = StatFs(storageBase.absolutePath).availableBytes
        if (totalBytes > 0L && availableBytes < safeAdd(totalBytes, reserveBytes)) {
            throw IOException(
                "Ruang kosong tidak cukup. Perkiraan data ${formatBytes(totalBytes)}, " +
                    "tersedia ${formatBytes(availableBytes)}."
            )
        }
        if (!gameDirectory.exists() && !gameDirectory.mkdirs()) {
            throw IOException("Folder runtime game tidak dapat dibuat.")
        }

        val marker = File(gameDirectory, ".nsr-importing")
        marker.writeText("Import in progress. An interrupted import must be run again.\n")

        var filesCopied = 0
        var bytesCopied = 0L
        var lastReportedBytes = 0L
        var executableFile: File? = null
        val totalFiles = entries.count { !it.isDirectory }

        onProgress(ImportProgress(0, totalFiles, 0L, totalBytes, "Memulai impor"))

        for (entry in entries) {
            val destination = resolveInsideGameDirectory(entry.relativePath)
            if (entry.isDirectory) {
                if (destination.exists() && !destination.isDirectory) {
                    throw IOException("Konflik file/folder: ${entry.relativePath}")
                }
                if (!destination.exists() && !destination.mkdirs()) {
                    throw IOException("Tidak dapat membuat folder: ${entry.relativePath}")
                }
                continue
            }

            val parent = destination.parentFile
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw IOException("Tidak dapat membuat folder: ${entry.relativePath}")
            }
            if (destination.exists() && destination.isDirectory) {
                throw IOException("Konflik folder/file: ${entry.relativePath}")
            }

            val documentUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                entry.documentId
            )
            val input = resolver.openInputStream(documentUri)
                ?: throw IOException("Tidak dapat membaca file: ${entry.relativePath}")

            input.use { source ->
                FileOutputStream(destination, false).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_SIZE)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        output.write(buffer, 0, count)
                        bytesCopied = safeAdd(bytesCopied, count.toLong())
                        if (bytesCopied - lastReportedBytes >= PROGRESS_INTERVAL_BYTES) {
                            lastReportedBytes = bytesCopied
                            onProgress(
                                ImportProgress(
                                    filesCopied,
                                    totalFiles,
                                    bytesCopied,
                                    totalBytes,
                                    entry.relativePath
                                )
                            )
                        }
                    }
                    output.fd.sync()
                }
            }

            filesCopied += 1
            if (entry.documentId == executableEntry.documentId) {
                executableFile = destination
            }
            onProgress(
                ImportProgress(
                    filesCopied,
                    totalFiles,
                    bytesCopied,
                    totalBytes,
                    entry.relativePath
                )
            )
        }

        val resolvedExecutable = executableFile
            ?: resolveInsideGameDirectory(executableEntry.relativePath)
        if (!resolvedExecutable.isFile) {
            throw IOException("File executable hasil impor tidak ditemukan.")
        }
        if (!marker.delete() && marker.exists()) {
            throw IOException("Impor selesai, tetapi penanda proses tidak dapat dihapus.")
        }

        return ImportedGame(
            gameDirectory = gameDirectory,
            executable = resolvedExecutable,
            fileCount = filesCopied,
            bytesCopied = bytesCopied
        )
    }

    private fun scanTree(treeUri: Uri): List<Entry> {
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val pending = ArrayDeque<PendingDirectory>()
        val visitedDirectories = HashSet<String>()
        val outputPaths = HashSet<String>()
        val entries = ArrayList<Entry>()

        pending.addLast(PendingDirectory(rootId, "", 0))
        visitedDirectories.add(rootId)

        while (pending.isNotEmpty()) {
            val current = pending.removeLast()
            if (current.depth > MAX_DIRECTORY_DEPTH) {
                throw IOException("Struktur folder terlalu dalam untuk diproses dengan aman.")
            }

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                current.documentId
            )
            val cursor = resolver.query(
                childrenUri,
                arrayOf(
                    Document.COLUMN_DOCUMENT_ID,
                    Document.COLUMN_DISPLAY_NAME,
                    Document.COLUMN_MIME_TYPE,
                    Document.COLUMN_SIZE
                ),
                null,
                null,
                null
            ) ?: throw IOException("Penyedia penyimpanan tidak dapat membaca daftar folder.")

            cursor.use {
                val idColumn = it.getColumnIndex(Document.COLUMN_DOCUMENT_ID)
                val nameColumn = it.getColumnIndex(Document.COLUMN_DISPLAY_NAME)
                val mimeColumn = it.getColumnIndex(Document.COLUMN_MIME_TYPE)
                val sizeColumn = it.getColumnIndex(Document.COLUMN_SIZE)
                if (idColumn < 0 || nameColumn < 0 || mimeColumn < 0) {
                    throw IOException("Penyedia penyimpanan tidak menyediakan metadata file lengkap.")
                }

                while (it.moveToNext()) {
                    val documentId = it.getString(idColumn)
                        ?: throw IOException("ID dokumen kosong.")
                    val displayName = it.getString(nameColumn)
                        ?: throw IOException("Nama file kosong.")
                    val name = safeSegment(displayName)
                    val mimeType = it.getString(mimeColumn)
                    val isDirectory = mimeType == Document.MIME_TYPE_DIR
                    val size = if (sizeColumn >= 0 && !it.isNull(sizeColumn)) {
                        it.getLong(sizeColumn).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                    val relativePath = if (current.relativePath.isEmpty()) {
                        name
                    } else {
                        "${current.relativePath}/$name"
                    }

                    if (!outputPaths.add(relativePath.lowercase())) {
                        throw IOException("Nama file/folder duplikat: $relativePath")
                    }
                    if (entries.size >= MAX_TREE_ENTRIES) {
                        throw IOException("Folder game berisi terlalu banyak entri.")
                    }

                    entries.add(
                        Entry(
                            documentId = documentId,
                            name = name,
                            relativePath = relativePath,
                            isDirectory = isDirectory,
                            size = size
                        )
                    )

                    if (isDirectory && visitedDirectories.add(documentId)) {
                        pending.addLast(
                            PendingDirectory(
                                documentId,
                                relativePath,
                                current.depth + 1
                            )
                        )
                    }
                }
            }
        }

        return entries
    }

    private fun safeSegment(value: String): String {
        if (value.isBlank() || value == "." || value == ".." || value.contains('\u0000')) {
            throw IOException("Nama file/folder tidak valid.")
        }
        if (value.contains('/') || value.contains('\\')) {
            throw IOException("Nama file/folder berisi pemisah path yang tidak aman.")
        }
        return value
    }

    private fun resolveInsideGameDirectory(relativePath: String): File {
        val base = gameDirectory.canonicalFile
        val destination = File(base, relativePath.replace('/', File.separatorChar)).canonicalFile
        val requiredPrefix = base.path + File.separator
        if (!destination.path.startsWith(requiredPrefix)) {
            throw IOException("Path impor keluar dari folder game.")
        }
        return destination
    }

    private fun safeAdd(left: Long, right: Long): Long {
        if (right > 0L && left > Long.MAX_VALUE - right) return Long.MAX_VALUE
        return left + right
    }

    companion object {
        private const val EXECUTABLE_NAME = "NSUNSR.exe"
        private const val MAX_DIRECTORY_DEPTH = 64
        private const val MAX_TREE_ENTRIES = 200_000
        private const val COPY_BUFFER_SIZE = 256 * 1024
        private const val PROGRESS_INTERVAL_BYTES = 4L * 1024L * 1024L

        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val units = arrayOf("KB", "MB", "GB", "TB")
            var value = bytes.toDouble()
            var unit = -1
            do {
                value /= 1024.0
                unit += 1
            } while (value >= 1024.0 && unit < units.lastIndex)
            return String.format(java.util.Locale.US, "%.1f %s", value, units[unit])
        }
    }
}
