package com.personal.notes.desktop.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.personal.notes.sync.NotebookCoverDefaults

@Immutable
data class DesktopExtendedColors(
    val sidebarBg: Color,
    val listBg: Color,
    val border: Color,
    val textMuted: Color,
    val success: Color,
    val warning: Color,
)

val DesktopAccentHexes = NotebookCoverDefaults.ACCENT_PRESETS

fun parseHexColor(hex: String, fallback: Color = Color(0xFF3654D1)): Color {
    val clean = hex.trim().removePrefix("#")
    return runCatching {
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> fallback
        }
    }.getOrElse { fallback }
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF3654D1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4EAFF),
    onPrimaryContainer = Color(0xFF10205A),
    secondary = Color(0xFF4F5D75),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1B1F26),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1F26),
    surfaceVariant = Color(0xFFF3F5F8),
    onSurfaceVariant = Color(0xFF596270),
    error = Color(0xFFC2255C),
    onError = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7C98FF),
    onPrimary = Color(0xFF0E1633),
    primaryContainer = Color(0xFF21316E),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Color(0xFF9FB2CC),
    onSecondary = Color(0xFF111822),
    background = Color(0xFF16191F),
    onBackground = Color(0xFFE8ECF2),
    surface = Color(0xFF1C2028),
    onSurface = Color(0xFFE8ECF2),
    surfaceVariant = Color(0xFF242934),
    onSurfaceVariant = Color(0xFFA3ADBC),
    error = Color(0xFFFF85AD),
    onError = Color(0xFF300816),
)

private val LightExt = DesktopExtendedColors(
    sidebarBg = Color(0xFFF6F7FA),
    listBg = Color(0xFFFAFBFD),
    border = Color(0xFFE2E6EC),
    textMuted = Color(0xFF596270),
    success = Color(0xFF1B7A46),
    warning = Color(0xFF9A5B00),
)

private val DarkExt = DesktopExtendedColors(
    sidebarBg = Color(0xFF12151B),
    listBg = Color(0xFF171B22),
    border = Color(0xFF2E3440),
    textMuted = Color(0xFFA3ADBC),
    success = Color(0xFF5CD690),
    warning = Color(0xFFF5B841),
)

val LocalDesktopColors = staticCompositionLocalOf { LightExt }

private val DesktopShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
)

@Composable
fun FolioDesktopTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalDesktopColors provides if (darkTheme) DarkExt else LightExt) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = DesktopShapes,
            content = content,
        )
    }
}
