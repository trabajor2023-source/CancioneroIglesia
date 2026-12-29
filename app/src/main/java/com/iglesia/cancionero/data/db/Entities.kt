package com.iglesia.cancionero.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val number: Int? = null,
    val title: String,
    val author: String = "",
    val category: String = "ALABANZA",
    val originalKey: String = "",
    val tempoBpm: String = "",
    val lyrics: String = "",
    val notes: String = "",
    val isFavorite: Boolean = false,
    // Relative path inside filesDir/audio/ (e.g. "audio/abc.mp3")
    val audioPath: String? = null,
    val audioDisplayName: String? = null,
    val audioDurationMs: Long = 0L,
    // Relative path inside filesDir/pdfs/ (e.g. "pdfs/abc.pdf")
    val pdfPath: String? = null,
    val pdfDisplayName: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val eventDate: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("songId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val position: Int = 0
)

data class PlaylistWithCount(
    @Embedded val playlist: PlaylistEntity,
    val songCount: Int
)

data class PlaylistSongItem(
    @Embedded val song: SongEntity,
    val position: Int
)
