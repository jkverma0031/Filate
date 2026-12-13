package com.chiezy.filemanager.data.cloud

enum class CloudProvider(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val brandColorHex: Long
) {
    GOOGLE_DRIVE(
        id = "google_drive",
        displayName = "Google Drive",
        subtitle = "Sign in with Google Account • View & edit Drive files",
        brandColorHex = 0xFF1A73E8
    ),
    ONEDRIVE(
        id = "onedrive",
        displayName = "Microsoft OneDrive",
        subtitle = "Sign in with Microsoft Account • View & edit OneDrive files",
        brandColorHex = 0xFF0078D4
    ),
    DROPBOX(
        id = "dropbox",
        displayName = "Dropbox",
        subtitle = "Sign in with Dropbox Account • View & edit Dropbox files",
        brandColorHex = 0xFF0061FF
    );

    companion object {
        fun fromId(id: String?): CloudProvider? = entries.firstOrNull { it.id == id }
    }
}

data class CloudAccountSession(
    val provider: CloudProvider,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val accountEmail: String
) {
    val isExpired: Boolean
        get() = expiresAtMs > 0L && System.currentTimeMillis() >= expiresAtMs - 60_000L
}

data class CloudFileItem(
    val id: String,
    val name: String,
    val isFolder: Boolean,
    val sizeBytes: Long,
    val mimeType: String,
    val pathOrId: String
)
