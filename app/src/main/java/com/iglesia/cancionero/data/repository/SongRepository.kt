package com.iglesia.cancionero.data.repository

import android.net.Uri
import com.iglesia.cancionero.data.db.CancioneroDatabase
import com.iglesia.cancionero.data.db.PlaylistEntity
import com.iglesia.cancionero.data.db.PlaylistSongCrossRef
import com.iglesia.cancionero.data.db.PlaylistSongItem
import com.iglesia.cancionero.data.db.PlaylistWithCount
import com.iglesia.cancionero.data.db.SongEntity
import com.iglesia.cancionero.data.storage.BackupManager
import com.iglesia.cancionero.data.storage.FileStorageManager
import com.iglesia.cancionero.data.storage.ImportedFileInfo
import com.iglesia.cancionero.domain.BackupResult
import com.iglesia.cancionero.domain.StorageStats
import kotlinx.coroutines.flow.Flow
import java.io.File

class SongRepository(
    database: CancioneroDatabase,
    private val fileStorage: FileStorageManager,
    private val backupManager: BackupManager
) {
    private val songDao = database.songDao()
    private val playlistDao = database.playlistDao()

    fun observeAllSongs(): Flow<List<SongEntity>> = songDao.observeAllSongs()
    fun observeSongById(id: Long): Flow<SongEntity?> = songDao.observeSongById(id)
    suspend fun getSongById(id: Long): SongEntity? = songDao.getSongById(id)
    suspend fun getNextSongNumber(): Int = (songDao.getMaxSongNumber() ?: 0) + 1

    suspend fun saveSong(song: SongEntity): Long {
        val now = System.currentTimeMillis()
        return if (song.id == 0L) {
            songDao.insertSong(song.copy(createdAt = now, updatedAt = now))
        } else {
            val previous = songDao.getSongById(song.id)
            if (previous != null) {
                if (previous.audioPath != null && previous.audioPath != song.audioPath) {
                    fileStorage.deleteRelativeFile(previous.audioPath)
                }
                if (previous.pdfPath != null && previous.pdfPath != song.pdfPath) {
                    fileStorage.deleteRelativeFile(previous.pdfPath)
                }
            }
            songDao.updateSong(song.copy(updatedAt = now))
            song.id
        }
    }

    suspend fun deleteSong(song: SongEntity) {
        fileStorage.deleteRelativeFile(song.audioPath)
        fileStorage.deleteRelativeFile(song.pdfPath)
        songDao.deleteSong(song)
    }

    suspend fun toggleFavorite(song: SongEntity) {
        songDao.setFavorite(song.id, !song.isFavorite)
    }

    // Files
    suspend fun importAudio(uri: Uri): ImportedFileInfo = fileStorage.importAudio(uri)
    suspend fun importPdf(uri: Uri): ImportedFileInfo = fileStorage.importPdf(uri)
    suspend fun readTextFile(uri: Uri): Pair<String, String> = fileStorage.readTextFile(uri)
    fun resolveFile(relativePath: String?): File? = fileStorage.resolveFile(relativePath)
    fun deleteOrphanTempFile(relativePath: String?) = fileStorage.deleteRelativeFile(relativePath)

    // Playlists
    fun observePlaylists(): Flow<List<PlaylistWithCount>> = playlistDao.observePlaylistsWithCount()
    fun observePlaylist(id: Long): Flow<PlaylistEntity?> = playlistDao.observePlaylist(id)
    fun observeSongsForPlaylist(playlistId: Long): Flow<List<PlaylistSongItem>> =
        playlistDao.observeSongsForPlaylist(playlistId)

    suspend fun createPlaylist(name: String, eventDate: String, notes: String): Long =
        playlistDao.insertPlaylist(
            PlaylistEntity(name = name.trim(), eventDate = eventDate.trim(), notes = notes.trim())
        )

    suspend fun updatePlaylist(playlist: PlaylistEntity) = playlistDao.updatePlaylist(playlist)
    suspend fun deletePlaylist(playlist: PlaylistEntity) = playlistDao.deletePlaylist(playlist)

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        val nextPos = playlistDao.getMaxPosition(playlistId) + 1
        playlistDao.insertCrossRef(PlaylistSongCrossRef(playlistId = playlistId, songId = songId, position = nextPos))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
        val remaining = playlistDao.getSongIdsForPlaylist(playlistId)
        playlistDao.replacePlaylistOrder(playlistId, remaining)
    }

    suspend fun moveSongInPlaylist(playlistId: Long, orderedSongIds: List<Long>) {
        playlistDao.replacePlaylistOrder(playlistId, orderedSongIds)
    }

    // Backup & stats
    suspend fun exportJson(destUri: Uri): Int = backupManager.exportJson(destUri)
    suspend fun exportFullZip(destUri: Uri): Int = backupManager.exportFullZip(destUri)
    suspend fun importBackup(srcUri: Uri): BackupResult = backupManager.importBackup(srcUri)

    suspend fun getStorageStats(): StorageStats {
        val songs = songDao.getAllSongsOnce()
        val playlists = playlistDao.getAllPlaylistsOnce()
        return StorageStats(
            totalSongs = songs.size,
            songsWithAudio = songs.count { !it.audioPath.isNullOrBlank() },
            songsWithPdf = songs.count { !it.pdfPath.isNullOrBlank() },
            totalPlaylists = playlists.size,
            audioBytes = fileStorage.directorySizeBytes(fileStorage.audioDir),
            pdfBytes = fileStorage.directorySizeBytes(fileStorage.pdfDir)
        )
    }
}
