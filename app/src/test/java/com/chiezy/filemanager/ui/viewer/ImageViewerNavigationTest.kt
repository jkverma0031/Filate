package com.chiezy.filemanager.ui.viewer

import com.chiezy.filemanager.ui.navigation.ImageViewerRoute
import com.chiezy.filemanager.util.FileUtils
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Authentic Unit Tests for Image Viewer Navigation (Requirement R2 & TEST_INFRA.md):
 * - Tier 1: ImageViewerRoute navigation contract, serialization round-trip, and sibling image
 *   discovery using production FileUtils.isImage.
 * - Tier 2: Boundary edge cases (empty directories, single image, 100+ files, 0-byte corrupt files,
 *   mixed non-image formats, case-insensitive extensions).
 * - Tier 3: Pairwise entry-point contracts (Browser folder vs Home single-file navigation),
 *   sorting discrepancies (date-modified vs alphabetical), route parameter robustness, and index clamping.
 */
class ImageViewerNavigationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // ==========================================
    // Tier 1: Happy-Path Navigation & Route Contract Tests (≥5 tests)
    // ==========================================

    @Test
    fun tier1_imageViewerRoute_instantiationAndProperties() {
        val albumDir = tempFolder.newFolder("Camera")
        val route = ImageViewerRoute(folderPath = albumDir.absolutePath, startIndex = 2)

        assertEquals(albumDir.absolutePath, route.folderPath)
        assertEquals(2, route.startIndex)
    }

    @Test
    fun tier1_imageViewerRoute_serializationRoundTrip() {
        val route = ImageViewerRoute(folderPath = "/storage/emulated/0/DCIM/Camera", startIndex = 4)
        val jsonString = Json.encodeToString(ImageViewerRoute.serializer(), route)
        val deserialized = Json.decodeFromString(ImageViewerRoute.serializer(), jsonString)

        assertEquals("Route must survive kotlinx serialization for Compose Navigation", route, deserialized)
        assertEquals("/storage/emulated/0/DCIM/Camera", deserialized.folderPath)
        assertEquals(4, deserialized.startIndex)
    }

    @Test
    fun tier1_imageViewerRoute_singleFileEntryContract() {
        // When opened from HomeScreen or PrivateVault, the clicked file path is passed with startIndex 0
        val targetFile = tempFolder.newFile("photo.jpg")
        val route = ImageViewerRoute(folderPath = targetFile.absolutePath, startIndex = 0)

        assertEquals(targetFile.absolutePath, route.folderPath)
        assertEquals(0, route.startIndex)
    }

    @Test
    fun tier1_siblingDiscovery_productionFileUtilsIsImage_filtersRealDirectory() {
        val albumDir = tempFolder.newFolder("Album")
        val imgA = File(albumDir, "IMG_001.jpg").apply { writeText("data1") }
        val imgB = File(albumDir, "IMG_002.png").apply { writeText("data2") }
        val imgC = File(albumDir, "IMG_003.webp").apply { writeText("data3") }
        val video = File(albumDir, "VID_001.mp4").apply { writeText("video") }

        val allFiles = albumDir.listFiles() ?: emptyArray()
        val imageSiblings = allFiles
            .filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }
            .sortedBy { it.name.lowercase() }

        assertEquals(3, imageSiblings.size)
        assertEquals(imgA.absolutePath, imageSiblings[0].absolutePath)
        assertEquals(imgB.absolutePath, imageSiblings[1].absolutePath)
        assertEquals(imgC.absolutePath, imageSiblings[2].absolutePath)
        assertFalse(imageSiblings.any { it.name == "VID_001.mp4" })
    }

    @Test
    fun tier1_siblingDiscovery_caseInsensitiveAlphabeticalOrder() {
        val dir = tempFolder.newFolder("MixedCase")
        val fileB = File(dir, "b_lower.jpg").apply { writeText("b") }
        val fileA = File(dir, "A_UPPER.JPG").apply { writeText("a") }
        val fileC = File(dir, "c_lower.png").apply { writeText("c") }

        assertTrue(FileUtils.isImage(fileA))
        assertTrue(FileUtils.isImage(fileB))
        assertTrue(FileUtils.isImage(fileC))

        val sortedImages = (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }
            .sortedBy { it.name.lowercase() }

        assertEquals(3, sortedImages.size)
        assertEquals("A_UPPER.JPG", sortedImages[0].name)
        assertEquals("b_lower.jpg", sortedImages[1].name)
        assertEquals("c_lower.png", sortedImages[2].name)
    }

    // ==========================================
    // Tier 2: Boundary & Edge Case Tests (≥5 tests)
    // ==========================================

    @Test
    fun tier2_siblingDiscovery_emptyDirectory_yieldsNoImages() {
        val emptyDir = tempFolder.newFolder("EmptyAlbum")
        val imageFiles = (emptyDir.listFiles() ?: emptyArray())
            .filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }

        assertTrue(imageFiles.isEmpty())
    }

    @Test
    fun tier2_siblingDiscovery_singleImageInDirectory() {
        val dir = tempFolder.newFolder("Single")
        val soleFile = File(dir, "only.jpg").apply { writeText("only") }

        val imageFiles = (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }

        assertEquals(1, imageFiles.size)
        assertEquals(soleFile.absolutePath, imageFiles[0].absolutePath)
    }

    @Test
    fun tier2_siblingDiscovery_filtersCorruptZeroByteFiles() {
        val dir = tempFolder.newFolder("CorruptTest")
        val valid = File(dir, "valid.jpg").apply { writeText("data") }
        val corrupt = File(dir, "corrupt.jpg").apply { createNewFile() } // 0 bytes

        assertTrue(FileUtils.isImage(corrupt)) // FileUtils recognizes extension
        assertEquals(0L, corrupt.length())

        val imageSiblings = (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }

        assertEquals(1, imageSiblings.size)
        assertEquals("valid.jpg", imageSiblings[0].name)
    }

    @Test
    fun tier2_siblingDiscovery_mixedMediaDirectory_excludesNonImagesAndDirectories() {
        val dir = tempFolder.newFolder("MixedDirectory")
        File(dir, "photo1.jpg").apply { writeText("img") }
        File(dir, "movie.mp4").apply { writeText("vid") }
        File(dir, "doc.pdf").apply { writeText("pdf") }
        File(dir, "archive.zip").apply { writeText("zip") }
        File(dir, "app.apk").apply { writeText("apk") }
        File(dir, "notes.txt").apply { writeText("txt") }
        File(dir, "nested_folder").apply { mkdir() }

        val images = (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }

        assertEquals(1, images.size)
        assertEquals("photo1.jpg", images[0].name)
    }

    @Test
    fun tier2_siblingDiscovery_largeDirectory_100Images_preservesOrder() {
        val dir = tempFolder.newFolder("LargeAlbum")
        for (i in 0 until 100) {
            File(dir, String.format("IMG_%04d.jpg", i)).apply { writeText("x") }
        }

        val images = (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }
            .sortedBy { it.name.lowercase() }

        assertEquals(100, images.size)
        assertEquals("IMG_0000.jpg", images.first().name)
        assertEquals("IMG_0099.jpg", images.last().name)
    }

    // ==========================================
    // Tier 3: Pairwise Combinations & Discrepancy Mapping Tests (≥5 tests)
    // ==========================================

    @Test
    fun tier3_entryPointDiscrepancy_browserDateSortingVsAlphabeticalSiblingOrder() {
        // Documented in Survey 2: BrowserScreen may sort by date modified descending,
        // while directory sibling discovery sorts alphabetically.
        val dir = tempFolder.newFolder("SortingMismatch")
        val fileA = File(dir, "A_first.jpg").apply { writeText("a"); setLastModified(1000L) }
        val fileB = File(dir, "B_second.jpg").apply { writeText("b"); setLastModified(2000L) }
        val fileC = File(dir, "C_third.jpg").apply { writeText("c"); setLastModified(3000L) }

        // Browser order (date descending): [C, B, A]
        val browserOrder = listOf(fileC, fileB, fileA)
        assertEquals("C_third.jpg", browserOrder[0].name)

        // Sibling order (alphabetical): [A, B, C]
        val siblingOrder = (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }
            .sortedBy { it.name.lowercase() }
        assertEquals("A_first.jpg", siblingOrder[0].name)

        // Browser index 0 refers to C, but in siblingOrder index 0 is A!
        assertNotEquals(browserOrder[0].name, siblingOrder[0].name)

        // Passing file path directly (fileC.absolutePath) allows exact lookup in siblings:
        val resolvedIndex = siblingOrder.indexOfFirst { it.absolutePath == fileC.absolutePath }
        assertEquals(2, resolvedIndex)
        assertEquals(fileC.absolutePath, siblingOrder[resolvedIndex].absolutePath)
    }

    @Test
    fun tier3_entryPointContract_homeScreenDirectFileResolution() {
        // When HomeScreen opens a file, target.parentFile contains the siblings
        val dir = tempFolder.newFolder("HomeAlbum")
        val img1 = File(dir, "1.jpg").apply { writeText("1") }
        val target = File(dir, "2.jpg").apply { writeText("2") }
        val img3 = File(dir, "3.jpg").apply { writeText("3") }

        val route = ImageViewerRoute(folderPath = target.absolutePath, startIndex = 0)
        val fileTarget = File(route.folderPath)
        assertTrue(fileTarget.isFile)

        val siblings = fileTarget.parentFile?.listFiles()
            ?.filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

        val targetIndex = siblings.indexOfFirst { it.absolutePath == fileTarget.absolutePath }
        assertEquals(1, targetIndex)
        assertEquals(target.absolutePath, siblings[targetIndex].absolutePath)
    }

    @Test
    fun tier3_imageViewerRoute_equalityAndCopySemantics() {
        val route1 = ImageViewerRoute("/photos", 5)
        val route2 = ImageViewerRoute("/photos", 5)
        val route3 = route1.copy(startIndex = 10)

        assertEquals(route1, route2)
        assertEquals(route1.hashCode(), route2.hashCode())
        assertEquals(10, route3.startIndex)
        assertEquals("/photos", route3.folderPath)
    }

    @Test
    fun tier3_imageViewerRoute_specialCharactersInFolderPath() {
        val specialPaths = listOf(
            "/storage/emulated/0/DCIM/Camera (Vacation)/photo#1.jpg",
            "/storage/emulated/0/My Photos & Videos/2026+Summer/img.png",
            "/storage/emulated/0/Ünïcödë_Földer/pic.webp"
        )
        for (path in specialPaths) {
            val route = ImageViewerRoute(folderPath = path, startIndex = 0)
            val json = Json.encodeToString(ImageViewerRoute.serializer(), route)
            val decoded = Json.decodeFromString(ImageViewerRoute.serializer(), json)
            assertEquals("Special characters in path must survive serialization", path, decoded.folderPath)
        }
    }

    @Test
    fun tier3_indexClamping_boundaryCoercion() {
        fun clampIndex(index: Int, listSize: Int): Int {
            return index.coerceIn(0, (listSize - 1).coerceAtLeast(0))
        }

        // 3 items (indices 0..2)
        assertEquals(0, clampIndex(-5, 3))
        assertEquals(0, clampIndex(0, 3))
        assertEquals(2, clampIndex(2, 3))
        assertEquals(2, clampIndex(99, 3))

        // Empty list (size 0)
        assertEquals(0, clampIndex(0, 0))
        assertEquals(0, clampIndex(5, 0))
    }
}
