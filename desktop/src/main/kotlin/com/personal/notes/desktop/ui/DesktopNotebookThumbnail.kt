package com.personal.notes.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.notes.sync.NotebookCoverDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/**
 * Desktop Compose Multiplatform match of Android's `NotebookCoverThumbnail`
 * (`app/src/main/java/com/personal/notes/ui/components/NotebookThumbnail.kt`).
 * Uses the exact same gradient alphas, colors, shapes, proportions, and AutoStories fallback.
 */
@Composable
fun DesktopNotebookCoverThumbnail(
    coverColorHex: String,
    coverImagePath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(NotebookCoverDefaults.SIDEBAR_CORNER_RADIUS_DP.dp),
    iconSize: Dp = NotebookCoverDefaults.SIDEBAR_ICON_SIZE_DP.dp,
) {
    val fallbackColor = MaterialTheme.colorScheme.primary
    val baseColor = parseHexColor(coverColorHex, fallbackColor)

    val bitmapState = produceState<ImageBitmap?>(initialValue = null, key1 = coverImagePath) {
        value = if (!coverImagePath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(coverImagePath)
                    if (file.exists() && file.isFile) {
                        SkiaImage.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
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

/**
 * Opens a native OS file picker filtered for notebook cover images (JPG, PNG, WEBP).
 */
fun pickNotebookCoverFile(): File? {
    val dialog = FileDialog(null as Frame?, "Choose Notebook Cover Image", FileDialog.LOAD)
    dialog.setFilenameFilter { _, name ->
        val lower = name.lowercase()
        lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")
    }
    dialog.isVisible = true
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null
    return File(dir, file).takeIf { it.exists() && it.isFile }
}
