package com.chiezy.filemanager.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Comprehensive Unit Tests for [FileUtils] covering:
 * - Tier 1: File extension extraction, FileCategory mapping, and format predicates (isImage, isVideo, etc.).
 * - Tier 2: Edge cases: empty/no extension, uppercase, multiple dots, hidden files, Zip-Slip traversal,
 *   non-conflicting name generation, and restricted paths.
 */
class FileUtilsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // ==========================================
    // Tier 1: Happy-Path & Category Mapping Tests (≥5 tests)
    // ==========================================

    @Test
    fun tier1_getExtension_standardExtensions() {
        assertEquals("jpg", FileUtils.getExtension(File("photo.jpg")))
        assertEquals("png", FileUtils.getExtension(File("screenshot.png")))
        assertEquals("mp4", FileUtils.getExtension(File("video.mp4")))
        assertEquals("mp3", FileUtils.getExtension(File("song.mp3")))
        assertEquals("pdf", FileUtils.getExtension(File("document.pdf")))
        assertEquals("zip", FileUtils.getExtension(File("archive.zip")))
        assertEquals("apk", FileUtils.getExtension(File("app.apk")))
        assertEquals("txt", FileUtils.getExtension(File("notes.txt")))
    }

    @Test
    fun tier1_getCategory_allPrimaryCategories() {
        assertEquals(FileCategory.IMAGES, FileUtils.getCategory(File("image.jpg")))
        assertEquals(FileCategory.VIDEOS, FileUtils.getCategory(File("movie.mkv")))
        assertEquals(FileCategory.AUDIO, FileUtils.getCategory(File("track.flac")))
        assertEquals(FileCategory.DOCUMENTS, FileUtils.getCategory(File("report.docx")))
        assertEquals(FileCategory.DOCUMENTS, FileUtils.getCategory(File("sheet.xlsx")))
        assertEquals(FileCategory.ARCHIVES, FileUtils.getCategory(File("backup.tar")))
        assertEquals(FileCategory.APKS, FileUtils.getCategory(File("installer.apk")))
        assertEquals(FileCategory.OTHER, FileUtils.getCategory(File("unknown.bin")))
    }

    @Test
    fun tier1_isImage_predicateSupportedFormats() {
        val supportedImages = listOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg")
        for (ext in supportedImages) {
            val file = File("test_image.$ext")
            assertTrue("Expected isImage to be true for .$ext", FileUtils.isImage(file))
        }

        // Non-images should be false
        assertFalse(FileUtils.isImage(File("video.mp4")))
        assertFalse(FileUtils.isImage(File("document.pdf")))
        assertFalse(FileUtils.isImage(File("song.mp3")))
    }

    @Test
    fun tier1_isVideo_predicateSupportedFormats() {
        val supportedVideos = listOf("mp4", "mkv", "avi", "mov", "webm", "flv", "3gp", "ts")
        for (ext in supportedVideos) {
            val file = File("sample_video.$ext")
            assertTrue("Expected isVideo to be true for .$ext", FileUtils.isVideo(file))
        }

        // Non-videos should be false
        assertFalse(FileUtils.isVideo(File("photo.png")))
        assertFalse(FileUtils.isVideo(File("archive.zip")))
    }

    @Test
    fun tier1_isAudio_isPdf_isZip_predicates() {
        // Audio
        val supportedAudio = listOf("mp3", "wav", "aac", "m4a", "flac", "ogg", "opus", "wma")
        for (ext in supportedAudio) {
            assertTrue("Expected isAudio for .$ext", FileUtils.isAudio(File("audio.$ext")))
        }

        // PDF
        assertTrue(FileUtils.isPdf(File("contract.pdf")))
        assertFalse(FileUtils.isPdf(File("contract.doc")))

        // ZIP
        assertTrue(FileUtils.isZip(File("files.zip")))
        assertTrue(FileUtils.isZipFile(File("files.zip")))
        assertFalse(FileUtils.isZip(File("files.rar")))
        assertFalse(FileUtils.isZip(File("files.7z")))
    }

    @Test
    fun tier1_isText_predicateCodeAndTextFormats() {
        val textExtensions = listOf("txt", "log", "md", "json", "xml", "html", "htm", "css", "js", "ts", "kt", "java", "py", "c", "cpp", "h")
        for (ext in textExtensions) {
            assertTrue("Expected isText for .$ext", FileUtils.isText(File("code.$ext")))
        }

        assertFalse(FileUtils.isText(File("binary.exe")))
        assertFalse(FileUtils.isText(File("picture.jpeg")))
    }

    // ==========================================
    // Tier 2: Boundary & Edge Case Tests (≥5 tests)
    // ==========================================

    @Test
    fun tier2_uppercaseAndMixedCaseExtensions() {
        val upperJpg = File("PHOTO.JPG")
        assertEquals("jpg", FileUtils.getExtension(upperJpg))
        assertTrue(FileUtils.isImage(upperJpg))
        assertEquals(FileCategory.IMAGES, FileUtils.getCategory(upperJpg))

        val mixedMp4 = File("Recording.Mp4")
        assertEquals("mp4", FileUtils.getExtension(mixedMp4))
        assertTrue(FileUtils.isVideo(mixedMp4))
        assertEquals(FileCategory.VIDEOS, FileUtils.getCategory(mixedMp4))

        val mixedZip = File("BACKUP.ZIP")
        assertEquals("zip", FileUtils.getExtension(mixedZip))
        assertTrue(FileUtils.isZip(mixedZip))
        assertEquals(FileCategory.ARCHIVES, FileUtils.getCategory(mixedZip))
    }

    @Test
    fun tier2_emptyAndMissingExtensions() {
        val noExt = File("Makefile")
        assertEquals("", FileUtils.getExtension(noExt))
        assertEquals(FileCategory.OTHER, FileUtils.getCategory(noExt))
        assertFalse(FileUtils.isImage(noExt))
        assertFalse(FileUtils.isVideo(noExt))
        assertFalse(FileUtils.isPdf(noExt))

        val dotAtEnd = File("filename.")
        assertEquals("", FileUtils.getExtension(dotAtEnd))
        assertEquals(FileCategory.OTHER, FileUtils.getCategory(dotAtEnd))
    }

    @Test
    fun tier2_multipleDotsInFilename() {
        // Tar.gz: kotlin extension is "gz"
        val tarGz = File("archive.tar.gz")
        assertEquals("gz", FileUtils.getExtension(tarGz))
        assertEquals(FileCategory.ARCHIVES, FileUtils.getCategory(tarGz))

        // Document with dots in name
        val multiDotPdf = File("monthly.financial.statement.2024.pdf")
        assertEquals("pdf", FileUtils.getExtension(multiDotPdf))
        assertEquals(FileCategory.DOCUMENTS, FileUtils.getCategory(multiDotPdf))
        assertTrue(FileUtils.isPdf(multiDotPdf))
    }

    @Test
    fun tier2_hiddenFilesHandling() {
        // Dotfile with image extension
        val hiddenPng = File(".secret_photo.png")
        assertEquals("png", FileUtils.getExtension(hiddenPng))
        assertTrue(FileUtils.isImage(hiddenPng))
        assertEquals(FileCategory.IMAGES, FileUtils.getCategory(hiddenPng))

        // Dotfile where the only dot is the prefix (e.g. .gitignore, .nomedia)
        val dotGitIgnore = File(".gitignore")
        assertEquals("gitignore", FileUtils.getExtension(dotGitIgnore))
        assertEquals(FileCategory.OTHER, FileUtils.getCategory(dotGitIgnore))

        val nomedia = File(".nomedia")
        assertEquals("nomedia", FileUtils.getExtension(nomedia))
        assertEquals(FileCategory.OTHER, FileUtils.getCategory(nomedia))
    }

    @Test
    fun tier2_directoryCategoryIsAlwaysOther() {
        val rootDir = tempFolder.newFolder("TestDirectory")
        assertEquals(FileCategory.OTHER, FileUtils.getCategory(rootDir))
        assertFalse(FileUtils.isImage(rootDir))
        assertFalse(FileUtils.isVideo(rootDir))
    }

    @Test
    fun tier2_getNonConflictingFile_resolvesUniqueNames() {
        val dir = tempFolder.newFolder("ConflictTest")

        // 1. File does not exist yet -> should return original name
        val file1 = FileUtils.getNonConflictingFile(dir, "document.pdf")
        assertEquals("document.pdf", file1.name)
        file1.createNewFile()

        // 2. File exists -> should append (1)
        val file2 = FileUtils.getNonConflictingFile(dir, "document.pdf")
        assertEquals("document (1).pdf", file2.name)
        file2.createNewFile()

        // 3. (1) exists -> should append (2)
        val file3 = FileUtils.getNonConflictingFile(dir, "document.pdf")
        assertEquals("document (2).pdf", file3.name)

        // 4. File without extension
        val noExt = FileUtils.getNonConflictingFile(dir, "README")
        assertEquals("README", noExt.name)
        noExt.createNewFile()

        val noExtDuplicate = FileUtils.getNonConflictingFile(dir, "README")
        assertEquals("README (1)", noExtDuplicate.name)
    }

    @Test
    fun tier2_zipSlipSafety_preventsPathTraversal() {
        val targetDir = tempFolder.newFolder("ExtractDir")

        // Safe relative paths
        assertTrue(FileUtils.isZipSlipSafe(targetDir, "file.txt"))
        assertTrue(FileUtils.isZipSlipSafe(targetDir, "nested/folder/file.png"))
        assertTrue(FileUtils.isZipSlipSafe(targetDir, "nested/./same.txt"))

        // Malicious traversal escaping target directory
        assertFalse(FileUtils.isZipSlipSafe(targetDir, "../outside.txt"))
        assertFalse(FileUtils.isZipSlipSafe(targetDir, "../../etc/passwd"))
        assertFalse(FileUtils.isZipSlipSafe(targetDir, "nested/../../escaped.sh"))
    }

    @Test
    fun tier2_isRestrictedPath_jvmEnvironmentReturnsFalse() {
        // In JVM unit tests, Build.VERSION.SDK_INT is 0 in AGP's mockable JAR (< Build.VERSION_CODES.R / API 30).
        // Under Android OS permissions, /Android/data and /Android/obb are only restricted on Android 11+ (API 30+).
        // On pre-Android-R (including JVM SDK_INT 0), FileUtils.isRestrictedPath correctly returns false for all paths.
        
        // Normal paths
        assertFalse(FileUtils.isRestrictedPath("/storage/emulated/0/Download"))
        assertFalse(FileUtils.isRestrictedPath("/storage/emulated/0/DCIM/Camera"))
        assertFalse(FileUtils.isRestrictedPath("/storage/emulated/0/Documents/report.pdf"))
        assertFalse(FileUtils.isRestrictedPath(""))

        // Paths containing /Android/data or /Android/obb - all invoke real FileUtils.isRestrictedPath
        assertFalse(FileUtils.isRestrictedPath("/storage/emulated/0/Android/data/com.example.app"))
        assertFalse(FileUtils.isRestrictedPath("/storage/emulated/0/Android/obb/com.example.app"))
        assertFalse(FileUtils.isRestrictedPath("C:\\Storage\\Android\\data\\com.example.app"))
        assertFalse(FileUtils.isRestrictedPath("C:\\Storage\\Android\\obb\\com.example.app"))
        assertFalse(FileUtils.isRestrictedPath("/storage/emulated/0/ANDROID/DATA/TEST"))
    }

    @Test
    fun tier2_getCategory_directoryNamedWithExtension_returnsOther() {
        // A directory named "Photos.jpg" or "Music.mp3" must still be categorized as OTHER
        val fakeImageDir = tempFolder.newFolder("Photos.jpg")
        assertEquals(FileCategory.OTHER, FileUtils.getCategory(fakeImageDir))
        assertFalse(FileUtils.isImage(fakeImageDir))

        val fakeAudioDir = tempFolder.newFolder("Albums.mp3")
        assertEquals(FileCategory.OTHER, FileUtils.getCategory(fakeAudioDir))
        assertFalse(FileUtils.isAudio(fakeAudioDir))
    }

    @Test
    fun tier2_getNonConflictingFile_multiDotAndDotfiles() {
        val dir = tempFolder.newFolder("AdvancedConflict")

        // Multi-dot filename: "archive.tar.gz" -> "archive.tar (1).gz"
        val tarGz = FileUtils.getNonConflictingFile(dir, "archive.tar.gz")
        assertEquals("archive.tar.gz", tarGz.name)
        tarGz.createNewFile()

        val tarGzConflict = FileUtils.getNonConflictingFile(dir, "archive.tar.gz")
        assertEquals("archive.tar (1).gz", tarGzConflict.name)

        // Hidden file: ".env" -> ".env (1)"
        val dotEnv = FileUtils.getNonConflictingFile(dir, ".env")
        assertEquals(".env", dotEnv.name)
        dotEnv.createNewFile()

        val dotEnvConflict = FileUtils.getNonConflictingFile(dir, ".env")
        assertEquals(".env (1)", dotEnvConflict.name)
    }

    @Test
    fun tier2_zipSlipSafety_complexRelativeTraversals() {
        val targetDir = tempFolder.newFolder("ZipExtract")

        // Root entry match
        assertTrue(FileUtils.isZipSlipSafe(targetDir, ""))
        assertTrue(FileUtils.isZipSlipSafe(targetDir, "."))

        // Deep nested paths
        assertTrue(FileUtils.isZipSlipSafe(targetDir, "dir1/dir2/dir3/file.txt"))

        // Path staying within target despite ..
        assertTrue(FileUtils.isZipSlipSafe(targetDir, "dir1/../dir2/file.txt"))

        // Path escaping target via complex traversal
        assertFalse(FileUtils.isZipSlipSafe(targetDir, "dir1/../../outside.txt"))
        assertFalse(FileUtils.isZipSlipSafe(targetDir, "../../../../../../../../etc/shadow"))
    }
}
