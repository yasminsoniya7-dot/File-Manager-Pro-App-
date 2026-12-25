package com.example

import com.example.core.FileUtils
import com.example.domain.model.BatchRenameConfig
import com.example.domain.model.FileItem
import com.example.domain.model.SortField
import com.example.i18n.BanglaStrings
import com.example.i18n.EnglishStrings
import com.example.domain.model.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileMasterUnitTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun formatSize_handlesCommonUnits() {
        assertEquals("0 B", FileUtils.formatSize(0L))
        assertEquals("512 B", FileUtils.formatSize(512L))
        assertEquals("1 KB", FileUtils.formatSize(1024L))
        assertEquals("1.5 MB", FileUtils.formatSize((1.5 * 1024 * 1024).toLong()))
        assertEquals("2 GB", FileUtils.formatSize(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:05", FileUtils.formatDuration(5_000L))
        assertEquals("02:15", FileUtils.formatDuration(135_000L))
        assertEquals("1:01:01", FileUtils.formatDuration(3_661_000L))
    }

    @Test
    fun sortFiles_keepsDirectoriesFirst() {
        val items = listOf(
            FileItem("1", "zebra.txt", "/zebra.txt", isDirectory = false, sizeBytes = 100, lastModifiedMillis = 10, mimeType = "text/plain", extension = "txt"),
            FileItem("2", "alpha", "/alpha", isDirectory = true, sizeBytes = 0, lastModifiedMillis = 5, mimeType = "dir", extension = ""),
            FileItem("3", "apple.jpg", "/apple.jpg", isDirectory = false, sizeBytes = 500, lastModifiedMillis = 20, mimeType = "image/jpeg", extension = "jpg")
        )
        val byName = FileUtils.sortFiles(items, SortField.NAME, ascending = true)
        assertEquals("alpha", byName[0].name)
        assertEquals("apple.jpg", byName[1].name)
        assertEquals("zebra.txt", byName[2].name)

        val bySizeDesc = FileUtils.sortFiles(items, SortField.SIZE, ascending = false)
        assertEquals("alpha", bySizeDesc[0].name)
        assertEquals("apple.jpg", bySizeDesc[1].name)
        assertEquals("zebra.txt", bySizeDesc[2].name)
    }

    @Test
    fun batchRename_appliesPrefixFindReplaceAndNumbering() {
        val cfg = BatchRenameConfig(
            prefix = "img_",
            suffix = "_edit",
            findText = "draft",
            replaceText = "final",
            addNumbering = true,
            startNumber = 1
        )
        val result = FileUtils.previewBatchRename("my_draft.png", isDirectory = false, index = 2, config = cfg)
        assertEquals("img_my_final_edit_3.png", result)
    }

    @Test
    fun fileTypeDetectors_identifyExtensionsCorrectly() {
        assertTrue(FileUtils.isImage("jpg"))
        assertTrue(FileUtils.isVideo("mp4"))
        assertTrue(FileUtils.isAudio("mp3"))
        assertTrue(FileUtils.isPdf("pdf"))
        assertTrue(FileUtils.isApk("apk"))
        assertTrue(FileUtils.isZip("zip"))
        assertTrue(FileUtils.isArchive("rar"))
        assertFalse(FileUtils.isZip("rar"))
    }

    @Test
    fun uniqueTargetFile_resolvesNameCollision() {
        val dir = tempFolder.newFolder("dest")
        tempFolder.newFile("dest/report.pdf")
        val next = FileUtils.uniqueTargetFile(dir, "report.pdf")
        assertEquals("report_(1).pdf", next.name)
    }

    @Test
    fun bilingualStrings_coverAllCategories() {
        FileCategory.entries.forEach { cat ->
            assertTrue(BanglaStrings.categoryName(cat).isNotBlank())
            assertTrue(EnglishStrings.categoryName(cat).isNotBlank())
        }
        assertTrue(BanglaStrings.ultimate.modApkInspector.isNotBlank())
        assertTrue(EnglishStrings.ultimate.modApkInspector.isNotBlank())
        assertTrue(BanglaStrings.ultimate.pseudoCodeBanner.isNotBlank())
    }

    @Test
    fun binaryXmlDecoder_handlesPlainXmlGracefully() {
        val sample = "<manifest package=\"com.example\"/>".toByteArray(Charsets.UTF_8)
        val decoded = com.example.data.service.BinaryXmlDecoder.decode(sample)
        assertTrue(decoded.contains("com.example"))
    }
}

