package com.iglesia.cancionero.domain

enum class SongCategory(val label: String) {
    ENTRADA("Entrada"),
    PERDON("Perdón"),
    GLORIA("Gloria"),
    SALMO_ALELUYA("Salmo / Aleluya"),
    OFERTORIO("Ofertorio"),
    SANTO("Santo"),
    COMUNION("Comunión"),
    ADORACION("Adoración"),
    ALABANZA("Alabanza"),
    MARIANA("Mariana"),
    NAVIDAD("Navidad"),
    SALIDA("Salida"),
    OTRA("Otra");

    companion object {
        fun fromLabel(value: String): SongCategory =
            entries.firstOrNull { it.name == value || it.label.equals(value, ignoreCase = true) } ?: OTRA
    }
}

enum class ChordNotation(val label: String) {
    ENGLISH("Americana (C D E)"),
    LATIN("Latina (Do Re Mi)")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro cálido"),
    DARK("Oscuro santuario")
}

enum class SortOrder(val label: String) {
    NUMBER("Número"),
    TITLE("Título A-Z"),
    RECENT("Recientes"),
    FAVORITES("Favoritas")
}

data class ChordSegment(
    val chord: String?,
    val text: String
)

sealed class LyricLine {
    data class SectionHeader(val label: String) : LyricLine()
    data class LyricWithChords(val segments: List<ChordSegment>) : LyricLine()
    data object Blank : LyricLine()
}

data class StorageStats(
    val totalSongs: Int = 0,
    val songsWithAudio: Int = 0,
    val songsWithPdf: Int = 0,
    val totalPlaylists: Int = 0,
    val audioBytes: Long = 0L,
    val pdfBytes: Long = 0L
)

data class BackupResult(
    val songsImported: Int,
    val songsUpdated: Int,
    val playlistsImported: Int,
    val audioFilesRestored: Int,
    val pdfFilesRestored: Int
)

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000
    val minutes = totalSec / 60
    val seconds = totalSec % 60
    return String.format("%d:%02d", minutes, seconds)
}
