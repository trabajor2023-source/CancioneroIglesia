package com.iglesia.cancionero

import com.iglesia.cancionero.domain.ChordEngine
import com.iglesia.cancionero.domain.ChordNotation
import com.iglesia.cancionero.domain.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordEngineTest {

    @Test
    fun transposeSimpleMajorAndMinorChords() {
        assertEquals("A", ChordEngine.transposeChord("G", 2))
        assertEquals("C", ChordEngine.transposeChord("B", 1))
        assertEquals("F#", ChordEngine.transposeChord("E", 2))
        assertEquals("Dm7", ChordEngine.transposeChord("Cm7", 2))
        assertEquals("Bb", ChordEngine.transposeChord("A", 1, preferFlats = true))
        assertEquals("G", ChordEngine.transposeChord("A", -2))
    }

    @Test
    fun transposeSlashChordsAndLatinNotation() {
        assertEquals("A/C#", ChordEngine.transposeChord("G/B", 2))
        assertEquals("La/Do#", ChordEngine.transposeChord("G/B", 2, ChordNotation.LATIN))
        assertEquals("Re", ChordEngine.transposeChord("Do", 2, ChordNotation.LATIN))
        assertEquals("D", ChordEngine.transposeChord("Do", 2, ChordNotation.ENGLISH))
        assertEquals("Solm7", ChordEngine.transposeChord("Em7", 3, ChordNotation.LATIN))
    }

    @Test
    fun parseChordProLyricsWithSectionsAndHiddenChords() {
        val raw = """
            [Coro]
            [G]Sublime [C]gracia [G]del Señor
            
            [Estrofa 1]
            Fui [Em]ciego mas [D]hoy veo yo
        """.trimIndent()

        val withChords = ChordEngine.parseLyrics(
            rawLyrics = raw,
            originalKey = "G",
            semitones = 2,
            notation = ChordNotation.ENGLISH,
            showChords = true
        )

        assertTrue(withChords[0] is LyricLine.SectionHeader)
        assertEquals("CORO", (withChords[0] as LyricLine.SectionHeader).label)

        val chorusLine = withChords[1] as LyricLine.LyricWithChords
        assertEquals("A", chorusLine.segments[0].chord)
        assertEquals("Sublime ", chorusLine.segments[0].text)
        assertEquals("D", chorusLine.segments[1].chord)
        assertEquals("gracia ", chorusLine.segments[1].text)
        assertEquals("A", chorusLine.segments[2].chord)

        assertTrue(withChords[2] is LyricLine.Blank)
        assertTrue(withChords[3] is LyricLine.SectionHeader)

        val withoutChords = ChordEngine.parseLyrics(
            rawLyrics = raw,
            originalKey = "G",
            semitones = 0,
            showChords = false
        )
        val hiddenLine = withoutChords[1] as LyricLine.LyricWithChords
        assertTrue(hiddenLine.segments.all { it.chord == null })
    }

    @Test
    fun parseStandaloneChordOverLyricsLines() {
        val raw = """
            G       D       Em      C
            El Señor es mi pastor, nada falta
        """.trimIndent()

        assertTrue(ChordEngine.isStandaloneChordLine("G   D   Em   C"))
        assertFalse(ChordEngine.isStandaloneChordLine("El Señor es mi pastor"))

        val parsed = ChordEngine.parseLyrics(raw, originalKey = "G", semitones = 2, showChords = true)
        assertEquals(1, parsed.size)
        val line = parsed[0] as LyricLine.LyricWithChords
        assertEquals("A", line.segments[0].chord)
    }

    @Test
    fun toShareableTextFormatsCleanly() {
        val out = ChordEngine.toShareableText(
            title = "Sublime Gracia",
            author = "Tradicional",
            originalKey = "G",
            lyrics = "[G]Sublime [C]gracia",
            semitones = 2,
            notation = ChordNotation.LATIN,
            includeChords = true
        )
        assertTrue(out.contains("SUBLIME GRACIA"))
        assertTrue(out.contains("Tono: La"))
        assertTrue(out.contains("La"))
        assertTrue(out.contains("Re"))
    }
}
