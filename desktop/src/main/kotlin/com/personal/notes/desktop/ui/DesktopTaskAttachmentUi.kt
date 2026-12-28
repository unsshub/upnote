package com.personal.notes.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.personal.notes.sync.ImageDisplaySizing
import com.personal.notes.sync.LinkPreviewFetcher
import com.personal.notes.sync.SyncAttachmentRecord
import com.personal.notes.sync.TaskAttachmentParser
import com.personal.notes.sync.TaskLinkRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.awt.Desktop
import java.io.File
import java.net.URI
import java.net.URL

fun openUrlInBrowser(url: String) {
    if (!TaskAttachmentParser.isSafeWebUrl(url)) return
    val opened = runCatching {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(url))
            true
        } else false
    }.getOrDefault(false)
    if (!opened) {
        runCatching { ProcessBuilder("xdg-open", url).start() }
    }
}

/**
 * Bounded LRU cache for lazily decoded desktop thumbnails so scrolling note lists
 * with many attached images stays smooth and keeps offline images instant.
 */
object DesktopThumbnailCache {
    private const val MAX_ENTRIES = 64
    private val map = object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    fun get(key: String): ImageBitmap? = map[key]

    @Synchronized
    fun put(key: String, bitmap: ImageBitmap) {
        map[key] = bitmap
    }
}

/**
 * Separate bounded LRU cache for full-resolution images when "Large images" mode is enabled,
 * loaded lazily off the UI thread so list and editor scrolling stays smooth.
 */
object DesktopFullImageCache {
    private const val MAX_ENTRIES = 16
    private val map = object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    fun get(key: String): ImageBitmap? = map[key]

    @Synchronized
    fun put(key: String, bitmap: ImageBitmap) {
        map[key] = bitmap
    }
}

@Composable
fun DesktopTaskImageRow(
    attachmentIds: List<String>,
    attachmentsById: Map<String, SyncAttachmentRecord>,
    onClickImage: (SyncAttachmentRecord) -> Unit,
    onRetryUpload: () -> Unit = {},
    thumbSize: Dp = 60.dp,
    startPadding: Dp = 32.dp,
    largeImages: Boolean = false,
) {
    val active = remember(attachmentIds, attachmentsById) {
        attachmentIds.mapNotNull { attachmentsById[it] }.filter { !it.isDeleted }
    }
    if (active.isEmpty()) return

    val maxVisible = TaskAttachmentParser.MAX_VISIBLE_THUMBNAILS
    val visible = active.take(maxVisible)
    val overflow = (active.size - visible.size).coerceAtLeast(0)

    if (largeImages) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPadding, top = 4.dp, bottom = 4.dp),
        ) {
            visible.forEach { att ->
                DesktopTaskLargeImage(
                    attachment = att,
                    onClick = {
                        if (att.uploadState == "FAILED") onRetryUpload() else onClickImage(att)
                    },
                )
            }
            if (overflow > 0) {
                val nextAtt = active[maxVisible]
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .border(1.dp, LocalDesktopColors.current.border, RoundedCornerShape(8.dp))
                        .clickable { onClickImage(nextAtt) },
                ) {
                    Text(
                        text = "+$overflow more image${if (overflow == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
        return
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = startPadding, top = 4.dp, bottom = 4.dp),
    ) {
        visible.forEach { att ->
            DesktopTaskImageThumb(
                attachment = att,
                thumbSize = thumbSize,
                onClick = {
                    if (att.uploadState == "FAILED") onRetryUpload() else onClickImage(att)
                },
            )
        }
        if (overflow > 0) {
            val nextAtt = active[maxVisible]
            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, LocalDesktopColors.current.border, RoundedCornerShape(8.dp))
                    .clickable { onClickImage(nextAtt) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+$overflow",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun DesktopTaskLargeImage(
    attachment: SyncAttachmentRecord,
    onClick: () -> Unit,
) {
    val ext = LocalDesktopColors.current
    val density = LocalDensity.current
    val cacheKey = attachment.localPath.orEmpty()
    val bitmap by produceState<ImageBitmap?>(
        initialValue = cacheKey.takeIf { it.isNotBlank() }?.let { DesktopFullImageCache.get(it) },
        key1 = cacheKey,
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            val path = attachment.localPath ?: return@withContext null
            val f = File(path)
            if (!f.exists() || !f.isFile) return@withContext null
            runCatching {
                SkiaImage.makeFromEncoded(f.readBytes()).toComposeImageBitmap().also {
                    DesktopFullImageCache.put(cacheKey, it)
                }
            }.getOrNull()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val loaded = bitmap
        val boxModifier = if (loaded != null && loaded.width > 0 && loaded.height > 0) {
            val sizeDp = ImageDisplaySizing.computeLargeImageSizeDp(
                imageWidthPx = loaded.width,
                imageHeightPx = loaded.height,
                availableWidthDp = maxWidth.value,
                density = density.density,
            )
            Modifier.width(sizeDp.widthDp.dp).height(sizeDp.heightDp.dp)
        } else {
            Modifier.width(minOf(maxWidth, 180.dp)).height(100.dp)
        }

        Box(
            modifier = boxModifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, ext.border, RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!,
                    contentDescription = attachment.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Rounded.BrokenImage, contentDescription = null, tint = ext.textMuted, modifier = Modifier.size(22.dp))
            }

            when (attachment.uploadState) {
                "UPLOADING" -> {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    }
                }
                "PENDING" -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = "Pending upload", tint = Color.White, modifier = Modifier.size(12.dp))
                    }
                }
                "FAILED" -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = "Upload failed, click to retry", tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopTaskImageThumb(
    attachment: SyncAttachmentRecord,
    thumbSize: Dp,
    onClick: () -> Unit,
) {
    val ext = LocalDesktopColors.current
    val cacheKey = attachment.localPath.orEmpty()
    val bitmap by produceState<ImageBitmap?>(
        initialValue = cacheKey.takeIf { it.isNotBlank() }?.let { DesktopThumbnailCache.get(it) },
        key1 = cacheKey,
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            val path = attachment.localPath ?: return@withContext null
            val f = File(path)
            if (!f.exists() || !f.isFile) return@withContext null
            runCatching {
                SkiaImage.makeFromEncoded(f.readBytes()).toComposeImageBitmap().also {
                    DesktopThumbnailCache.put(cacheKey, it)
                }
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .size(thumbSize)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, ext.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = attachment.fileName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(Icons.Rounded.BrokenImage, contentDescription = null, tint = ext.textMuted, modifier = Modifier.size(20.dp))
        }

        when (attachment.uploadState) {
            "UPLOADING" -> {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                }
            }
            "PENDING" -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = "Pending upload", tint = Color.White, modifier = Modifier.size(10.dp))
                }
            }
            "FAILED" -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = "Upload failed, click to retry", tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

@Composable
fun DesktopTaskLinksColumn(
    links: List<TaskLinkRef>,
    startPadding: Dp = 32.dp,
    fetchPreviews: Boolean = true,
) {
    val safeLinks = remember(links) { links.filter { TaskAttachmentParser.isSafeWebUrl(it.url) } }
    if (safeLinks.isEmpty()) return
    val ext = LocalDesktopColors.current
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, top = 2.dp, bottom = 4.dp),
    ) {
        safeLinks.forEach { link ->
            var preview by remember(link.url) { mutableStateOf(LinkPreviewFetcher.getCached(link.url)) }
            LaunchedEffect(link.url, fetchPreviews) {
                if (fetchPreviews && preview == null) preview = LinkPreviewFetcher.fetchPreview(link.url)
            }
            val previewImage by produceState<ImageBitmap?>(initialValue = null, key1 = preview?.imageUrl) {
                val imgUrl = preview?.imageUrl ?: return@produceState
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = URL(imgUrl).openStream().use { it.readBytes() }
                        SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
                    }.getOrNull()
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(7.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ext.border, RoundedCornerShape(7.dp))
                    .clickable { openUrlInBrowser(link.url) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    if (previewImage != null) {
                        Image(
                            bitmap = previewImage!!,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(5.dp)),
                        )
                    } else {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val heading = preview?.title ?: link.label
                        if (!heading.isNullOrBlank()) {
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = link.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Open in browser", tint = ext.textMuted, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
fun DesktopImageLightboxDialog(
    attachment: SyncAttachmentRecord,
    onDismiss: () -> Unit,
    onRetryUpload: () -> Unit,
    onRemove: () -> Unit,
) {
    val fullBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = attachment.localPath) {
        value = withContext(Dispatchers.IO) {
            val path = attachment.localPath ?: return@withContext null
            val f = File(path)
            if (!f.exists() || !f.isFile) return@withContext null
            runCatching { SkiaImage.makeFromEncoded(f.readBytes()).toComposeImageBitmap() }.getOrNull()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF14161B),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.width(760.dp).height(580.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = attachment.fileName,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (attachment.uploadState == "FAILED") {
                            TextButton(onClick = onRetryUpload) {
                                Text("Retry upload", color = Color(0xFFFFB74D))
                            }
                        }
                        TextButton(onClick = onRemove) {
                            Text("Remove", color = Color(0xFFFF8A80))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (fullBitmap != null) {
                        Image(
                            bitmap = fullBitmap!!,
                            contentDescription = attachment.fileName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text("Image is downloading or unavailable locally.", color = Color.White.copy(alpha = 0.7f))
                    }
                }
                if (attachment.uploadError != null) {
                    Text(
                        text = "Upload failed: ${attachment.uploadError}",
                        color = Color(0xFFFF8A80),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}
