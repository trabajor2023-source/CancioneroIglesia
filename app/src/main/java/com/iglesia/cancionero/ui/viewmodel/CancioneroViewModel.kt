package com.iglesia.cancionero.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.iglesia.cancionero.CancioneroApp
import com.iglesia.cancionero.data.db.PlaylistEntity
import com.iglesia.cancionero.data.db.PlaylistSongItem
import com.iglesia.cancionero.data.db.PlaylistWithCount
import com.iglesia.cancionero.data.db.SongEntity
import com.iglesia.cancionero.data.media.AudioPlaybackState
import com.iglesia.cancionero.data.media.LocalAudioPlayer
import com.iglesia.cancionero.data.preferences.AppPreferences
import com.iglesia.cancionero.data.preferences.UserSettings
import com.iglesia.cancionero.data.repository.SongRepository
import com.iglesia.cancionero.data.storage.ImportedFileInfo
import com.iglesia.cancionero.domain.BackupResult
import com.iglesia.cancionero.domain.ChordNotation
import com.iglesia.cancionero.domain.SortOrder
import com.iglesia.cancionero.domain.StorageStats
import com.iglesia.cancionero.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class CancioneroViewModel(
    private val repository: SongRepository,
    private val preferences: AppPreferences,
    private val audioPlayer: LocalAudioPlayer
) : ViewModel() {

    val settings: StateFlow<UserSettings> = preferences.settings
    val audioState: StateFlow<AudioPlaybackState> = audioPlayer.state

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // null = Todas, "FAVORITES" = Favoritas, otherwise SongCategory.name
    private val _selectedFilter = MutableStateFlow<String?>(null)
    val selectedFilter: StateFlow<String?> = _selectedFilter.asStateFlow()

    val allSongs: StateFlow<List<SongEntity>> = repository.observeAllSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredSongs: StateFlow<List<SongEntity>> = combine(
        allSongs,
        _searchQuery,
        _selectedFilter,
        settings
    ) { songs, query, filter, prefs ->
        val q = query.trim().lowercase()
        val filtered = songs.filter { song ->
            val matchesFilter = when (filter) {
                null -> true
                FILTER_FAVORITES -> song.isFavorite
                FILTER_WITH_AUDIO -> !song.audioPath.isNullOrBlank()
                FILTER_WITH_PDF -> !song.pdfPath.isNullOrBlank()
                else -> song.category.equals(filter, ignoreCase = true)
            }
            val matchesQuery = q.isEmpty() ||
                song.title.lowercase().contains(q) ||
                song.author.lowercase().contains(q) ||
                song.lyrics.lowercase().contains(q) ||
                song.notes.lowercase().contains(q) ||
                (song.number?.toString() == q) ||
                (song.number?.toString()?.contains(q) == true)
            matchesFilter && matchesQuery
        }

        when (prefs.sortOrder) {
            SortOrder.NUMBER -> filtered.sortedWith(
                compareBy<SongEntity>({ it.number == null }, { it.number ?: Int.MAX_VALUE }, { it.title.lowercase() })
            )
            SortOrder.TITLE -> filtered.sortedBy { it.title.lowercase() }
            SortOrder.RECENT -> filtered.sortedByDescending { it.updatedAt }
            SortOrder.FAVORITES -> filtered.sortedWith(
                compareByDescending<SongEntity> { it.isFavorite }.thenBy { it.title.lowercase() }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistWithCount>> = repository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun clearMessage() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateFilter(filter: String?) {
        _selectedFilter.value = filter
    }

    fun observeSong(id: Long): Flow<SongEntity?> = repository.observeSongById(id)
    suspend fun getSongById(id: Long): SongEntity? = repository.getSongById(id)
    suspend fun getNextSongNumber(): Int = repository.getNextSongNumber()

    fun toggleFavorite(song: SongEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(song)
        }
    }

    fun saveSong(song: SongEntity, onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repository.saveSong(song)
            refreshStats()
            _snackbarMessage.value = if (song.id == 0L) "Canción guardada" else "Cambios guardados"
            onSaved(id)
        }
    }

    fun deleteSong(song: SongEntity, onDeleted: () -> Unit) {
        viewModelScope.launch {
            val audioFile = resolveFile(song.audioPath)
            if (audioFile != null && audioState.value.loadedPath == audioFile.absolutePath) {
                audioPlayer.stopAndRelease()
            }
            repository.deleteSong(song)
            refreshStats()
            _snackbarMessage.value = "Canción eliminada"
            onDeleted()
        }
    }

    // File imports
    suspend fun importAudioFile(uri: Uri): Result<ImportedFileInfo> = runCatching {
        repository.importAudio(uri)
    }

    suspend fun importPdfFile(uri: Uri): Result<ImportedFileInfo> = runCatching {
        repository.importPdf(uri)
    }

    suspend fun importLyricsTextFile(uri: Uri): Result<Pair<String, String>> = runCatching {
        repository.readTextFile(uri)
    }

    fun discardTempFile(relativePath: String?) {
        repository.deleteOrphanTempFile(relativePath)
    }

    fun resolveFile(relativePath: String?): File? = repository.resolveFile(relativePath)

    // Audio playback
    fun playOrToggleSongAudio(song: SongEntity) {
        val file = resolveFile(song.audioPath)
        if (file == null) {
            _snackbarMessage.value = "No se encontró el archivo de audio en el equipo."
            return
        }
        audioPlayer.loadAndToggle(file, song.audioDisplayName ?: song.title)
    }

    fun loadSongAudioIfNeeded(song: SongEntity) {
        val file = resolveFile(song.audioPath) ?: return
        if (audioState.value.loadedPath != file.absolutePath) {
            audioPlayer.load(file, song.audioDisplayName ?: song.title, autoPlay = false)
        }
    }

    fun seekAudio(positionMs: Long) = audioPlayer.seekTo(positionMs)
    fun toggleAudioLoop() = audioPlayer.toggleLoop()
    fun cycleAudioSpeed() = audioPlayer.cycleSpeed()
    fun stopAudio() = audioPlayer.stopAndRelease()

    // Playlists
    fun observePlaylist(id: Long): Flow<PlaylistEntity?> = repository.observePlaylist(id)
    fun observeSongsForPlaylist(id: Long): Flow<List<PlaylistSongItem>> = repository.observeSongsForPlaylist(id)

    fun createPlaylist(name: String, date: String, notes: String, onCreated: (Long) -> Unit = {}) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(name, date, notes)
            refreshStats()
            _snackbarMessage.value = "Repertorio \"$name\" creado"
            onCreated(id)
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist)
            refreshStats()
            _snackbarMessage.value = "Repertorio eliminado"
            onDeleted()
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, songId)
            _snackbarMessage.value = "Agregada al repertorio"
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun moveSongInPlaylist(playlistId: Long, currentItems: List<PlaylistSongItem>, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in currentItems.indices || toIndex !in currentItems.indices) return
        val mutable = currentItems.map { it.song.id }.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        viewModelScope.launch {
            repository.moveSongInPlaylist(playlistId, mutable)
        }
    }

    // Settings
    fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    fun setChordNotation(notation: ChordNotation) = preferences.setChordNotation(notation)
    fun setDefaultFontSizeSp(size: Float) = preferences.setDefaultFontSizeSp(size)
    fun setShowChordsByDefault(show: Boolean) = preferences.setShowChordsByDefault(show)
    fun setKeepScreenOn(keepOn: Boolean) = preferences.setKeepScreenOn(keepOn)
    fun setSortOrder(order: SortOrder) = preferences.setSortOrder(order)

    // Backup & stats
    fun refreshStats() {
        viewModelScope.launch {
            _storageStats.value = repository.getStorageStats()
        }
    }

    suspend fun exportFullBackupZip(uri: Uri): Result<Int> = runCatching {
        repository.exportFullZip(uri)
    }

    suspend fun exportJsonBackup(uri: Uri): Result<Int> = runCatching {
        repository.exportJson(uri)
    }

    suspend fun importBackup(uri: Uri): Result<BackupResult> = runCatching {
        val result = repository.importBackup(uri)
        refreshStats()
        result
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.stopAndRelease()
    }

    companion object {
        const val FILTER_FAVORITES = "FAVORITES"
        const val FILTER_WITH_AUDIO = "WITH_AUDIO"
        const val FILTER_WITH_PDF = "WITH_PDF"

        fun factory(app: CancioneroApp): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CancioneroViewModel(
                        repository = app.repository,
                        preferences = app.preferences,
                        audioPlayer = app.audioPlayer
                    ) as T
                }
            }
    }
}
