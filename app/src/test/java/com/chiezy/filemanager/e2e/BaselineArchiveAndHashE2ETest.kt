package com.chiezy.filemanager.e2e

import com.chiezy.filemanager.data.repository.ZipRepository
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.HashUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Step 1 Baseline E2E Tests (Tier 1 & Tier 2) for existing R1 archive and hashing contracts:
 * - [ZipRepository]: unencrypted & AES-256 encrypted compress, info, virtual listing,
 *   single-entry streaming, full/selective extraction, wrong-password rejection,
 *   Zip-Slip path traversal rejection, empty/nested directories, non-conflicting output.
 * - [HashUtils]: SHA-256 determinism, empty file, multi-KB binary buffer boundary,
 *   single-byte sensitivity, and salted PIN hashing.
 */
class BaselineArchiveAndHashE2ETest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val zipRepository = ZipRepository()

    private fun oracleSha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    // ==========================================
    // Tier 1: ZipRepository Happy-Path E2E
    // ==========================================

    @Test
    fun tier1_unencryptedArchive_compressInspectListStreamAndExtract_roundTripsRealFiles() = runBlocking {
        val work = tempFolder.newFolder("plain_zip")
        val srcDir = File(work, "bundle").apply { mkdirs() }
        val imgFile = E2EFixtures.writeFile(srcDir, "icon.png", E2EFixtures.validPngBytes())
        val docFile = E2EFixtures.writeFile(File(srcDir, "docs"), "manual.pdf", E2EFixtures.validPdfBytes("Manual"))
        val jsonFile = E2EFixtures.writeTextFile(File(srcDir, "docs/meta"), "manifest.json", E2EFixtures.validJsonText())

        val targetZip = File(work, "archive.zip")
        val compressResult = zipRepository.compressFiles(listOf(srcDir), targetZip)
        assertTrue("compressFiles should succeed", compressResult.isSuccess)
        val zipFile = compressResult.getOrThrow()
        assertEquals(targetZip.absolutePath, zipFile.absolutePath)
        assertTrue(zipFile.exists() && zipFile.length() > 0L)
        assertFalse(zipRepository.isZipEncrypted(zipFile))

        val info = zipRepository.getArchiveInfo(zipFile).getOrThrow()
        assertFalse(info.isEncrypted)
        assertTrue(info.totalEntries >= 3)
        assertEquals(
            imgFile.length() + docFile.length() + jsonFile.length(),
            info.totalUncompressedSize
        )

        // Virtual browsing at root -> "bundle" directory
        val rootEntries = zipRepository.listVirtualDirectory(zipFile, "").getOrThrow()
        assertEquals(1, rootEntries.size)
        assertEquals("bundle", rootEntries.first().name)
        assertTrue(rootEntries.first().isDirectory)

        // Virtual browsing inside "bundle" -> folder "docs" + file "icon.png"
        val bundleEntries = zipRepository.listVirtualDirectory(zipFile, "bundle").getOrThrow()
        assertEquals(listOf("docs", "icon.png"), bundleEntries.map { it.name })
        assertTrue(bundleEntries[0].isDirectory)
        assertFalse(bundleEntries[1].isDirectory)
        assertEquals(FileCategory.IMAGES, bundleEntries[1].category)

        // Virtual browsing inside "bundle/docs/meta" -> "manifest.json"
        val metaEntries = zipRepository.listVirtualDirectory(zipFile, "bundle/docs/meta").getOrThrow()
        assertEquals(1, metaEntries.size)
        assertEquals("manifest.json", metaEntries.first().name)
        assertEquals(FileCategory.DOCUMENTS, metaEntries.first().category)

        // Stream single entry without unpacking
        val streamedBytes = zipRepository.getEntryInputStream(zipFile, "bundle/icon.png")?.use { it.readBytes() }
        assertNotNull("getEntryInputStream should return stream for valid entry", streamedBytes)
        assertArrayEquals(E2EFixtures.validPngBytes(), streamedBytes)

        // Full extraction and byte-exact verification
        val extractDir = File(work, "extracted")
        assertTrue(zipRepository.extractAll(zipFile, extractDir).isSuccess)
        assertArrayEquals(E2EFixtures.validPngBytes(), File(extractDir, "bundle/icon.png").readBytes())
        assertArrayEquals(E2EFixtures.validPdfBytes("Manual"), File(extractDir, "bundle/docs/manual.pdf").readBytes())
        assertEquals(E2EFixtures.validJsonText(), File(extractDir, "bundle/docs/meta/manifest.json").readText())
    }

    @Test
    fun tier1_selectiveExtractEntries_extractsOnlyRequestedEntries() = runBlocking {
        val work = tempFolder.newFolder("selective")
        val f1 = E2EFixtures.writeTextFile(work, "notes.md", E2EFixtures.validMarkdownText())
        val f2 = E2EFixtures.writeTextFile(work, "data.csv", E2EFixtures.validCsvText())
        val f3 = E2EFixtures.writeFile(work, "clip.ts", E2EFixtures.validMpegTsBytes())

        val zipFile = zipRepository.compressFiles(listOf(f1, f2, f3), File(work, "mix.zip")).getOrThrow()

        val outDir = File(work, "partial_out")
        val extractResult = zipRepository.extractEntries(zipFile, listOf("notes.md", "data.csv"), outDir)
        assertTrue(extractResult.isSuccess)
        assertTrue(File(outDir, "notes.md").exists())
        assertTrue(File(outDir, "data.csv").exists())
        assertFalse("Unrequested entry must not be extracted", File(outDir, "clip.ts").exists())
        assertEquals(E2EFixtures.validCsvText(), File(outDir, "data.csv").readText())
    }

    @Test
    fun tier1_aes256EncryptedArchive_compressInspectStreamAndExtractWithCorrectPassword() = runBlocking {
        val work = tempFolder.newFolder("aes_zip")
        val secretFile = E2EFixtures.writeTextFile(work, "credentials.json", E2EFixtures.validJsonText())
        val binaryBlob = E2EFixtures.writeFile(work, "payload.bin", E2EFixtures.validElfBinaryBytes(512))
        val password = "Strong!Pass#2026"

        val zipFile = zipRepository.compressFiles(
            sourceFiles = listOf(secretFile, binaryBlob),
            destinationZip = File(work, "vault.zip"),
            password = password
        ).getOrThrow()

        assertTrue("Archive should be detected as encrypted", zipRepository.isZipEncrypted(zipFile))
        val info = zipRepository.getArchiveInfo(zipFile, password).getOrThrow()
        assertTrue(info.isEncrypted)
        assertEquals(2, info.totalEntries)

        val entries = zipRepository.listVirtualDirectory(zipFile, "", password).getOrThrow()
        assertEquals(2, entries.size)
        assertTrue(entries.all { it.isEncrypted })

        // Stream single encrypted entry with correct password
        val streamedJson = zipRepository.getEntryInputStream(zipFile, "credentials.json", password)
            ?.use { it.readBytes().toString(Charsets.UTF_8) }
        assertEquals(E2EFixtures.validJsonText(), streamedJson)

        // Extract all with correct password
        val outDir = File(work, "decrypted")
        assertTrue(zipRepository.extractAll(zipFile, outDir, password).isSuccess)
        assertEquals(E2EFixtures.validJsonText(), File(outDir, "credentials.json").readText())
        assertArrayEquals(E2EFixtures.validElfBinaryBytes(512), File(outDir, "payload.bin").readBytes())
    }

    // ==========================================
    // Tier 2: ZipRepository Boundary, Security & Error Handling
    // ==========================================

    @Test
    fun tier2_encryptedArchive_wrongOrMissingPasswordRejected() = runBlocking {
        val work = tempFolder.newFolder("wrong_pw")
        val secret = E2EFixtures.writeTextFile(work, "secret.txt", "Top secret offline payload")
        val zipFile = zipRepository.compressFiles(listOf(secret), File(work, "locked.zip"), "CorrectPass99").getOrThrow()

        val outWrong = File(work, "out_wrong")
        val wrongExtract = zipRepository.extractAll(zipFile, outWrong, "WrongPass00")
        assertTrue("Wrong password must fail extractAll", wrongExtract.isFailure)
        assertFalse(
            "Plaintext must not appear on disk after wrong password",
            File(outWrong, "secret.txt").takeIf { it.exists() }?.readText() == "Top secret offline payload"
        )

        val outEmpty = File(work, "out_empty")
        val missingExtract = zipRepository.extractAll(zipFile, outEmpty, password = null)
        assertTrue("Missing password must fail extractAll", missingExtract.isFailure)

        val wrongSelective = zipRepository.extractEntries(zipFile, listOf("secret.txt"), File(work, "out_sel"), "Bad")
        assertTrue("Wrong password must fail extractEntries", wrongSelective.isFailure)

        // Streaming with wrong password must either return null or fail when reading
        val wrongStreamBytes = runCatching {
            zipRepository.getEntryInputStream(zipFile, "secret.txt", "Bad")?.use { it.readBytes() }
        }.getOrNull()
        assertNotEquals(
            "Streaming with wrong password must never expose plaintext",
            "Top secret offline payload",
            wrongStreamBytes?.toString(Charsets.UTF_8)
        )
    }

    @Test
    fun tier2_zipSlipMaliciousEntries_rejectedInExtractAllExtractEntriesAndVirtualListing() = runBlocking {
        val work = tempFolder.newFolder("zip_slip")
        val maliciousZip = File(work, "evil.zip")
        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("safe/ok.txt"))
            zos.write("ok".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("../escaped.txt"))
            zos.write("pwned".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("nested/../../also_escaped.txt"))
            zos.write("pwned2".toByteArray())
            zos.closeEntry()
        }

        // Virtual listing filters out traversal entries while keeping safe entries
        val listed = zipRepository.listVirtualDirectory(maliciousZip, "").getOrThrow()
        assertFalse(listed.any { it.name.contains("..") })
        assertTrue(listed.any { it.name == "safe" && it.isDirectory })

        val extractDir = File(work, "sandbox/extract")
        val extractAllResult = zipRepository.extractAll(maliciousZip, extractDir)
        assertTrue("extractAll must fail on Zip-Slip entry", extractAllResult.isFailure)
        assertTrue(
            "Failure exception must be SecurityException",
            extractAllResult.exceptionOrNull() is SecurityException
        )
        assertFalse("Escaped file must not exist outside targetDir", File(work, "sandbox/escaped.txt").exists())
        assertFalse("Escaped file must not exist at work root", File(work, "also_escaped.txt").exists())

        val selectiveResult = zipRepository.extractEntries(maliciousZip, listOf("../escaped.txt"), extractDir)
        assertTrue("extractEntries must reject Zip-Slip path", selectiveResult.isFailure)
        assertTrue(selectiveResult.exceptionOrNull() is SecurityException)
    }

    @Test
    fun tier2_emptyAndNestedDirectories_andNonConflictingDestinationZip() = runBlocking {
        val work = tempFolder.newFolder("dirs_conflict")
        val rootDir = File(work, "project").apply { mkdirs() }
        File(rootDir, "empty_sub").mkdirs()
        E2EFixtures.writeTextFile(File(rootDir, "a/b/c"), "deep.txt", "deep-content")

        val destZip = File(work, "backup.zip")
        val firstZip = zipRepository.compressFiles(listOf(rootDir), destZip).getOrThrow()
        assertEquals("backup.zip", firstZip.name)

        // Compressing again to the same target path must auto-rename to backup (1).zip
        val secondZip = zipRepository.compressFiles(listOf(rootDir), destZip).getOrThrow()
        assertEquals("backup (1).zip", secondZip.name)
        assertTrue(firstZip.exists() && secondZip.exists())

        val extractDir = File(work, "out")
        assertTrue(zipRepository.extractAll(firstZip, extractDir).isSuccess)
        assertTrue(File(extractDir, "project/empty_sub").isDirectory)
        assertEquals("deep-content", File(extractDir, "project/a/b/c/deep.txt").readText())
    }

    @Test
    fun tier2_corruptOrMissingZip_failsGracefullyWithoutCrash() = runBlocking {
        val work = tempFolder.newFolder("bad_zip")
        val missingZip = File(work, "does_not_exist.zip")
        val corruptZip = E2EFixtures.writeFile(work, "corrupt.zip", E2EFixtures.randomUnknownBinaryBytes(64))

        assertTrue(zipRepository.getArchiveInfo(missingZip).isFailure)
        assertTrue(zipRepository.getArchiveInfo(corruptZip).isFailure)
        assertTrue(zipRepository.listVirtualDirectory(corruptZip, "").isFailure)
        assertTrue(zipRepository.extractAll(corruptZip, File(work, "out")).isFailure)
        assertFalse(zipRepository.isZipEncrypted(corruptZip))
    }

    // ==========================================
    // Tier 1 & Tier 2: HashUtils E2E
    // ==========================================

    @Test
    fun tier1_calculateSha256_deterministicAndMatchesMessageDigestOracle() = runBlocking {
        val work = tempFolder.newFolder("hash_t1")
        val payload = E2EFixtures.validPngBytes() + E2EFixtures.validPdfBytes("HashCheck")
        val file = E2EFixtures.writeFile(work, "artifact.dat", payload)

        val expected = oracleSha256(payload)
        val first = HashUtils.calculateSha256(file)
        val second = HashUtils.calculateSha256(file)

        assertEquals(64, first.length)
        assertTrue("Hash must be lowercase hex", first.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(expected, first)
        assertEquals("Repeated SHA-256 calls must be deterministic", first, second)
    }

    @Test
    fun tier2_calculateSha256_emptyFileAndMultiBufferBinaryAndSensitivity() = runBlocking {
        val work = tempFolder.newFolder("hash_t2")

        // Empty file known SHA-256
        val emptyFile = E2EFixtures.writeFile(work, "empty.bin", ByteArray(0))
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            HashUtils.calculateSha256(emptyFile)
        )

        // Multi-KB binary spanning multiple 8192-byte read chunks
        val largeBytes = ByteArray(25_000) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }
        val largeFileA = E2EFixtures.writeFile(work, "large_a.bin", largeBytes)
        val modifiedBytes = largeBytes.copyOf().also { it[20_000] = (it[20_000].toInt() xor 0x01).toByte() }
        val largeFileB = E2EFixtures.writeFile(work, "large_b.bin", modifiedBytes)

        val hashA = HashUtils.calculateSha256(largeFileA)
        val hashB = HashUtils.calculateSha256(largeFileB)
        assertEquals(oracleSha256(largeBytes), hashA)
        assertEquals(oracleSha256(modifiedBytes), hashB)
        assertNotEquals("1-bit difference beyond 16KB must produce distinct SHA-256", hashA, hashB)
    }

    @Test
    fun tier2_hashPin_saltedDeterministicAndCollisionFreeForDistinctInputs() {
        val h1 = HashUtils.hashPin("1234")
        val h1Repeat = HashUtils.hashPin("1234")
        val h2 = HashUtils.hashPin("1235")
        val hEmpty = HashUtils.hashPin("")

        assertEquals(h1, h1Repeat)
        assertEquals(64, h1.length)
        assertNotEquals("PIN hash must not equal raw PIN", "1234", h1)
        assertNotEquals("Unsalted SHA-256 must differ from salted hashPin", oracleSha256("1234".toByteArray()), h1)
        assertNotEquals(h1, h2)
        assertNotEquals(h1, hEmpty)
    }
}
