package app.tessera.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF1F1D2B)
val Gold = Color(0xFFB8862B)
val ConflictRed = Color(0xFFD64545)

val RegionColors = listOf(
    Color(0xFFF6B7A6), // coral
    Color(0xFFB7D9F7), // sky
    Color(0xFFC9E4B4), // sage
    Color(0xFFF3D98B), // butter
    Color(0xFFD7C3F1), // lavender
    Color(0xFFF2B8D6), // rose
    Color(0xFFA8E0D7), // mint
    Color(0xFFE3E1DC), // stone
    Color(0xFFF7C98E), // apricot
    Color(0xFFB9C2F0), // periwinkle
)
val RegionColorsDark = RegionColors.map { lerp(it, Color(0xFF3A3744), 0.18f) }

private val Light = lightColorScheme(
    primary = Ink, onPrimary = Color.White,
    background = Color(0xFFFAF8F5), onBackground = Ink,
    surface = Color(0xFFFAF8F5), onSurface = Ink,
    surfaceVariant = Color(0xFFF0ECE6), onSurfaceVariant = Color(0xFF6B6878),
    outline = Color(0xFFD9D4CC),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFECE9F2), onPrimary = Ink,
    background = Color(0xFF121117), onBackground = Color(0xFFECE9F2),
    surface = Color(0xFF121117), onSurface = Color(0xFFECE9F2),
    surfaceVariant = Color(0xFF1E1D26), onSurfaceVariant = Color(0xFF9D9AAB),
    outline = Color(0xFF2E2C38),
)

private val Type = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

val Mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 17.sp, fontWeight = FontWeight.Medium)

@Composable
fun TesseraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Type,
        content = content,
    )
}
