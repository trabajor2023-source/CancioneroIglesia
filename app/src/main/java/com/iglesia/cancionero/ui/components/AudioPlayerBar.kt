package com.iglesia.cancionero.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iglesia.cancionero.data.media.AudioPlaybackState
import com.iglesia.cancionero.domain.formatDuration
import com.iglesia.cancionero.ui.theme.LocalSanctuaryColors

@Composable
fun AudioPlayerBar(
    displayName: String,
    durationHintMs: Long,
    playbackState: AudioPlaybackState,
    isThisTrackLoaded: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleLoop: () -> Unit,
    onCycleSpeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extraColors = LocalSanctuaryColors.current
    val effectiveDuration = if (isThisTrackLoaded && playbackState.durationMs > 0L) {
        playbackState.durationMs
    } else {
        durationHintMs
    }
    val effectivePos = if (isThisTrackLoaded) playbackState.positionMs else 0L
    val isPlaying = isThisTrackLoaded && playbackState.isPlaying
    val isPreparing = isThisTrackLoaded && playbackState.isPreparing

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = null,
                    tint = extraColors.audioBadge,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(extraColors.audioBadgeBg)
                        .padding(6.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            isThisTrackLoaded && playbackState.error != null -> playbackState.error
                            isPreparing -> "Cargando pista desde internet…"
                            else -> "Pista • ${formatDuration(effectivePos)} / ${formatDuration(effectiveDuration)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isThisTrackLoaded && playbackState.error != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                TextButton(
                    onClick = onCycleSpeed,
                    modifier = Modifier.padding(end = 2.dp)
                ) {
                    val speedText = when {
                        playbackState.playbackSpeed < 0.9f -> "0.75x"
                        playbackState.playbackSpeed > 1.1f -> "1.25x"
                        else -> "1x"
                    }
                    Text(
                        text = speedText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                IconButton(onClick = onToggleLoop) {
                    Icon(
                        imageVector = if (playbackState.isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repetir pista",
                        tint = if (playbackState.isLooping) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { onSeek((effectivePos - 5000L).coerceAtLeast(0L)) },
                    enabled = isThisTrackLoaded && !isPreparing
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay5,
                        contentDescription = "Retroceder 5 segundos"
                    )
                }

                Slider(
                    value = if (effectiveDuration > 0L) {
                        (effectivePos.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
                    } else 0f,
                    onValueChange = { fraction ->
                        if (isThisTrackLoaded && !isPreparing && effectiveDuration > 0L) {
                            onSeek((fraction * effectiveDuration).toLong())
                        }
                    },
                    enabled = isThisTrackLoaded && !isPreparing && effectiveDuration > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.weight(1f)
                )

                FilledIconButton(
                    onClick = onPlayPause,
                    enabled = !isPreparing,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.size(44.dp)
                ) {
                    if (isPreparing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pausar" else "Reproducir pista"
                        )
                    }
                }
            }
        }
    }
}
