package com.iglesia.cancionero.data.remote

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class UploadedMediaResult(
    val downloadUrl: String,
    val storagePath: String,
    val displayName: String,
    val durationMs: Long = 0L
)

/**
 * Online repository backed by Firebase Authentication, Cloud Firestore, and Firebase Storage.
 * - All signed-in users see songs, audio tracks (pistas), PDFs, and playlists in real time.
 * - Only users with role == ADMIN can upload, edit, or delete songs, media files, and playlists.
 */
class FirebaseRepository(private val context: Context) {

    val isFirebaseConfigured: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    private val auth: FirebaseAuth?
        get() = if (isFirebaseConfigured) FirebaseAuth.getInstance() else null

    private val firestore: FirebaseFirestore?
        get() = if (isFirebaseConfigured) FirebaseFirestore.getInstance() else null

    private val storage: FirebaseStorage?
        get() = if (isFirebaseConfigured) FirebaseStorage.getInstance() else null

    val currentUserId: String?
        get() = auth?.currentUser?.uid

    fun observeAuthUid(): Flow<String?> {
        val firebaseAuth = auth ?: return flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { a ->
                trySend(a.currentUser?.uid)
            }
            firebaseAuth.addAuthStateListener(listener)
            awaitClose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> {
        val db = firestore ?: return flowOf(null)
        val firebaseUser = auth?.currentUser
        return callbackFlow {
            val reg = db.collection(COL_USERS).document(uid)
                .addSnapshotListener { snap, _ ->
                    if (snap != null && snap.exists()) {
                        trySend(
                            UserProfile(
                                uid = uid,
                                name = snap.getString("name")
                                    ?.takeIf { it.isNotBlank() }
                                    ?: firebaseUser?.displayName.orEmpty(),
                                email = snap.getString("email")
                                    ?.takeIf { it.isNotBlank() }
                                    ?: firebaseUser?.email.orEmpty(),
                                role = UserRole.fromString(snap.getString("role"))
                            )
                        )
                    } else if (firebaseUser != null) {
                        // Fallback profile while document is being created
                        trySend(
                            UserProfile(
                                uid = uid,
                                name = firebaseUser.displayName.orEmpty().ifBlank {
                                    firebaseUser.email?.substringBefore('@').orEmpty()
                                },
                                email = firebaseUser.email.orEmpty(),
                                role = UserRole.USER
                            )
                        )
                    } else {
                        trySend(null)
                    }
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun signIn(email: String, password: String): UserProfile {
        val firebaseAuth = requireAuth()
        val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: throw IllegalStateException("No se pudo iniciar sesión.")
        return ensureUserDocument(user.uid, user.displayName.orEmpty(), user.email.orEmpty())
    }

    suspend fun register(name: String, email: String, password: String): UserProfile {
        val firebaseAuth = requireAuth()
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        val result = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
        val user = result.user ?: throw IllegalStateException("No se pudo crear la cuenta.")

        runCatching {
            val req = UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
            user.updateProfile(req).await()
        }

        val db = requireFirestore()
        val data = hashMapOf(
            "name" to cleanName,
            "email" to cleanEmail,
            "role" to UserRole.USER.name,
            "createdAt" to System.currentTimeMillis()
        )
        db.collection(COL_USERS).document(user.uid).set(data).await()
        return UserProfile(uid = user.uid, name = cleanName, email = cleanEmail, role = UserRole.USER)
    }

    private suspend fun ensureUserDocument(uid: String, displayName: String, email: String): UserProfile {
        val db = requireFirestore()
        val docRef = db.collection(COL_USERS).document(uid)
        val snap = docRef.get().await()
        if (snap.exists()) {
            return UserProfile(
                uid = uid,
                name = snap.getString("name").orEmpty().ifBlank { displayName.ifBlank { email.substringBefore('@') } },
                email = snap.getString("email").orEmpty().ifBlank { email },
                role = UserRole.fromString(snap.getString("role"))
            )
        }
        val fallbackName = displayName.ifBlank { email.substringBefore('@') }
        docRef.set(
            hashMapOf(
                "name" to fallbackName,
                "email" to email,
                "role" to UserRole.USER.name,
                "createdAt" to System.currentTimeMillis()
            )
        ).await()
        return UserProfile(uid = uid, name = fallbackName, email = email, role = UserRole.USER)
    }

    fun signOut() {
        auth?.signOut()
    }

    // ---- Songs ----

    fun observeSongs(): Flow<List<RemoteSong>> {
        val db = firestore ?: return flowOf(emptyList())
        return callbackFlow {
            val reg: ListenerRegistration = db.collection(COL_SONGS)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    val list = snap?.documents?.mapNotNull { doc ->
                        try {
                            RemoteSong(
                                id = doc.id,
                                number = doc.getLong("number")?.toInt(),
                                title = doc.getString("title").orEmpty(),
                                author = doc.getString("author").orEmpty(),
                                category = doc.getString("category") ?: "ALABANZA",
                                originalKey = doc.getString("originalKey").orEmpty(),
                                tempoBpm = doc.getString("tempoBpm").orEmpty(),
                                lyrics = doc.getString("lyrics").orEmpty(),
                                notes = doc.getString("notes").orEmpty(),
                                audioUrl = doc.getString("audioUrl"),
                                audioStoragePath = doc.getString("audioStoragePath"),
                                audioDisplayName = doc.getString("audioDisplayName"),
                                audioDurationMs = doc.getLong("audioDurationMs") ?: 0L,
                                pdfUrl = doc.getString("pdfUrl"),
                                pdfStoragePath = doc.getString("pdfStoragePath"),
                                pdfDisplayName = doc.getString("pdfDisplayName"),
                                createdByUid = doc.getString("createdByUid").orEmpty(),
                                createdByName = doc.getString("createdByName").orEmpty(),
                                createdAt = doc.getLong("createdAt") ?: 0L,
                                updatedAt = doc.getLong("updatedAt") ?: 0L
                            )
                        } catch (_: Exception) {
                            null
                        }
                    } ?: emptyList()
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun getSongById(id: String): RemoteSong? {
        val db = firestore ?: return null
        val doc = db.collection(COL_SONGS).document(id).get().await()
        if (!doc.exists()) return null
        return RemoteSong(
            id = doc.id,
            number = doc.getLong("number")?.toInt(),
            title = doc.getString("title").orEmpty(),
            author = doc.getString("author").orEmpty(),
            category = doc.getString("category") ?: "ALABANZA",
            originalKey = doc.getString("originalKey").orEmpty(),
            tempoBpm = doc.getString("tempoBpm").orEmpty(),
            lyrics = doc.getString("lyrics").orEmpty(),
            notes = doc.getString("notes").orEmpty(),
            audioUrl = doc.getString("audioUrl"),
            audioStoragePath = doc.getString("audioStoragePath"),
            audioDisplayName = doc.getString("audioDisplayName"),
            audioDurationMs = doc.getLong("audioDurationMs") ?: 0L,
            pdfUrl = doc.getString("pdfUrl"),
            pdfStoragePath = doc.getString("pdfStoragePath"),
            pdfDisplayName = doc.getString("pdfDisplayName"),
            createdByUid = doc.getString("createdByUid").orEmpty(),
            createdByName = doc.getString("createdByName").orEmpty(),
            createdAt = doc.getLong("createdAt") ?: 0L,
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    }

    suspend fun saveSong(
        song: RemoteSong,
        authorProfile: UserProfile,
        newAudioUri: Uri? = null,
        newAudioName: String? = null,
        removeAudio: Boolean = false,
        newPdfUri: Uri? = null,
        newPdfName: String? = null,
        removePdf: Boolean = false,
        onStatus: (String) -> Unit = {}
    ): String {
        val db = requireFirestore()
        val isNew = song.id.isBlank()
        val docRef = if (isNew) db.collection(COL_SONGS).document() else db.collection(COL_SONGS).document(song.id)
        val songId = docRef.id

        var audioUrl = if (removeAudio) null else song.audioUrl
        var audioStoragePath = if (removeAudio) null else song.audioStoragePath
        var audioDisplayName = if (removeAudio) null else song.audioDisplayName
        var audioDurationMs = if (removeAudio) 0L else song.audioDurationMs

        if ((removeAudio || newAudioUri != null) && !song.audioStoragePath.isNullOrBlank()) {
            deleteStorageFileQuietly(song.audioStoragePath)
        }
        if (newAudioUri != null) {
            onStatus("Subiendo pista de audio…")
            val uploaded = uploadAudio(songId, newAudioUri, newAudioName)
            audioUrl = uploaded.downloadUrl
            audioStoragePath = uploaded.storagePath
            audioDisplayName = uploaded.displayName
            audioDurationMs = uploaded.durationMs
        }

        var pdfUrl = if (removePdf) null else song.pdfUrl
        var pdfStoragePath = if (removePdf) null else song.pdfStoragePath
        var pdfDisplayName = if (removePdf) null else song.pdfDisplayName

        if ((removePdf || newPdfUri != null) && !song.pdfStoragePath.isNullOrBlank()) {
            deleteStorageFileQuietly(song.pdfStoragePath)
        }
        if (newPdfUri != null) {
            onStatus("Subiendo partitura PDF…")
            val uploaded = uploadPdf(songId, newPdfUri, newPdfName)
            pdfUrl = uploaded.downloadUrl
            pdfStoragePath = uploaded.storagePath
            pdfDisplayName = uploaded.displayName
        }

        onStatus("Guardando canción…")
        val now = System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "number" to song.number,
            "title" to song.title.trim(),
            "author" to song.author.trim(),
            "category" to song.category,
            "originalKey" to song.originalKey.trim(),
            "tempoBpm" to song.tempoBpm.trim(),
            "lyrics" to song.lyrics,
            "notes" to song.notes.trim(),
            "audioUrl" to audioUrl,
            "audioStoragePath" to audioStoragePath,
            "audioDisplayName" to audioDisplayName,
            "audioDurationMs" to audioDurationMs,
            "pdfUrl" to pdfUrl,
            "pdfStoragePath" to pdfStoragePath,
            "pdfDisplayName" to pdfDisplayName,
            "createdByUid" to if (isNew) authorProfile.uid else song.createdByUid,
            "createdByName" to if (isNew) authorProfile.name else song.createdByName,
            "createdAt" to if (isNew) now else song.createdAt,
            "updatedAt" to now
        )
        docRef.set(data).await()
        return songId
    }

    suspend fun deleteSong(song: RemoteSong) {
        val db = requireFirestore()
        deleteStorageFileQuietly(song.audioStoragePath)
        deleteStorageFileQuietly(song.pdfStoragePath)
        db.collection(COL_SONGS).document(song.id).delete().await()
    }

    private suspend fun uploadAudio(songId: String, uri: Uri, preferredName: String?): UploadedMediaResult {
        val st = requireStorage()
        val displayName = preferredName?.takeIf { it.isNotBlank() } ?: queryDisplayName(uri) ?: "pista.mp3"
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val isMp3 = displayName.lowercase().endsWith(".mp3") || mime == "audio/mpeg" || mime == "audio/mp3"
        if (!isMp3) {
            throw IllegalArgumentException("Solo se permiten archivos de audio en formato MP3.")
        }
        val path = "songs/$songId/audio_${UUID.randomUUID()}.mp3"
        val ref = st.reference.child(path)
        val durationMs = readUriAudioDuration(uri)

        ref.putFile(uri).await()
        val url = ref.downloadUrl.await().toString()
        return UploadedMediaResult(
            downloadUrl = url,
            storagePath = path,
            displayName = displayName,
            durationMs = durationMs
        )
    }

    private suspend fun uploadPdf(songId: String, uri: Uri, preferredName: String?): UploadedMediaResult {
        val st = requireStorage()
        val displayName = preferredName?.takeIf { it.isNotBlank() } ?: queryDisplayName(uri) ?: "partitura.pdf"
        val path = "songs/$songId/pdf_${UUID.randomUUID()}.pdf"
        val ref = st.reference.child(path)

        ref.putFile(uri).await()
        val url = ref.downloadUrl.await().toString()
        return UploadedMediaResult(
            downloadUrl = url,
            storagePath = path,
            displayName = displayName
        )
    }

    private suspend fun deleteStorageFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        val st = storage ?: return
        runCatching { st.reference.child(path).delete().await() }
    }

    suspend fun readTextFile(uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(uri) ?: "letra.txt"
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: ""
        displayName to text
    }

    /**
     * Downloads a remote PDF temporarily into cacheDir so Android's PdfRenderer can display it.
     */
    suspend fun fetchRemotePdfToTemp(urlString: String, cacheKey: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "remote_pdfs").apply { if (!exists()) mkdirs() }
        val safeKey = cacheKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val dest = File(dir, "$safeKey.pdf")
        if (dest.exists() && dest.length() > 0L) return@withContext dest

        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        try {
            conn.inputStream.use { input ->
                FileOutputStream(dest).use { out ->
                    input.copyTo(out)
                }
            }
        } finally {
            conn.disconnect()
        }
        dest
    }

    fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun guessExtension(uri: Uri, displayName: String, fallback: String): String {
        val fromName = displayName.substringAfterLast('.', "").lowercase()
        if (fromName.length in 2..5 && fromName.all { it.isLetterOrDigit() }) return fromName
        val mime = context.contentResolver.getType(uri)
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.takeIf { it.isNotBlank() } ?: fallback
    }

    private fun readUriAudioDuration(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    // ---- Playlists ----

    fun observePlaylists(): Flow<List<RemotePlaylist>> {
        val db = firestore ?: return flowOf(emptyList())
        return callbackFlow {
            val reg = db.collection(COL_PLAYLISTS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    val list = snap?.documents?.mapNotNull { doc ->
                        try {
                            @Suppress("UNCHECKED_CAST")
                            val ids = (doc.get("songIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                            RemotePlaylist(
                                id = doc.id,
                                name = doc.getString("name").orEmpty(),
                                eventDate = doc.getString("eventDate").orEmpty(),
                                notes = doc.getString("notes").orEmpty(),
                                songIds = ids,
                                createdByUid = doc.getString("createdByUid").orEmpty(),
                                createdAt = doc.getLong("createdAt") ?: 0L
                            )
                        } catch (_: Exception) {
                            null
                        }
                    } ?: emptyList()
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun createPlaylist(name: String, eventDate: String, notes: String, authorUid: String): String {
        val db = requireFirestore()
        val ref = db.collection(COL_PLAYLISTS).document()
        ref.set(
            hashMapOf(
                "name" to name.trim(),
                "eventDate" to eventDate.trim(),
                "notes" to notes.trim(),
                "songIds" to emptyList<String>(),
                "createdByUid" to authorUid,
                "createdAt" to System.currentTimeMillis()
            )
        ).await()
        return ref.id
    }

    suspend fun updatePlaylistSongs(playlistId: String, songIds: List<String>) {
        val db = requireFirestore()
        db.collection(COL_PLAYLISTS).document(playlistId).update("songIds", songIds).await()
    }

    suspend fun deletePlaylist(playlistId: String) {
        val db = requireFirestore()
        db.collection(COL_PLAYLISTS).document(playlistId).delete().await()
    }

    private fun requireAuth(): FirebaseAuth =
        auth ?: throw IllegalStateException("Firebase no está configurado. Agrega app/google-services.json y vuelve a compilar.")

    private fun requireFirestore(): FirebaseFirestore =
        firestore ?: throw IllegalStateException("Firebase no está configurado. Agrega app/google-services.json y vuelve a compilar.")

    private fun requireStorage(): FirebaseStorage =
        storage ?: throw IllegalStateException("Firebase Storage no está configurado. Agrega app/google-services.json y vuelve a compilar.")

    companion object {
        private const val COL_USERS = "users"
        private const val COL_SONGS = "songs"
        private const val COL_PLAYLISTS = "playlists"
    }
}
