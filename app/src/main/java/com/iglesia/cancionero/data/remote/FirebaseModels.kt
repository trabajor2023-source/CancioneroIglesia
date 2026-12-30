package com.iglesia.cancionero.data.remote

enum class UserRole(val label: String) {
    ADMIN("Administrador"),
    USER("Usuario");

    companion object {
        fun fromString(value: String?): UserRole =
            if (value.equals("ADMIN", ignoreCase = true)) ADMIN else USER
    }
}

data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: UserRole = UserRole.USER
) {
    val isAdmin: Boolean get() = role == UserRole.ADMIN
}

data class RemoteSong(
    val id: String = "",
    val number: Int? = null,
    val title: String = "",
    val author: String = "",
    val category: String = "ALABANZA",
    val originalKey: String = "",
    val tempoBpm: String = "",
    val lyrics: String = "",
    val notes: String = "",
    // Audio track stored in Firebase Storage
    val audioUrl: String? = null,
    val audioStoragePath: String? = null,
    val audioDisplayName: String? = null,
    val audioDurationMs: Long = 0L,
    // PDF sheet stored in Firebase Storage
    val pdfUrl: String? = null,
    val pdfStoragePath: String? = null,
    val pdfDisplayName: String? = null,
    val createdByUid: String = "",
    val createdByName: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

data class RemotePlaylist(
    val id: String = "",
    val name: String = "",
    val eventDate: String = "",
    val notes: String = "",
    val songIds: List<String> = emptyList(),
    val createdByUid: String = "",
    val createdAt: Long = 0L
)
