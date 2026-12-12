package dev.chatocr.app.ui

import android.content.Context
import android.content.ContextWrapper
import android.view.ViewTreeObserver
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Explicit surface roles keep dialogs, menus and sheets in the same palette.
private val Light = lightColorScheme(
    primary = Color(0xFF4353A4), onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E8FF), onPrimaryContainer = Color(0xFF22316D), inversePrimary = Color(0xFFB8C5FF),
    secondary = Color(0xFF4C5272), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9EAF8), onSecondaryContainer = Color(0xFF29304C),
    tertiary = Color(0xFF805B27), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF5E8CE), onTertiaryContainer = Color(0xFF75501D),
    background = Color(0xFFF8F9FD), onBackground = Color(0xFF1B2035),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1B2035),
    surfaceVariant = Color(0xFFEAEDF7), onSurfaceVariant = Color(0xFF1B2035), surfaceTint = Color(0xFF4353A4),
    surfaceDim = Color(0xFFDCE0EF), surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1F3FB),
    surfaceContainer = Color(0xFFEAEDF7), surfaceContainerHigh = Color(0xFFE4E8F5), surfaceContainerHighest = Color(0xFFDDE2F2),
    outline = Color(0xFF747B99), outlineVariant = Color(0xFFDADFF0),
    inverseSurface = Color(0xFF292E49), inverseOnSurface = Color(0xFFF5F6FF),
    error = Color(0xFFA43D35), onError = Color.White,
    errorContainer = Color(0xFFFBE5E1), onErrorContainer = Color(0xFF742A23), scrim = Color(0xFF0D132D)
)
private val Dark = darkColorScheme(
    primary = Color(0xFFB8C5FF), onPrimary = Color(0xFF192859),
    primaryContainer = Color(0xFF303F74), onPrimaryContainer = Color(0xFFE5E9FF), inversePrimary = Color(0xFF4353A4),
    secondary = Color(0xFFC0C5E1), onSecondary = Color(0xFF232B48),
    secondaryContainer = Color(0xFF363E5B), onSecondaryContainer = Color(0xFFE2E6FF),
    tertiary = Color(0xFFE9C48E), onTertiary = Color(0xFF452F11),
    tertiaryContainer = Color(0xFF493A24), onTertiaryContainer = Color(0xFFE9C48E),
    background = Color(0xFF121521), onBackground = Color(0xFFEEF0FF),
    surface = Color(0xFF191E30), onSurface = Color(0xFFEEF0FF),
    surfaceVariant = Color(0xFF272D43), onSurfaceVariant = Color(0xFFEEF0FF), surfaceTint = Color(0xFFB8C5FF),
    surfaceDim = Color(0xFF121521), surfaceBright = Color(0xFF383F58),
    surfaceContainerLowest = Color(0xFF0D101C), surfaceContainerLow = Color(0xFF1D2336),
    surfaceContainer = Color(0xFF242A3F), surfaceContainerHigh = Color(0xFF2B3249), surfaceContainerHighest = Color(0xFF343B53),
    outline = Color(0xFF959DBB), outlineVariant = Color(0xFF363F5C),
    inverseSurface = Color(0xFFE8EBFF), inverseOnSurface = Color(0xFF292E48),
    error = Color(0xFFF1ADA4), onError = Color(0xFF5D211C),
    errorContainer = Color(0xFF572C26), onErrorContainer = Color(0xFFF7CBC3), scrim = Color.Black
)

private val ArchiveTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 36.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 22.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 22.sp)
)

@Composable
fun ChatOcrTheme(mode: String, content: @Composable () -> Unit) {
    val dark = mode == "dark" || (mode == "system" && isSystemInDarkTheme())
    val scheme = if (dark) Dark else Light
    val view = LocalView.current
    DisposableEffect(view, dark) {
        fun updateBars() {
            view.context.findActivity()?.window?.let { window ->
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
                @Suppress("DEPRECATION")
                window.navigationBarColor = scheme.background.toArgb()
            }
        }
        // Reapply after a modal window releases focus and restores system bars.
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { focused -> if (focused) updateBars() }
        val observer = view.viewTreeObserver
        observer.addOnWindowFocusChangeListener(listener)
        updateBars()
        onDispose { if (observer.isAlive) observer.removeOnWindowFocusChangeListener(listener) }
    }
    MaterialTheme(colorScheme = scheme, typography = ArchiveTypography,
        shapes = Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(24.dp)), content = content)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext !== this) baseContext.findActivity() else null
    else -> null
}

internal val Paper: Color @Composable get() = MaterialTheme.colorScheme.background
internal val Sheet: Color @Composable get() = MaterialTheme.colorScheme.surface
internal val Panel: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow
internal val Ink: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val Accent: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val Line: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
internal val Peach: Color @Composable get() = MaterialTheme.colorScheme.tertiaryContainer
internal val Amber: Color @Composable get() = MaterialTheme.colorScheme.onTertiaryContainer
