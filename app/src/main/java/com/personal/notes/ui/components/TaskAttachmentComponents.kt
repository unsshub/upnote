package com.personal.notes.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.notes.data.model.AttachmentEntity
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.sync.ImageDisplaySizing
import com.personal.notes.sync.LinkPreviewFetcher
import com.personal.notes.sync.LinkPreviewMetadata
import com.personal.notes.sync.TaskAttachmentParser
import com.personal.notes.sync.TaskLinkRef
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

/**
 * Bounded in-memory LRU cache for lazily decoded task image thumbnails so
 * note lists and editors scroll smoothly even with many attached images.
 */
object AndroidThumbnailCache {
    private val cache = LruCache<String, ImageBitmap>(64)

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

/**
 * Separate bounded LRU cache for full-resolution images when "Large images" mode is enabled,
 * loaded lazily off the main thread so scrolling stays smooth without stretching thumbnails.
 */
object AndroidFullImageCache {
    private val cache = LruCache<String, ImageBitmap>(12)

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

@Composable
fun TaskImageThumbnailRow(
    attachmentIds: List<String>,
    attachmentsById: Map<String, AttachmentEntity>,
    uploadStates: Map<String, Pair<String, String?>> = emptyMap(),
    onTapImage: (AttachmentEntity) -> Unit,
    onRetryUpload: () -> Unit = {},
    thumbSize: Dp = 64.dp,
    startPadding: Dp = 44.dp,
    sampleSize: Int = 2,
    largeImages: Boolean = false,
) {
    val activeAttachments = remember(attachmentIds, attachmentsById) {
        attachmentIds.mapNotNull { attachmentsById[it] }.filter { !it.isDeleted }
    }
    if (activeAttachments.isEmpty()) return

    val maxVisible = TaskAttachmentParser.MAX_VISIBLE_THUMBNAILS
    val visible = activeAttachments.take(maxVisible)
    val overflowCount = (activeAttachments.size - visible.size).coerceAtLeast(0)

    if (largeImages) {
        Column(
            verticalArrangement = Arrangement.spacedBy(NoteSpacing.sm),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPadding, bottom = NoteSpacing.xs),
        ) {
            visible.forEach { att ->
                val uploadPair = uploadStates[att.id]
                val effectiveState = uploadPair?.first
                    ?: if (att.syncStatus == SyncStatus.SYNCED) "SYNCED" else "PENDING"
                TaskLargeImage(
                    attachment = att,
                    uploadState = effectiveState,
                    onClick = {
                        if (effectiveState == "FAILED") onRetryUpload() else onTapImage(att)
                    },
                )
            }
            if (overflowCount > 0) {
                val nextAtt = activeAttachments[maxVisible]
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .border(1.dp, LocalNoteColors.current.border, RoundedCornerShape(8.dp))
                        .clickable { onTapImage(nextAtt) },
                ) {
                    Text(
                        text = "+$overflowCount more image${if (overflowCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
        return
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(NoteSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = startPadding, bottom = NoteSpacing.xs),
    ) {
        visible.forEach { att ->
            val uploadPair = uploadStates[att.id]
            val effectiveState = uploadPair?.first
                ?: if (att.syncStatus == SyncStatus.SYNCED) "SYNCED" else "PENDING"
            TaskImageThumb(
                attachment = att,
                uploadState = effectiveState,
                thumbSize = thumbSize,
                sampleSize = sampleSize,
                onClick = {
                    if (effectiveState == "FAILED") onRetryUpload() else onTapImage(att)
                },
            )
        }
        if (overflowCount > 0) {
            val nextAtt = activeAttachments[maxVisible]
            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, LocalNoteColors.current.border, RoundedCornerShape(8.dp))
                    .clickable { onTapImage(nextAtt) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+$overflowCount",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun TaskLargeImage(
    attachment: AttachmentEntity,
    uploadState: String,
    onClick: () -> Unit,
) {
    val ext = LocalNoteColors.current
    val density = LocalDensity.current
    val cacheKey = attachment.localPath.orEmpty()
    val bitmap by produceState<ImageBitmap?>(
        initialValue = cacheKey.takeIf { it.isNotBlank() }?.let { AndroidFullImageCache.get(it) },
        key1 = cacheKey,
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            val path = attachment.localPath ?: return@withContext null
            val f = File(path)
            if (!f.exists()) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 1 }
                BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()?.also {
                    AndroidFullImageCache.put(cacheKey, it)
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
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = "Loading image",
                    tint = ext.textMuted,
                    modifier = Modifier.size(22.dp),
                )
            }

            when (uploadState) {
                "UPLOADING" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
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
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = "Pending upload",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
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
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Upload failed, tap to retry",
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskImageThumb(
    attachment: AttachmentEntity,
    uploadState: String,
    thumbSize: Dp,
    sampleSize: Int,
    onClick: () -> Unit,
) {
    val ext = LocalNoteColors.current
    val cacheKey = "${attachment.localPath}|$sampleSize"
    val bitmap by produceState<ImageBitmap?>(
        initialValue = attachment.localPath?.let { AndroidThumbnailCache.get(cacheKey) },
        key1 = cacheKey,
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            val path = attachment.localPath ?: return@withContext null
            val f = File(path)
            if (!f.exists()) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()?.also {
                    AndroidThumbnailCache.put(cacheKey, it)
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
            Icon(
                imageVector = Icons.Rounded.BrokenImage,
                contentDescription = "Loading image",
                tint = ext.textMuted,
                modifier = Modifier.size(22.dp),
            )
        }

        // Upload progress / pending / failed badge
        when (uploadState) {
            "UPLOADING" -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            "PENDING" -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = "Pending upload",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
            "FAILED" -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Upload failed, tap to retry",
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun TaskLinksColumn(
    links: List<TaskLinkRef>,
    startPadding: Dp = 44.dp,
    fetchPreviews: Boolean = true,
) {
    val safeLinks = remember(links) { links.filter { TaskAttachmentParser.isSafeWebUrl(it.url) } }
    if (safeLinks.isEmpty()) return
    val uriHandler = LocalUriHandler.current
    val ext = LocalNoteColors.current
    Column(
        verticalArrangement = Arrangement.spacedBy(NoteSpacing.xs),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, bottom = NoteSpacing.xs),
    ) {
        safeLinks.forEach { link ->
            var preview by remember(link.url) { mutableStateOf(LinkPreviewFetcher.getCached(link.url)) }
            LaunchedEffect(link.url, fetchPreviews) {
                if (fetchPreviews && preview == null) {
                    preview = LinkPreviewFetcher.fetchPreview(link.url)
                }
            }
            val previewImage by produceState<ImageBitmap?>(initialValue = null, key1 = preview?.imageUrl) {
                val imgUrl = preview?.imageUrl ?: return@produceState
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        URL(imgUrl).openStream().use { stream ->
                            val bytes = stream.readBytes()
                            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                        }
                    }.getOrNull()
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ext.border, RoundedCornerShape(8.dp))
                    .clickable {
                        if (TaskAttachmentParser.isSafeWebUrl(link.url)) {
                            runCatching { uriHandler.openUri(link.url) }
                        }
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = NoteSpacing.sm, vertical = 6.dp),
                ) {
                    if (previewImage != null) {
                        Image(
                            bitmap = previewImage!!,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(NoteSpacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        val heading = preview?.title ?: link.label
                        if (!heading.isNullOrBlank()) {
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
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
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = "Open link",
                        tint = ext.textMuted,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun FullSizeImageLightboxDialog(
    attachment: AttachmentEntity,
    uploadState: String,
    uploadError: String?,
    onDismiss: () -> Unit,
    onRetryUpload: () -> Unit,
    onRemoveFromTask: () -> Unit,
) {
    val fullBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = attachment.localPath) {
        value = withContext(Dispatchers.IO) {
            val path = attachment.localPath ?: return@withContext null
            val f = File(path)
            if (!f.exists()) return@withContext null
            runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = Color.Black.copy(alpha = 0.94f),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (fullBitmap != null) {
                    Image(
                        bitmap = fullBitmap!!,
                        contentDescription = attachment.fileName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 64.dp, horizontal = 12.dp),
                    )
                } else {
                    Text(
                        text = "Image is downloading or unavailable locally.",
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(12.dp),
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (uploadState == "FAILED") {
                            TextButton(onClick = onRetryUpload) {
                                Text("Retry upload", color = Color(0xFFFFB74D))
                            }
                        }
                        TextButton(onClick = onRemoveFromTask) {
                            Text("Remove", color = Color(0xFFFF8A80))
                        }
                    }
                }

                if (uploadError != null) {
                    Text(
                        text = "Upload failed: $uploadError",
                        color = Color(0xFFFF8A80),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                    )
                }
            }
        }
    }
}
