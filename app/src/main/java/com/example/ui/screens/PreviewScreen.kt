package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.core.FileUtils
import com.example.domain.model.ApkInfo
import com.example.domain.model.ChecksumInfo
import com.example.domain.model.FileItem
import com.example.domain.model.MediaMetadataInfo
import com.example.domain.model.PreviewTarget
import com.example.domain.model.ZipEntryInfo
import com.example.i18n.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PreviewScreen(
    target: PreviewTarget,
    apkInfo: ApkInfo?,
    isInspectingApk: Boolean,
    onInspectApk: (FileItem) -> Unit,
    zipEntries: List<ZipEntryInfo>,
    isReadingZip: Boolean,
    onInspectZip: (FileItem) -> Unit,
    onExtractZip: (FileItem) -> Unit,
    mediaMetadata: MediaMetadataInfo? = null,
    onLoadMediaMetadata: (FileItem) -> Unit = {},
    onOpenInApkInspector: (FileItem) -> Unit = {},
    onOpenInCodeStudio: (FileItem) -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showMetadataDialog by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)

    val currentItem = when (target) {
        is PreviewTarget.Image -> target.item
        is PreviewTarget.Video -> target.item
        is PreviewTarget.Audio -> target.item
        is PreviewTarget.Pdf -> target.item
        is PreviewTarget.Text -> target.item
        is PreviewTarget.Apk -> target.item
        is PreviewTarget.Zip -> target.item
    }

    LaunchedEffect(target) {
        when (target) {
            is PreviewTarget.Apk -> onInspectApk(target.item)
            is PreviewTarget.Zip -> onInspectZip(target.item)
            else -> Unit
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (target is PreviewTarget.Image || target is PreviewTarget.Video) Color.Black else MaterialTheme.colorScheme.background)
    ) {
        val barColor = if (target is PreviewTarget.Image || target is PreviewTarget.Video) Color.Black.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surface
        val barContent = if (target is PreviewTarget.Image || target is PreviewTarget.Video) Color.White else MaterialTheme.colorScheme.onSurface

        Surface(color = barColor, contentColor = barContent) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = strings.close, tint = barContent)
                }
                Text(
                    text = currentItem.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = barContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (target is PreviewTarget.Image || target is PreviewTarget.Video || target is PreviewTarget.Audio) {
                    IconButton(onClick = {
                        onLoadMediaMetadata(currentItem)
                        showMetadataDialog = true
                    }) {
                        Icon(Icons.Outlined.Info, contentDescription = strings.ultimate.mediaMetadataTitle, tint = barContent)
                    }
                }
                if (target is PreviewTarget.Text) {
                    IconButton(onClick = { onOpenInCodeStudio(currentItem) }) {
                        Icon(Icons.Outlined.Code, contentDescription = strings.ultimate.modCodeStudio, tint = barContent)
                    }
                }
                if (target is PreviewTarget.Apk) {
                    IconButton(onClick = { onOpenInApkInspector(currentItem) }) {
                        Icon(Icons.Outlined.Android, contentDescription = strings.ultimate.modApkInspector, tint = barContent)
                    }
                }
                IconButton(onClick = { FileUtils.shareItems(context, listOf(currentItem)) }) {
                    Icon(Icons.Outlined.Share, contentDescription = strings.share, tint = barContent)
                }
                IconButton(onClick = { FileUtils.openExternally(context, currentItem) }) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = strings.openExternally, tint = barContent)
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (target) {
                is PreviewTarget.Image -> ImagePreviewContent(target)
                is PreviewTarget.Video -> VideoPreviewContent(target.item)
                is PreviewTarget.Audio -> AudioPreviewContent(target.item)
                is PreviewTarget.Pdf -> PdfPreviewContent(target.item)
                is PreviewTarget.Text -> TextPreviewContent(target.item)
                is PreviewTarget.Apk -> ApkPreviewContent(target.item, apkInfo, isInspectingApk)
                is PreviewTarget.Zip -> ZipPreviewContent(target.item, zipEntries, isReadingZip) {
                    onExtractZip(target.item)
                    onClose()
                }
            }
        }
    }

    if (showMetadataDialog) {
        AlertDialog(
            onDismissRequest = { showMetadataDialog = false },
            title = { Text(strings.ultimate.mediaMetadataTitle) },
            text = {
                val meta = mediaMetadata
                if (meta == null) {
                    CircularProgressIndicator()
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoLine(strings.propName, meta.fileName)
                        InfoLine(strings.propType, meta.mimeType)
                        InfoLine(strings.propSize, FileUtils.formatSize(meta.fileSizeBytes))
                        meta.resolution?.let { InfoLine("Resolution", it) }
                        meta.durationMs?.let { InfoLine("Duration", FileUtils.formatDuration(it)) }
                        meta.bitrateBps?.let { InfoLine("Bitrate", "${it / 1000} kbps") }
                        meta.title?.let { InfoLine("Title", it) }
                        meta.artist?.let { InfoLine("Artist", it) }
                        meta.album?.let { InfoLine("Album", it) }
                        meta.cameraMakeModel?.let { InfoLine("Camera", it) }
                        meta.dateTaken?.let { InfoLine("Date Taken", it) }
                        meta.orientation?.let { InfoLine("Orientation", it) }
                        if (meta.gpsPresent) InfoLine("GPS EXIF", "Present")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showMetadataDialog = false }) { Text(strings.close) }
            }
        )
    }
}

@Composable
private fun ZipPreviewContent(
    item: FileItem,
    entries: List<ZipEntryInfo>,
    isLoading: Boolean,
    onExtractAll: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.FolderZip, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.zipContents, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "${entries.size} ${strings.zipEntriesCount} • ${FileUtils.formatSize(item.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onExtractAll, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Outlined.Unarchive, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.extractAllBtn)
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(strings.zipEmpty, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(entries, key = { it.name }) { entry ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (entry.isDirectory) Icons.Outlined.Folder else Icons.Outlined.InsertDriveFile,
                                contentDescription = entry.name,
                                tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.name.trimEnd('/'),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!entry.isDirectory && entry.sizeBytes > 0L) {
                                    Text(
                                        text = FileUtils.formatSize(entry.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImagePreviewContent(target: PreviewTarget.Image) {
    val startIndex = target.siblings.indexOfFirst { it.id == target.item.id }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = startIndex) { target.siblings.size }

    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
        val img = target.siblings[page]
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        val model: Any? = img.parsedUri ?: File(img.path).takeIf { it.exists() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = newScale
                        offset = if (newScale > 1f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = model,
                contentDescription = img.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
        }
    }
}

@Composable
private fun VideoPreviewContent(item: FileItem) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val uri = remember(item) { FileUtils.safeUriForFile(context, item) }
    var hasError by remember { mutableStateOf(false) }

    if (uri == null || hasError) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(strings.videoError, color = Color.White)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { FileUtils.openExternally(context, item) }) {
                    Text(strings.openExternally)
                }
            }
        }
        return
    }

    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                val controller = MediaController(ctx)
                controller.setAnchorView(this)
                setMediaController(controller)
                setVideoURI(uri)
                setOnPreparedListener { mp ->
                    mp.isLooping = false
                    start()
                }
                setOnErrorListener { _, _, _ ->
                    hasError = true
                    true
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
        onRelease = { it.stopPlayback() }
    )
}

@Composable
private fun AudioPreviewContent(item: FileItem) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val uri = remember(item) { FileUtils.safeUriForFile(context, item) }

    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(uri) {
        val mp = uri?.let {
            runCatching {
                MediaPlayer().apply {
                    setDataSource(context, it)
                    prepare()
                    durationMs = duration.toLong().coerceAtLeast(0L)
                    setOnCompletionListener { isPlaying = false }
                }
            }.getOrNull()
        }
        player = mp
        onDispose {
            runCatching {
                mp?.stop()
                mp?.release()
            }
        }
    }

    LaunchedEffect(isPlaying, player) {
        while (isPlaying && player != null) {
            positionMs = runCatching { player?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
            delay(300L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(140.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.AudioFile,
                contentDescription = item.name,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(item.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(
            if (isPlaying) strings.audioPlaying else strings.audioPaused,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(24.dp))
        Slider(
            value = if (durationMs > 0L) positionMs.toFloat() / durationMs.toFloat() else 0f,
            onValueChange = { frac ->
                val targetPos = (frac * durationMs).toLong()
                positionMs = targetPos
                runCatching { player?.seekTo(targetPos.toInt()) }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(FileUtils.formatDuration(positionMs), style = MaterialTheme.typography.labelSmall)
            Text(FileUtils.formatDuration(durationMs), style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(24.dp))
        Surface(
            onClick = {
                player?.let { mp ->
                    if (isPlaying) {
                        mp.pause()
                        isPlaying = false
                    } else {
                        mp.start()
                        isPlaying = true
                    }
                }
            },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) strings.audioPaused else strings.audioPlaying,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
private fun PdfPreviewContent(item: FileItem) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var loadError by remember { mutableStateOf(false) }

    DisposableEffect(item.path) {
        val opened = runCatching {
            val descriptor = if (item.isSaf) {
                context.contentResolver.openFileDescriptor(Uri.parse(item.contentUri ?: item.path), "r")
            } else {
                ParcelFileDescriptor.open(File(item.path), ParcelFileDescriptor.MODE_READ_ONLY)
            }
            if (descriptor != null) {
                val r = PdfRenderer(descriptor)
                pfd = descriptor
                renderer = r
                pageCount = r.pageCount
                true
            } else false
        }.getOrDefault(false)
        if (!opened) loadError = true

        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    LaunchedEffect(renderer, pageIndex) {
        val r = renderer ?: return@LaunchedEffect
        if (pageIndex in 0 until r.pageCount) {
            val bmp = withContext(Dispatchers.IO) {
                r.openPage(pageIndex).use { page ->
                    val w = (page.width * 2).coerceAtMost(1440)
                    val h = (page.height * 2).coerceAtMost(2200)
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
            pageBitmap = bmp
        }
    }

    if (loadError) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            OutlinedButton(onClick = { FileUtils.openExternally(context, item) }) {
                Text(strings.openExternally)
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = pageBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "${strings.pageLabel} ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator()
            }
        }
        if (pageCount > 0) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = { if (pageIndex > 0) pageIndex-- },
                        enabled = pageIndex > 0
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.NavigateBefore, contentDescription = strings.prevPage)
                        Text(strings.prevPage)
                    }
                    Text(
                        "${strings.pageLabel} ${pageIndex + 1} / $pageCount",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedButton(
                        onClick = { if (pageIndex + 1 < pageCount) pageIndex++ },
                        enabled = pageIndex + 1 < pageCount
                    ) {
                        Text(strings.nextPage)
                        Icon(Icons.AutoMirrored.Outlined.NavigateNext, contentDescription = strings.nextPage)
                    }
                }
            }
        }
    }
}

@Composable
private fun TextPreviewContent(item: FileItem) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var content by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(item.path) {
        content = withContext(Dispatchers.IO) {
            runCatching {
                val stream = if (item.isSaf) {
                    context.contentResolver.openInputStream(Uri.parse(item.contentUri ?: item.path))
                } else {
                    File(item.path).inputStream()
                }
                stream?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                    val buf = CharArray(150_000)
                    val len = reader.read(buf)
                    if (len > 0) String(buf, 0, len) else ""
                }
            }.getOrNull()
        }
    }

    val text = content
    if (text == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else if (text.isBlank()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(strings.textPreviewEmpty, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else if (item.extension.equals("md", true) || item.extension.equals("markdown", true)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            text.lines().forEach { line ->
                when {
                    line.startsWith("# ") -> Text(line.removePrefix("# "), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    line.startsWith("## ") -> Text(line.removePrefix("## "), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    line.startsWith("### ") -> Text(line.removePrefix("### "), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    line.startsWith("- ") || line.startsWith("* ") -> Text("• " + line.drop(2), style = MaterialTheme.typography.bodyMedium)
                    else -> Text(line, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ApkPreviewContent(
    item: FileItem,
    info: ApkInfo?,
    isLoading: Boolean
) {
    val strings = LocalAppStrings.current
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (info == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(strings.operationFailed, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (info.iconBitmap != null) {
                        Image(
                            bitmap = info.iconBitmap.asImageBitmap(),
                            contentDescription = info.appName,
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(info.appName, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(info.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(FileUtils.formatSize(info.fileSizeBytes), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoLine(strings.apkVersion, "${info.versionName} (${info.versionCode})")
                    InfoLine(strings.apkMinSdk, "API ${info.minSdk}")
                    InfoLine(strings.apkTargetSdk, "API ${info.targetSdk}")
                }
            }
        }
        item {
            Text(
                "${strings.apkPermissions} (${info.permissions.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
        if (info.permissions.isEmpty()) {
            item { Text(strings.noPermissions, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(info.permissions) { perm ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = perm.removePrefix("android.permission."),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
fun ChecksumDialog(
    info: ChecksumInfo?,
    isLoading: Boolean,
    onCopied: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    fun copyHash(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        onCopied(strings.copiedToClipboard)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.viewChecksum) },
        text = {
            if (isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text(strings.checksumCalculating)
                }
            } else if (info == null) {
                Text(strings.operationFailed)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HashBox("MD5", info.md5) { copyHash("MD5", info.md5) }
                    HashBox("SHA-1", info.sha1) { copyHash("SHA-1", info.sha1) }
                    HashBox("SHA-256", info.sha256) { copyHash("SHA-256", info.sha256) }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

@Composable
private fun HashBox(label: String, value: String, onCopy: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onCopy)
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = label, modifier = Modifier.size(18.dp))
            }
        }
    }
}
