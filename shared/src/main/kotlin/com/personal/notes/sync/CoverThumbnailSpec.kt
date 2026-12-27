package com.personal.notes.sync

import java.security.MessageDigest

/**
 * Shared visual constants matching Android's NotebookThumbnail.kt, DrawerContent.kt,
 * and NotebooksGridScreen.kt so Android and Desktop render identical notebook covers.
 */
object NotebookCoverDefaults {
    const val DEFAULT_COLOR_HEX: String = "#3654D1"

    const val SIDEBAR_SIZE_DP: Int = 28
    const val SIDEBAR_CORNER_RADIUS_DP: Int = 6
    const val SIDEBAR_ICON_SIZE_DP: Int = 15

    const val GRID_ASPECT_RATIO: Float = 0.82f
    const val GRID_CORNER_RADIUS_DP: Int = 16
    const val GRID_ICON_SIZE_DP: Int = 48

    const val GRADIENT_TOP_ALPHA: Float = 0.92f
    const val GRADIENT_BOTTOM_ALPHA: Float = 0.68f
    const val ICON_TINT_ALPHA: Float = 0.92f
    const val SCRIM_BOTTOM_ALPHA: Float = 0.68f

    val ACCENT_PRESETS: List<Pair<String, String>> = listOf(
        "Indigo" to "#3654D1",
        "Emerald" to "#1B7A46",
        "Amber" to "#9A5B00",
        "Rose" to "#C2255C",
        "Slate" to "#3B4A62",
    )
}

/**
 * Shared Supabase Storage path and hashing helpers for private notebook cover sync.
 * All paths are scoped under `{userId}/covers/...` so Storage RLS enforces per-user isolation.
 */
object CoverStoragePaths {
    const val BUCKET_NAME: String = "folio-media"

    fun remoteCoverPath(userId: String, notebookId: String, bytes: ByteArray, fileNameHint: String = "cover.jpg"): String {
        val (ext, _) = detectImageExtensionAndMime(fileNameHint, bytes)
        val hash = sha256Short(bytes)
        return "$userId/covers/${notebookId}_$hash.$ext"
    }

    fun cacheFileName(remotePath: String): String {
        val leaf = remotePath.substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "cover.jpg" }
        return "synced_$leaf"
    }

    fun detectImageExtensionAndMime(fileNameHint: String, bytes: ByteArray): Pair<String, String> {
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        ) {
            return "png" to "image/png"
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        ) {
            return "webp" to "image/webp"
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        ) {
            return "jpg" to "image/jpeg"
        }
        return when (fileNameHint.substringAfterLast('.', "").lowercase()) {
            "png" -> "png" to "image/png"
            "webp" -> "webp" to "image/webp"
            else -> "jpg" to "image/jpeg"
        }
    }

    fun sha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }
}
