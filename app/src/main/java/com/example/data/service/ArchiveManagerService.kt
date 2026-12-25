package com.example.data.service

import android.content.Context
import android.media.MediaScannerConnection
import com.example.core.FileUtils
import com.example.domain.model.ArchiveInspectionResult
import com.example.domain.model.FileItem
import com.example.domain.model.Zip4jArchiveEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File

class ArchiveManagerService(private val context: Context) {

    suspend fun inspectArchive(archivePath: String, password: String? = null): Result<ArchiveInspectionResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(archivePath)
                require(file.exists() && file.canRead()) { "Archive file not readable" }
                val ext = file.extension.lowercase()
                if (ext == "rar" || ext == "7z") {
                    error("RAR/7z native extraction requires optional native codec; ZIP/JAR/APK are fully supported.")
                }

                val zipFile = if (!password.isNullOrEmpty()) {
                    ZipFile(file, password.toCharArray())
                } else {
                    ZipFile(file)
                }

                zipFile.use { zf ->
                    val isValid = zf.isValidZipFile
                    val headers = if (isValid) zf.fileHeaders else emptyList()
                    val entries = headers.map { fh ->
                        Zip4jArchiveEntry(
                            path = fh.fileName,
                            fileName = fh.fileName.trimEnd('/').substringAfterLast('/'),
                            sizeBytes = fh.uncompressedSize.coerceAtLeast(0L),
                            compressedSizeBytes = fh.compressedSize.coerceAtLeast(0L),
                            crc = fh.crc,
                            isDirectory = fh.isDirectory,
                            isEncrypted = fh.isEncrypted
                        )
                    }.sortedWith(compareBy<Zip4jArchiveEntry> { !it.isDirectory }.thenBy { it.path.lowercase() })

                    ArchiveInspectionResult(
                        archivePath = file.absolutePath,
                        archiveName = file.name,
                        format = ext.uppercase().ifEmpty { "ZIP" },
                        totalSizeBytes = file.length(),
                        uncompressedSizeBytes = entries.sumOf { it.sizeBytes },
                        entryCount = entries.size,
                        isEncrypted = entries.any { it.isEncrypted } || zf.isEncrypted,
                        isIntegrityValid = isValid && entries.all {
                            it.isDirectory || it.isEncrypted || it.crc != 0L || it.sizeBytes == 0L
                        },
                        entries = entries
                    )
                }
            }
        }

    suspend fun createZipArchive(
        items: List<FileItem>,
        destDirPath: String,
        archiveName: String,
        password: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = File(destDirPath)
            require(destDir.exists() && destDir.isDirectory) { "Destination folder unavailable" }
            val cleanName = archiveName.trim()
                .let { if (it.endsWith(".zip", true)) it else "$it.zip" }
                .replace(Regex("[/\\\\:*?\"<>|]"), "_")
            val targetZip = FileUtils.uniqueTargetFile(destDir, cleanName)

            val params = ZipParameters().apply {
                compressionLevel = CompressionLevel.NORMAL
                if (!password.isNullOrEmpty()) {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                }
            }

            val zf = if (!password.isNullOrEmpty()) {
                ZipFile(targetZip, password.toCharArray())
            } else {
                ZipFile(targetZip)
            }

            zf.use { zip ->
                val filesToAdd = mutableListOf<File>()
                val foldersToAdd = mutableListOf<File>()
                for (item in items) {
                    val f = File(item.path)
                    if (!f.exists()) continue
                    if (f.isDirectory) foldersToAdd.add(f) else filesToAdd.add(f)
                }
                if (filesToAdd.isNotEmpty()) zip.addFiles(filesToAdd, params)
                for (dir in foldersToAdd) {
                    zip.addFolder(dir, params)
                }
            }

            MediaScannerConnection.scanFile(context, arrayOf(targetZip.absolutePath), null, null)
            targetZip.absolutePath
        }
    }

    suspend fun extractArchive(
        archivePath: String,
        destParentDirPath: String,
        password: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(archivePath)
            require(src.exists() && src.canRead()) { "Archive not readable" }
            val parentDir = File(destParentDirPath).apply { mkdirs() }
            val outFolder = FileUtils.uniqueTargetFile(parentDir, src.nameWithoutExtension)
            check(outFolder.mkdirs()) { "Cannot create destination folder" }
            val baseCanonical = outFolder.canonicalFile
            val basePrefix = baseCanonical.path.trimEnd(File.separatorChar) + File.separatorChar

            val zf = if (!password.isNullOrEmpty()) {
                ZipFile(src, password.toCharArray())
            } else {
                ZipFile(src)
            }

            zf.use { zip ->
                require(zip.isValidZipFile) { "Corrupted or invalid ZIP archive" }
                // Strict Zip-Slip confinement check before extracting any entries
                for (header in zip.fileHeaders) {
                    val resolved = File(baseCanonical, header.fileName).canonicalFile
                    require(resolved.path == baseCanonical.path || resolved.path.startsWith(basePrefix)) {
                        "Blocked unsafe Zip-Slip entry: ${header.fileName}"
                    }
                }
                zip.extractAll(baseCanonical.absolutePath)
            }

            MediaScannerConnection.scanFile(context, arrayOf(baseCanonical.absolutePath), null, null)
            baseCanonical.absolutePath
        }
    }
}
