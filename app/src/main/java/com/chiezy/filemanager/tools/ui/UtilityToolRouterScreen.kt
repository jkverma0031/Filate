package com.chiezy.filemanager.tools.ui

import androidx.compose.runtime.Composable
import com.chiezy.filemanager.tools.model.AppTool

@Composable
fun UtilityToolRouterScreen(
    toolId: String,
    onNavigateBack: () -> Unit,
    onOpenPdf: (String) -> Unit,
    onNavigateToPremium: () -> Unit
) {
    when (toolId) {
        AppTool.IMAGE_FORMAT_CONVERTER.id -> ImageConverterScreen(onNavigateBack, onNavigateToPremium)
        AppTool.PDF_COMPRESSOR.id -> PdfCompressorScreen(onNavigateBack, onOpenPdf, onNavigateToPremium)
        AppTool.PDF_TO_IMAGES.id -> PdfToImagesScreen(onNavigateBack, onNavigateToPremium)
        AppTool.PDF_EDITOR.id -> PdfEditorLauncherScreen(onNavigateBack, onOpenPdf, onNavigateToPremium)
        AppTool.PDF_LOCK.id -> PdfLockUnlockScreen(isLockMode = true, onNavigateBack = onNavigateBack, onOpenPdf = onOpenPdf, onNavigateToPremium = onNavigateToPremium)
        AppTool.PDF_UNLOCK.id -> PdfLockUnlockScreen(isLockMode = false, onNavigateBack = onNavigateBack, onOpenPdf = onOpenPdf, onNavigateToPremium = onNavigateToPremium)
        AppTool.PPT_TO_PDF.id -> PptToPdfScreen(onNavigateBack, onOpenPdf, onNavigateToPremium)
        AppTool.VIDEO_TO_MP3.id -> VideoToAudioScreen(onNavigateBack, onNavigateToPremium)
        AppTool.VIDEO_COMPRESSOR.id -> VideoCompressorScreen(onNavigateBack, onNavigateToPremium)
        AppTool.SECURE_SHREDDER.id -> SecureShredderScreen(onNavigateBack, onNavigateToPremium)
        else -> ImageConverterScreen(onNavigateBack, onNavigateToPremium)
    }
}
