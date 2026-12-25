package com.example.data.storage

import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.core.FileUtils
import com.example.data.local.SafRootEntity
import com.example.domain.model.BreadcrumbItem
import com.example.domain.model.FileCategory
import com.example.domain.model.FileItem
import com.example.domain.model.StorageOverview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

class StorageAccessService(private val context: Context) {

    fun internalRootPath(): String = Environment.getExternalStorageDirectory().absolutePath

    fun getStorageOverview(safRoots: List<SafRootEntity>): StorageOverview {
        val internalPath = Environment.getExternalStorageDirectory().path
        val statFs = runCatching { StatFs(internalPath) }.getOrNull()
        val total = statFs?.totalBytes ?: 0L
        val free = statFs?.availableBytes ?: 0L
        val used = (total - free).coerceAtLeast(0L)

        val extDirs = context.getExternalFilesDirs(null).filterNotNull()
        var sdTotal = 0L
        var sdFree = 0L
        var sdUsed = 0L
        var hasSd = false
        for (dir in extDirs) {
            if (Environment.isExternalStorageRemovable(dir)) {
                val sdStat = runCatching { StatFs(dir.path) }.getOrNull()
                if (sdStat != null && sdStat.totalBytes > 0L) {
                    sdTotal = sdStat.totalBytes
                    sdFree = sdStat.availableBytes
                    sdUsed = (sdTotal - sdFree).coerceAtLeast(0L)
                    hasSd = true
                    break
                }
            }
        }
        val sdRoot = safRoots.firstOrNull { it.isSdCard } ?: safRoots.firstOrNull()
        return StorageOverview(
            totalBytes = total,
            usedBytes = used,
            freeBytes = free,
            sdCardTotalBytes = sdTotal,
            sdCardUsedBytes = sdUsed,
            sdCardFreeBytes = sdFree,
            sdCardName = sdRoot?.displayName,
            sdCardTreeUri = sdRoot?.treeUri,
            hasSdCard = hasSd || sdRoot != null
        )
    }

    /**
     * Lists a directory using direct File API when allowed; on Android 11+ without All Files Access,
     * falls back to virtual public folders at the storage root so users never hit a blank screen.
     */
    suspend fun listDirectory(
        path: String,
        showHidden: Boolean
    ): Pair<List<FileItem>, Boolean> = withContext(Dispatchers.IO) {
        val dir = File(path)
        val children = runCatching { dir.listFiles() }.getOrNull()
        if (children != null && (children.isNotEmpty() || PermissionHelper.isAllFilesAccessGranted() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R)) {
            val mapped = children
                .filter { showHidden || !it.name.startsWith('.') }
                .map { it.toFileItem() }
            return@withContext mapped to false
        }

        val root = internalRootPath()
        if (path == root || path == "$root/") {
            return@withContext buildVirtualPublicFolders() to true
        }

        // Subfolder fallback via MediaStore bucket path when direct listing is blocked
        val subItems = queryMediaStoreByRelativeFolder(dir)
        subItems to (subItems.isEmpty() && !PermissionHelper.isAllFilesAccessGranted())
    }

    private fun buildVirtualPublicFolders(): List<FileItem> {
        val root = internalRootPath()
        val folders = listOf(
            "DCIM" to Environment.DIRECTORY_DCIM,
            "Pictures" to Environment.DIRECTORY_PICTURES,
            "Movies" to Environment.DIRECTORY_MOVIES,
            "Music" to Environment.DIRECTORY_MUSIC,
            "Download" to Environment.DIRECTORY_DOWNLOADS,
            "Documents" to Environment.DIRECTORY_DOCUMENTS,
            "Bluetooth" to "Bluetooth"
        )
        return folders.map { (label, rel) ->
            val target = File(root, rel)
            val count = runCatching { countMediaInFolderName(rel) }.getOrDefault(0)
            FileItem(
                id = "virtual_${target.absolutePath}",
                name = label,
                path = target.absolutePath,
                isDirectory = true,
                sizeBytes = 0L,
                lastModifiedMillis = target.lastModified(),
                mimeType = "vnd.android.document/directory",
                extension = "",
                childCount = count
            )
        }
    }

    private fun countMediaInFolderName(folderName: String): Int {
        val uri = MediaStore.Files.getContentUri("external")
        val selection = "${MediaStore.Files.FileColumns.DATA} LIKE ?"
        val args = arrayOf("%/$folderName/%")
        return runCatching {
            context.contentResolver.query(uri, arrayOf(MediaStore.Files.FileColumns._ID), selection, args, null)?.use {
                it.count
            } ?: 0
        }.getOrDefault(0)
    }

    private fun queryMediaStoreByRelativeFolder(dir: File): List<FileItem> {
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        val pathPrefix = dir.absolutePath.trimEnd('/') + "/"
        val items = mutableListOf<FileItem>()
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                "${MediaStore.Files.FileColumns.DATA} LIKE ?",
                arrayOf("$pathPrefix%"),
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                while (cursor.moveToNext() && items.size < 400) {
                    val name = cursor.getString(nameCol) ?: continue
                    val id = cursor.getLong(idCol)
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val mime = cursor.getString(mimeCol) ?: FileUtils.guessMimeType(name)
                    if (mime == "vnd.android.document/directory") continue
                    val contentUri = ContentUris.withAppendedId(uri, id).toString()
                    items.add(
                        FileItem(
                            id = path ?: contentUri,
                            name = name,
                            path = path ?: contentUri,
                            contentUri = contentUri,
                            isDirectory = false,
                            sizeBytes = cursor.getLong(sizeCol),
                            lastModifiedMillis = cursor.getLong(modCol) * 1000L,
                            mimeType = mime,
                            extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        )
                    )
                }
            }
        }
        return items
    }

    /**
     * Direct DocumentsContract batch query for SAF trees.
     */
    suspend fun listSafDirectory(
        treeUriString: String,
        documentUriString: String?,
        showHidden: Boolean
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return@withContext emptyList()
        val parentDocId = if (!documentUriString.isNullOrBlank()) {
            runCatching { DocumentsContract.getDocumentId(Uri.parse(documentUriString)) }
                .getOrElse { DocumentsContract.getTreeDocumentId(treeUri) }
        } else {
            DocumentsContract.getTreeDocumentId(treeUri)
        }
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val results = mutableListOf<FileItem>()
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol) ?: docId
                    if (!showHidden && name.startsWith('.')) continue
                    val mime = cursor.getString(mimeCol) ?: "*/*"
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (cursor.isNull(sizeCol)) 0L else cursor.getLong(sizeCol)
                    val modified = if (cursor.isNull(modCol)) 0L else cursor.getLong(modCol)
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    results.add(
                        FileItem(
                            id = docUri.toString(),
                            name = name,
                            path = docUri.toString(),
                            contentUri = docUri.toString(),
                            isDirectory = isDir,
                            sizeBytes = if (isDir) 0L else size,
                            lastModifiedMillis = modified,
                            mimeType = mime,
                            extension = ext,
                            isHidden = name.startsWith('.'),
                            isSaf = true,
                            safTreeUri = treeUriString
                        )
                    )
                }
            }
        }
        results
    }

    fun getSafRootDisplayName(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        return when {
            docId.isEmpty() -> "SAF Folder"
            docId.contains(":") -> {
                val after = docId.substringAfter(":")
                if (after.isNotBlank()) after.substringAfterLast("/") else docId.substringBefore(":")
            }
            else -> docId.substringAfterLast("/")
        }
    }

    fun isRemovableSafRoot(treeUri: Uri): Boolean {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        val volume = docId.substringBefore(":", "")
        return volume.isNotEmpty() && !volume.equals("primary", ignoreCase = true)
    }

    /**
     * Hybrid MediaStore + direct filesystem merged discovery for every category.
     * Ensures newly copied or unindexed photos/videos/files still show up reliably.
     */
    suspend fun listCategory(
        category: FileCategory,
        showHidden: Boolean,
        safRoots: List<SafRootEntity>
    ): List<FileItem> = withContext(Dispatchers.IO) {
        when (category) {
            FileCategory.INTERNAL -> listDirectory(internalRootPath(), showHidden).first
            FileCategory.DOWNLOADS -> {
                val merged = LinkedHashMap<String, FileItem>()
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (dir.exists()) {
                    listDirectory(dir.absolutePath, showHidden).first.forEach { merged[it.path] = it }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    queryMediaStore(MediaStore.Downloads.EXTERNAL_CONTENT_URI, 300).forEach {
                        merged.putIfAbsent(it.path, it)
                    }
                }
                merged.values.toList()
            }
            FileCategory.DCIM -> {
                val merged = LinkedHashMap<String, FileItem>()
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
                if (dir.exists()) {
                    listDirectory(dir.absolutePath, showHidden).first.forEach { merged[it.path] = it }
                }
                if (merged.isEmpty()) {
                    queryMediaStoreByRelativeFolder(dir).forEach { merged.putIfAbsent(it.path, it) }
                }
                merged.values.toList()
            }
            FileCategory.BLUETOOTH -> {
                val list = LinkedHashMap<String, FileItem>()
                listOf(
                    File(internalRootPath(), "Bluetooth"),
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Bluetooth")
                ).forEach { dir ->
                    if (dir.exists()) {
                        listDirectory(dir.absolutePath, showHidden).first.forEach { list.putIfAbsent(it.path, it) }
                    }
                }
                list.values.toList()
            }
            FileCategory.IMAGES -> {
                mergeMediaAndFs(
                    mediaItems = queryMediaStore(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, 600),
                    dirs = listOf(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    ),
                    matcher = { ext -> FileUtils.isImage(ext) },
                    showHidden = showHidden
                )
            }
            FileCategory.VIDEOS -> {
                mergeMediaAndFs(
                    mediaItems = queryMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, 600),
                    dirs = listOf(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    ),
                    matcher = { ext -> FileUtils.isVideo(ext) },
                    showHidden = showHidden
                )
            }
            FileCategory.AUDIO -> {
                mergeMediaAndFs(
                    mediaItems = queryMediaStore(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, 600),
                    dirs = listOf(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_ALARMS),
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_RINGTONES)
                    ),
                    matcher = { ext -> FileUtils.isAudio(ext) },
                    showHidden = showHidden
                )
            }
            FileCategory.DOCUMENTS -> queryDocumentsByExtension(
                setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "rtf", "md")
            )
            FileCategory.APK -> queryDocumentsByExtension(setOf("apk"))
            FileCategory.ARCHIVES -> queryDocumentsByExtension(setOf("zip", "rar", "7z", "tar", "gz"))
            FileCategory.SD_CARD -> {
                val root = safRoots.firstOrNull { it.isSdCard } ?: safRoots.firstOrNull()
                if (root != null) {
                    listSafDirectory(root.treeUri, null, showHidden)
                } else {
                    emptyList()
                }
            }
        }
    }

    private fun mergeMediaAndFs(
        mediaItems: List<FileItem>,
        dirs: List<File>,
        matcher: (String) -> Boolean,
        showHidden: Boolean
    ): List<FileItem> {
        val merged = LinkedHashMap<String, FileItem>()
        mediaItems.forEach { merged[it.path] = it }
        dirs.filter { it.exists() && it.isDirectory }.forEach { dir ->
            walkLimited(dir, maxDepth = 4, maxVisit = 1200, showHidden = showHidden) { file ->
                if (!file.isDirectory) {
                    val ext = file.extension.lowercase(Locale.ROOT)
                    if (matcher(ext)) {
                        val existing = merged[file.absolutePath]
                        if (existing == null) {
                            merged[file.absolutePath] = file.toFileItem()
                        }
                    }
                }
            }
        }
        return merged.values.sortedByDescending { it.lastModifiedMillis }
    }

    /**
     * Fast live counts for Dashboard category tiles.
     */
    suspend fun getCategoryCounts(safRoots: List<SafRootEntity>): Map<FileCategory, Int> =
        withContext(Dispatchers.IO) {
            val counts = mutableMapOf<FileCategory, Int>()
            counts[FileCategory.IMAGES] = countUri(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            counts[FileCategory.VIDEOS] = countUri(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            counts[FileCategory.AUDIO] = countUri(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)

            val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            counts[FileCategory.DOWNLOADS] = runCatching { dlDir.list()?.size ?: 0 }.getOrDefault(0).let {
                if (it > 0) it else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    countUri(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
                } else 0
            }
            val dcimDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
            counts[FileCategory.DCIM] = runCatching { dcimDir.list()?.size ?: 0 }.getOrDefault(0).let {
                if (it > 0) it else countMediaInFolderName(Environment.DIRECTORY_DCIM)
            }
            val btDir = File(internalRootPath(), "Bluetooth")
            counts[FileCategory.BLUETOOTH] = runCatching { btDir.list()?.size ?: 0 }.getOrDefault(0)

            val extCounts = countExtensionsFast()
            counts[FileCategory.DOCUMENTS] = extCounts.first
            counts[FileCategory.APK] = extCounts.second
            counts[FileCategory.ARCHIVES] = extCounts.third
            counts[FileCategory.INTERNAL] = runCatching { File(internalRootPath()).list()?.size ?: 7 }.getOrDefault(7)
            counts[FileCategory.SD_CARD] = safRoots.size
            counts
        }

    private fun countUri(uri: Uri): Int = runCatching {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use {
            it.count
        } ?: 0
    }.getOrDefault(0)

    private fun countExtensionsFast(): Triple<Int, Int, Int> {
        var docs = 0
        var apks = 0
        var archives = 0
        val uri = MediaStore.Files.getContentUri("external")
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Files.FileColumns.DISPLAY_NAME),
                "${MediaStore.Files.FileColumns.SIZE} > 0",
                null,
                null
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol) ?: continue
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    when {
                        FileUtils.isApk(ext) -> apks++
                        FileUtils.isArchive(ext) -> archives++
                        FileUtils.isDocument(ext) -> docs++
                    }
                }
            }
        }
        return Triple(docs, apks, archives)
    }

    /**
     * Triggers Android MediaScanner on common public directories (or specific paths) so
     * newly saved/moved/downloaded photos, videos, and files become visible immediately.
     */
    suspend fun rescanMedia(paths: List<String>? = null): Int = withContext(Dispatchers.IO) {
        val targetPaths = if (!paths.isNullOrEmpty()) {
            paths
        } else {
            val roots = listOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            )
            val collected = mutableListOf<String>()
            roots.filter { it.exists() }.forEach { dir ->
                collected.add(dir.absolutePath)
                walkLimited(dir, maxDepth = 2, maxVisit = 250, showHidden = false) { f ->
                    if (!f.isDirectory) collected.add(f.absolutePath)
                }
            }
            collected.distinct()
        }
        if (targetPaths.isEmpty()) return@withContext 0
        suspendCancellableCoroutine { cont ->
            var done = 0
            val total = targetPaths.size
            MediaScannerConnection.scanFile(context, targetPaths.toTypedArray(), null) { _, _ ->
                done++
                if (done >= total && cont.isActive) {
                    cont.resume(done)
                }
            }
        }
    }

    suspend fun queryRecentFiles(limit: Int = 20): List<FileItem> = withContext(Dispatchers.IO) {
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        val selection = "${MediaStore.Files.FileColumns.SIZE} > 0 AND ${MediaStore.Files.FileColumns.DISPLAY_NAME} IS NOT NULL"
        val items = mutableListOf<FileItem>()
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                selection,
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)

                while (cursor.moveToNext() && items.size < limit) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    if (name.startsWith('.')) continue
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val size = cursor.getLong(sizeCol)
                    val modified = cursor.getLong(modCol) * 1000L
                    val mime = cursor.getString(mimeCol) ?: FileUtils.guessMimeType(name)
                    if (mime == "vnd.android.document/directory") continue
                    val contentUri = ContentUris.withAppendedId(uri, id)
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    items.add(
                        FileItem(
                            id = path ?: contentUri.toString(),
                            name = name,
                            path = path ?: contentUri.toString(),
                            contentUri = contentUri.toString(),
                            isDirectory = false,
                            sizeBytes = size,
                            lastModifiedMillis = modified,
                            mimeType = mime,
                            extension = ext
                        )
                    )
                }
            }
        }
        items
    }

    suspend fun searchFiles(
        query: String,
        showHidden: Boolean,
        safRoots: List<SafRootEntity> = emptyList(),
        maxResults: Int = 200
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val found = LinkedHashMap<String, FileItem>()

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
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("%$clean%"),
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)

                while (cursor.moveToNext() && found.size < maxResults) {
                    val name = cursor.getString(nameCol) ?: continue
                    if (!showHidden && name.startsWith('.')) continue
                    val id = cursor.getLong(idCol)
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val fileObj = path?.let { File(it) }
                    val isDir = fileObj?.isDirectory == true
                    val contentUri = ContentUris.withAppendedId(uri, id).toString()
                    val key = path ?: contentUri
                    val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    found[key] = FileItem(
                        id = key,
                        name = name,
                        path = key,
                        contentUri = contentUri,
                        isDirectory = isDir,
                        sizeBytes = if (isDir) 0L else cursor.getLong(sizeCol),
                        lastModifiedMillis = cursor.getLong(modCol) * 1000L,
                        mimeType = cursor.getString(mimeCol) ?: FileUtils.guessMimeType(name),
                        extension = ext,
                        isHidden = name.startsWith('.')
                    )
                }
            }
        }

        val lowerQuery = clean.lowercase(Locale.ROOT)
        if (found.size < maxResults && PermissionHelper.isAllFilesAccessGranted()) {
            walkLimited(File(internalRootPath()), maxDepth = 4, maxVisit = 2500, showHidden = showHidden) { file ->
                if (found.size >= maxResults) return@walkLimited
                if (file.name.lowercase(Locale.ROOT).contains(lowerQuery)) {
                    found.putIfAbsent(file.absolutePath, file.toFileItem())
                }
            }
        }

        if (found.size < maxResults && safRoots.isNotEmpty()) {
            safRoots.forEach { root ->
                listSafDirectory(root.treeUri, null, showHidden).forEach { item ->
                    if (found.size < maxResults && item.name.lowercase(Locale.ROOT).contains(lowerQuery)) {
                        found.putIfAbsent(item.id, item)
                    }
                }
            }
        }
        found.values.toList()
    }

    private fun queryMediaStore(uri: Uri, limit: Int = 600): List<FileItem> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        val items = mutableListOf<FileItem>()
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)

                while (cursor.moveToNext() && items.size < limit) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val size = cursor.getLong(sizeCol)
                    val modified = cursor.getLong(modCol) * 1000L
                    val mime = cursor.getString(mimeCol) ?: FileUtils.guessMimeType(name)
                    val contentUri = ContentUris.withAppendedId(uri, id)
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    items.add(
                        FileItem(
                            id = path ?: contentUri.toString(),
                            name = name,
                            path = path ?: contentUri.toString(),
                            contentUri = contentUri.toString(),
                            isDirectory = false,
                            sizeBytes = size,
                            lastModifiedMillis = modified,
                            mimeType = mime,
                            extension = ext
                        )
                    )
                }
            }
        }
        return items
    }

    private fun queryDocumentsByExtension(extensions: Set<String>): List<FileItem> {
        val found = LinkedHashMap<String, FileItem>()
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
                null,
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)

                while (cursor.moveToNext() && found.size < 500) {
                    val name = cursor.getString(nameCol) ?: continue
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (ext !in extensions) continue
                    val id = cursor.getLong(idCol)
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val contentUri = ContentUris.withAppendedId(uri, id).toString()
                    val key = path ?: contentUri
                    found[key] = FileItem(
                        id = key,
                        name = name,
                        path = key,
                        contentUri = contentUri,
                        isDirectory = false,
                        sizeBytes = cursor.getLong(sizeCol),
                        lastModifiedMillis = cursor.getLong(modCol) * 1000L,
                        mimeType = cursor.getString(mimeCol) ?: FileUtils.guessMimeType(name),
                        extension = ext
                    )
                }
            }
        }
        val dirs = listOf(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            File(internalRootPath(), "Bluetooth")
        )
        dirs.filter { it.exists() && it.isDirectory }.forEach { dir ->
            walkLimited(dir, maxDepth = 3, maxVisit = 900, showHidden = false) { file ->
                if (!file.isDirectory) {
                    val ext = file.extension.lowercase(Locale.ROOT)
                    if (ext in extensions) {
                        found.putIfAbsent(file.absolutePath, file.toFileItem())
                    }
                }
            }
        }
        return found.values.sortedByDescending { it.lastModifiedMillis }
    }

    fun buildBreadcrumbs(path: String): List<BreadcrumbItem> {
        val root = internalRootPath()
        val list = mutableListOf<BreadcrumbItem>()
        if (!path.startsWith(root)) {
            return listOf(BreadcrumbItem(File(path).name.ifBlank { path }, path))
        }
        list.add(BreadcrumbItem("Internal", root))
        val relative = path.removePrefix(root).trim('/')
        if (relative.isEmpty()) return list
        var current = root
        relative.split('/').filter { it.isNotBlank() }.forEach { segment ->
            current = "$current/$segment"
            list.add(BreadcrumbItem(segment, current))
        }
        return list
    }

    fun File.toFileItem(): FileItem {
        val isDir = isDirectory
        val ext = if (isDir) "" else extension.lowercase(Locale.ROOT)
        val count = if (isDir) runCatching { list()?.size ?: 0 }.getOrDefault(0) else 0
        return FileItem(
            id = absolutePath,
            name = name.ifBlank { absolutePath },
            path = absolutePath,
            contentUri = null,
            isDirectory = isDir,
            sizeBytes = if (isDir) 0L else length(),
            lastModifiedMillis = lastModified(),
            mimeType = if (isDir) "vnd.android.document/directory" else FileUtils.guessMimeType(name),
            extension = ext,
            childCount = count,
            isHidden = name.startsWith('.')
        )
    }

    fun discoverMountedVolumes(): List<com.example.domain.model.MountedVolumeInfo> {
        val mgr = context.getSystemService(Context.STORAGE_SERVICE) as? android.os.storage.StorageManager
            ?: return emptyList()
        return mgr.storageVolumes.mapNotNull { vol ->
            val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                vol.directory
            } else {
                null
            }
            val label = vol.getDescription(context).ifBlank { if (vol.isRemovable) "Removable Drive" else "Internal" }
            val path = dir?.absolutePath
            val stat = path?.let { runCatching { StatFs(it) }.getOrNull() }
            val lower = label.lowercase(Locale.ROOT) + " " + (path?.lowercase(Locale.ROOT) ?: "")
            val isUsb = vol.isRemovable && (lower.contains("usb") || lower.contains("otg"))
            com.example.domain.model.MountedVolumeInfo(
                id = vol.uuid ?: label,
                label = label,
                path = path,
                isRemovable = vol.isRemovable,
                isUsbOtg = isUsb,
                totalBytes = stat?.totalBytes ?: 0L,
                freeBytes = stat?.availableBytes ?: 0L
            )
        }
    }

    private fun walkLimited(
        root: File,
        maxDepth: Int,
        maxVisit: Int,
        showHidden: Boolean,
        onFile: (File) -> Unit
    ) {
        var visited = 0
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.addLast(root to 0)
        while (stack.isNotEmpty() && visited < maxVisit) {
            val (current, depth) = stack.removeLast()
            val children = runCatching { current.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (visited >= maxVisit) return
                if (!showHidden && child.name.startsWith('.')) continue
                if (child.name == "Android" && depth == 0) continue
                visited++
                onFile(child)
                if (child.isDirectory && depth + 1 < maxDepth) {
                    stack.addLast(child to depth + 1)
                }
            }
        }
    }
}
