package com.example.data.service

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.domain.model.FileDiffLine
import com.example.domain.model.FileDiffResult
import com.example.domain.model.FileItem
import com.example.domain.model.MediaMetadataInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class MediaMetadataService(private val context: Context) {

    suspend fun extractMediaMetadata(item: FileItem): MediaMetadataInfo = withContext(Dispatchers.IO) {
        val ext = item.extension.lowercase()
        if (item.mimeType.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "heic")) {
            return@withContext extractImageMetadata(item)
        }
        extractAudioVideoMetadata(item)
    }

    private fun extractImageMetadata(item: FileItem): MediaMetadataInfo {
        var width = 0
        var height = 0
        var camera: String? = null
        var dateTaken: String? = null
        var orientation: String? = null
        var hasGps = false

        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (item.isSaf || !File(item.path).exists()) {
                item.parsedUri?.let { uri ->
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                }
            } else {
                BitmapFactory.decodeFile(item.path, opts)
            }
            width = opts.outWidth
            height = opts.outHeight
        }

        runCatching {
            val exif = if (File(item.path).exists()) {
                ExifInterface(item.path)
            } else {
                item.parsedUri?.let { uri ->
                    context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                }
            }
            if (exif != null) {
                val make = exif.getAttribute(ExifInterface.TAG_MAKE).orEmpty().trim()
                val model = exif.getAttribute(ExifInterface.TAG_MODEL).orEmpty().trim()
                camera = listOf(make, model).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { null }
                dateTaken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                val ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                orientation = ori.toString()
                hasGps = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE) != null
            }
        }

        return MediaMetadataInfo(
            fileName = item.name,
            mimeType = item.mimeType,
            fileSizeBytes = item.sizeBytes,
            resolution = if (width > 0 && height > 0) "${width}x${height}" else null,
            cameraMakeModel = camera,
            dateTaken = dateTaken,
            orientation = orientation,
            gpsPresent = hasGps
        )
    }

    private fun extractAudioVideoMetadata(item: FileItem): MediaMetadataInfo {
        val retriever = MediaMetadataRetriever()
        return try {
            val f = File(item.path)
            if (f.exists() && f.canRead()) {
                retriever.setDataSource(f.absolutePath)
            } else if (item.parsedUri != null) {
                retriever.setDataSource(context, item.parsedUri)
            }
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val date = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
            MediaMetadataInfo(
                fileName = item.name,
                mimeType = item.mimeType,
                fileSizeBytes = item.sizeBytes,
                resolution = if (!w.isNullOrEmpty() && !h.isNullOrEmpty()) "${w}x${h}" else null,
                durationMs = duration,
                bitrateBps = bitrate,
                title = title,
                artist = artist,
                album = album,
                dateTaken = date
            )
        } catch (_: Throwable) {
            MediaMetadataInfo(item.name, item.mimeType, item.sizeBytes)
        } finally {
            runCatching { retriever.release() }
        }
    }
}

class FileDiffService(private val context: Context) {

    suspend fun compareFiles(left: FileItem, right: FileItem): Result<FileDiffResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val leftSha = sha256(left)
                val rightSha = sha256(right)
                val identical = leftSha.isNotEmpty() && leftSha == rightSha
                val leftBytes = readBoundedBytes(left, 128 * 1024)
                val rightBytes = readBoundedBytes(right, 128 * 1024)
                val isBinary = leftBytes.take(512).any { it == 0.toByte() } || rightBytes.take(512).any { it == 0.toByte() }

                val diffLines = if (isBinary) {
                    emptyList()
                } else {
                    val lLines = leftBytes.toString(Charsets.UTF_8).lines()
                    val rLines = rightBytes.toString(Charsets.UTF_8).lines()
                    val max = maxOf(lLines.size, rLines.size).coerceAtMost(350)
                    (0 until max).map { idx ->
                        val l = lLines.getOrNull(idx).orEmpty()
                        val r = rLines.getOrNull(idx).orEmpty()
                        FileDiffLine(
                            leftLineNumber = if (idx < lLines.size) idx + 1 else null,
                            rightLineNumber = if (idx < rLines.size) idx + 1 else null,
                            leftText = l,
                            rightText = r,
                            isChanged = l != r
                        )
                    }
                }

                FileDiffResult(
                    leftName = left.name,
                    rightName = right.name,
                    leftSize = left.sizeBytes,
                    rightSize = right.sizeBytes,
                    leftSha256 = leftSha,
                    rightSha256 = rightSha,
                    identicalBytes = identical,
                    diffLines = diffLines,
                    isBinary = isBinary
                )
            }
        }

    suspend fun saveTextContent(item: FileItem, newContent: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = newContent.toByteArray(Charsets.UTF_8)
                if (item.isSaf || !File(item.path).canWrite()) {
                    val uri = item.parsedUri ?: Uri.parse(item.path)
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                        ?: error("File is read-only")
                } else {
                    File(item.path).writeBytes(bytes)
                }
            }
        }

    private fun readBoundedBytes(item: FileItem, maxBytes: Int): ByteArray {
        val stream = if (item.isSaf || !File(item.path).exists()) {
            item.parsedUri?.let { context.contentResolver.openInputStream(it) }
        } else {
            FileInputStream(File(item.path))
        } ?: return ByteArray(0)
        return stream.use { input ->
            val buf = ByteArray(maxBytes)
            val r = input.read(buf)
            if (r <= 0) ByteArray(0) else buf.copyOfRange(0, r)
        }
    }

    private fun sha256(item: FileItem): String = runCatching {
        val stream = if (item.isSaf || !File(item.path).exists()) {
            item.parsedUri?.let { context.contentResolver.openInputStream(it) }
        } else {
            FileInputStream(File(item.path))
        } ?: return ""
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        stream.use { input ->
            var r = input.read(buf)
            while (r > 0) {
                digest.update(buf, 0, r)
                r = input.read(buf)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")
}
