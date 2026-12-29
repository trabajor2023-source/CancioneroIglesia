package com.iglesia.cancionero

import android.app.Application
import com.iglesia.cancionero.data.db.CancioneroDatabase
import com.iglesia.cancionero.data.media.LocalAudioPlayer
import com.iglesia.cancionero.data.preferences.AppPreferences
import com.iglesia.cancionero.data.repository.SongRepository
import com.iglesia.cancionero.data.storage.BackupManager
import com.iglesia.cancionero.data.storage.FileStorageManager

class CancioneroApp : Application() {
    lateinit var database: CancioneroDatabase
        private set
    lateinit var fileStorage: FileStorageManager
        private set
    lateinit var preferences: AppPreferences
        private set
    lateinit var repository: SongRepository
        private set
    lateinit var audioPlayer: LocalAudioPlayer
        private set

    override fun onCreate() {
        super.onCreate()
        database = CancioneroDatabase.getInstance(this)
        fileStorage = FileStorageManager(this)
        preferences = AppPreferences(this)
        val backupManager = BackupManager(this, database, fileStorage)
        repository = SongRepository(database, fileStorage, backupManager)
        audioPlayer = LocalAudioPlayer()
    }
}
