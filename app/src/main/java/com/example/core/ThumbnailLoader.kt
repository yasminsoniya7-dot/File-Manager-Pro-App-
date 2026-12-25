package com.example.core

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import com.example.domain.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lightweight bounded in-memory thumbnail cache (max ~12 MB) tuned for 4GB RAM Android devices.
 * Decodes real video frames and APK launcher icons off the main thread.
 */
object ThumbnailLoader {

    private const val MAX_CACHE_BYTES = 12 * 1024 * 1024

    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun getCached(key: String): Bitmap? = cache.get(key)

    fun clear() {
        cache.evictAll()
    }

    suspend fun loadVideoThumbnail(context: Context, item: FileItem): Bitmap? = withContext(Dispatchers.IO) {
        val key = "vid_${item.id}"
        cache.get(key)?.let { return@withContext it }

        val bmp = runCatching {
            val uri = item.parsedUri ?: File(item.path).takeIf { it.exists() }?.let { Uri.fromFile(it) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri != null && uri.scheme == "content") {
                context.contentResolver.loadThumbnail(uri, Size(240, 240), null)
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    val file = File(item.path)
                    if (file.exists() && file.canRead()) {
                        retriever.setDataSource(file.absolutePath)
                    } else if (uri != null) {
                        retriever.setDataSource(context, uri)
                    } else {
                        return@runCatching null
                    }
                    retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }.getOrNull()

        if (bmp != null) {
            val scaled = scaleDown(bmp, 240)
            cache.put(key, scaled)
            return@withContext scaled
        }
        null
    }

    suspend fun loadApkIcon(context: Context, item: FileItem): Bitmap? = withContext(Dispatchers.IO) {
        val key = "apk_${item.id}"
        cache.get(key)?.let { return@withContext it }

        val file = File(item.path)
        if (!file.exists() || !file.canRead()) return@withContext null

        val bmp = runCatching {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, 0)
            } ?: return@runCatching null
            val appInfo = pkgInfo.applicationInfo ?: return@runCatching null
            appInfo.sourceDir = file.absolutePath
            appInfo.publicSourceDir = file.absolutePath
            val drawable = pm.getApplicationIcon(appInfo)
            drawableToBitmap(drawable, 128)
        }.getOrNull()

        if (bmp != null) {
            cache.put(key, bmp)
        }
        bmp
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return scaleDown(drawable.bitmap, sizePx)
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }
}
