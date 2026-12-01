package com.chiezy.filemanager.tools.model

private val IMAGE_RASTER_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")
private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "webm", "flv", "3gp", "ts", "m4v")

enum class ToolCategory(val displayName: String) {
    IMAGE("Image"),
    PDF_DOCS("PDF & Docs"),
    AUDIO_VIDEO("Audio & Video"),
    FILE_UTILITIES("File Utilities")
}

enum class AppTool(
    val id: String,
    val displayName: String,
    val shortDescription: String,
    val category: ToolCategory,
    val isFreeByDefault: Boolean,
    val priceInr: Int,
    val playProductId: String?,
    val supportedExtensions: Set<String>,
    val supportsMultiInput: Boolean
) {
    // ── Image Tools ──
    IMAGE_COMPRESS(
        id = "image_compress",
        displayName = "Image Compressor",
        shortDescription = "Compress photos with estimated size display and quality sliders",
        category = ToolCategory.IMAGE,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_image_compress",
        supportedExtensions = IMAGE_RASTER_EXTENSIONS,
        supportsMultiInput = true
    ),
    IMAGE_FORMAT_CONVERTER(
        id = "image_format_converter",
        displayName = "Image Converter",
        shortDescription = "Convert images offline between JPG, PNG, and WEBP",
        category = ToolCategory.IMAGE,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_image_format_converter",
        supportedExtensions = IMAGE_RASTER_EXTENSIONS,
        supportsMultiInput = true
    ),

    // ── PDF & Document Tools ──
    WORD_TO_PDF(
        id = "word_to_pdf",
        displayName = "Word to PDF",
        shortDescription = "Convert legacy .doc and .rtf Word files to PDF offline",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_word_to_pdf",
        supportedExtensions = setOf("doc", "rtf"),
        supportsMultiInput = false
    ),
    DOCX_TO_PDF(
        id = "docx_to_pdf",
        displayName = "DOCX to PDF",
        shortDescription = "Convert modern .docx documents into clean A4 PDFs",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_docx_to_pdf",
        supportedExtensions = setOf("docx"),
        supportsMultiInput = false
    ),
    PPT_TO_PDF(
        id = "ppt_to_pdf",
        displayName = "PPT / PPTX to PDF",
        shortDescription = "Convert PowerPoint presentations (.ppt, .pptx) to PDF slides",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_ppt_to_pdf",
        supportedExtensions = setOf("ppt", "pptx"),
        supportsMultiInput = false
    ),
    PDF_MERGE(
        id = "pdf_merge",
        displayName = "Merge PDFs",
        shortDescription = "Combine multiple PDF files into one ordered document with drag reorder",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_merge",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = true
    ),
    PDF_COMPRESSOR(
        id = "pdf_compressor",
        displayName = "PDF Compressor",
        shortDescription = "Shrink large PDF files offline with quality presets and estimated size",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_compressor",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PDF_EDITOR(
        id = "pdf_editor",
        displayName = "PDF Studio & Editor",
        shortDescription = "Crop, filter, rotate, annotate, reorder and export PDF pages",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_editor",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PDF_TO_IMAGES(
        id = "pdf_to_images",
        displayName = "PDF to Images",
        shortDescription = "Render PDF pages as high-resolution PNG or JPG images",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_to_images",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PDF_LOCK(
        id = "pdf_lock",
        displayName = "Lock PDF (Protect)",
        shortDescription = "Encrypt and set a password on any PDF file for maximum security",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_lock",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PDF_UNLOCK(
        id = "pdf_unlock",
        displayName = "Unlock PDF (Decrypt)",
        shortDescription = "Remove password protection from encrypted PDF files",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_unlock",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),

    // ── Audio & Video Tools ──
    VIDEO_TO_MP3(
        id = "video_to_mp3",
        displayName = "Video to MP3 Converter",
        shortDescription = "Extract high-quality audio tracks from MP4, MKV, and MOV videos to MP3",
        category = ToolCategory.AUDIO_VIDEO,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_video_to_mp3",
        supportedExtensions = VIDEO_EXTENSIONS,
        supportsMultiInput = true
    ),
    VIDEO_COMPRESSOR(
        id = "video_compressor",
        displayName = "Video Compressor",
        shortDescription = "Shrink video file sizes offline with 3 compression modes and live size estimates",
        category = ToolCategory.AUDIO_VIDEO,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_video_compressor",
        supportedExtensions = VIDEO_EXTENSIONS,
        supportsMultiInput = false
    ),

    // ── File Utilities ──
    SECURE_SHREDDER(
        id = "secure_shredder",
        displayName = "Secure File Shredder",
        shortDescription = "Permanently wipe sensitive files by overwriting data blocks before deleting",
        category = ToolCategory.FILE_UTILITIES,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_secure_shredder",
        supportedExtensions = setOf("*"),
        supportsMultiInput = true
    ),
    LOCAL_TRANSFER(
        id = "local_transfer",
        displayName = "Filate Share",
        shortDescription = "Transfer files at ultra-fast Wi-Fi speeds between devices with zero mobile data",
        category = ToolCategory.FILE_UTILITIES,
        isFreeByDefault = true,
        priceInr = 0,
        playProductId = null,
        supportedExtensions = setOf("*"),
        supportsMultiInput = true
    ),
    QR_SCANNER(
        id = "qr_scanner",
        displayName = "QR & Barcode Scanner",
        shortDescription = "Scan barcodes and QR codes to open URLs, Wi-Fi networks, or product info",
        category = ToolCategory.FILE_UTILITIES,
        isFreeByDefault = true,
        priceInr = 0,
        playProductId = null,
        supportedExtensions = setOf("*"),
        supportsMultiInput = false
    )
}
