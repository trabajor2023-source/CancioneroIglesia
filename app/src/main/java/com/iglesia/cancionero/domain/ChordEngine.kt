package com.iglesia.cancionero.domain

/**
 * Parses ChordPro lyrics (e.g. "[G]Sublime [C]gracia [G]del Señor"),
 * transposes chords by semitones (including slash chords like G/B and extensions like Dm7, F#m7b5),
 * and converts between English (C D E F G A B) and Latin (Do Re Mi Fa Sol La Si) notation.
 */
object ChordEngine {

    private val SHARP_SCALE = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val FLAT_SCALE = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")

    private val NOTE_TO_SEMITONE = mapOf(
        "C" to 0, "B#" to 0,
        "C#" to 1, "DB" to 1,
        "D" to 2,
        "D#" to 3, "EB" to 3,
        "E" to 4, "FB" to 4,
        "F" to 5, "E#" to 5,
        "F#" to 6, "GB" to 6,
        "G" to 7,
        "G#" to 8, "AB" to 8,
        "A" to 9,
        "A#" to 10, "BB" to 10,
        "B" to 11, "CB" to 11
    )

    private val LATIN_TO_ENGLISH = listOf(
        "SOL" to "G",
        "DO" to "C",
        "RE" to "D",
        "MI" to "E",
        "FA" to "F",
        "LA" to "A",
        "SI" to "B"
    )

    private val ENGLISH_TO_LATIN = mapOf(
        "C" to "Do",
        "D" to "Re",
        "E" to "Mi",
        "F" to "Fa",
        "G" to "Sol",
        "A" to "La",
        "B" to "Si"
    )

    private val FLAT_PREFERRED_KEYS = setOf("F", "Bb", "Eb", "Ab", "Db", "Gb", "Dm", "Gm", "Cm", "Fm", "Bbm", "Ebm")

    val AVAILABLE_KEYS = listOf(
        "C", "C#", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B",
        "Cm", "C#m", "Dm", "Ebm", "Em", "Fm", "F#m", "Gm", "G#m", "Am", "Bbm", "Bm"
    )

    private val CHORD_TOKEN_REGEX = Regex("^([A-Ga-g]|Do|Re|Mi|Fa|Sol|La|Si|do|re|mi|fa|sol|la|si|DO|RE|MI|FA|SOL|LA|SI)([#b]?)(.*)$")
    private val BRACKET_REGEX = Regex("\\[([^\\]]+)\\]")
    private val SECTION_HEADERS = setOf(
        "coro", "estrofa", "verso", "puente", "intro", "introducción", "introduccion",
        "final", "outro", "estribillo", "pre-coro", "precoro", "interludio", "solo",
        "aleluya", "bis", "tag", "coda", "verso 1", "verso 2", "verso 3", "verso 4",
        "estrofa 1", "estrofa 2", "estrofa 3", "estrofa 4", "estrofa 5", "estrofa 6",
        "coro 1", "coro 2"
    )

    /**
     * Normalizes a single chord token root (English or Latin) into English root + suffix,
     * transposes it by [semitones], and formats according to [notation].
     */
    fun transposeChord(
        rawChord: String,
        semitones: Int,
        notation: ChordNotation = ChordNotation.ENGLISH,
        preferFlats: Boolean = false
    ): String {
        val trimmed = rawChord.trim()
        if (trimmed.isEmpty()) return trimmed

        // Support slash chords such as G/B or Sol/Si
        if (trimmed.contains('/')) {
            val parts = trimmed.split('/', limit = 2)
            val main = transposeSinglePart(parts[0], semitones, notation, preferFlats)
            val bass = transposeSinglePart(parts[1], semitones, notation, preferFlats)
            return "$main/$bass"
        }
        return transposeSinglePart(trimmed, semitones, notation, preferFlats)
    }

    private fun transposeSinglePart(
        part: String,
        semitones: Int,
        notation: ChordNotation,
        preferFlats: Boolean
    ): String {
        val normalized = normalizeLatinRootToEnglish(part.trim())
        val match = CHORD_TOKEN_REGEX.matchEntire(normalized) ?: return part
        val rawRoot = match.groupValues[1].uppercase()
        val accidental = match.groupValues[2]
        val suffix = match.groupValues[3]

        val lookup = rawRoot + accidental.uppercase()
        val baseSemitone = NOTE_TO_SEMITONE[lookup] ?: return part
        val shifted = ((baseSemitone + semitones) % 12 + 12) % 12

        val targetScale = if (preferFlats) FLAT_SCALE else SHARP_SCALE
        val transposedRoot = targetScale[shifted]

        val displayRoot = when (notation) {
            ChordNotation.ENGLISH -> transposedRoot
            ChordNotation.LATIN -> {
                val letter = transposedRoot.take(1)
                val acc = transposedRoot.drop(1)
                (ENGLISH_TO_LATIN[letter] ?: letter) + acc
            }
        }
        return displayRoot + suffix
    }

    private fun normalizeLatinRootToEnglish(chord: String): String {
        val upper = chord.uppercase()
        for ((latin, english) in LATIN_TO_ENGLISH) {
            if (upper.startsWith(latin)) {
                return english + chord.substring(latin.length)
            }
        }
        return chord
    }

    fun shouldPreferFlats(originalKey: String, semitones: Int): Boolean {
        if (originalKey.isBlank()) return false
        val transposed = transposeChord(originalKey, semitones, ChordNotation.ENGLISH, preferFlats = false)
        val transposedFlat = transposeChord(originalKey, semitones, ChordNotation.ENGLISH, preferFlats = true)
        return transposedFlat in FLAT_PREFERRED_KEYS || transposed in FLAT_PREFERRED_KEYS
    }

    fun transposeKey(
        originalKey: String,
        semitones: Int,
        notation: ChordNotation
    ): String {
        if (originalKey.isBlank()) return ""
        val preferFlats = shouldPreferFlats(originalKey, semitones)
        return transposeChord(originalKey, semitones, notation, preferFlats)
    }

    /**
     * Checks whether a chord inside brackets is actually a section label like [Coro] or [Estrofa 1]
     * rather than a musical chord.
     */
    fun isSectionLabel(content: String): Boolean {
        val clean = content.trim().lowercase().removeSuffix(":")
        return clean in SECTION_HEADERS ||
            clean.startsWith("estrofa ") ||
            clean.startsWith("verso ") ||
            clean.startsWith("coro ") ||
            clean.startsWith("puente ")
    }

    /**
     * Checks if a raw line looks like a chord-only line (e.g. "G   D   Em   C").
     */
    fun isStandaloneChordLine(line: String): Boolean {
        val tokens = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return false
        return tokens.all { isValidChordToken(it) }
    }

    fun isValidChordToken(token: String): Boolean {
        val clean = token.trim().trim('(', ')', '|', '-', '.', ',')
        if (clean.isEmpty()) return false
        if (clean.contains('/')) {
            val parts = clean.split('/', limit = 2)
            return isValidSingleChord(parts[0]) && isValidSingleChord(parts[1])
        }
        return isValidSingleChord(clean)
    }

    private fun isValidSingleChord(part: String): Boolean {
        val normalized = normalizeLatinRootToEnglish(part)
        val regex = Regex("^[A-G][#b]?(m|maj|min|dim|aug|sus|add|M)?[0-9]*(sus[24]|add[0-9]+|b5|#5|b9|#9|#11)?$")
        return regex.matches(normalized)
    }

    /**
     * Returns suggested diatonic chords for a given key to help users quickly insert chords.
     */
    fun suggestedChordsForKey(key: String, notation: ChordNotation = ChordNotation.ENGLISH): List<String> {
        val cleanKey = normalizeLatinRootToEnglish(key.trim().ifEmpty { "G" })
        val isMinor = cleanKey.endsWith("m") && !cleanKey.endsWith("dim") && !cleanKey.endsWith("maj")
        val rootPart = if (isMinor) cleanKey.dropLast(1) else cleanKey
        val rootIndex = NOTE_TO_SEMITONE[rootPart.uppercase()] ?: 7 // Default G
        val preferFlats = cleanKey in FLAT_PREFERRED_KEYS

        val intervals = if (isMinor) {
            listOf(0 to "m", 2 to "dim", 3 to "", 5 to "m", 7 to "m", 7 to "", 8 to "", 10 to "")
        } else {
            listOf(0 to "", 2 to "m", 4 to "m", 5 to "", 7 to "", 7 to "7", 9 to "m", 11 to "dim")
        }

        return intervals.map { (offset, quality) ->
            val scale = if (preferFlats) FLAT_SCALE else SHARP_SCALE
            val root = scale[(rootIndex + offset) % 12]
            transposeChord(root + quality, 0, notation, preferFlats)
        }.distinct()
    }

    /**
     * Parses raw ChordPro or plain text into structured [LyricLine] items for display.
     * Supports:
     * - Inline ChordPro: `[G]Sublime [C]gracia`
     * - Section directives: `{coro}`, `{c: Coro}`, `[Coro]`, `CORO:`, `Estrofa 1:`
     * - Plain chord-over-lyrics lines automatically paired when no brackets are present
     */
    fun parseLyrics(
        rawLyrics: String,
        originalKey: String = "",
        semitones: Int = 0,
        notation: ChordNotation = ChordNotation.ENGLISH,
        showChords: Boolean = true
    ): List<LyricLine> {
        if (rawLyrics.isBlank()) return emptyList()

        val preferFlats = shouldPreferFlats(originalKey, semitones)
        val lines = rawLyrics.replace("\r\n", "\n").split('\n')
        val result = mutableListOf<LyricLine>()

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                result.add(LyricLine.Blank)
                i++
                continue
            }

            // ChordPro directive like {title: ...}, {c: Coro}, {chorus}, {soc}, {eoc}
            if (trimmed.startsWith('{') && trimmed.endsWith('}')) {
                val inner = trimmed.substring(1, trimmed.length - 1).trim()
                val directive = inner.lowercase()
                when {
                    directive.startsWith("c:") || directive.startsWith("comment:") -> {
                        val label = inner.substringAfter(':').trim()
                        if (label.isNotEmpty()) result.add(LyricLine.SectionHeader(label))
                    }
                    directive == "soc" || directive == "start_of_chorus" || directive == "coro" -> {
                        result.add(LyricLine.SectionHeader("CORO"))
                    }
                    directive == "eoc" || directive == "end_of_chorus" -> {
                        // visual spacing handled naturally
                    }
                    directive.startsWith("start_of_verse") || directive == "sov" -> {
                        val label = inner.substringAfter(':', "Estrofa").trim()
                        result.add(LyricLine.SectionHeader(label.ifEmpty { "Estrofa" }))
                    }
                    directive.startsWith("title:") || directive.startsWith("t:") ||
                        directive.startsWith("key:") || directive.startsWith("k:") ||
                        directive.startsWith("subtitle:") || directive.startsWith("st:") -> {
                        // metadata directive ignored in lyrics body
                    }
                    else -> {
                        if (inner.length <= 28) result.add(LyricLine.SectionHeader(inner))
                    }
                }
                i++
                continue
            }

            // Standalone bracket section header like [Coro] or [Estrofa 1]
            if (trimmed.startsWith('[') && trimmed.endsWith(']') &&
                BRACKET_REGEX.findAll(trimmed).count() == 1
            ) {
                val inside = trimmed.substring(1, trimmed.length - 1).trim()
                if (isSectionLabel(inside)) {
                    result.add(LyricLine.SectionHeader(inside.uppercase()))
                    i++
                    continue
                }
            }

            // Plain section label ending with ':' like "Coro:" or "Estrofa 1:"
            if (trimmed.endsWith(':') && trimmed.length <= 26 &&
                isSectionLabel(trimmed.removeSuffix(":"))
            ) {
                result.add(LyricLine.SectionHeader(trimmed.removeSuffix(":").uppercase()))
                i++
                continue
            }

            // Inline ChordPro line containing [Chord]
            if (BRACKET_REGEX.containsMatchIn(line)) {
                val segments = parseInlineChordLine(line, semitones, notation, preferFlats, showChords)
                result.add(LyricLine.LyricWithChords(segments))
                i++
                continue
            }

            // Standalone chord-over-lyrics line (not bracketed)
            if (isStandaloneChordLine(line)) {
                if (showChords) {
                    val transposedLine = line.replace(Regex("[^\\s|()]+")) { token ->
                        if (isValidChordToken(token.value)) {
                            transposeChord(token.value, semitones, notation, preferFlats)
                        } else {
                            token.value
                        }
                    }
                    val nextLine = lines.getOrNull(i + 1)
                    if (nextLine != null && nextLine.isNotBlank() &&
                        !isStandaloneChordLine(nextLine) && !BRACKET_REGEX.containsMatchIn(nextLine)
                    ) {
                        result.add(LyricLine.LyricWithChords(pairChordLineWithLyrics(transposedLine, nextLine)))
                        i += 2
                        continue
                    } else {
                        result.add(LyricLine.LyricWithChords(listOf(ChordSegment(transposedLine.trimEnd(), ""))))
                    }
                } else {
                    // skip chord-only line when chords are hidden
                }
                i++
                continue
            }

            // Plain lyric line
            result.add(LyricLine.LyricWithChords(listOf(ChordSegment(null, line))))
            i++
        }

        return result
    }

    private fun parseInlineChordLine(
        line: String,
        semitones: Int,
        notation: ChordNotation,
        preferFlats: Boolean,
        showChords: Boolean
    ): List<ChordSegment> {
        val segments = mutableListOf<ChordSegment>()
        var cursor = 0
        var pendingChord: String? = null

        for (match in BRACKET_REGEX.findAll(line)) {
            if (match.range.first > cursor) {
                val text = line.substring(cursor, match.range.first)
                if (pendingChord != null || text.isNotEmpty()) {
                    segments.add(ChordSegment(if (showChords) pendingChord else null, text))
                    pendingChord = null
                }
            } else if (pendingChord != null) {
                // Two consecutive chords like [G][D]
                segments.add(ChordSegment(if (showChords) pendingChord else null, "   "))
                pendingChord = null
            }

            val rawChord = match.groupValues[1].trim()
            pendingChord = if (rawChord.isEmpty()) {
                null
            } else {
                transposeChord(rawChord, semitones, notation, preferFlats)
            }
            cursor = match.range.last + 1
        }

        if (cursor < line.length) {
            val tail = line.substring(cursor)
            segments.add(ChordSegment(if (showChords) pendingChord else null, tail))
        } else if (pendingChord != null) {
            segments.add(ChordSegment(if (showChords) pendingChord else null, ""))
        }

        return if (segments.isEmpty()) {
            listOf(ChordSegment(null, line))
        } else {
            segments
        }
    }

    private fun pairChordLineWithLyrics(chordLine: String, lyricLine: String): List<ChordSegment> {
        val chordMatches = Regex("\\S+").findAll(chordLine).toList()
        if (chordMatches.isEmpty()) return listOf(ChordSegment(null, lyricLine))

        val segments = mutableListOf<ChordSegment>()
        val firstStart = chordMatches.first().range.first
        if (firstStart > 0) {
            val leadText = if (firstStart <= lyricLine.length) {
                lyricLine.substring(0, firstStart)
            } else {
                lyricLine
            }
            if (leadText.isNotEmpty()) {
                segments.add(ChordSegment(null, leadText))
            }
        }

        for (idx in chordMatches.indices) {
            val start = chordMatches[idx].range.first
            val end = chordMatches.getOrNull(idx + 1)?.range?.first ?: maxOf(lyricLine.length, start)
            val text = when {
                start >= lyricLine.length -> "   "
                end > lyricLine.length -> lyricLine.substring(start)
                else -> lyricLine.substring(start, end)
            }
            segments.add(ChordSegment(chordMatches[idx].value, text))
        }
        return segments
    }

    /**
     * Converts ChordPro text into clean plain text (optionally keeping transposed chords above lines)
     * for sharing via WhatsApp or printing.
     */
    fun toShareableText(
        title: String,
        author: String,
        originalKey: String,
        lyrics: String,
        semitones: Int,
        notation: ChordNotation,
        includeChords: Boolean
    ): String {
        val sb = StringBuilder()
        sb.appendLine(title.uppercase())
        val meta = buildList {
            if (author.isNotBlank()) add(author)
            if (originalKey.isNotBlank()) {
                add("Tono: ${transposeKey(originalKey, semitones, notation)}")
            }
        }.joinToString(" • ")
        if (meta.isNotBlank()) sb.appendLine(meta)
        sb.appendLine()

        val parsed = parseLyrics(lyrics, originalKey, semitones, notation, showChords = includeChords)
        for (line in parsed) {
            when (line) {
                is LyricLine.Blank -> sb.appendLine()
                is LyricLine.SectionHeader -> sb.appendLine("[${line.label}]")
                is LyricLine.LyricWithChords -> {
                    if (includeChords && line.segments.any { !it.chord.isNullOrBlank() }) {
                        val chordBuf = StringBuilder()
                        val lyricBuf = StringBuilder()
                        for (seg in line.segments) {
                            val chordStr = seg.chord.orEmpty()
                            val textStr = seg.text
                            val width = maxOf(textStr.length, if (chordStr.isNotEmpty()) chordStr.length + 1 else 0)
                            chordBuf.append(chordStr.padEnd(width))
                            lyricBuf.append(textStr.padEnd(width))
                        }
                        sb.appendLine(chordBuf.toString().trimEnd())
                        if (lyricBuf.isNotBlank()) sb.appendLine(lyricBuf.toString().trimEnd())
                    } else {
                        sb.appendLine(line.segments.joinToString("") { it.text }.trimEnd())
                    }
                }
            }
        }
        return sb.toString().trimEnd()
    }
}
