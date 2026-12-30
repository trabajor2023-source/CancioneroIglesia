package com.iglesia.cancionero.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.iglesia.cancionero.CancioneroApp
import com.iglesia.cancionero.data.media.AudioPlaybackState
import com.iglesia.cancionero.data.media.StreamAudioPlayer
import com.iglesia.cancionero.data.preferences.AppPreferences
import com.iglesia.cancionero.data.preferences.UserSettings
import com.iglesia.cancionero.data.remote.FirebaseRepository
import com.iglesia.cancionero.data.remote.RemotePlaylist
import com.iglesia.cancionero.data.remote.RemoteSong
import com.iglesia.cancionero.data.remote.UserProfile
import com.iglesia.cancionero.domain.ChordNotation
import com.iglesia.cancionero.domain.SortOrder
import com.iglesia.cancionero.domain.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class CancioneroViewModel(
    private val repository: FirebaseRepository,
    private val preferences: AppPreferences,
    private val audioPlayer: StreamAudioPlayer
) : ViewModel() {

    val isFirebaseConfigured: Boolean
        get() = repository.isFirebaseConfigured

    val settings: StateFlow<UserSettings> = preferences.settings
    val audioState: StateFlow<AudioPlaybackState> = audioPlayer.state

    val authUid: StateFlow<String?> = repository.observeAuthUid()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.currentUserId)

    val userProfile: StateFlow<UserProfile?> = authUid
        .flatMapLatest { uid ->
            if (uid == null) flowOf(null) else repository.observeUserProfile(uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allSongs: StateFlow<List<RemoteSong>> = authUid
        .flatMapLatest { uid ->
            if (uid == null) flowOf(emptyList()) else repository.observeSongs()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<RemotePlaylist>> = authUid
        .flatMapLatest { uid ->
            if (uid == null) flowOf(emptyList()) else repository.observePlaylists()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredSongs: StateFlow<List<RemoteSong>> = combine(
        allSongs,
        _searchQuery,
        settings
    ) { songs, query, prefs ->
        val q = query.trim().lowercase()
        val matched = if (q.isEmpty()) {
            songs
        } else {
            songs.filter { song ->
                song.title.lowercase().contains(q) ||
                    song.author.lowercase().contains(q) ||
                    song.lyrics.lowercase().contains(q) ||
                    song.notes.lowercase().contains(q) ||
                    (song.number?.toString()?.contains(q) == true)
            }
        }
        when (prefs.sortOrder) {
            SortOrder.NUMBER -> matched.sortedWith(
                compareBy<RemoteSong>({ it.number == null }, { it.number ?: Int.MAX_VALUE }, { it.title.lowercase() })
            )
            SortOrder.TITLE -> matched.sortedBy { it.title.lowercase() }
            SortOrder.RECENT -> matched.sortedByDescending { it.updatedAt }
            SortOrder.FAVORITES -> matched.sortedBy { it.title.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun clearMessage() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // ---- Auth ----

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _authError.value = "Ingresa tu correo y contraseña."
            return
        }
        viewModelScope.launch {
            _authBusy.value = true
            _authError.value = null
            runCatching { repository.signIn(email, password) }
                .onFailure {
                    _authError.value = friendlyAuthError(it.localizedMessage)
                }
            _authBusy.value = false
        }
    }

    fun register(name: String, email: String, password: String) {
        if (name.isBlank() || email.isBlank() || password.length < 6) {
            _authError.value = "Completa tu nombre, correo y una contraseña de al menos 6 caracteres."
            return
        }
        viewModelScope.launch {
            _authBusy.value = true
            _authError.value = null
            runCatching { repository.register(name, email, password) }
                .onSuccess {
                    _snackbarMessage.value = "Cuenta creada como Usuario"
                }
                .onFailure {
                    _authError.value = friendlyAuthError(it.localizedMessage)
                }
            _authBusy.value = false
        }
    }

    fun signOut() {
        audioPlayer.stopAndRelease()
        repository.signOut()
    }

    private fun friendlyAuthError(raw: String?): String {
        val lower = raw.orEmpty().lowercase()
        return when {
            lower.contains("badly formatted") -> "El correo electrónico no es válido."
            lower.contains("invalid") || lower.contains("wrong password") || lower.contains("credential") ->
                "Correo o contraseña incorrectos."
            lower.contains("already in use") -> "Ese correo ya está registrado."
            lower.contains("network") -> "Sin conexión a internet. Verifica tu red."
            lower.contains("no está configurado") -> raw.orEmpty()
            else -> raw?.takeIf { it.isNotBlank() } ?: "No se pudo autenticar. Intenta nuevamente."
        }
    }

    // ---- Songs ----

    fun getNextSongNumber(): Int = (allSongs.value.mapNotNull { it.number }.maxOrNull() ?: 0) + 1

    suspend fun getSongById(id: String): RemoteSong? =
        allSongs.value.firstOrNull { it.id == id } ?: runCatching { repository.getSongById(id) }.getOrNull()

    suspend fun readLyricsTextFile(uri: Uri): Result<Pair<String, String>> = runCatching {
        repository.readTextFile(uri)
    }

    fun queryDisplayName(uri: Uri): String? = repository.queryDisplayName(uri)

    fun saveSong(
        song: RemoteSong,
        newAudioUri: Uri? = null,
        newAudioName: String? = null,
        removeAudio: Boolean = false,
        newPdfUri: Uri? = null,
        newPdfName: String? = null,
        removePdf: Boolean = false,
        onStatus: (String) -> Unit = {},
        onSaved: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val profile = userProfile.value
        if (profile == null || !profile.isAdmin) {
            onError("Solo el administrador puede subir o editar canciones.")
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.saveSong(
                    song = song,
                    authorProfile = profile,
                    newAudioUri = newAudioUri,
                    newAudioName = newAudioName,
                    removeAudio = removeAudio,
                    newPdfUri = newPdfUri,
                    newPdfName = newPdfName,
                    removePdf = removePdf,
                    onStatus = onStatus
                )
            }.onSuccess { id ->
                _snackbarMessage.value = if (song.id.isBlank()) "Canción publicada para todos" else "Cambios guardados"
                onSaved(id)
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Error al guardar la canción. Revisa tu conexión.")
            }
        }
    }

    fun deleteSong(song: RemoteSong, onDeleted: () -> Unit) {
        if (userProfile.value?.isAdmin != true) {
            _snackbarMessage.value = "Solo el administrador puede eliminar canciones."
            return
        }
        viewModelScope.launch {
            if (!song.audioUrl.isNullOrBlank() && audioState.value.loadedUrl == song.audioUrl) {
                audioPlayer.stopAndRelease()
            }
            runCatching { repository.deleteSong(song) }
                .onSuccess {
                    _snackbarMessage.value = "Canción eliminada"
                    onDeleted()
                }
                .onFailure {
                    _snackbarMessage.value = "No se pudo eliminar: ${it.localizedMessage ?: "error de red"}"
                }
        }
    }

    // ---- Streaming audio & PDF ----

    fun playOrToggleTrack(song: RemoteSong) {
        val url = song.audioUrl
        if (url.isNullOrBlank()) {
            _snackbarMessage.value = "Esta canción no tiene pista adjunta."
            return
        }
        audioPlayer.loadAndToggle(url, song.audioDisplayName ?: song.title, song.audioDurationMs)
    }

    fun prepareTrackMetadata(song: RemoteSong) {
        val url = song.audioUrl ?: return
        audioPlayer.prepareMetadata(url, song.audioDisplayName ?: song.title, song.audioDurationMs)
    }

    fun seekAudio(positionMs: Long) = audioPlayer.seekTo(positionMs)
    fun toggleAudioLoop() = audioPlayer.toggleLoop()
    fun cycleAudioSpeed() = audioPlayer.cycleSpeed()

    suspend fun fetchRemotePdf(url: String, songId: String): Result<File> = runCatching {
        repository.fetchRemotePdfToTemp(url, songId)
    }

    // ---- Playlists ----

    fun createPlaylist(name: String, date: String, notes: String, onCreated: (String) -> Unit = {}) {
        val profile = userProfile.value ?: return
        if (!profile.isAdmin || name.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.createPlaylist(name, date, notes, profile.uid) }
                .onSuccess { id ->
                    _snackbarMessage.value = "Repertorio «$name» creado"
                    onCreated(id)
                }
                .onFailure {
                    _snackbarMessage.value = "Error al crear repertorio."
                }
        }
    }

    fun deletePlaylist(playlist: RemotePlaylist, onDeleted: () -> Unit = {}) {
        if (userProfile.value?.isAdmin != true) return
        viewModelScope.launch {
            runCatching { repository.deletePlaylist(playlist.id) }
                .onSuccess {
                    _snackbarMessage.value = "Repertorio eliminado"
                    onDeleted()
                }
                .onFailure {
                    _snackbarMessage.value = "Error al eliminar repertorio."
                }
        }
    }

    fun addSongToPlaylist(playlist: RemotePlaylist, songId: String) {
        if (userProfile.value?.isAdmin != true) return
        if (songId in playlist.songIds) return
        viewModelScope.launch {
            runCatching { repository.updatePlaylistSongs(playlist.id, playlist.songIds + songId) }
                .onSuccess { _snackbarMessage.value = "Agregada al repertorio" }
                .onFailure { _snackbarMessage.value = "No se pudo agregar." }
        }
    }

    fun removeSongFromPlaylist(playlist: RemotePlaylist, songId: String) {
        if (userProfile.value?.isAdmin != true) return
        viewModelScope.launch {
            val updated = playlist.songIds.filterNot { it == songId }
            runCatching { repository.updatePlaylistSongs(playlist.id, updated) }
        }
    }

    fun moveSongInPlaylist(playlist: RemotePlaylist, fromIndex: Int, toIndex: Int) {
        if (userProfile.value?.isAdmin != true) return
        if (fromIndex !in playlist.songIds.indices || toIndex !in playlist.songIds.indices) return
        val mutable = playlist.songIds.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        viewModelScope.launch {
            runCatching { repository.updatePlaylistSongs(playlist.id, mutable) }
        }
    }

    // ---- Preferences ----
    fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    fun setChordNotation(notation: ChordNotation) = preferences.setChordNotation(notation)
    fun setDefaultFontSizeSp(size: Float) = preferences.setDefaultFontSizeSp(size)
    fun setShowChordsByDefault(show: Boolean) = preferences.setShowChordsByDefault(show)
    fun setKeepScreenOn(keepOn: Boolean) = preferences.setKeepScreenOn(keepOn)
    fun setSortOrder(order: SortOrder) = preferences.setSortOrder(order)

    override fun onCleared() {
        super.onCleared()
        audioPlayer.stopAndRelease()
    }

    companion object {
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
