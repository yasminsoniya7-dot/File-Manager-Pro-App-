package com.example.domain.model

import android.net.Uri

enum class AppLanguage(val code: String) {
    BN("bn"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: BN
    }
}

enum class ThemeMode(val key: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: LIGHT
    }
}

enum class ViewMode(val key: String) {
    LIST("list"),
    GRID("grid");

    companion object {
        fun fromKey(key: String?): ViewMode =
            entries.firstOrNull { it.key == key } ?: LIST
    }
}

enum class SortField(val key: String) {
    NAME("name"),
    SIZE("size"),
    DATE("date"),
    TYPE("type");

    companion object {
        fun fromKey(key: String?): SortField =
            entries.firstOrNull { it.key == key } ?: NAME
    }
}

enum class FileCategory(val key: String) {
    INTERNAL("internal"),
    DOWNLOADS("downloads"),
    DOCUMENTS("documents"),
    IMAGES("images"),
    VIDEOS("videos"),
    AUDIO("audio"),
    APK("apk"),
    ARCHIVES("archives"),
    DCIM("dcim"),
    BLUETOOTH("bluetooth"),
    SD_CARD("sd_card")
}

enum class ExplorerFilter {
    ALL,
    FOLDERS,
    IMAGES,
    VIDEOS,
    AUDIO,
    DOCS,
    APK,
    ARCHIVES
}

data class ZipEntryInfo(
    val name: String,
    val sizeBytes: Long,
    val isDirectory: Boolean
)

data class FileItem(
    val id: String,
    val name: String,
    val path: String,
    val contentUri: String? = null,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val mimeType: String,
    val extension: String,
    val childCount: Int = 0,
    val isHidden: Boolean = false,
    val isSaf: Boolean = false,
    val safTreeUri: String? = null,
    val isFavorite: Boolean = false,
    val tagLabel: String? = null,
    val tagColorHex: Long? = null,
    val note: String? = null
) {
    val parsedUri: Uri?
        get() = contentUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
}

data class BreadcrumbItem(
    val label: String,
    val path: String,
    val isSaf: Boolean = false,
    val safTreeUri: String? = null
)

data class StorageOverview(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val sdCardTotalBytes: Long = 0L,
    val sdCardUsedBytes: Long = 0L,
    val sdCardFreeBytes: Long = 0L,
    val sdCardName: String? = null,
    val sdCardTreeUri: String? = null,
    val hasSdCard: Boolean = false
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class CategoryStat(
    val category: FileCategory,
    val fileCount: Int,
    val totalBytes: Long
)

data class FolderSizeInfo(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val fileCount: Int
)

data class DuplicateGroup(
    val hash: String,
    val fileSize: Long,
    val files: List<FileItem>
) {
    val wastedBytes: Long
        get() = fileSize * (files.size - 1).coerceAtLeast(0)
}

data class ApkInfo(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val fileSizeBytes: Long,
    val permissions: List<String>,
    val iconBitmap: android.graphics.Bitmap? = null
)

data class ChecksumInfo(
    val fileName: String,
    val fileSizeBytes: Long,
    val md5: String,
    val sha1: String,
    val sha256: String
)

data class ClipboardState(
    val items: List<FileItem> = emptyList(),
    val isMove: Boolean = false
) {
    val hasItems: Boolean get() = items.isNotEmpty()
}

data class BatchRenameConfig(
    val prefix: String = "",
    val suffix: String = "",
    val findText: String = "",
    val replaceText: String = "",
    val addNumbering: Boolean = false,
    val startNumber: Int = 1
)

sealed interface ExplorerSource {
    data class Directory(val path: String) : ExplorerSource
    data class SafFolder(val treeUri: String, val documentUri: String, val displayName: String) : ExplorerSource
    data class Category(val category: FileCategory) : ExplorerSource
    data class Search(val query: String) : ExplorerSource
}

sealed interface PreviewTarget {
    data class Image(val item: FileItem, val siblings: List<FileItem>) : PreviewTarget
    data class Video(val item: FileItem) : PreviewTarget
    data class Audio(val item: FileItem) : PreviewTarget
    data class Pdf(val item: FileItem) : PreviewTarget
    data class Text(val item: FileItem) : PreviewTarget
    data class Apk(val item: FileItem) : PreviewTarget
    data class Zip(val item: FileItem) : PreviewTarget
}

data class PermissionStatus(
    val hasAllFilesAccess: Boolean,
    val hasMediaAccess: Boolean,
    val hasLegacyReadWrite: Boolean,
    val safRootsCount: Int,
    val hasPartialVisualAccess: Boolean = false
) {
    val hasAnyStorageAccess: Boolean
        get() = hasAllFilesAccess || hasMediaAccess || hasPartialVisualAccess || hasLegacyReadWrite || safRootsCount > 0
}
