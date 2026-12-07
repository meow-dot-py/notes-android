package dev.nestorida.notes.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val AppBackground = Color(0xFF0F1115)
val AppSurface = Color(0xFF181B22)
val AppSurfaceVariant = Color(0xFF222631)
val AppOutline = Color(0xFF2E3442)
val AppOnSurface = Color(0xFFECEEF2)
val AppOnSurfaceMuted = Color(0xFF9AA3B5)
val AppPrimary = Color(0xFF8EA4FF)
val AppOnPrimary = Color(0xFF0E1428)
val AppSecondary = Color(0xFF7DD3FC)

private val NotesDarkColorScheme = darkColorScheme(
    primary = AppPrimary,
    onPrimary = AppOnPrimary,
    primaryContainer = Color(0xFF222C4A),
    onPrimaryContainer = Color(0xFFDCE3FF),
    secondary = AppSecondary,
    onSecondary = Color(0xFF09202B),
    background = AppBackground,
    onBackground = AppOnSurface,
    surface = AppSurface,
    onSurface = AppOnSurface,
    surfaceVariant = AppSurfaceVariant,
    onSurfaceVariant = AppOnSurfaceMuted,
    outline = AppOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF2B0B0B)
)

private val NotesTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun NotesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NotesDarkColorScheme,
        typography = NotesTypography,
        content = content
    )
}
