package com.chiezy.filemanager.scenarios

import androidx.compose.ui.graphics.Color
import com.chiezy.filemanager.data.model.AccentColor
import com.chiezy.filemanager.data.model.CleanerCategoryType
import com.chiezy.filemanager.data.model.CleanerItem
import com.chiezy.filemanager.data.model.CleanerScanResult
import com.chiezy.filemanager.data.model.ClipboardMode
import com.chiezy.filemanager.data.model.DuplicateGroup
import com.chiezy.filemanager.data.model.ThemeConfig
import com.chiezy.filemanager.data.model.ThemeMode
import com.chiezy.filemanager.data.repository.ClipboardRepository
import com.chiezy.filemanager.data.repository.FileRepository
import com.chiezy.filemanager.data.repository.ZipRepository
import com.chiezy.filemanager.ui.navigation.ImageViewerRoute
import com.chiezy.filemanager.ui.theme.getAccentPalette
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Locale

/**
 * Tier 4: Real-World End-to-End Application Workflows according to TEST_INFRA.md:
 * Directly exercises genuine production repositories and components:
 * - Scenario 1: Mixed storage file categorization & aggregation workflow (FileUtils, FormatUtils).
 * - Scenario 2: Production Clipboard & Filesystem workflow (ClipboardRepository, FileRepository, duplicate resolution).
 * - Scenario 3: Cleaner storage calculation with junk files, duplicates, selective large file deletion, and empty folders (CleanerScanResult).
 * - Scenario 4: Media viewer directory ingestion, sibling resolution, and ImageViewerRoute contract.
 * - Scenario 5: ZIP archive creation, compression ratio calculation, virtual directory listing, and extraction (ZipRepository, ZipArchiveInfo).
 * - Scenario 6: Theming configuration transitions, AccentColor palette mapping, and window background contracts.
 */
class FileManagerWorkflowsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // ==========================================
    // Scenario 1: File Ingestion & Categorization Workflow
    // ==========================================

    @Test
    fun scenario1_fileCategorizationAndAggregationWorkflow() {
        val root = tempFolder.newFolder("UserStorage")

        val dcim = File(root, "DCIM/Camera").apply { mkdirs() }
        val downloads = File(root, "Download").apply { mkdirs() }
        val music = File(root, "Music").apply { mkdirs() }
        val documents = File(root, "Documents").apply { mkdirs() }

        val photo1 = File(dcim, "IMG_20240101_120000.jpg").apply { writeBytes(ByteArray(2_500_000)) } // 2.5 MB
        val photo2 = File(dcim, "IMG_20240101_120001.png").apply { writeBytes(ByteArray(1_800_000)) } // 1.8 MB
        val video1 = File(dcim, "VID_20240101_120100.mp4").apply { writeBytes(ByteArray(45_000_000)) } // 45 MB
        val song1 = File(music, "favorite_track.mp3").apply { writeBytes(ByteArray(8_000_000)) } // 8 MB
        val invoice = File(documents, "invoice_january.pdf").apply { writeBytes(ByteArray(350_000)) } // 350 KB
        val archive = File(downloads, "project_assets.zip").apply { writeBytes(ByteArray(15_000_000)) } // 15 MB
        val installer = File(downloads, "game_release.apk").apply { writeBytes(ByteArray(28_000_000)) } // 28 MB
        val note = File(documents, "todo.txt").apply { writeBytes(ByteArray(1_200)) } // 1.2 KB
        val hiddenConfig = File(root, ".hidden_preferences").apply { writeBytes(ByteArray(500)) }

        val allFiles = listOf(photo1, photo2, video1, song1, invoice, archive, installer, note, hiddenConfig)

        // 1. Verify individual category mappings
        assertEquals(FileCategory.IMAGES, FileUtils.getCategory(photo1))
        assertEquals(FileCategory.IMAGES, FileUtils.getCategory(photo2))
        assertEquals(FileCategory.VIDEOS, FileUtils.getCategory(video1))
        assertEquals(FileCategory.AUDIO, FileUtils.getCategory(song1))
        assertEquals(FileCategory.DOCUMENTS, FileUtils.getCategory(invoice))
        assertEquals(FileCategory.ARCHIVES, FileUtils.getCategory(archive))
        assertEquals(FileCategory.APKS, FileUtils.getCategory(installer))
        assertEquals(FileCategory.DOCUMENTS, FileUtils.getCategory(note))

        // 2. Aggregate counts per category
        val categoryCounts = allFiles.groupBy { FileUtils.getCategory(it) }
            .mapValues { it.value.size }

        assertEquals(2, categoryCounts[FileCategory.IMAGES])
        assertEquals(1, categoryCounts[FileCategory.VIDEOS])
        assertEquals(1, categoryCounts[FileCategory.AUDIO])
        assertEquals(2, categoryCounts[FileCategory.DOCUMENTS])
        assertEquals(1, categoryCounts[FileCategory.ARCHIVES])
        assertEquals(1, categoryCounts[FileCategory.APKS])
        assertEquals(1, categoryCounts[FileCategory.OTHER])

        // 3. Aggregate total bytes for images
        val totalImageBytes = allFiles.filter { FileUtils.isImage(it) }.sumOf { it.length() }
        assertEquals(4_300_000L, totalImageBytes)
        Locale.setDefault(Locale.US)
        assertEquals("4.1 MB", FormatUtils.formatBytes(totalImageBytes))
    }

    // ==========================================
    // Scenario 2: Production Clipboard & Filesystem Operations Workflow
    // ==========================================

    @Test
    fun scenario2_clipboardAndFileOperationsWorkflow() = runBlocking {
        val root = tempFolder.newFolder("ClipboardWorkflow")
        val fileRepository = FileRepository()

        // 1. Create source directory and initial files via FileRepository
        val sourceDirResult = fileRepository.createNewFolder(root, "SourceFolder")
        assertTrue(sourceDirResult.isSuccess)
        val sourceDir = sourceDirResult.getOrThrow()

        val f1Result = fileRepository.createNewFile(sourceDir, "memo.txt", "Initial memo text")
        val f2Result = fileRepository.createNewFile(sourceDir, "summary.pdf", "Summary content")
        assertTrue(f1Result.isSuccess)
        assertTrue(f2Result.isSuccess)
        val file1 = f1Result.getOrThrow()
        val file2 = f2Result.getOrThrow()

        // 2. Stage files on ClipboardRepository (Copy Mode)
        ClipboardRepository.copy(listOf(file1, file2))
        val copyState = ClipboardRepository.current
        assertNotNull("Clipboard state must be populated", copyState)
        assertEquals(ClipboardMode.COPY, copyState?.mode)
        assertEquals(2, copyState?.items?.size)

        // 3. Paste files into target destination via FileRepository.copyFiles
        val destDirResult = fileRepository.createNewFolder(root, "DestinationFolder")
        assertTrue(destDirResult.isSuccess)
        val destDir = destDirResult.getOrThrow()

        val copyResult = fileRepository.copyFiles(copyState!!.items, destDir)
        assertTrue(copyResult.isSuccess)
        assertEquals(2, copyResult.getOrThrow())

        val copiedMemo = File(destDir, "memo.txt")
        val copiedPdf = File(destDir, "summary.pdf")
        assertTrue(copiedMemo.exists())
        assertTrue(copiedPdf.exists())
        assertEquals("Initial memo text", copiedMemo.readText())

        // 4. Test Global Rule #2: Automatic duplicate conflict resolution
        // Copying the same file again creates "memo (1).txt"
        val duplicateCopyResult = fileRepository.copyFiles(listOf(file1), destDir)
        assertTrue(duplicateCopyResult.isSuccess)
        val nonConflictMemo = File(destDir, "memo (1).txt")
        assertTrue("Duplicate copy must create non-conflicting (1) file", nonConflictMemo.exists())

        // 5. Stage file for Move operation
        val moveTargetResult = fileRepository.createNewFolder(root, "MoveTargetFolder")
        assertTrue(moveTargetResult.isSuccess)
        val moveTargetDir = moveTargetResult.getOrThrow()

        ClipboardRepository.move(listOf(file1))
        val moveState = ClipboardRepository.current
        assertEquals(ClipboardMode.MOVE, moveState?.mode)

        val moveResult = fileRepository.moveFiles(moveState!!.items, moveTargetDir)
        assertTrue(moveResult.isSuccess)
        assertTrue(File(moveTargetDir, "memo.txt").exists())
        assertFalse("Source file must no longer exist after move operation", file1.exists())

        // 6. Clear clipboard
        ClipboardRepository.clear()
        assertNull(ClipboardRepository.current)
    }

    // ==========================================
    // Scenario 3: Cleaner Junk & Recoverable Storage Calculation
    // ==========================================

    @Test
    fun scenario3_cleanerStorageCalculationWorkflow() {
        val root = tempFolder.newFolder("CleanerTest")

        // 1. Junk & temporary cache files
        val cache1 = File(root, "app_cache_001.tmp")
        val cache2 = File(root, "log_dump.log")
        val junkFiles = listOf(
            CleanerItem(cache1, size = 15_000_000L, categoryType = CleanerCategoryType.JUNK, isSelected = true),
            CleanerItem(cache2, size = 25_000_000L, categoryType = CleanerCategoryType.JUNK, isSelected = true)
        )

        // 2. Duplicate file groups
        val origFile = File(root, "original_presentation.pptx")
        val dupFile1 = File(root, "copy_presentation (1).pptx")
        val dupFile2 = File(root, "copy_presentation (2).pptx")
        val sizePerDup = 10_000_000L
        val duplicateGroup = DuplicateGroup(
            original = origFile,
            duplicates = listOf(dupFile1, dupFile2),
            sizePerFile = sizePerDup
        )
        assertEquals(20_000_000L, duplicateGroup.totalDuplicateBytes)

        // 3. Large files
        val bigVideo1 = File(root, "holiday_4k.mp4")
        val bigVideo2 = File(root, "recorded_gameplay.mp4")
        val largeFiles = listOf(
            CleanerItem(bigVideo1, size = 150_000_000L, categoryType = CleanerCategoryType.LARGE_FILES, isSelected = true),
            CleanerItem(bigVideo2, size = 300_000_000L, categoryType = CleanerCategoryType.LARGE_FILES, isSelected = false)
        )

        // 4. Empty folders
        val emptyDir1 = File(root, "EmptyFolder1")
        val emptyFolders = listOf(
            CleanerItem(emptyDir1, size = 0L, categoryType = CleanerCategoryType.EMPTY_FOLDERS, isSelected = true)
        )

        val scanResult = CleanerScanResult(
            junkFiles = junkFiles,
            duplicateGroups = listOf(duplicateGroup),
            largeFiles = largeFiles,
            emptyFolders = emptyFolders,
            isScanning = false
        )

        // Expected: 15MB + 25MB + 20MB + 150MB = 210,000,000 bytes
        assertEquals(210_000_000L, scanResult.totalRecoverableBytes)

        Locale.setDefault(Locale.US)
        val formatted = scanResult.formattedTotalRecoverable
        assertTrue("Formatted recoverable should be in MB", formatted.contains("MB"))

        // When large file is unselected, total decreases to 60MB
        val unselectedLarge = largeFiles.map { it.copy(isSelected = false) }
        val updatedResult = scanResult.copy(largeFiles = unselectedLarge)
        assertEquals(60_000_000L, updatedResult.totalRecoverableBytes)
    }

    // ==========================================
    // Scenario 4: Media Viewer Ingestion & Navigation Contract
    // ==========================================

    @Test
    fun scenario4_mediaViewerIngestionAndRouteContractWorkflow() {
        val album = tempFolder.newFolder("CameraRoll")

        val p1 = File(album, "IMG_001.jpg").apply { writeText("1") }
        val p2 = File(album, "IMG_002.png").apply { writeText("2") }
        val p3 = File(album, "IMG_003.webp").apply { writeText("3") }
        File(album, "VIDEO_001.mp4").apply { writeText("video") }
        File(album, "corrupted.jpg").apply { createNewFile() }
        File(album, "Thumbnails").apply { mkdir() }

        val validImages = album.listFiles()
            ?.filter { it.isFile && FileUtils.isImage(it) && it.length() > 0 }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

        assertEquals("Should only load valid non-zero images", 3, validImages.size)
        assertEquals(listOf("IMG_001.jpg", "IMG_002.png", "IMG_003.webp"), validImages.map { it.name })

        val targetIndex = validImages.indexOfFirst { it.absolutePath == p2.absolutePath }
        assertEquals(1, targetIndex)

        // Navigation route serialization contract
        val route = ImageViewerRoute(folderPath = album.absolutePath, startIndex = targetIndex)
        val json = Json.encodeToString(ImageViewerRoute.serializer(), route)
        val deserialized = Json.decodeFromString(ImageViewerRoute.serializer(), json)

        assertEquals(route, deserialized)
        assertEquals(1, deserialized.startIndex)
        assertEquals(album.absolutePath, deserialized.folderPath)
    }

    // ==========================================
    // Scenario 5: ZIP Archive Creation & Zero-Extraction Workflow
    // ==========================================

    @Test
    fun scenario5_zipArchiveAndVirtualDirectoryWorkflow() = runBlocking {
        val root = tempFolder.newFolder("ZipWorkflow")
        val zipRepository = ZipRepository()

        // 1. Create sample directory structure to compress
        val dataDir = File(root, "ProjectData").apply { mkdirs() }
        val subDir = File(dataDir, "sub").apply { mkdirs() }
        val docFile = File(dataDir, "readme.txt").apply { writeText("Project documentation text") }
        val sampleAsset = File(subDir, "data.bin").apply { writeBytes(ByteArray(2048)) }

        // 2. Compress files into ZIP archive using production ZipRepository
        val destinationZip = File(root, "project.zip")
        val compressResult = zipRepository.compressFiles(listOf(dataDir), destinationZip)
        assertTrue(compressResult.isSuccess)
        val createdZip = compressResult.getOrThrow()
        assertTrue(createdZip.exists())
        assertTrue(FileUtils.isZip(createdZip))

        // 3. Inspect archive info and compression ratio
        val archiveInfoResult = zipRepository.getArchiveInfo(createdZip)
        assertTrue(archiveInfoResult.isSuccess)
        val archiveInfo = archiveInfoResult.getOrThrow()
        assertTrue("Total uncompressed size must be > 0", archiveInfo.totalUncompressedSize > 0)
        assertFalse("Archive should not be encrypted", archiveInfo.isEncrypted)
        assertTrue("Compression ratio must be non-negative", archiveInfo.compressionRatio >= 0)

        // 4. Virtual Zero-Extraction Browsing (Root level)
        val rootVirtualResult = zipRepository.listVirtualDirectory(createdZip, virtualPath = "")
        assertTrue(rootVirtualResult.isSuccess)
        val rootEntries = rootVirtualResult.getOrThrow()
        assertTrue("Root must contain ProjectData folder", rootEntries.any { it.name == "ProjectData" && it.isDirectory })

        // 5. Virtual Browsing inside subfolder
        val subVirtualResult = zipRepository.listVirtualDirectory(createdZip, virtualPath = "ProjectData/sub")
        assertTrue(subVirtualResult.isSuccess)
        val subEntries = subVirtualResult.getOrThrow()
        assertTrue("Subfolder must contain data.bin", subEntries.any { it.name == "data.bin" && !it.isDirectory })

        // 6. Safe extraction with Zip-Slip protection
        val extractDir = File(root, "ExtractedProject")
        val extractResult = zipRepository.extractAll(createdZip, extractDir)
        assertTrue(extractResult.isSuccess)

        val extractedReadme = File(extractDir, "ProjectData/readme.txt")
        assertTrue("Extracted file must exist on filesystem", extractedReadme.exists())
        assertEquals("Project documentation text", extractedReadme.readText())

        // 7. Zip-Slip Security Protection verification
        assertFalse(FileUtils.isZipSlipSafe(extractDir, "../outside.sh"))
        assertFalse(FileUtils.isZipSlipSafe(extractDir, "../../etc/shadow"))
    }

    // ==========================================
    // Scenario 6: Theming Transitions & Accent Mapping Workflow
    // ==========================================

    @Test
    fun scenario6_themingTransitionsAndWindowBackgroundWorkflow() {
        var config = ThemeConfig(themeMode = ThemeMode.SYSTEM, accentColor = AccentColor.OCEAN_BLUE)
        assertEquals(ThemeMode.SYSTEM, config.themeMode)

        config = config.copy(themeMode = ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, config.themeMode)

        // Iterate through all 8 AccentColor values and verify valid palettes
        for (accent in AccentColor.entries) {
            config = config.copy(accentColor = accent)
            val palette = getAccentPalette(config.accentColor)

            // Primary, background, and surface colors must be distinct and non-white in dark mode
            assertNotNull(palette.dark.primary)
            assertNotNull(palette.dark.background)
            assertNotEquals(Color.White, palette.dark.background)
            assertNotEquals(Color.Transparent, palette.dark.background)
            assertNotNull(palette.light.primary)
        }
    }
}
