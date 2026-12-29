package com.iglesia.cancionero.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iglesia.cancionero.domain.ChordEngine
import com.iglesia.cancionero.domain.ChordNotation
import com.iglesia.cancionero.domain.LyricLine
import com.iglesia.cancionero.ui.theme.LocalSanctuaryColors

/**
 * Renders ChordPro or plain lyrics with color-coded chords positioned cleanly
 * above their corresponding syllables, wrapping gracefully on any screen width.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChordLyricsView(
    rawLyrics: String,
    originalKey: String,
    semitones: Int,
    notation: ChordNotation,
    showChords: Boolean,
    fontSizeSp: Float,
    modifier: Modifier = Modifier
) {
    val lines = remember(rawLyrics, originalKey, semitones, notation, showChords) {
        ChordEngine.parseLyrics(
            rawLyrics = rawLyrics,
            originalKey = originalKey,
            semitones = semitones,
            notation = notation,
            showChords = showChords
        )
    }

    val extraColors = LocalSanctuaryColors.current
    val chordFontSize = (fontSizeSp - 2f).coerceAtLeast(11f).sp
    val lyricLineHeight = (fontSizeSp * 1.42f).sp

    if (lines.isEmpty()) {
        Text(
            text = "Esta canción aún no tiene letra escrita. Puedes editarla o abrir la partitura PDF si está adjunta.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 16.dp)
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        lines.forEach { line ->
            when (line) {
                is LyricLine.Blank -> {
                    Spacer(modifier = Modifier.height(14.dp))
                }

                is LyricLine.SectionHeader -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = line.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = extraColors.section,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(extraColors.section.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                is LyricLine.LyricWithChords -> {
                    val hasAnyChord = showChords && line.segments.any { !it.chord.isNullOrBlank() }
                    if (!hasAnyChord) {
                        Text(
                            text = line.segments.joinToString("") { it.text },
                            fontSize = fontSizeSp.sp,
                            lineHeight = lyricLineHeight,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    } else {
                        // Break segments into word-aware chunks inside FlowRow so lines wrap cleanly
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.Start,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            line.segments.forEach { seg ->
                                Column(
                                    horizontalAlignment = Alignment.Start,
                                    modifier = Modifier.padding(end = if (seg.text.isEmpty()) 8.dp else 0.dp)
                                ) {
                                    Text(
                                        text = seg.chord?.takeIf { it.isNotBlank() } ?: " ",
                                        fontSize = chordFontSize,
                                        lineHeight = (chordFontSize.value + 2f).sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.SansSerif,
                                        color = extraColors.chord,
                                        modifier = if (!seg.chord.isNullOrBlank()) {
                                            Modifier.padding(end = 4.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    if (seg.text.isNotEmpty()) {
                                        Text(
                                            text = seg.text,
                                            fontSize = fontSizeSp.sp,
                                            lineHeight = (fontSizeSp * 1.25f).sp,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
