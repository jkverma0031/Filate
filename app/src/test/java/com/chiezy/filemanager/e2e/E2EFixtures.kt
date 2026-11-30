package com.chiezy.filemanager.e2e

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-JVM deterministic real-file fixture builders using [java.io.File].
 * Generates valid headers, containers, and payloads for format classification,
 * archive/hash operations, universal viewers, and cross-feature E2E testing.
 */
object E2EFixtures {

    /**
     * Minimal valid 1x1 RGBA PNG image (67 bytes, valid signature, IHDR, IDAT, IEND + CRCs).
     */
    fun validPngBytes(): ByteArray {
        val out = ByteArrayOutputStream()
        // PNG file signature
        out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))

        // IHDR: 1x1, 8-bit, colorType=2 (RGB), compression=0, filter=0, interlace=0
        val ihdrData = ByteBuffer.allocate(13).order(ByteOrder.BIG_ENDIAN)
            .putInt(1)
            .putInt(1)
            .put(8.toByte())
            .put(2.toByte())
            .put(0.toByte())
            .put(0.toByte())
            .put(0.toByte())
            .array()
        writePngChunk(out, "IHDR", ihdrData)

        // IDAT: zlib-compressed single scanline (filter=0, R=255, G=0, B=0)
        val rawScanline = byteArrayOf(0x00, 0xFF.toByte(), 0x00, 0x00)
        val deflater = Deflater()
        deflater.setInput(rawScanline)
        deflater.finish()
        val compressed = ByteArray(64)
        val len = deflater.deflate(compressed)
        deflater.end()
        writePngChunk(out, "IDAT", compressed.copyOf(len))

        // IEND
        writePngChunk(out, "IEND", ByteArray(0))
        return out.toByteArray()
    }

    private fun writePngChunk(out: ByteArrayOutputStream, type: String, data: ByteArray) {
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        val lenBytes = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(data.size).array()
        out.write(lenBytes)
        out.write(typeBytes)
        out.write(data)
        val crc = CRC32().apply {
            update(typeBytes)
            update(data)
        }.value
        out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc.toInt()).array())
    }

    /**
     * Minimal valid JPEG/JFIF byte sequence (SOI + APP0 JFIF + DQT + SOF0 1x1 + EOI).
     */
    fun validJpegBytes(): ByteArray = byteArrayOf(
        // SOI
        0xFF.toByte(), 0xD8.toByte(),
        // APP0 JFIF
        0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10,
        0x4A, 0x46, 0x49, 0x46, 0x00, // "JFIF\0"
        0x01, 0x01, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00,
        // SOF0 (Baseline DCT, 1x1, 1 component)
        0xFF.toByte(), 0xC0.toByte(), 0x00, 0x0B,
        0x08, 0x00, 0x01, 0x00, 0x01, 0x01, 0x01, 0x11, 0x00,
        // EOI
        0xFF.toByte(), 0xD9.toByte()
    )

    /**
     * Minimal valid 1x1 GIF89a image.
     */
    fun validGif89aBytes(): ByteArray = byteArrayOf(
        // Header: "GIF89a"
        0x47, 0x49, 0x46, 0x38, 0x39, 0x61,
        // Logical Screen Descriptor: 1x1, GCT flag=1, 2 colors
        0x01, 0x00, 0x01, 0x00, 0x80.toByte(), 0x00, 0x00,
        // Global Color Table (2 * 3 bytes)
        0x00, 0x00, 0x00, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        // Image Descriptor (0,0, 1x1)
        0x2C, 0x00, 0x00, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00,
        // Image Data (LZW min code size 2, 2 bytes data, block terminator)
        0x02, 0x02, 0x44, 0x01, 0x00,
        // Trailer
        0x3B
    )

    /**
     * Minimal valid UTF-8 SVG vector graphic.
     */
    fun validSvgText(title: String = "Fixture"): String =
        """<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24"><title>$title</title><circle cx="12" cy="12" r="10" fill="#1565C0"/></svg>"""

    fun validSvgBytes(title: String = "Fixture"): ByteArray = validSvgText(title).toByteArray(Charsets.UTF_8)

    /**
     * Minimal valid RIFF/WEBP container (1x1 lossless VP8L frame).
     */
    fun validWebpBytes(): ByteArray {
        // 1x1 lossless VP8L payload (14 bytes)
        val vp8lPayload = byteArrayOf(
            0x2F, 0x00, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        )
        val chunkSize = vp8lPayload.size
        val riffSize = 4 + 8 + chunkSize // "WEBP" + "VP8L"+len + payload
        val out = ByteArrayOutputStream()
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(riffSize).array())
        out.write("WEBP".toByteArray(Charsets.US_ASCII))
        out.write("VP8L".toByteArray(Charsets.US_ASCII))
        out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(chunkSize).array())
        out.write(vp8lPayload)
        return out.toByteArray()
    }

    /**
     * Minimal valid PDF 1.4 document with Catalog, Pages, Page, xref table, and %%EOF.
     */
    fun validPdfBytes(title: String = "E2E Sample PDF"): ByteArray {
        val sb = StringBuilder()
        sb.append("%PDF-1.4\n")
        val off1 = sb.length
        sb.append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        val off2 = sb.length
        sb.append("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n")
        val off3 = sb.length
        sb.append("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R >>\nendobj\n")
        val streamContent = "BT /F1 12 Tf 72 720 Td ($title) Tj ET\n"
        val off4 = sb.length
        sb.append("4 0 obj\n<< /Length ${streamContent.length} >>\nstream\n${streamContent}endstream\nendobj\n")
        val xrefOffset = sb.length
        sb.append("xref\n0 5\n")
        sb.append("0000000000 65535 f \n")
        sb.append("%010d 00000 n \n".format(off1))
        sb.append("%010d 00000 n \n".format(off2))
        sb.append("%010d 00000 n \n".format(off3))
        sb.append("%010d 00000 n \n".format(off4))
        sb.append("trailer\n<< /Size 5 /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        return sb.toString().toByteArray(Charsets.US_ASCII)
    }

    /**
     * Builds a standard ZIP archive in-memory from a map of entryPath -> bytes.
     */
    fun buildZipBytes(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((path, data) in entries) {
                zos.putNextEntry(ZipEntry(path))
                if (!path.endsWith("/")) {
                    zos.write(data)
                }
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    /**
     * Minimal valid OOXML (.docx) ZIP archive containing [Content_Types].xml, _rels/.rels, and word/document.xml.
     */
    fun validDocxBytes(paragraphText: String = "Hello from DOCX fixture"): ByteArray {
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>""".toByteArray(Charsets.UTF_8)

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>""".toByteArray(Charsets.UTF_8)

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    <w:p><w:r><w:t>$paragraphText</w:t></w:r></w:p>
  </w:body>
</w:document>""".toByteArray(Charsets.UTF_8)

        return buildZipBytes(
            linkedMapOf(
                "[Content_Types].xml" to contentTypes,
                "_rels/.rels" to rels,
                "word/document.xml" to documentXml
            )
        )
    }

    /**
     * Minimal valid POSIX ustar TAR archive containing the provided entries.
     */
    fun buildTarBytes(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        for ((name, content) in entries) {
            val header = ByteArray(512)
            val nameBytes = name.toByteArray(Charsets.UTF_8)
            require(nameBytes.size <= 100) { "TAR entry name too long for fixture: $name" }
            System.arraycopy(nameBytes, 0, header, 0, nameBytes.size)

            // mode (100..107), uid (108..115), gid (116..123)
            writeAscii(header, 100, "0000644\u0000")
            writeAscii(header, 108, "0000000\u0000")
            writeAscii(header, 116, "0000000\u0000")

            // size in octal (124..135)
            val sizeOctal = content.size.toString(8).padStart(11, '0') + "\u0000"
            writeAscii(header, 124, sizeOctal)

            // mtime in octal (136..147)
            writeAscii(header, 136, "00000000000\u0000")

            // checksum placeholder spaces (148..155)
            for (i in 148..155) header[i] = ' '.code.toByte()

            // typeflag '0' (regular file) at 156
            header[156] = '0'.code.toByte()

            // ustar magic at 257..262 and version "00" at 263..264
            writeAscii(header, 257, "ustar\u0000")
            writeAscii(header, 263, "00")

            // Compute header checksum
            val checksum = header.sumOf { it.toInt() and 0xFF }
            val chkStr = checksum.toString(8).padStart(6, '0') + "\u0000 "
            writeAscii(header, 148, chkStr)

            out.write(header)
            out.write(content)
            val remainder = content.size % 512
            if (remainder != 0) {
                out.write(ByteArray(512 - remainder))
            }
        }
        // Two 512-byte zero blocks as EOF trailer
        out.write(ByteArray(1024))
        return out.toByteArray()
    }

    private fun writeAscii(target: ByteArray, offset: Int, text: String) {
        val bytes = text.toByteArray(Charsets.US_ASCII)
        System.arraycopy(bytes, 0, target, offset, bytes.size)
    }

    /**
     * Compresses raw bytes into valid GZIP format (\x1F\x8B\x08...).
     */
    fun buildGzipBytes(rawBytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(rawBytes) }
        return out.toByteArray()
    }

    /**
     * Builds a valid .tar.gz archive from the given entries.
     */
    fun buildTarGzBytes(entries: Map<String, ByteArray>): ByteArray =
        buildGzipBytes(buildTarBytes(entries))

    /**
     * Builds a minimal APK/JAR-like ZIP containing AndroidManifest.xml (and classes.dex header for APKs).
     */
    fun validApkBytes(packageName: String = "com.example.fixture"): ByteArray {
        val manifest = """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$packageName">
  <uses-permission android:name="android.permission.INTERNET"/>
</manifest>""".toByteArray(Charsets.UTF_8)
        val dexHeader = "dex\n035\u0000".toByteArray(Charsets.US_ASCII) + ByteArray(24)
        return buildZipBytes(
            linkedMapOf(
                "AndroidManifest.xml" to manifest,
                "classes.dex" to dexHeader
            )
        )
    }

    /**
     * Builds a minimal JAR archive with META-INF/MANIFEST.MF and a dummy class entry.
     */
    fun validJarBytes(mainClass: String = "com.example.Main"): ByteArray {
        val manifest = "Manifest-Version: 1.0\r\nMain-Class: $mainClass\r\n\r\n".toByteArray(Charsets.UTF_8)
        val classMagic = byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte(), 0x00, 0x00, 0x00, 0x3D)
        return buildZipBytes(
            linkedMapOf(
                "META-INF/MANIFEST.MF" to manifest,
                "com/example/Main.class" to classMagic
            )
        )
    }

    /**
     * Builds MPEG-TS video stream packets: [packetCount] packets of 188 bytes each starting with 0x47 sync byte.
     */
    fun validMpegTsBytes(packetCount: Int = 4): ByteArray {
        val data = ByteArray(packetCount * 188) { 0xFF.toByte() }
        for (p in 0 until packetCount) {
            val base = p * 188
            data[base] = 0x47 // MPEG-TS sync byte
            data[base + 1] = 0x40 // payload unit start indicator
            data[base + 2] = 0x00 // PID 0x0000 (PAT)
            data[base + 3] = (0x10 or (p and 0x0F)).toByte()
        }
        return data
    }

    /**
     * Valid UTF-8 TypeScript source text (disambiguates from MPEG-TS `.ts`).
     */
    fun validTypeScriptText(): String = """
        |export interface FileMetadata {
        |  readonly name: string;
        |  readonly sizeBytes: number;
        |}
        |
        |export function formatSize(bytes: number): string {
        |  return `${'$'}{bytes} B`;
        |}
    """.trimMargin() + "\n"

    fun validJsonText(): String =
        """{"app":"FileManager","version":1,"offline":true,"items":[{"id":1,"name":"report.pdf"},{"id":2,"name":"photo.png"}]}"""

    fun validXmlText(): String =
        """<?xml version="1.0" encoding="UTF-8"?>
<config>
  <theme id="CLASSIC" dark="false"/>
  <tools count="3"/>
</config>
"""

    fun validCsvText(): String =
        "id,name,size,category\n1,\"report, final.pdf\",2048,DOCUMENTS\n2,photo.png,1024,IMAGES\n"

    fun validMarkdownText(): String = """
        |# Study Notes
        |
        |- **Topic A**: Offline tools
        |- **Topic B**: Universal viewer
        |
        |```kotlin
        |fun hello() = println("FileManager")
        |```
    """.trimMargin() + "\n"

    fun validHtmlText(): String =
        """<!DOCTYPE html><html><head><meta charset="utf-8"><title>E2E Doc</title></head><body><h1>Offline Preview</h1><p>Content</p></body></html>"""

    /**
     * ELF 64-bit header followed by deterministic non-UTF-8 binary bytes.
     */
    fun validElfBinaryBytes(totalSize: Int = 256): ByteArray {
        val size = totalSize.coerceAtLeast(64)
        val bytes = ByteArray(size) { i -> ((i * 73 + 0xA5) and 0xFF).toByte() }
        // ELF magic: 0x7F 'E' 'L' 'F', 64-bit, little-endian, version 1
        bytes[0] = 0x7F
        bytes[1] = 'E'.code.toByte()
        bytes[2] = 'L'.code.toByte()
        bytes[3] = 'F'.code.toByte()
        bytes[4] = 2 // ELFCLASS64
        bytes[5] = 1 // ELFDATA2LSB
        bytes[6] = 1 // EV_CURRENT
        bytes[7] = 0
        return bytes
    }

    /**
     * Arbitrary non-UTF-8 binary payload without standard file magic.
     */
    fun randomUnknownBinaryBytes(size: Int = 128, seed: Int = 42): ByteArray {
        return ByteArray(size) { i ->
            val v = ((i * 131 + seed * 17) xor (i shl 3)) and 0xFF
            // Avoid accidentally matching ASCII text or PNG/PDF/PK signatures at offset 0
            if (i == 0) 0xFE.toByte() else v.toByte()
        }
    }

    fun writeFile(dir: File, name: String, bytes: ByteArray): File =
        File(dir, name).apply {
            parentFile?.mkdirs()
            writeBytes(bytes)
        }

    fun writeTextFile(dir: File, name: String, text: String): File =
        File(dir, name).apply {
            parentFile?.mkdirs()
            writeText(text, Charsets.UTF_8)
        }
}
