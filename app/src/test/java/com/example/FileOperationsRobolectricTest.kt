package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FileMasterDatabase
import com.example.data.local.PreferencesManager
import com.example.data.service.FileAnalyzerService
import com.example.data.service.FileOperationsService
import com.example.domain.model.BatchRenameConfig
import com.example.domain.model.FileItem
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FileOperationsRobolectricTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var db: FileMasterDatabase
    private lateinit var ops: FileOperationsService
    private lateinit var analyzer: FileAnalyzerService

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = androidx.room.Room.inMemoryDatabaseBuilder(context, FileMasterDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        ops = FileOperationsService(context, db.recycleBinDao(), db.vaultDao())
        analyzer = FileAnalyzerService(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appName_matchesFileMasterPro() {
        assertEquals("FileMaster Pro", context.getString(R.string.app_name))
    }

    @Test
    fun createRenameCopyMove_realFileFlow() = runTest {
        val root = tempFolder.newFolder("storage")
        val createdRes = ops.createFolder(root.absolutePath, "Docs")
        assertTrue(createdRes.isSuccess)
        val docsDir = File(createdRes.getOrThrow())
        assertTrue(docsDir.exists() && docsDir.isDirectory)

        val srcFile = File(docsDir, "note.txt").apply { writeText("hello filemaster") }
        val item = fileToItem(srcFile)

        val renamedRes = ops.renameItem(item, "updated.txt")
        assertTrue(renamedRes.isSuccess)
        val renamedFile = File(renamedRes.getOrThrow())
        assertTrue(renamedFile.exists())
        assertFalse(srcFile.exists())

        val copyDest = tempFolder.newFolder("copy_dest")
        val copyRes = ops.copyOrMoveItems(listOf(fileToItem(renamedFile)), copyDest.absolutePath, isMove = false)
        assertEquals(1, copyRes.getOrThrow())
        assertTrue(File(copyDest, "updated.txt").exists())
        assertTrue(renamedFile.exists())

        val moveDest = tempFolder.newFolder("move_dest")
        val moveRes = ops.copyOrMoveItems(listOf(fileToItem(renamedFile)), moveDest.absolutePath, isMove = true)
        assertEquals(1, moveRes.getOrThrow())
        assertTrue(File(moveDest, "updated.txt").exists())
        assertFalse(renamedFile.exists())
    }

    @Test
    fun batchRename_updatesMultipleFiles() = runTest {
        val dir = tempFolder.newFolder("batch")
        val f1 = File(dir, "photo.jpg").apply { writeText("1") }
        val f2 = File(dir, "photo2.jpg").apply { writeText("2") }
        val res = ops.batchRename(
            listOf(fileToItem(f1), fileToItem(f2)),
            BatchRenameConfig(prefix = "fm_", addNumbering = true, startNumber = 1)
        )
        assertEquals(2, res.getOrThrow())
        assertTrue(File(dir, "fm_photo_1.jpg").exists())
        assertTrue(File(dir, "fm_photo2_2.jpg").exists())
    }

    @Test
    fun zipCreateInspectAndExtract_roundTrip() = runTest {
        val dir = tempFolder.newFolder("zip_src")
        val f1 = File(dir, "a.txt").apply { writeText("alpha") }
        val f2 = File(dir, "b.txt").apply { writeText("beta") }
        val outParent = tempFolder.newFolder("zip_out")

        val zipRes = ops.createZip(listOf(fileToItem(f1), fileToItem(f2)), outParent.absolutePath, "bundle.zip")
        assertTrue(zipRes.isSuccess)
        val zipFile = File(zipRes.getOrThrow())
        assertTrue(zipFile.exists())

        val entriesRes = ops.listZipEntries(fileToItem(zipFile))
        assertTrue(entriesRes.isSuccess)
        val names = entriesRes.getOrThrow().map { it.name }.toSet()
        assertTrue("a.txt" in names)
        assertTrue("b.txt" in names)

        val extractDirRes = ops.extractZip(fileToItem(zipFile), outParent.absolutePath)
        assertTrue(extractDirRes.isSuccess)
        val extractedDir = File(extractDirRes.getOrThrow())
        assertEquals("alpha", File(extractedDir, "a.txt").readText())
        assertEquals("beta", File(extractedDir, "b.txt").readText())
    }

    @Test
    fun extractZip_rejectsZipSlipTraversal() = runTest {
        val dir = tempFolder.newFolder("evil_zip_dir")
        val evilZip = File(dir, "evil.zip")
        ZipOutputStream(FileOutputStream(evilZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../escaped.txt"))
            zos.write("bad".toByteArray())
            zos.closeEntry()
        }
        val res = ops.extractZip(fileToItem(evilZip), dir.absolutePath)
        assertTrue(res.isFailure)
    }

    @Test
    fun checksums_computeValidDigests() = runTest {
        val f = tempFolder.newFile("hashme.txt").apply { writeText("FileMasterPro") }
        val info = analyzer.calculateChecksums(fileToItem(f))
        assertNotNull(info)
        assertEquals(32, info!!.md5.length)
        assertEquals(40, info.sha1.length)
        assertEquals(64, info.sha256.length)
    }

    @Test
    fun preferencesManager_verifiesSaltedPin() = runTest {
        val pm = PreferencesManager(context)
        pm.setVaultPin("1234")
        val fieldHash = java.security.MessageDigest.getInstance("SHA-256")
            .digest("testSalt:1234".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertTrue(pm.verifyPin("1234", fieldHash, "testSalt"))
        assertFalse(pm.verifyPin("0000", fieldHash, "testSalt"))
    }

    private fun fileToItem(f: File): FileItem = FileItem(
        id = f.absolutePath,
        name = f.name,
        path = f.absolutePath,
        isDirectory = f.isDirectory,
        sizeBytes = if (f.isDirectory) 0L else f.length(),
        lastModifiedMillis = f.lastModified(),
        mimeType = if (f.isDirectory) "vnd.android.document/directory" else "application/octet-stream",
        extension = f.extension.lowercase()
    )
}
