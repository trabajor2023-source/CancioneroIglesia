package com.iglesia.cancionero.data.media

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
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
import java.io.File

data class AudioPlaybackState(
    val loadedPath: String? = null,
    val displayName: String? = null,
    val isPlaying: Boolean = false,
    val isLooping: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null
)

/**
 * Lightweight offline audio player wrapping Android's MediaPlayer for local MP3/M4A/WAV/OGG files.
 */
class LocalAudioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    fun loadAndToggle(file: File, displayName: String) {
        if (_state.value.loadedPath == file.absolutePath && mediaPlayer != null) {
            togglePlayPause()
            return
        }
        load(file, displayName, autoPlay = true)
    }

    fun load(file: File, displayName: String, autoPlay: Boolean = false) {
        if (!file.exists()) {
            _state.value = AudioPlaybackState(error = "El archivo de audio no se encuentra en el equipo.")
            return
        }

        if (_state.value.loadedPath == file.absolutePath && mediaPlayer != null) {
            if (autoPlay && _state.value.isPlaying.not()) {
                startInternal()
            }
            return
        }

        releasePlayerOnly()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(file.absolutePath)
                isLooping = _state.value.isLooping
                prepare()
                setOnCompletionListener {
                    if (!isLooping) {
                        _state.value = _state.value.copy(isPlaying = false, positionMs = 0L)
                        seekTo(0)
                        stopProgressTicker()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        error = "No se pudo reproducir este formato de audio."
                    )
                    stopProgressTicker()
                    true
                }
            }
            mediaPlayer = mp
            val speed = _state.value.playbackSpeed
            if (speed != 1.0f) applySpeed(mp, speed)

            _state.value = _state.value.copy(
                loadedPath = file.absolutePath,
                displayName = displayName,
                durationMs = mp.duration.toLong().coerceAtLeast(0L),
                positionMs = 0L,
                isPlaying = false,
                error = null
            )
            if (autoPlay) startInternal()
        } catch (e: Exception) {
            _state.value = AudioPlaybackState(
                error = "Error al cargar audio: ${e.localizedMessage ?: "formato no compatible"}"
            )
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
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
            _state.value = _state.value.copy(isPlaying = false, error = "No se pudo iniciar la reproducción.")
        }
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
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
        val currentIdx = speeds.indexOfFirst { kotlin.math.abs(it - _state.value.playbackSpeed) < 0.05f }
        val nextSpeed = speeds[(currentIdx + 1) % speeds.size]
        mediaPlayer?.let { applySpeed(it, nextSpeed) }
        _state.value = _state.value.copy(playbackSpeed = nextSpeed)
    }

    private fun applySpeed(mp: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val wasPlaying = mp.isPlaying
                val params = PlaybackParams().setSpeed(speed)
                mp.playbackParams = params
                if (!wasPlaying) mp.pause()
            }
        }
    }

    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                if (mp.isPlaying) {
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
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }
}
