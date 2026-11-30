package com.chiezy.filemanager.tools.model

private val IMAGE_RASTER_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")
private val EXIF_SUPPORTED_EXTENSIONS = setOf("jpg", "jpeg", "heic", "heif")
private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "webm", "flv", "3gp", "ts", "m4v")
private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "aac", "m4a", "flac", "ogg", "opus")
private val TEXT_CODE_EXTENSIONS = setOf(
    "txt", "log", "md", "markdown", "json", "xml", "html", "htm",
    "css", "js", "ts", "kt", "kts", "java", "py", "c", "cpp", "h", "hpp",
    "csv", "tsv", "yaml", "yml", "ini", "conf", "properties", "gradle", "sh", "sql"
)

enum class ToolCategory(val displayName: String) {
    IMAGE("Image"),
    PDF_DOCS("PDF & Docs"),
    TEXT_DATA("Text & Data"),
    AUDIO_VIDEO("Audio & Video"),
    ARCHIVE("Archive"),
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
    // ── Free Tools ──
    IMAGE_VIEWER_PRO(
        id = "image_viewer_pro",
        displayName = "Image Viewer",
        shortDescription = "High-resolution offline viewer with multi-touch zoom and metadata EXIF info",
        category = ToolCategory.IMAGE,
        isFreeByDefault = true,
        priceInr = 0,
        playProductId = null,
        supportedExtensions = IMAGE_RASTER_EXTENSIONS,
        supportsMultiInput = false
    ),
    PDF_VIEWER_FREE(
        id = "pdf_viewer_free",
        displayName = "PDF Reader",
        shortDescription = "Fast offline PDF viewer with jump to page, print, and share",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = true,
        priceInr = 0,
        playProductId = null,
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    DOC_VIEWER_FREE(
        id = "doc_viewer_free",
        displayName = "Universal Document Viewer",
        shortDescription = "View TXT, Markdown, JSON, XML, CSV, code, and document files offline",
        category = ToolCategory.TEXT_DATA,
        isFreeByDefault = true,
        priceInr = 0,
        playProductId = null,
        supportedExtensions = TEXT_CODE_EXTENSIONS,
        supportsMultiInput = false
    ),

    // ── Paid: Image Tools (₹99 or Pro) ──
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
    IMAGE_EXIF_PRIVACY(
        id = "image_exif_privacy",
        displayName = "EXIF & Privacy Stripper",
        shortDescription = "Inspect camera metadata and strip GPS & EXIF tags",
        category = ToolCategory.IMAGE,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_image_exif_privacy",
        supportedExtensions = EXIF_SUPPORTED_EXTENSIONS,
        supportsMultiInput = true
    ),
    IMAGE_WATERMARK(
        id = "image_watermark",
        displayName = "Image Watermark",
        shortDescription = "Stamp customizable text watermarks onto photos offline",
        category = ToolCategory.IMAGE,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_image_watermark",
        supportedExtensions = IMAGE_RASTER_EXTENSIONS,
        supportsMultiInput = true
    ),
    IMAGE_COLLAGE(
        id = "image_collage",
        displayName = "Photo Collage",
        shortDescription = "Combine multiple photos into grid collages with spacing",
        category = ToolCategory.IMAGE,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_image_collage",
        supportedExtensions = IMAGE_RASTER_EXTENSIONS,
        supportsMultiInput = true
    ),

    // ── Paid: PDF & Document Tools (₹99 or Pro) ──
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
    PDF_TO_PPT(
        id = "pdf_to_ppt",
        displayName = "PDF to PPT Presentation",
        shortDescription = "Convert PDF document pages into PowerPoint presentation slides",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_to_ppt",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PPT_VIEWER(
        id = "ppt_viewer",
        displayName = "PPT / PPTX Slide Viewer",
        shortDescription = "View PowerPoint slide decks and presentations offline",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_ppt_viewer",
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
    PDF_SPLIT(
        id = "pdf_split",
        displayName = "Split PDF",
        shortDescription = "Split a PDF by page ranges or fixed page chunks",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_split",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PDF_PAGE_ORGANIZER(
        id = "pdf_page_organizer",
        displayName = "Rearrange PDF Pages",
        shortDescription = "Drag to reorder, rotate, or delete individual PDF pages",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_page_organizer",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PDF_LOCK(
        id = "pdf_lock",
        displayName = "Lock PDF (Password Protect)",
        shortDescription = "Encrypt PDF documents with custom owner & user passwords",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_lock",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PDF_UNLOCK(
        id = "pdf_unlock",
        displayName = "Unlock PDF (Remove Password)",
        shortDescription = "Decrypt password-protected PDFs and save clean unlocked copies",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_unlock",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PDF_SIGN(
        id = "pdf_sign",
        displayName = "Sign PDF Document",
        shortDescription = "Stamp digital signatures and handwritten signature stamps onto PDF pages",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_sign",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
    ),
    PDF_WATERMARK(
        id = "pdf_watermark",
        displayName = "PDF Watermark",
        shortDescription = "Overlay diagonal text watermarks across PDF pages",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_pdf_watermark",
        supportedExtensions = setOf("pdf"),
        supportsMultiInput = false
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
    TEXT_TO_PDF(
        id = "text_to_pdf",
        displayName = "Text to PDF",
        shortDescription = "Convert TXT, Markdown, CSV, or code files into PDFs",
        category = ToolCategory.PDF_DOCS,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_text_to_pdf",
        supportedExtensions = setOf("txt", "md", "markdown", "csv", "log", "json", "xml"),
        supportsMultiInput = false
    ),

    // ── Paid: Audio & Video Tools (₹99 or Pro) ──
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

    // ── Paid: Text & Data Utilities (₹99 or Pro) ──
    JSON_FORMATTER(
        id = "json_formatter",
        displayName = "JSON Formatter",
        shortDescription = "Validate, pretty-print, or minify JSON files offline",
        category = ToolCategory.TEXT_DATA,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_json_formatter",
        supportedExtensions = setOf("json", "txt"),
        supportsMultiInput = false
    ),
    CSV_PRO_VIEWER(
        id = "csv_pro_viewer",
        displayName = "CSV / TSV Spreadsheet Inspector",
        shortDescription = "Search, filter columns, and inspect large CSV data tables offline",
        category = ToolCategory.TEXT_DATA,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_csv_pro_viewer",
        supportedExtensions = setOf("csv", "tsv", "txt"),
        supportsMultiInput = false
    ),
    ENCODER_DECODER(
        id = "encoder_decoder",
        displayName = "Base64 / URL / Hex Codec",
        shortDescription = "Encode and decode Base64, URL, and Hex text or files",
        category = ToolCategory.TEXT_DATA,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_encoder_decoder",
        supportedExtensions = TEXT_CODE_EXTENSIONS,
        supportsMultiInput = false
    ),
    TEXT_TRANSFORM(
        id = "text_transform",
        displayName = "Text Transform & Stats",
        shortDescription = "Sort, deduplicate, change case, and count lines/words",
        category = ToolCategory.TEXT_DATA,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_text_transform",
        supportedExtensions = TEXT_CODE_EXTENSIONS,
        supportsMultiInput = false
    ),
    MARKDOWN_TO_HTML(
        id = "markdown_to_html",
        displayName = "Markdown to HTML",
        shortDescription = "Compile Markdown documents into standalone HTML files",
        category = ToolCategory.TEXT_DATA,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_markdown_to_html",
        supportedExtensions = setOf("md", "markdown", "txt"),
        supportsMultiInput = false
    ),

    // ── Paid: Archive & Compression Tools (₹99 or Pro) ──
    PROTECTED_ZIP(
        id = "protected_zip",
        displayName = "Encrypted ZIP Creator",
        shortDescription = "Create AES-256 password-protected ZIP archives",
        category = ToolCategory.ARCHIVE,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_protected_zip",
        supportedExtensions = setOf("*"),
        supportsMultiInput = true
    ),
    TAR_GZ_CREATOR(
        id = "tar_gz_creator",
        displayName = "TAR & GZ Packer",
        shortDescription = "Pack files into UNIX TAR, GZ, and TAR.GZ archives",
        category = ToolCategory.ARCHIVE,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_tar_gz_creator",
        supportedExtensions = setOf("*"),
        supportsMultiInput = true
    ),
    ZIP_INSPECTOR(
        id = "zip_inspector",
        displayName = "Archive Integrity Inspector",
        shortDescription = "Inspect compression ratios, CRC32 checksums, and test archives",
        category = ToolCategory.ARCHIVE,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_zip_inspector",
        supportedExtensions = setOf("zip", "rar", "7z", "tar", "gz"),
        supportsMultiInput = false
    ),

    // ── Paid: File & Security Utilities (₹99 or Pro) ──
    HASH_CALCULATOR(
        id = "hash_calculator",
        displayName = "File Hash & Checksum Calculator",
        shortDescription = "Compute MD5, SHA-1, and SHA-256 hashes to verify file integrity",
        category = ToolCategory.FILE_UTILITIES,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_hash_calculator",
        supportedExtensions = setOf("*"),
        supportsMultiInput = false
    ),
    BATCH_RENAMER(
        id = "batch_renamer",
        displayName = "Batch File Renamer",
        shortDescription = "Rename multiple files using prefix, suffix, numbering, or replace rules",
        category = ToolCategory.FILE_UTILITIES,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_batch_renamer",
        supportedExtensions = setOf("*"),
        supportsMultiInput = true
    ),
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
    DUPLICATE_FINDER(
        id = "duplicate_finder",
        displayName = "Duplicate File Finder",
        shortDescription = "Scan storage for byte-exact duplicate files to reclaim free space",
        category = ToolCategory.FILE_UTILITIES,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_duplicate_finder",
        supportedExtensions = setOf("*"),
        supportsMultiInput = false
    ),
    FILE_SIGNATURE_INSPECTOR(
        id = "file_signature_inspector",
        displayName = "File Magic Bytes Inspector",
        shortDescription = "Examine raw magic header bytes to verify true file formats",
        category = ToolCategory.FILE_UTILITIES,
        isFreeByDefault = false,
        priceInr = 99,
        playProductId = "tool_file_signature_inspector",
        supportedExtensions = setOf("*"),
        supportsMultiInput = false
    )
}
