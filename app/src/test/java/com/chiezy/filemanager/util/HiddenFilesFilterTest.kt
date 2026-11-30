package com.chiezy.filemanager.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HiddenFilesFilterTest {

    @Test
    fun `isHiddenPath detects dot files and dot ancestor folders`() {
        assertTrue(FileUtils.isHiddenPath("/storage/emulated/0/.nomedia"))
        assertTrue(FileUtils.isHiddenPath("/storage/emulated/0/DCIM/.thumbnails/img.jpg"))
        assertTrue(FileUtils.isHiddenPath("/storage/emulated/0/WhatsApp/Media/.Statuses/vid.mp4"))
        assertTrue(FileUtils.isHiddenPath("/storage/emulated/0/.Trash/doc.pdf"))
        assertTrue(FileUtils.isHiddenPath("/storage/emulated/0/Download/.trashed-123-photo.jpg"))
        assertFalse(FileUtils.isHiddenPath("/storage/emulated/0/Download/report.pdf"))
        assertFalse(FileUtils.isHiddenPath("/storage/emulated/0/DCIM/Camera/IMG_001.jpg"))
        assertFalse(FileUtils.isHiddenPath(""))
    }

    @Test
    fun `isHiddenFile detects dot-prefixed and hidden-parent files`() {
        assertTrue(FileUtils.isHiddenFile(File("/storage/emulated/0/.secret")))
        assertTrue(FileUtils.isHiddenFile(File("/storage/emulated/0/.hidden_dir/note.txt")))
        assertFalse(FileUtils.isHiddenFile(File("/storage/emulated/0/Documents/notes.txt")))
    }
}
