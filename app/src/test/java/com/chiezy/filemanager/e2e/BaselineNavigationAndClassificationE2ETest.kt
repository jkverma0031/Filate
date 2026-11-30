package com.chiezy.filemanager.e2e

import com.chiezy.filemanager.ui.navigation.AudioPlayerRoute
import com.chiezy.filemanager.ui.navigation.BrowserRoute
import com.chiezy.filemanager.ui.navigation.ImageViewerRoute
import com.chiezy.filemanager.ui.navigation.PdfViewerRoute
import com.chiezy.filemanager.ui.navigation.PremiumRoute
import com.chiezy.filemanager.ui.navigation.PrivateStorageRoute
import com.chiezy.filemanager.ui.navigation.RecentFilesRoute
import com.chiezy.filemanager.ui.navigation.SearchRoute
import com.chiezy.filemanager.ui.navigation.ThemesRoute
import com.chiezy.filemanager.ui.navigation.TrashRoute
import com.chiezy.filemanager.ui.navigation.VideoPlayerRoute
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Step 1 Baseline E2E Tests (Tier 1 & Tier 2) for R3 navigation route contracts
 * and [FileUtils] real-file classification and path safety helpers.
 */
class BaselineNavigationAndClassificationE2ETest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val json = Json { encodeDefaults = true }

    private fun <T> assertRouteRoundTrip(serializer: KSerializer<T>, route: T) {
        val encoded = json.encodeToString(serializer, route)
        val decoded = json.decodeFromString(serializer, encoded)
        assertEquals(route, decoded)
    }

    // ==========================================
    // Tier 1: @Serializable Route Round-Trips
    // ==========================================

    @Test
    fun tier1_parameterizedRoutes_jsonSerializationRoundTrips() {
        assertRouteRoundTrip(BrowserRoute.serializer(), BrowserRoute())
        assertRouteRoundTrip(
            BrowserRoute.serializer(),
            BrowserRoute(path = "/storage/emulated/0/Documents", isZip = false, categoryName = "DOCUMENTS")
        )
        assertRouteRoundTrip(
            BrowserRoute.serializer(),
            BrowserRoute(path = "/storage/emulated/0/Download/bundle.zip", isZip = true, categoryName = null)
        )
        assertRouteRoundTrip(
            ImageViewerRoute.serializer(),
            ImageViewerRoute(folderPath = "/storage/emulated/0/DCIM/Camera", startIndex = 4)
        )
        assertRouteRoundTrip(
            VideoPlayerRoute.serializer(),
            VideoPlayerRoute(filePath = "/storage/emulated/0/Movies/clip.mp4")
        )
        assertRouteRoundTrip(
            PdfViewerRoute.serializer(),
            PdfViewerRoute(filePath = "/storage/emulated/0/Documents/invoice.pdf")
        )
        assertRouteRoundTrip(
            AudioPlayerRoute.serializer(),
            AudioPlayerRoute(folderPath = "/storage/emulated/0/Music", startIndex = 2)
        )
    }

    @Test
    fun tier1_objectRoutes_jsonSerializationRoundTrips() {
        assertRouteRoundTrip(ThemesRoute.serializer(), ThemesRoute)
        assertRouteRoundTrip(PremiumRoute.serializer(), PremiumRoute)
        assertRouteRoundTrip(SearchRoute.serializer(), SearchRoute)
        assertRouteRoundTrip(RecentFilesRoute.serializer(), RecentFilesRoute)
        assertRouteRoundTrip(TrashRoute.serializer(), TrashRoute)
        assertRouteRoundTrip(PrivateStorageRoute.serializer(), PrivateStorageRoute)
    }

    @Test
    fun tier2_routes_preserveSpecialCharactersUnicodeAndBoundaryIndices() {
        val specialPath = "/storage/emulated/0/My Docs (2026)/résumé [final] & notes #1.pdf"
        assertRouteRoundTrip(PdfViewerRoute.serializer(), PdfViewerRoute(filePath = specialPath))
        assertRouteRoundTrip(VideoPlayerRoute.serializer(), VideoPlayerRoute(filePath = specialPath))
        assertRouteRoundTrip(
            ImageViewerRoute.serializer(),
            ImageViewerRoute(folderPath = "/storage/emulated/0/Photos & SVG/日本語", startIndex = 0)
        )
        assertRouteRoundTrip(
            AudioPlayerRoute.serializer(),
            AudioPlayerRoute(folderPath = "/storage/emulated/0/Music/Mix'26", startIndex = Int.MAX_VALUE)
        )
        assertRouteRoundTrip(
            BrowserRoute.serializer(),
            BrowserRoute(path = "", isZip = false, categoryName = "")
        )
    }

    // ==========================================
    // Tier 1: FileUtils Real-File Classification
    // ==========================================

    @Test
    fun tier1_fileUtils_classifiesRealFixtureFilesAcrossCategories() {
        val dir = tempFolder.newFolder("fixtures_classify")

        val png = E2EFixtures.writeFile(dir, "photo.png", E2EFixtures.validPngBytes())
        val jpg = E2EFixtures.writeFile(dir, "photo.jpg", E2EFixtures.validJpegBytes())
        val gif = E2EFixtures.writeFile(dir, "anim.gif", E2EFixtures.validGif89aBytes())
        val svg = E2EFixtures.writeFile(dir, "vector.svg", E2EFixtures.validSvgBytes())
        val webp = E2EFixtures.writeFile(dir, "pic.webp", E2EFixtures.validWebpBytes())
        val pdf = E2EFixtures.writeFile(dir, "doc.pdf", E2EFixtures.validPdfBytes())
        val docx = E2EFixtures.writeFile(dir, "letter.docx", E2EFixtures.validDocxBytes())
        val csv = E2EFixtures.writeTextFile(dir, "table.csv", E2EFixtures.validCsvText())
        val zip = E2EFixtures.writeFile(dir, "pack.zip", E2EFixtures.buildZipBytes(mapOf("a.txt" to byteArrayOf(1))))
        val tar = E2EFixtures.writeFile(dir, "pack.tar", E2EFixtures.buildTarBytes(mapOf("a.txt" to byteArrayOf(1))))
        val gz = E2EFixtures.writeFile(dir, "pack.tar.gz", E2EFixtures.buildTarGzBytes(mapOf("a.txt" to byteArrayOf(1))))
        val apk = E2EFixtures.writeFile(dir, "app.apk", E2EFixtures.validApkBytes())
        val json = E2EFixtures.writeTextFile(dir, "config.json", E2EFixtures.validJsonText())
        val xml = E2EFixtures.writeTextFile(dir, "layout.xml", E2EFixtures.validXmlText())
        val md = E2EFixtures.writeTextFile(dir, "README.md", E2EFixtures.validMarkdownText())
        val html = E2EFixtures.writeTextFile(dir, "index.html", E2EFixtures.validHtmlText())
        val mp4 = E2EFixtures.writeFile(dir, "video.mp4", byteArrayOf(0, 0, 0, 0x18))
        val mp3 = E2EFixtures.writeFile(dir, "song.mp3", byteArrayOf(0x49, 0x44, 0x33))
        val bin = E2EFixtures.writeFile(dir, "firmware.bin", E2EFixtures.validElfBinaryBytes())

        // Images
        for (img in listOf(png, jpg, gif, svg, webp)) {
            assertEquals(FileCategory.IMAGES, FileUtils.getCategory(img))
            assertTrue("${img.name} must satisfy isImage", FileUtils.isImage(img))
            assertFalse(FileUtils.isVideo(img))
            assertFalse(FileUtils.isPdf(img))
        }

        // Documents & Text
        assertEquals(FileCategory.DOCUMENTS, FileUtils.getCategory(pdf))
        assertTrue(FileUtils.isPdf(pdf))
        assertEquals(FileCategory.DOCUMENTS, FileUtils.getCategory(docx))
        assertEquals(FileCategory.DOCUMENTS, FileUtils.getCategory(csv))
        assertTrue(FileUtils.isText(json))
        assertTrue(FileUtils.isText(xml))
        assertTrue(FileUtils.isText(md))
        assertTrue(FileUtils.isText(html))

        // Video & Audio
        assertEquals(FileCategory.VIDEOS, FileUtils.getCategory(mp4))
        assertTrue(FileUtils.isVideo(mp4))
        assertEquals(FileCategory.AUDIO, FileUtils.getCategory(mp3))
        assertTrue(FileUtils.isAudio(mp3))

        // Archives & APKs
        assertEquals(FileCategory.ARCHIVES, FileUtils.getCategory(zip))
        assertTrue(FileUtils.isZip(zip))
        assertTrue(FileUtils.isZipFile(zip))
        assertEquals(FileCategory.ARCHIVES, FileUtils.getCategory(tar))
        assertFalse(FileUtils.isZip(tar))
        assertEquals(FileCategory.ARCHIVES, FileUtils.getCategory(gz))
        assertEquals(FileCategory.APKS, FileUtils.getCategory(apk))
        assertTrue(FileUtils.isApk(apk))
        assertFalse(FileUtils.isZip(apk))

        // Unknown binary
        assertEquals(FileCategory.OTHER, FileUtils.getCategory(bin))
        assertFalse(FileUtils.isText(bin))
        assertFalse(FileUtils.isImage(bin))
    }

    // ==========================================
    // Tier 2: FileUtils Edge Cases & Path Helpers
    // ==========================================

    @Test
    fun tier2_fileUtils_getExtension_handlesCaseMultiDotMissingAndHidden() {
        assertEquals("jpg", FileUtils.getExtension(File("CAMERA_001.JPG")))
        assertEquals("gz", FileUtils.getExtension(File("backup.2026.tar.gz")))
        assertEquals("", FileUtils.getExtension(File("Dockerfile")))
        assertEquals("", FileUtils.getExtension(File("trailingdot.")))
        assertEquals("nomedia", FileUtils.getExtension(File(".nomedia")))
        assertEquals("png", FileUtils.getExtension(File(".hidden.preview.PNG")))
    }

    @Test
    fun tier2_fileUtils_directoriesNamedLikeFiles_neverClassifiedAsMediaOrArchives() {
        val dir = tempFolder.newFolder("dir_trap")
        val fakePngDir = File(dir, "folder.png").apply { mkdirs() }
        val fakeZipDir = File(dir, "folder.zip").apply { mkdirs() }
        val fakePdfDir = File(dir, "folder.pdf").apply { mkdirs() }
        val fakeApkDir = File(dir, "folder.apk").apply { mkdirs() }

        for (d in listOf(fakePngDir, fakeZipDir, fakePdfDir, fakeApkDir)) {
            assertEquals(FileCategory.OTHER, FileUtils.getCategory(d))
            assertFalse(FileUtils.isImage(d))
            assertFalse(FileUtils.isVideo(d))
            assertFalse(FileUtils.isAudio(d))
            assertFalse(FileUtils.isPdf(d))
            assertFalse(FileUtils.isZip(d))
            assertFalse(FileUtils.isZipFile(d))
            assertFalse(FileUtils.isApk(d))
            assertFalse(FileUtils.isText(d))
        }
    }

    @Test
    fun tier2_fileUtils_getNonConflictingFile_handlesConflictsMultiDotAndDotfiles() {
        val dir = tempFolder.newFolder("conflict_dir")

        val first = FileUtils.getNonConflictingFile(dir, "export.pdf")
        assertEquals("export.pdf", first.name)
        first.writeBytes(E2EFixtures.validPdfBytes())

        val second = FileUtils.getNonConflictingFile(dir, "export.pdf")
        assertEquals("export (1).pdf", second.name)
        second.writeBytes(E2EFixtures.validPdfBytes())

        val third = FileUtils.getNonConflictingFile(dir, "export.pdf")
        assertEquals("export (2).pdf", third.name)

        // Multi-dot file
        val tarGz1 = FileUtils.getNonConflictingFile(dir, "logs.tar.gz").apply { createNewFile() }
        assertEquals("logs.tar.gz", tarGz1.name)
        val tarGz2 = FileUtils.getNonConflictingFile(dir, "logs.tar.gz")
        assertEquals("logs.tar (1).gz", tarGz2.name)

        // Dotfile without secondary extension
        val env1 = FileUtils.getNonConflictingFile(dir, ".env").apply { createNewFile() }
        assertEquals(".env", env1.name)
        val env2 = FileUtils.getNonConflictingFile(dir, ".env")
        assertEquals(".env (1)", env2.name)
    }

    @Test
    fun tier2_fileUtils_zipSlipAndHiddenPathSafety() {
        val target = tempFolder.newFolder("safe_extract_root")

        // Safe zip entry paths
        assertTrue(FileUtils.isZipSlipSafe(target, "readme.txt"))
        assertTrue(FileUtils.isZipSlipSafe(target, "assets/images/logo.png"))
        assertTrue(FileUtils.isZipSlipSafe(target, "a/b/../c/data.json"))

        // Unsafe zip traversal paths
        assertFalse(FileUtils.isZipSlipSafe(target, "../escape.txt"))
        assertFalse(FileUtils.isZipSlipSafe(target, "sub/../../escape.txt"))
        assertFalse(FileUtils.isZipSlipSafe(target, "/etc/passwd"))

        // Hidden path detection (Unix & Windows separators)
        assertFalse(FileUtils.isHiddenPath(""))
        assertFalse(FileUtils.isHiddenPath("   "))
        assertFalse(FileUtils.isHiddenPath("/storage/emulated/0/Documents/report.pdf"))
        assertTrue(FileUtils.isHiddenPath(".nomedia"))
        assertTrue(FileUtils.isHiddenPath("/storage/emulated/0/.thumbnails/cache.bin"))
        assertTrue(FileUtils.isHiddenPath("C:\\Users\\demo\\.secret\\notes.txt"))
    }
}
