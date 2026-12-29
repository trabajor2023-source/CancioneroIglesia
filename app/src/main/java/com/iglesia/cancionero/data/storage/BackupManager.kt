package com.iglesia.cancionero.data.storage

import android.content.Context
import android.net.Uri
import com.iglesia.cancionero.data.db.CancioneroDatabase
import com.iglesia.cancionero.data.db.PlaylistEntity
import com.iglesia.cancionero.data.db.PlaylistSongCrossRef
import com.iglesia.cancionero.data.db.SongEntity
import com.iglesia.cancionero.domain.BackupResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Exports and imports full offline backups:
 * - `.zip`: includes `cancionero.json` + every attached audio and PDF file.
 * - `.json`: lightweight backup containing lyrics, chords, metadata, and playlists only.
 */
class BackupManager(
    private val context: Context,
    private val database: CancioneroDatabase,
    private val fileStorage: FileStorageManager
) {
    private val songDao = database.songDao()
    private val playlistDao = database.playlistDao()

    suspend fun exportJson(destUri: Uri): Int = withContext(Dispatchers.IO) {
        val songs = songDao.getAllSongsOnce()
        val jsonString = buildBackupJson(songs, includeMediaRefs = false).toString(2)
        context.contentResolver.openOutputStream(destUri)?.use { out ->
            out.write(jsonString.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("No se pudo escribir el archivo de respaldo.")
        songs.size
    }

    suspend fun exportFullZip(destUri: Uri): Int = withContext(Dispatchers.IO) {
        val songs = songDao.getAllSongsOnce()
        val jsonBytes = buildBackupJson(songs, includeMediaRefs = true).toString(2).toByteArray(Charsets.UTF_8)

        val outStream = context.contentResolver.openOutputStream(destUri)
            ?: throw IllegalStateException("No se pudo crear el archivo ZIP de respaldo.")

        ZipOutputStream(BufferedOutputStream(outStream)).use { zip ->
            zip.putNextEntry(ZipEntry("cancionero.json"))
            zip.write(jsonBytes)
            zip.closeEntry()

            val addedPaths = mutableSetOf<String>()
            for (song in songs) {
                listOfNotNull(song.audioPath, song.pdfPath).forEach { relPath ->
                    if (addedPaths.add(relPath)) {
                        val file = fileStorage.resolveFile(relPath)
                        if (file != null && file.exists()) {
                            zip.putNextEntry(ZipEntry(relPath))
                            file.inputStream().use { input -> input.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            }
        }
        songs.size
    }

    suspend fun importBackup(srcUri: Uri): BackupResult = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(srcUri).orEmpty()
        val uriString = srcUri.toString().lowercase()
        val isZip = mime.contains("zip") || uriString.endsWith(".zip") || peekIsZip(srcUri)

        if (isZip) {
            importZip(srcUri)
        } else {
            val text = context.contentResolver.openInputStream(srcUri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: throw IllegalStateException("No se pudo leer el archivo seleccionado.")
            importFromJson(JSONObject(text), restoredMedia = emptySet(), audioCount = 0, pdfCount = 0)
        }
    }

    private fun peekIsZip(uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
            } ?: false
        }.getOrDefault(false)
    }

    private suspend fun importZip(srcUri: Uri): BackupResult {
        val input = context.contentResolver.openInputStream(srcUri)
            ?: throw IllegalStateException("No se pudo abrir el respaldo ZIP.")

        var jsonText: String? = null
        val restoredFiles = mutableSetOf<String>()
        var audioCount = 0
        var pdfCount = 0

        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name.replace('\\', '/')
                // Guard against zip-slip path traversal
                if (!entry.isDirectory && !name.contains("..") && !name.startsWith('/')) {
                    when {
                        name == "cancionero.json" -> {
                            val baos = ByteArrayOutputStream()
                            zip.copyTo(baos)
                            jsonText = baos.toString(Charsets.UTF_8.name())
                        }
                        name.startsWith("audio/") -> {
                            fileStorage.saveStreamToRelativePath(zip, name)
                            restoredFiles.add(name)
                            audioCount++
                        }
                        name.startsWith("pdfs/") -> {
                            fileStorage.saveStreamToRelativePath(zip, name)
                            restoredFiles.add(name)
                            pdfCount++
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val json = jsonText ?: throw IllegalStateException("El ZIP no contiene un archivo cancionero.json válido.")
        return importFromJson(JSONObject(json), restoredFiles, audioCount, pdfCount)
    }

    private suspend fun buildBackupJson(songs: List<SongEntity>, includeMediaRefs: Boolean): JSONObject {
        val playlists = playlistDao.getAllPlaylistsOnce()
        val root = JSONObject()
        root.put("format", "cancionero-iglesia-backup")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val songsArr = JSONArray()
        for (s in songs) {
            val obj = JSONObject().apply {
                put("backupId", s.id)
                if (s.number != null) put("number", s.number)
                put("title", s.title)
                put("author", s.author)
                put("category", s.category)
                put("originalKey", s.originalKey)
                put("tempoBpm", s.tempoBpm)
                put("lyrics", s.lyrics)
                put("notes", s.notes)
                put("isFavorite", s.isFavorite)
                if (includeMediaRefs) {
                    if (!s.audioPath.isNullOrBlank()) put("audioPath", s.audioPath)
                    if (!s.audioDisplayName.isNullOrBlank()) put("audioDisplayName", s.audioDisplayName)
                    put("audioDurationMs", s.audioDurationMs)
                    if (!s.pdfPath.isNullOrBlank()) put("pdfPath", s.pdfPath)
                    if (!s.pdfDisplayName.isNullOrBlank()) put("pdfDisplayName", s.pdfDisplayName)
                }
            }
            songsArr.put(obj)
        }
        root.put("songs", songsArr)

        val playlistsArr = JSONArray()
        for (p in playlists) {
            val songIds = playlistDao.getSongIdsForPlaylist(p.id)
            val idsArr = JSONArray()
            songIds.forEach { idsArr.put(it) }
            playlistsArr.put(
                JSONObject().apply {
                    put("name", p.name)
                    put("eventDate", p.eventDate)
                    put("notes", p.notes)
                    put("songBackupIds", idsArr)
                }
            )
        }
        root.put("playlists", playlistsArr)
        return root
    }

    private suspend fun importFromJson(
        root: JSONObject,
        restoredMedia: Set<String>,
        audioCount: Int,
        pdfCount: Int
    ): BackupResult {
        val songsArr = root.optJSONArray("songs") ?: JSONArray()
        val idMap = mutableMapOf<Long, Long>()
        var imported = 0
        var updated = 0

        for (i in 0 until songsArr.length()) {
            val obj = songsArr.getJSONObject(i)
            val title = obj.optString("title").trim()
            if (title.isEmpty()) continue

            val backupId = obj.optLong("backupId", -1L)
            val number = if (obj.has("number") && !obj.isNull("number")) obj.optInt("number") else null
            val audioPath = obj.optString("audioPath").takeIf { it.isNotBlank() && it in restoredMedia }
            val pdfPath = obj.optString("pdfPath").takeIf { it.isNotBlank() && it in restoredMedia }

            val existing = songDao.findByTitle(title)
            if (existing != null) {
                val merged = existing.copy(
                    number = number ?: existing.number,
                    author = obj.optString("author", existing.author),
                    category = obj.optString("category", existing.category),
                    originalKey = obj.optString("originalKey", existing.originalKey),
                    tempoBpm = obj.optString("tempoBpm", existing.tempoBpm),
                    lyrics = obj.optString("lyrics", existing.lyrics),
                    notes = obj.optString("notes", existing.notes),
                    isFavorite = obj.optBoolean("isFavorite", existing.isFavorite),
                    audioPath = audioPath ?: existing.audioPath,
                    audioDisplayName = if (audioPath != null) obj.optString("audioDisplayName") else existing.audioDisplayName,
                    audioDurationMs = if (audioPath != null) obj.optLong("audioDurationMs", existing.audioDurationMs) else existing.audioDurationMs,
                    pdfPath = pdfPath ?: existing.pdfPath,
                    pdfDisplayName = if (pdfPath != null) obj.optString("pdfDisplayName") else existing.pdfDisplayName,
                    updatedAt = System.currentTimeMillis()
                )
                songDao.updateSong(merged)
                if (backupId > 0) idMap[backupId] = existing.id
                updated++
            } else {
                val newSong = SongEntity(
                    number = number,
                    title = title,
                    author = obj.optString("author", ""),
                    category = obj.optString("category", "ALABANZA"),
                    originalKey = obj.optString("originalKey", ""),
                    tempoBpm = obj.optString("tempoBpm", ""),
                    lyrics = obj.optString("lyrics", ""),
                    notes = obj.optString("notes", ""),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    audioPath = audioPath,
                    audioDisplayName = if (audioPath != null) obj.optString("audioDisplayName") else null,
                    audioDurationMs = if (audioPath != null) obj.optLong("audioDurationMs", 0L) else 0L,
                    pdfPath = pdfPath,
                    pdfDisplayName = if (pdfPath != null) obj.optString("pdfDisplayName") else null
                )
                val newId = songDao.insertSong(newSong)
                if (backupId > 0) idMap[backupId] = newId
                imported++
            }
        }

        val playlistsArr = root.optJSONArray("playlists") ?: JSONArray()
        var playlistsImported = 0
        for (i in 0 until playlistsArr.length()) {
            val obj = playlistsArr.getJSONObject(i)
            val name = obj.optString("name").trim()
            if (name.isEmpty()) continue
            if (playlistDao.findByName(name) != null) continue

            val playlistId = playlistDao.insertPlaylist(
                PlaylistEntity(
                    name = name,
                    eventDate = obj.optString("eventDate", ""),
                    notes = obj.optString("notes", "")
                )
            )
            val songIdsArr = obj.optJSONArray("songBackupIds") ?: JSONArray()
            var pos = 0
            for (j in 0 until songIdsArr.length()) {
                val oldId = songIdsArr.optLong(j, -1L)
                val mappedId = idMap[oldId] ?: continue
                playlistDao.insertCrossRef(
                    PlaylistSongCrossRef(playlistId = playlistId, songId = mappedId, position = pos++)
                )
            }
            playlistsImported++
        }

        return BackupResult(
            songsImported = imported,
            songsUpdated = updated,
            playlistsImported = playlistsImported,
            audioFilesRestored = audioCount,
            pdfFilesRestored = pdfCount
        )
    }
}
