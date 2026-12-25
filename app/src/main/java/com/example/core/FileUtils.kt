package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.domain.model.AppLanguage
import com.example.domain.model.BatchRenameConfig
import com.example.domain.model.FileItem
import com.example.domain.model.SortField
import java.io.File
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileUtils {

    private val imageExts = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg")
    private val videoExts = setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "3gp", "webm", "m4v")
    private val audioExts = setOf("mp3", "wav", "aac", "ogg", "flac", "m4a", "opus", "wma", "amr")
    private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "rtf", "md", "json", "xml", "log", "html")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
    private val textExts = setOf("txt", "md", "json", "xml", "csv", "log", "kt", "java", "py", "js", "html", "css", "ini", "properties", "gradle", "yml", "yaml", "sh")

    fun isImage(ext: String, mime: String = ""): Boolean =
        ext.lowercase(Locale.ROOT) in imageExts || mime.startsWith("image/")

    fun isVideo(ext: String, mime: String = ""): Boolean =
        ext.lowercase(Locale.ROOT) in videoExts || mime.startsWith("video/")

    fun isAudio(ext: String, mime: String = ""): Boolean =
        ext.lowercase(Locale.ROOT) in audioExts || mime.startsWith("audio/")

    fun isPdf(ext: String, mime: String = ""): Boolean =
        ext.lowercase(Locale.ROOT) == "pdf" || mime == "application/pdf"

    fun isApk(ext: String, mime: String = ""): Boolean =
        ext.lowercase(Locale.ROOT) == "apk" || mime == "application/vnd.android.package-archive"

    fun isArchive(ext: String): Boolean = ext.lowercase(Locale.ROOT) in archiveExts

    fun isZip(ext: String): Boolean = ext.lowercase(Locale.ROOT) == "zip"

    fun isDocument(ext: String): Boolean = ext.lowercase(Locale.ROOT) in docExts

    fun isText(ext: String, mime: String = ""): Boolean =
        ext.lowercase(Locale.ROOT) in textExts || mime.startsWith("text/")

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        val df = if (index == 0) DecimalFormat("#,##0") else DecimalFormat("#,##0.##")
        return "${df.format(value)} ${units[index]}"
    }

    fun formatDate(millis: Long, language: AppLanguage): String {
        if (millis <= 0L) return "—"
        val locale = if (language == AppLanguage.BN) Locale("bn", "BD") else Locale.getDefault()
        return runCatching {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", locale).format(Date(millis))
        }.getOrElse {
            SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
        }
    }

    fun formatDuration(millis: Long): String {
        val totalSec = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) "%d:%02d:%02d".format(hours, mins, secs) else "%02d:%02d".format(mins, secs)
    }

    fun guessMimeType(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext == "apk") return "application/vnd.android.package-archive"
        if (ext == "rar") return "application/x-rar-compressed"
        if (ext == "7z") return "application/x-7z-compressed"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    fun sortFiles(items: List<FileItem>, field: SortField, ascending: Boolean): List<FileItem> {
        val dirComparator = compareBy<FileItem> { !it.isDirectory }
        val fieldComparator = when (field) {
            SortField.NAME -> compareBy<FileItem, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.SIZE -> compareBy<FileItem> { it.sizeBytes }
            SortField.DATE -> compareBy<FileItem> { it.lastModifiedMillis }
            SortField.TYPE -> compareBy<FileItem, String>(String.CASE_INSENSITIVE_ORDER) { it.extension }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val combined = if (ascending) {
            dirComparator.then(fieldComparator)
        } else {
            dirComparator.then(fieldComparator.reversed())
        }
        return items.sortedWith(combined)
    }

    fun previewBatchRename(originalName: String, isDirectory: Boolean, index: Int, config: BatchRenameConfig): String {
        val dotIdx = if (!isDirectory) originalName.lastIndexOf('.') else -1
        val baseName = if (dotIdx > 0) originalName.substring(0, dotIdx) else originalName
        val ext = if (dotIdx > 0) originalName.substring(dotIdx) else ""
        var updated = baseName
        if (config.findText.isNotEmpty()) {
            updated = updated.replace(config.findText, config.replaceText, ignoreCase = false)
        }
        updated = "${config.prefix}$updated${config.suffix}"
        if (config.addNumbering) {
            updated = "${updated}_${config.startNumber + index}"
        }
        val clean = updated.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
        return if (clean.isEmpty()) originalName else "$clean$ext"
    }

    fun uniqueTargetFile(parent: File, desiredName: String): File {
        var candidate = File(parent, desiredName)
        if (!candidate.exists()) return candidate
        val dotIdx = desiredName.lastIndexOf('.')
        val base = if (dotIdx > 0) desiredName.substring(0, dotIdx) else desiredName
        val ext = if (dotIdx > 0) desiredName.substring(dotIdx) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(parent, "${base}_($counter)$ext")
            counter++
        }
        return candidate
    }

    fun safeUriForFile(context: Context, item: FileItem): Uri? {
        if (item.isSaf) return item.parsedUri
        val file = File(item.path)
        if (file.exists()) {
            return runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.getOrNull() ?: item.parsedUri
        }
        return item.parsedUri
    }

    fun openExternally(context: Context, item: FileItem): Boolean {
        val uri = safeUriForFile(context, item) ?: return false
        val mime = item.mimeType.ifBlank { guessMimeType(item.name) }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, item.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    fun shareItems(context: Context, items: List<FileItem>): Boolean {
        val uris = ArrayList(items.mapNotNull { if (!it.isDirectory) safeUriForFile(context, it) else null })
        if (uris.isEmpty()) return false
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(Intent.createChooser(intent, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var sum = 0L
        dir.listFiles()?.forEach { child ->
            sum += if (child.isDirectory) dirSizeBytes(child) else child.length()
        }
        return sum
    }

    fun clearDirContents(dir: File) {
        if (!dir.exists()) return
        dir.listFiles()?.forEach { it.deleteRecursively() }
    }
}
