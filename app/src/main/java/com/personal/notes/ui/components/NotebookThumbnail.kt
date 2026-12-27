package com.personal.notes.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.notes.sync.NotebookCoverDefaults
import com.personal.notes.ui.theme.parseHexColorOrDefault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Copies a gallery-picked image Uri into app-private storage (filesDir/covers/)
 * so notebook thumbnails persist reliably across reboots without needing URI grants.
 */
suspend fun copyCoverImageToAppStorage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
        val destFile = File(coversDir, "cover_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return@withContext null
        destFile.absolutePath
    }.getOrNull()
}

@Composable
fun NotebookCoverThumbnail(
    coverColorHex: String,
    coverImagePath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    iconSize: Dp = 16.dp,
) {
    val fallbackColor = MaterialTheme.colorScheme.primary
    val baseColor = parseHexColorOrDefault(coverColorHex, fallbackColor)

    val bitmapState = produceState<ImageBitmap?>(initialValue = null, key1 = coverImagePath) {
        value = if (!coverImagePath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(coverImagePath)
                    if (file.exists()) {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                    } else null
                }.getOrNull()
            }
        } else null
    }

    val loadedBitmap = bitmapState.value
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        baseColor.copy(alpha = NotebookCoverDefaults.GRADIENT_TOP_ALPHA),
                        baseColor.copy(alpha = NotebookCoverDefaults.GRADIENT_BOTTOM_ALPHA),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (loadedBitmap != null) {
            Image(
                bitmap = loadedBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.AutoStories,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = NotebookCoverDefaults.ICON_TINT_ALPHA),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
