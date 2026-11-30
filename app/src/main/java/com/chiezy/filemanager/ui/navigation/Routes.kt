package com.chiezy.filemanager.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object LockGateRoute

@Serializable
object PermissionGateRoute

@Serializable
object HomeRoute

@Serializable
data class BrowserRoute(
    val path: String = "",
    val isZip: Boolean = false,
    val categoryName: String? = null
)

@Serializable
data class ImageViewerRoute(val folderPath: String, val startIndex: Int)

@Serializable
data class ImageEditorRoute(val filePath: String = "")

@Serializable
object AllToolsRoute

@Serializable
object PdfMergeRoute

@Serializable
object ImageCompressRoute

@Serializable
object StorageAnalysisRoute

@Serializable
object BarcodeScannerRoute

@Serializable
data class LocalTransferRoute(val receiveUrl: String = "")

@Serializable
data class DocumentViewerRoute(val filePath: String)

@Serializable
data class AppDownloaderRoute(val initialUrl: String = "", val localApkPath: String = "")

@Serializable
data class DocToPdfRoute(val mode: String = "docx")

@Serializable
data class UtilityToolRoute(val toolId: String)

@Serializable
data class VideoPlayerRoute(val filePath: String)

@Serializable
data class PdfViewerRoute(val filePath: String)

@Serializable
data class AudioPlayerRoute(val folderPath: String, val startIndex: Int)

@Serializable
object PrivateStorageRoute

@Serializable
object CleanerRoute

@Serializable
object SearchRoute

@Serializable
object SettingsRoute

@Serializable
object PrivateVaultSettingsRoute

@Serializable
object TrashRoute

@Serializable
object PremiumRoute

@Serializable
object ThemesRoute

@Serializable
object RecentFilesRoute

@Serializable
object PrivacyPolicyRoute
