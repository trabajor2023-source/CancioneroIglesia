package com.iglesia.cancionero.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.iglesia.cancionero.data.seed.SeedSongs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [SongEntity::class, PlaylistEntity::class, PlaylistSongCrossRef::class],
    version = 1,
    exportSchema = true
)
abstract class CancioneroDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        @Volatile
        private var INSTANCE: CancioneroDatabase? = null

        fun getInstance(context: Context): CancioneroDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CancioneroDatabase::class.java,
                    "cancionero_iglesia.db"
                )
                    .addCallback(SeedCallback(context.applicationContext))
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class SeedCallback(private val appContext: Context) : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                CoroutineScope(Dispatchers.IO).launch {
                    val database = getInstance(appContext)
                    val songs = SeedSongs.initialSongs()
                    database.songDao().insertSongs(songs)

                    val playlistId = database.playlistDao().insertPlaylist(
                        PlaylistEntity(
                            name = "Misa Dominical (Ejemplo)",
                            eventDate = "Domingo",
                            notes = "Repertorio de ejemplo listo para adaptar a tu coro."
                        )
                    )
                    listOf(1L, 2L, 3L, 4L, 5L).forEachIndexed { idx, songId ->
                        database.playlistDao().insertCrossRef(
                            PlaylistSongCrossRef(playlistId = playlistId, songId = songId, position = idx)
                        )
                    }
                }
            }
        }
    }
}
