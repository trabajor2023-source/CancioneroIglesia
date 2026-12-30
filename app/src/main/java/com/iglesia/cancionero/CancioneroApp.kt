package com.iglesia.cancionero

import android.app.Application
import com.google.firebase.FirebaseApp
import com.iglesia.cancionero.data.media.StreamAudioPlayer
import com.iglesia.cancionero.data.preferences.AppPreferences
import com.iglesia.cancionero.data.remote.FirebaseRepository

class CancioneroApp : Application() {
    lateinit var preferences: AppPreferences
        private set
    lateinit var repository: FirebaseRepository
        private set
    lateinit var audioPlayer: StreamAudioPlayer
        private set

    override fun onCreate() {
        super.onCreate()
        // Initializes Firebase automatically when app/google-services.json is bundled.
        runCatching { FirebaseApp.initializeApp(this) }
        preferences = AppPreferences(this)
        repository = FirebaseRepository(this)
        audioPlayer = StreamAudioPlayer()
    }
}
