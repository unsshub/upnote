package com.personal.notes.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.notes.data.model.FontFamilyChoice
import com.personal.notes.data.model.ThemeMode
import com.personal.notes.data.model.UserPreferences

@Immutable
data class NoteExtendedColors(
    val border: Color,
    val borderInput: Color,
    val textMuted: Color,
    val success: Color,
    val warning: Color,
    val highlightYellow: Color,
    val highlightGreen: Color,
    val highlightBlue: Color,
    val highlightPink: Color,
)

data class AccentPreset(
    val name: String,
    val hex: String,
    val light: Color,
    val onLight: Color,
    val dark: Color,
    val onDark: Color,
)

val AccentPresets = listOf(
    AccentPreset("Indigo", "#3654D1", Color(0xFF3654D1), Color(0xFFFFFFFF), Color(0xFF7C98FF), Color(0xFF0E1633)),
    AccentPreset("Emerald", "#1B7A46", Color(0xFF1B7A46), Color(0xFFFFFFFF), Color(0xFF5CD690), Color(0xFF082615)),
    AccentPreset("Amber", "#9A5B00", Color(0xFF9A5B00), Color(0xFFFFFFFF), Color(0xFFF5B841), Color(0xFF2B1800)),
    AccentPreset("Rose", "#C2255C", Color(0xFFC2255C), Color(0xFFFFFFFF), Color(0xFFFF85AD), Color(0xFF300816)),
    AccentPreset("Slate", "#3B4A62", Color(0xFF3B4A62), Color(0xFFFFFFFF), Color(0xFF9FB2CC), Color(0xFF111822)),
)

val LightExtendedColors = NoteExtendedColors(
    border = Color(0xFFE2E6EC),
    borderInput = Color(0xFF76808F),
    textMuted = Color(0xFF596270),
    success = Color(0xFF1B7A46),
    warning = Color(0xFF9A5B00),
    highlightYellow = Color(0xFFFFF3B0),
    highlightGreen = Color(0xFFD8F5E3),
    highlightBlue = Color(0xFFDCEBFF),
    highlightPink = Color(0xFFFCE0EC),
)

val DarkExtendedColors = NoteExtendedColors(
    border = Color(0xFF2E3440),
    borderInput = Color(0xFF8B95A5),
    textMuted = Color(0xFFA3ADBC),
    success = Color(0xFF5CD690),
    warning = Color(0xFFF5B841),
    highlightYellow = Color(0xFF4D4114),
    highlightGreen = Color(0xFF17422A),
    highlightBlue = Color(0xFF183354),
    highlightPink = Color(0xFF4D1E34),
)

val LocalNoteColors = staticCompositionLocalOf { LightExtendedColors }

object NoteSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val section = 32.dp
}

val NoteShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

fun FontFamilyChoice.toComposeFontFamily(): FontFamily = when (this) {
    FontFamilyChoice.SANS -> FontFamily.SansSerif
    FontFamilyChoice.SERIF -> FontFamily.Serif
    FontFamilyChoice.MONO -> FontFamily.Monospace
}

fun noteTypography(baseFamily: FontFamily = FontFamily.SansSerif): Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 26.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

fun parseHexColorOrDefault(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

@Composable
fun FolioNotesTheme(
    preferences: UserPreferences,
    content: @Composable () -> Unit,
) {
    val isDark = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accentPreset = AccentPresets.find { it.hex.equals(preferences.accentHex, ignoreCase = true) }
        ?: AccentPresets.first()

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accentPreset.dark,
            onPrimary = accentPreset.onDark,
            background = Color(0xFF121418),
            onBackground = Color(0xFFF1F3F6),
            surface = Color(0xFF1B1E24),
            onSurface = Color(0xFFF1F3F6),
            surfaceVariant = Color(0xFF252932),
            onSurfaceVariant = Color(0xFFA3ADBC),
            outline = Color(0xFF8B95A5),
            outlineVariant = Color(0xFF2E3440),
            error = Color(0xFFFF7B7B),
            onError = Color(0xFF2D0808),
        )
    } else {
        lightColorScheme(
            primary = accentPreset.light,
            onPrimary = accentPreset.onLight,
            background = Color(0xFFFFFFFF),
            onBackground = Color(0xFF15181E),
            surface = Color(0xFFF6F7F9),
            onSurface = Color(0xFF15181E),
            surfaceVariant = Color(0xFFECEFF4),
            onSurfaceVariant = Color(0xFF596270),
            outline = Color(0xFF76808F),
            outlineVariant = Color(0xFFE2E6EC),
            error = Color(0xFFC62828),
            onError = Color(0xFFFFFFFF),
        )
    }

    val extended = if (isDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalNoteColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = noteTypography(preferences.fontFamily.toComposeFontFamily()),
            shapes = NoteShapes,
            content = content,
        )
    }
}
