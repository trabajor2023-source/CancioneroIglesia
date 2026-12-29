package com.iglesia.cancionero.data.storage

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

data class ImportedFileInfo(
    val relativePath: String,
    val displayName: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L
)

/**
 * Copies user-selected audio, PDF, and text files from Android's document picker (SAF)
 * into app-private storage (filesDir/audio and filesDir/pdfs) so songs always stay
 * available offline even if the original file is moved or deleted from Downloads.
 */
class FileStorageManager(private val context: Context) {

    val audioDir: File
        get() = File(context.filesDir, "audio").apply { if (!exists()) mkdirs() }

    val pdfDir: File
        get() = File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }

    fun resolveFile(relativePath: String?): File? {
        if (relativePath.isNullOrBlank()) return null
        val file = File(context.filesDir, relativePath)
        return if (file.exists()) file else null
    }

    suspend fun importAudio(uri: Uri): ImportedFileInfo = withContext(Dispatchers.IO) {
        val displayName = getDisplayName(uri) ?: "audio_cancion.mp3"
        val ext = guessExtension(uri, displayName, fallback = "mp3")
        val fileName = "${UUID.randomUUID()}.$ext"
        val dest = File(audioDir, fileName)
        copyUriToFile(uri, dest)
        val duration = readAudioDuration(dest)
        ImportedFileInfo(
            relativePath = "audio/$fileName",
            displayName = displayName,
            sizeBytes = dest.length(),
            durationMs = duration
        )
    }

    suspend fun importPdf(uri: Uri): ImportedFileInfo = withContext(Dispatchers.IO) {
        val displayName = getDisplayName(uri) ?: "partitura.pdf"
        val fileName = "${UUID.randomUUID()}.pdf"
        val dest = File(pdfDir, fileName)
        copyUriToFile(uri, dest)
        ImportedFileInfo(
            relativePath = "pdfs/$fileName",
            displayName = displayName,
            sizeBytes = dest.length(),
            durationMs = 0L
        )
    }

    suspend fun readTextFile(uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val displayName = getDisplayName(uri) ?: "letra.txt"
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: ""
        displayName to text
    }

    fun saveStreamToRelativePath(input: InputStream, relativePath: String): Long {
        val dest = File(context.filesDir, relativePath)
        dest.parentFile?.let { if (!it.exists()) it.mkdirs() }
        FileOutputStream(dest).use { out ->
            input.copyTo(out)
        }
        return dest.length()
    }

    fun deleteRelativeFile(relativePath: String?) {
        if (relativePath.isNullOrBlank()) return
        runCatching {
            val file = File(context.filesDir, relativePath)
            if (file.exists()) file.delete()
        }
    }

    fun directorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun copyUriToFile(uri: Uri, dest: File) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("No se pudo abrir el archivo seleccionado.")
        input.use { stream ->
            FileOutputStream(dest).use { out ->
                stream.copyTo(out, bufferSize = 16 * 1024)
            }
        }
    }

    private fun getDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun guessExtension(uri: Uri, displayName: String, fallback: String): String {
        val fromName = displayName.substringAfterLast('.', "").lowercase()
        if (fromName.length in 2..5 && fromName.all { it.isLetterOrDigit() }) {
            return fromName
        }
        val mime = context.contentResolver.getType(uri)
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        return fromMime?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun readAudioDuration(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
