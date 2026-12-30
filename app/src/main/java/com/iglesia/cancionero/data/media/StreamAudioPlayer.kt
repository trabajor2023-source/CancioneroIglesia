package com.iglesia.cancionero.data.media

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlaybackState(
    val loadedUrl: String? = null,
    val displayName: String? = null,
    val isPreparing: Boolean = false,
    val isPlaying: Boolean = false,
    val isLooping: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null
)

/**
 * Streams audio tracks (pistas) directly from Firebase Storage HTTPS URLs using Android MediaPlayer.
 */
class StreamAudioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    fun loadAndToggle(url: String, displayName: String, durationHintMs: Long = 0L) {
        if (_state.value.loadedUrl == url && mediaPlayer != null && !_state.value.isPreparing) {
            togglePlayPause()
            return
        }
        if (_state.value.loadedUrl == url && _state.value.isPreparing) {
            return
        }
        loadUrl(url, displayName, durationHintMs, autoPlay = true)
    }

    fun prepareMetadata(url: String, displayName: String, durationHintMs: Long = 0L) {
        if (_state.value.loadedUrl == url && (mediaPlayer != null || _state.value.isPreparing)) return
        loadUrl(url, displayName, durationHintMs, autoPlay = false)
    }

    private fun loadUrl(url: String, displayName: String, durationHintMs: Long, autoPlay: Boolean) {
        releasePlayerOnly()
        _state.value = _state.value.copy(
            loadedUrl = url,
            displayName = displayName,
            isPreparing = true,
            isPlaying = false,
            positionMs = 0L,
            durationMs = durationHintMs,
            error = null
        )

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(url)
                isLooping = _state.value.isLooping
                setOnPreparedListener { player ->
                    val speed = _state.value.playbackSpeed
                    if (speed != 1.0f) applySpeed(player, speed)
                    _state.value = _state.value.copy(
                        isPreparing = false,
                        durationMs = player.duration.toLong().coerceAtLeast(durationHintMs),
                        error = null
                    )
                    if (autoPlay) startInternal()
                }
                setOnCompletionListener {
                    if (!isLooping) {
                        _state.value = _state.value.copy(isPlaying = false, positionMs = 0L)
                        runCatching { seekTo(0) }
                        stopProgressTicker()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    _state.value = _state.value.copy(
                        isPreparing = false,
                        isPlaying = false,
                        error = "No se pudo cargar la pista. Revisa tu conexión a internet."
                    )
                    stopProgressTicker()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                isPreparing = false,
                isPlaying = false,
                error = "Error al reproducir pista: ${e.localizedMessage ?: "sin conexión"}"
            )
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (_state.value.isPreparing) return
        if (mp.isPlaying) {
            mp.pause()
            _state.value = _state.value.copy(isPlaying = false, positionMs = mp.currentPosition.toLong())
            stopProgressTicker()
        } else {
            startInternal()
        }
    }

    private fun startInternal() {
        val mp = mediaPlayer ?: return
        try {
            mp.start()
            _state.value = _state.value.copy(isPlaying = true, error = null)
            startProgressTicker()
        } catch (_: Exception) {
            _state.value = _state.value.copy(isPlaying = false, error = "No se pudo iniciar la pista.")
        }
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        if (_state.value.isPreparing) return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs)
        runCatching { mp.seekTo(clamped.toInt()) }
        _state.value = _state.value.copy(positionMs = clamped)
    }

    fun toggleLoop() {
        val next = !_state.value.isLooping
        mediaPlayer?.isLooping = next
        _state.value = _state.value.copy(isLooping = next)
    }

    fun cycleSpeed() {
        val speeds = listOf(0.75f, 1.0f, 1.25f)
        val idx = speeds.indexOfFirst { kotlin.math.abs(it - _state.value.playbackSpeed) < 0.05f }
        val next = speeds[(idx + 1) % speeds.size]
        if (!_state.value.isPreparing) {
            mediaPlayer?.let { applySpeed(it, next) }
        }
        _state.value = _state.value.copy(playbackSpeed = next)
    }

    private fun applySpeed(mp: MediaPlayer, speed: Float) {
        runCatching {
            val wasPlaying = mp.isPlaying
            mp.playbackParams = PlaybackParams().setSpeed(speed)
            if (!wasPlaying) mp.pause()
        }
    }

    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                if (!_state.value.isPreparing && mp.isPlaying) {
                    _state.value = _state.value.copy(positionMs = mp.currentPosition.toLong())
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    fun stopAndRelease() {
        releasePlayerOnly()
        _state.value = AudioPlaybackState()
    }

    private fun releasePlayerOnly() {
        stopProgressTicker()
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }
}
