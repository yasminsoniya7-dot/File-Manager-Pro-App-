package com.example.data.service

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.core.FileUtils
import com.example.domain.model.ApkInfo
import com.example.domain.model.CategoryStat
import com.example.domain.model.ChecksumInfo
import com.example.domain.model.DuplicateGroup
import com.example.domain.model.FileCategory
import com.example.domain.model.FileItem
import com.example.domain.model.FolderSizeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

data class AnalysisReport(
    val categoryStats: List<CategoryStat>,
    val largestFiles: List<FileItem>,
    val largestFolders: List<FolderSizeInfo>,
    val totalScannedBytes: Long
)

class FileAnalyzerService(private val context: Context) {

    suspend fun analyzeStorage(): AnalysisReport = withContext(Dispatchers.IO) {
        val buckets = mutableMapOf<FileCategory, Pair<Int, Long>>()
        fun addTo(cat: FileCategory, size: Long) {
            val current = buckets[cat] ?: (0 to 0L)
            buckets[cat] = (current.first + 1) to (current.second + size)
        }

        val allFiles = mutableListOf<FileItem>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                "${MediaStore.Files.FileColumns.SIZE} > 0",
                null,
                "${MediaStore.Files.FileColumns.SIZE} DESC"
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)

                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val name = cursor.getString(nameCol) ?: continue
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val size = cursor.getLong(sizeCol)
                    val mime = cursor.getString(mimeCol) ?: FileUtils.guessMimeType(name)
                    if (mime == "vnd.android.document/directory") continue
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val cat = when {
                        FileUtils.isImage(ext, mime) -> FileCategory.IMAGES
                        FileUtils.isVideo(ext, mime) -> FileCategory.VIDEOS
                        FileUtils.isAudio(ext, mime) -> FileCategory.AUDIO
                        FileUtils.isApk(ext, mime) -> FileCategory.APK
                        FileUtils.isArchive(ext) -> FileCategory.ARCHIVES
                        FileUtils.isDocument(ext) -> FileCategory.DOCUMENTS
                        else -> FileCategory.INTERNAL
                    }
                    addTo(cat, size)
                    if (allFiles.size < 40 && path != null) {
                        allFiles.add(
                            FileItem(
                                id = path,
                                name = name,
                                path = path,
                                isDirectory = false,
                                sizeBytes = size,
                                lastModifiedMillis = cursor.getLong(modCol) * 1000L,
                                mimeType = mime,
                                extension = ext
                            )
                        )
                    }
                }
            }
        }

        // Largest top-level folders via direct filesystem scan
        val root = Environment.getExternalStorageDirectory()
        val folderSizes = mutableListOf<FolderSizeInfo>()
        root.listFiles()?.forEach { child ->
            currentCoroutineContext().ensureActive()
            if (child.isDirectory && !child.name.startsWith('.') && child.name != "Android") {
                val (sz, cnt) = folderSizeBounded(child, maxFiles = 2500)
                if (sz > 0L) {
                    folderSizes.add(FolderSizeInfo(child.name, child.absolutePath, sz, cnt))
                }
            }
        }

        val orderedCats = listOf(
            FileCategory.IMAGES,
            FileCategory.VIDEOS,
            FileCategory.AUDIO,
            FileCategory.DOCUMENTS,
            FileCategory.APK,
            FileCategory.ARCHIVES,
            FileCategory.INTERNAL
        ).mapNotNull { cat ->
            buckets[cat]?.let { (count, bytes) ->
                if (bytes > 0L) CategoryStat(cat, count, bytes) else null
            }
        }.sortedByDescending { it.totalBytes }

        AnalysisReport(
            categoryStats = orderedCats,
            largestFiles = allFiles.sortedByDescending { it.sizeBytes }.take(25),
            largestFolders = folderSizes.sortedByDescending { it.sizeBytes }.take(15),
            totalScannedBytes = orderedCats.sumOf { it.totalBytes }
        )
    }

    suspend fun findLargeFiles(minSizeBytes: Long = 10L * 1024L * 1024L): List<FileItem> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<FileItem>()
            val uri = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_MODIFIED,
                MediaStore.Files.FileColumns.MIME_TYPE
            )
        runCatching {
            val contentBase = MediaStore.Files.getContentUri("external")
            context.contentResolver.query(
                uri,
                projection,
                "${MediaStore.Files.FileColumns.SIZE} >= ?",
                arrayOf(minSizeBytes.toString()),
                "${MediaStore.Files.FileColumns.SIZE} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                while (cursor.moveToNext() && results.size < 100) {
                    currentCoroutineContext().ensureActive()
                    val name = cursor.getString(nameCol) ?: continue
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val id = if (idCol >= 0) cursor.getLong(idCol) else -1L
                    val cUri = if (id >= 0L) android.content.ContentUris.withAppendedId(contentBase, id).toString() else null
                    if (path == null && cUri == null) continue
                    if (path != null && File(path).isDirectory) continue
                    val key = path ?: cUri!!
                    results.add(
                        FileItem(
                            id = key,
                            name = name,
                            path = key,
                            contentUri = cUri,
                            isDirectory = false,
                            sizeBytes = cursor.getLong(sizeCol),
                            lastModifiedMillis = cursor.getLong(modCol) * 1000L,
                            mimeType = cursor.getString(mimeCol) ?: FileUtils.guessMimeType(name),
                            extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        )
                    )
                }
            }
        }
            results
        }

    suspend fun findDuplicates(): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val bySize = mutableMapOf<Long, MutableList<FileItem>>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                "${MediaStore.Files.FileColumns.SIZE} > 1024",
                null,
                "${MediaStore.Files.FileColumns.SIZE} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                var visited = 0
                while (cursor.moveToNext() && visited < 1500) {
                    currentCoroutineContext().ensureActive()
                    visited++
                    val id = cursor.getLong(idCol)
                    val cUri = android.content.ContentUris.withAppendedId(uri, id).toString()
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val f = path?.let { File(it) }
                    if (f != null && f.isDirectory) continue
                    val size = cursor.getLong(sizeCol)
                    val name = cursor.getString(nameCol) ?: f?.name ?: continue
                    val key = path ?: cUri
                    val item = FileItem(
                        id = key,
                        name = name,
                        path = key,
                        contentUri = cUri,
                        isDirectory = false,
                        sizeBytes = size,
                        lastModifiedMillis = cursor.getLong(modCol) * 1000L,
                        mimeType = cursor.getString(mimeCol) ?: FileUtils.guessMimeType(name),
                        extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    )
                    bySize.getOrPut(size) { mutableListOf() }.add(item)
                }
            }
        }

        val groups = mutableListOf<DuplicateGroup>()
        for ((size, candidates) in bySize) {
            if (candidates.size < 2) continue
            currentCoroutineContext().ensureActive()
            val byHash = mutableMapOf<String, MutableList<FileItem>>()
            for (item in candidates) {
                currentCoroutineContext().ensureActive()
                val hash = runCatching {
                    val file = File(item.path)
                    if (file.exists() && file.canRead()) {
                        computeHashForFile(file, "SHA-256")
                    } else if (item.contentUri != null) {
                        computeHashFromStream(context.contentResolver.openInputStream(Uri.parse(item.contentUri)), "SHA-256")
                    } else null
                }.getOrNull() ?: continue
                byHash.getOrPut(hash) { mutableListOf() }.add(item)
            }
            for ((hash, matches) in byHash) {
                if (matches.size >= 2) {
                    groups.add(DuplicateGroup(hash = hash, fileSize = size, files = matches))
                }
            }
        }
        groups.sortedByDescending { it.wastedBytes }
    }

    suspend fun findEmptyFolders(): List<FileItem> = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        val empties = mutableListOf<FileItem>()
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.addLast(root to 0)
        var visited = 0
        while (stack.isNotEmpty() && visited < 3000) {
            currentCoroutineContext().ensureActive()
            val (dir, depth) = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (!child.isDirectory) continue
                if (child.name.startsWith('.')) continue
                if (child.name == "Android" && depth == 0) continue
                visited++
                val sub = child.listFiles()
                if (sub != null && sub.isEmpty()) {
                    empties.add(
                        FileItem(
                            id = child.absolutePath,
                            name = child.name,
                            path = child.absolutePath,
                            isDirectory = true,
                            sizeBytes = 0L,
                            lastModifiedMillis = child.lastModified(),
                            mimeType = "vnd.android.document/directory",
                            extension = "",
                            childCount = 0
                        )
                    )
                } else if (depth < 5) {
                    stack.addLast(child to depth + 1)
                }
            }
        }
        empties.sortedBy { it.name }
    }

    suspend fun inspectApk(item: FileItem): ApkInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(item.path)
            if (!file.exists()) return@withContext null
            val pm = context.packageManager
            val flags = PackageManager.GET_PERMISSIONS
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, flags)
            } ?: return@withContext null

            val appInfo = pkgInfo.applicationInfo
            appInfo?.sourceDir = file.absolutePath
            appInfo?.publicSourceDir = file.absolutePath
            val appName = appInfo?.let { pm.getApplicationLabel(it).toString() } ?: item.name
            val drawable = appInfo?.let { runCatching { pm.getApplicationIcon(it) }.getOrNull() }
            val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
            ApkInfo(
                appName = appName,
                packageName = pkgInfo.packageName,
                versionName = pkgInfo.versionName ?: "—",
                versionCode = vCode,
                minSdk = appInfo?.minSdkVersion ?: 0,
                targetSdk = appInfo?.targetSdkVersion ?: 0,
                fileSizeBytes = file.length(),
                permissions = pkgInfo.requestedPermissions?.toList() ?: emptyList(),
                iconBitmap = drawable?.toBitmapSafe()
            )
        }.getOrNull()
    }

    suspend fun calculateChecksums(item: FileItem): ChecksumInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val openStream: () -> InputStream? = {
                if (item.isSaf) {
                    context.contentResolver.openInputStream(Uri.parse(item.contentUri ?: item.path))
                } else {
                    FileInputStream(File(item.path))
                }
            }
            val md5 = computeHashFromStream(openStream(), "MD5")
            val sha1 = computeHashFromStream(openStream(), "SHA-1")
            val sha256 = computeHashFromStream(openStream(), "SHA-256")
            ChecksumInfo(
                fileName = item.name,
                fileSizeBytes = item.sizeBytes,
                md5 = md5,
                sha1 = sha1,
                sha256 = sha256
            )
        }.getOrNull()
    }

    private fun computeHashForFile(file: File, algorithm: String): String {
        FileInputStream(file).use { return computeHashFromStream(it, algorithm) }
    }

    private fun computeHashFromStream(stream: InputStream?, algorithm: String): String {
        requireNotNull(stream) { "Unable to open file stream" }
        val digest = MessageDigest.getInstance(algorithm)
        val buffer = ByteArray(16 * 1024)
        stream.use { input ->
            var read = input.read(buffer)
            while (read > 0) {
                digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun folderSizeBounded(root: File, maxFiles: Int): Pair<Long, Int> {
        var total = 0L
        var count = 0
        val stack = ArrayDeque<File>()
        stack.addLast(root)
        while (stack.isNotEmpty() && count < maxFiles) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (c in children) {
                if (count >= maxFiles) break
                if (c.isDirectory) {
                    stack.addLast(c)
                } else {
                    total += c.length()
                    count++
                }
            }
        }
        return total to count
    }

    private fun Drawable.toBitmapSafe(): Bitmap? = runCatching {
        if (this is BitmapDrawable && bitmap != null) return bitmap
        val w = intrinsicWidth.coerceAtLeast(96)
        val h = intrinsicHeight.coerceAtLeast(96)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp
    }.getOrNull()
}
