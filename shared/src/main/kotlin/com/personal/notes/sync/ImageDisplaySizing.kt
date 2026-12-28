package com.personal.notes.sync

data class DisplaySizeDp(
    val widthDp: Float,
    val heightDp: Float,
)

/**
 * Computes the display size for "Large images" mode:
 * - Renders at the image's natural pixel size (converted to dp by screen density),
 * - Shrinks proportionally to fit [availableWidthDp] when wider than the container,
 * - Preserves exact aspect ratio,
 * - Never upscales small images past their original size.
 */
object ImageDisplaySizing {
    fun computeLargeImageSizeDp(
        imageWidthPx: Int,
        imageHeightPx: Int,
        availableWidthDp: Float,
        density: Float,
    ): DisplaySizeDp {
        val safeW = imageWidthPx.coerceAtLeast(1)
        val safeH = imageHeightPx.coerceAtLeast(1)
        val safeDensity = density.coerceAtLeast(0.5f)
        val safeAvail = availableWidthDp.coerceAtLeast(1f)

        val naturalWidthDp = safeW / safeDensity
        val displayWidthDp = minOf(safeAvail, naturalWidthDp)
        val displayHeightDp = displayWidthDp * (safeH.toFloat() / safeW.toFloat())
        return DisplaySizeDp(widthDp = displayWidthDp, heightDp = displayHeightDp)
    }
}
