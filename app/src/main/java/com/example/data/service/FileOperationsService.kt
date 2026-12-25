package com.example.data.service

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.DocumentsContract
import com.example.core.FileUtils
import com.example.data.local.RecycleBinDao
import com.example.data.local.RecycleBinEntity
import com.example.data.local.VaultDao
import com.example.data.local.VaultItemEntity
import com.example.domain.model.BatchRenameConfig
import com.example.domain.model.FileItem
import com.example.domain.model.ZipEntryInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class FileOperationsService(
    private val context: Context,
    private val recycleBinDao: RecycleBinDao,
    private val vaultDao: VaultDao
) {
    private val recycleDir: File by lazy {
        File(context.filesDir, "recycle_bin").apply { mkdirs() }
    }

    private val vaultDir: File by lazy {
        File(context.filesDir, "private_vault").apply { mkdirs() }
    }

    suspend fun createFolder(parentPath: String, folderName: String, isSaf: Boolean = false): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = folderName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
                require(safeName.isNotEmpty()) { "Invalid folder name" }
                if (isSaf) {
                    val parentUri = Uri.parse(parentPath)
                    val created = DocumentsContract.createDocument(
                        context.contentResolver,
                        parentUri,
                        DocumentsContract.Document.MIME_TYPE_DIR,
                        safeName
                    ) ?: error("Could not create SAF folder")
                    created.toString()
                } else {
                    val target = File(parentPath, safeName)
                    if (target.exists()) error("Folder already exists")
                    check(target.mkdirs()) { "Could not create folder" }
                    notifyMediaScanner(target.absolutePath)
                    target.absolutePath
                }
            }
        }

    suspend fun renameItem(item: FileItem, newName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = newName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
            require(safeName.isNotEmpty()) { "Invalid name" }
            if (item.isSaf) {
                val uri = Uri.parse(item.contentUri ?: item.path)
                val renamed = DocumentsContract.renameDocument(context.contentResolver, uri, safeName)
                    ?: error("Rename failed")
                renamed.toString()
            } else {
                val src = File(item.path)
                require(src.exists()) { "File not found" }
                val dest = File(src.parentFile, safeName)
                if (dest.exists()) error("Name already exists")
                check(src.renameTo(dest)) { "Rename failed" }
                notifyMediaScanner(src.absolutePath, dest.absolutePath)
                dest.absolutePath
            }
        }
    }

    suspend fun batchRename(items: List<FileItem>, config: BatchRenameConfig): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                var successCount = 0
                items.forEachIndexed { index, item ->
                    val targetName = FileUtils.previewBatchRename(item.name, item.isDirectory, index, config)
                    if (targetName != item.name) {
                        val res = renameItem(item, targetName)
                        if (res.isSuccess) successCount++
                    }
                }
                successCount
            }
        }

    suspend fun copyOrMoveItems(
        items: List<FileItem>,
        targetDirPath: String,
        isMove: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val targetDir = File(targetDirPath)
            require(targetDir.exists() && targetDir.isDirectory) { "Target folder unavailable" }
            var completed = 0
            for (item in items) {
                if (item.isSaf) {
                    val uri = Uri.parse(item.contentUri ?: item.path)
                    if (!item.isDirectory) {
                        val dest = FileUtils.uniqueTargetFile(targetDir, item.name)
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(dest).use { output -> input.copyTo(output) }
                        } ?: error("Cannot read SAF file")
                        if (isMove) {
                            runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                        }
                        completed++
                    }
                    continue
                }
                val src = File(item.path)
                if (!src.exists()) continue
                if (isMove && src.parentFile?.absolutePath == targetDir.absolutePath) continue
                val dest = FileUtils.uniqueTargetFile(targetDir, src.name)
                if (isMove) {
                    val renamed = src.renameTo(dest)
                    if (!renamed) {
                        copyRecursive(src, dest)
                        src.deleteRecursively()
                    }
                } else {
                    copyRecursive(src, dest)
                }
                notifyMediaScanner(src.absolutePath, dest.absolutePath)
                completed++
            }
            completed
        }
    }

    suspend fun moveToRecycleBin(items: List<FileItem>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            for (item in items) {
                if (item.isSaf) {
                    val uri = Uri.parse(item.contentUri ?: item.path)
                    if (DocumentsContract.deleteDocument(context.contentResolver, uri)) {
                        count++
                    }
                    continue
                }
                val src = File(item.path)
                if (!src.exists()) continue
                val size = if (src.isDirectory) FileUtils.dirSizeBytes(src) else src.length()
                val trashFile = File(recycleDir, "${UUID.randomUUID()}_${src.name}")
                val moved = src.renameTo(trashFile)
                if (!moved) {
                    copyRecursive(src, trashFile)
                    src.deleteRecursively()
                }
                recycleBinDao.insert(
                    RecycleBinEntity(
                        originalName = src.name,
                        originalPath = src.absolutePath,
                        trashPath = trashFile.absolutePath,
                        sizeBytes = size,
                        mimeType = item.mimeType,
                        isDirectory = item.isDirectory
                    )
                )
                count++
            }
            count
        }
    }

    suspend fun restoreFromRecycleBin(entity: RecycleBinEntity): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val trashFile = File(entity.trashPath)
            require(trashFile.exists()) { "Trash item missing" }
            val originalParent = File(entity.originalPath).parentFile ?: context.filesDir
            originalParent.mkdirs()
            val dest = FileUtils.uniqueTargetFile(originalParent, entity.originalName)
            val moved = trashFile.renameTo(dest)
            if (!moved) {
                copyRecursive(trashFile, dest)
                trashFile.deleteRecursively()
            }
            recycleBinDao.deleteById(entity.id)
            notifyMediaScanner(dest.absolutePath)
            dest.absolutePath
        }
    }

    suspend fun permanentlyDeleteFromBin(entity: RecycleBinEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            File(entity.trashPath).deleteRecursively()
            recycleBinDao.deleteById(entity.id)
        }
    }

    suspend fun emptyRecycleBin(entities: List<RecycleBinEntity>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            entities.forEach { File(it.trashPath).deleteRecursively() }
            recycleBinDao.clearAll()
        }
    }

    suspend fun deletePermanently(items: List<FileItem>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            for (item in items) {
                if (item.isSaf) {
                    val uri = Uri.parse(item.contentUri ?: item.path)
                    if (runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)) {
                        count++
                    }
                } else {
                    val f = File(item.path)
                    if (f.exists() && f.deleteRecursively()) count++
                }
            }
            count
        }
    }

    suspend fun createZip(items: List<FileItem>, destinationDir: String, zipName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = zipName.trim().let { if (it.endsWith(".zip", true)) it else "$it.zip" }
                val destDir = File(destinationDir).apply { mkdirs() }
                val zipFile = FileUtils.uniqueTargetFile(destDir, safeName)
                ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                    val buffer = ByteArray(16 * 1024)
                    items.forEach { item ->
                        val src = File(item.path)
                        if (src.exists()) {
                            zipRecursive(src, src.name, zos, buffer)
                        }
                    }
                }
                notifyMediaScanner(zipFile.absolutePath)
                zipFile.absolutePath
            }
        }

    suspend fun listZipEntries(zipItem: FileItem): Result<List<ZipEntryInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputStream = if (zipItem.isSaf) {
                    context.contentResolver.openInputStream(Uri.parse(zipItem.contentUri ?: zipItem.path))
                        ?: error("Cannot open ZIP")
                } else {
                    FileInputStream(File(zipItem.path))
                }
                val entries = mutableListOf<ZipEntryInfo>()
                inputStream.use { stream ->
                    ZipInputStream(BufferedInputStream(stream)).use { zis ->
                        var entry: ZipEntry? = zis.nextEntry
                        while (entry != null && entries.size < 500) {
                            entries.add(
                                ZipEntryInfo(
                                    name = entry.name,
                                    sizeBytes = entry.size.coerceAtLeast(0L),
                                    isDirectory = entry.isDirectory
                                )
                            )
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
                entries
            }
        }

    suspend fun extractZip(zipItem: FileItem, targetParentDir: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val baseName = zipItem.name.substringBeforeLast('.', zipItem.name)
                val outDir = FileUtils.uniqueTargetFile(File(targetParentDir), baseName).apply { mkdirs() }
                val canonicalOutDir = outDir.canonicalPath
                val inputStream = if (zipItem.isSaf) {
                    context.contentResolver.openInputStream(Uri.parse(zipItem.contentUri ?: zipItem.path))
                        ?: error("Cannot open ZIP")
                } else {
                    FileInputStream(File(zipItem.path))
                }
                inputStream.use { stream ->
                    ZipInputStream(BufferedInputStream(stream)).use { zis ->
                        val buffer = ByteArray(16 * 1024)
                        var entry: ZipEntry? = zis.nextEntry
                        while (entry != null) {
                            val outFile = File(outDir, entry.name)
                            // Guard against Zip Slip path traversal
                            val canonicalEntry = outFile.canonicalPath
                            require(canonicalEntry.startsWith(canonicalOutDir + File.separator) || canonicalEntry == canonicalOutDir) {
                                "Unsafe ZIP entry: ${entry.name}"
                            }
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                                    var len = zis.read(buffer)
                                    while (len > 0) {
                                        bos.write(buffer, 0, len)
                                        len = zis.read(buffer)
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
                notifyMediaScanner(outDir.absolutePath)
                outDir.absolutePath
            }
        }

    suspend fun moveToVault(item: FileItem): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(!item.isDirectory) { "Only files can be vaulted" }
            val vaultFileName = "${UUID.randomUUID()}.fmv"
            val dest = File(vaultDir, vaultFileName)
            var size = item.sizeBytes
            if (item.isSaf) {
                val uri = Uri.parse(item.contentUri ?: item.path)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                } ?: error("Cannot read file")
                size = dest.length()
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
            } else {
                val src = File(item.path)
                require(src.exists()) { "File not found" }
                size = src.length()
                val moved = src.renameTo(dest)
                if (!moved) {
                    src.copyTo(dest, overwrite = true)
                    src.delete()
                }
            }
            vaultDao.insert(
                VaultItemEntity(
                    originalName = item.name,
                    originalPath = item.path,
                    vaultFileName = vaultFileName,
                    vaultPath = dest.absolutePath,
                    sizeBytes = size,
                    mimeType = item.mimeType,
                    extension = item.extension
                )
            )
        }
    }

    suspend fun restoreFromVault(entity: VaultItemEntity, fallbackDir: File): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(entity.vaultPath)
                require(src.exists()) { "Vault file missing" }
                val parent = File(entity.originalPath).parentFile?.takeIf { it.exists() || it.mkdirs() } ?: fallbackDir
                parent.mkdirs()
                val dest = FileUtils.uniqueTargetFile(parent, entity.originalName)
                val moved = src.renameTo(dest)
                if (!moved) {
                    src.copyTo(dest, overwrite = true)
                    src.delete()
                }
                vaultDao.deleteById(entity.id)
                dest.absolutePath
            }
        }

    suspend fun deleteFromVault(entity: VaultItemEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            File(entity.vaultPath).delete()
            vaultDao.deleteById(entity.id)
        }
    }

    private fun copyRecursive(src: File, dest: File) {
        if (src.isDirectory) {
            dest.mkdirs()
            src.listFiles()?.forEach { child ->
                copyRecursive(child, File(dest, child.name))
            }
        } else {
            dest.parentFile?.mkdirs()
            src.inputStream().use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            }
        }
    }

    private fun zipRecursive(file: File, entryName: String, zos: ZipOutputStream, buffer: ByteArray) {
        if (file.isDirectory) {
            val children = file.listFiles() ?: return
            if (children.isEmpty()) {
                zos.putNextEntry(ZipEntry("$entryName/"))
                zos.closeEntry()
            } else {
                children.forEach { child ->
                    zipRecursive(child, "$entryName/${child.name}", zos, buffer)
                }
            }
        } else {
            BufferedInputStream(FileInputStream(file)).use { bis ->
                zos.putNextEntry(ZipEntry(entryName))
                var len = bis.read(buffer)
                while (len > 0) {
                    zos.write(buffer, 0, len)
                    len = bis.read(buffer)
                }
                zos.closeEntry()
            }
        }
    }

    private fun notifyMediaScanner(vararg paths: String) {
        if (paths.isEmpty()) return
        runCatching {
            MediaScannerConnection.scanFile(context, paths, null, null)
        }
    }
}
