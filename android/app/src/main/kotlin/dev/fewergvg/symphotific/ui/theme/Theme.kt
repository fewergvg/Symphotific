package dev.fewergvg.symphotific.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.fewergvg.symphotific.model.ThemeMode

@Immutable
data class SymphoExtendedColors(
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val cardBorder: Color,
    val hiResGold: Color,
    val hiResGoldContainer: Color,
    val bitPerfectGreen: Color,
    val bitPerfectContainer: Color,
    val navBarBackground: Color,
    val isDark: Boolean,
)

private val SymphoDarkExtended = SymphoExtendedColors(
    surfaceElevated = Color(0xFF161923),
    surfaceSubtle = Color(0xFF1D2130),
    cardBorder = Color.White.copy(alpha = 0.08f),
    hiResGold = Color(0xFFF6B888),
    hiResGoldContainer = Color(0xFF332418),
    bitPerfectGreen = Color(0xFF34D399),
    bitPerfectContainer = Color(0xFF0E2922),
    navBarBackground = Color(0xEE0D0F16),
    isDark = true,
)

private val SymphoAmoledExtended = SymphoExtendedColors(
    surfaceElevated = Color(0xFF0E1017),
    surfaceSubtle = Color(0xFF151822),
    cardBorder = Color.White.copy(alpha = 0.10f),
    hiResGold = Color(0xFFF6B888),
    hiResGoldContainer = Color(0xFF332418),
    bitPerfectGreen = Color(0xFF34D399),
    bitPerfectContainer = Color(0xFF0E2922),
    navBarBackground = Color(0xF5050609),
    isDark = true,
)

private val SymphoLightExtended = SymphoExtendedColors(
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFECEDF6),
    cardBorder = Color(0xFF15182A).copy(alpha = 0.09f),
    hiResGold = Color(0xFFC77832),
    hiResGoldContainer = Color(0xFFFFF0E2),
    bitPerfectGreen = Color(0xFF059669),
    bitPerfectContainer = Color(0xFFDDF8EE),
    navBarBackground = Color(0xF5FFFFFF),
    isDark = false,
)

val LocalSymphoColors = staticCompositionLocalOf { SymphoDarkExtended }

object SymphoTheme {
    val colors: SymphoExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSymphoColors.current
}

private val SymphotificDarkScheme = darkColorScheme(
    primary = Color(0xFF8B95FF),
    onPrimary = Color(0xFF0E1128),
    primaryContainer = Color(0xFF232952),
    onPrimaryContainer = Color(0xFFE3E6FF),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF062017),
    secondaryContainer = Color(0xFF0E2922),
    onSecondaryContainer = Color(0xFFB7F7DC),
    tertiary = Color(0xFFF6B888),
    onTertiary = Color(0xFF2B1808),
    tertiaryContainer = Color(0xFF332418),
    onTertiaryContainer = Color(0xFFFFE5CF),
    background = Color(0xFF0A0B0F),
    surface = Color(0xFF11131B),
    surfaceVariant = Color(0xFF191D29),
    surfaceContainer = Color(0xFF151823),
    onBackground = Color(0xFFF4F5FA),
    onSurface = Color(0xFFF4F5FA),
    onSurfaceVariant = Color(0xFF969CB4),
    outline = Color(0xFF272C3D),
)

private val SymphotificAmoledScheme = SymphotificDarkScheme.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF08090D),
    surfaceVariant = Color(0xFF12141E),
    surfaceContainer = Color(0xFF0D0F16),
    outline = Color(0xFF202433),
)

private val SymphotificLightScheme = lightColorScheme(
    primary = Color(0xFF4B56D2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E5FF),
    onPrimaryContainer = Color(0xFF151C5A),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF8EE),
    onSecondaryContainer = Color(0xFF043B29),
    tertiary = Color(0xFFC77832),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFF0E2),
    onTertiaryContainer = Color(0xFF3A1E04),
    background = Color(0xFFF5F6FB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFECEEF6),
    surfaceContainer = Color(0xFFFFFFFF),
    onBackground = Color(0xFF131624),
    onSurface = Color(0xFF131624),
    onSurfaceVariant = Color(0xFF5C627A),
    outline = Color(0xFFD8DCEB),
)

@Composable
fun SymphotificAppTheme(
    mode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val scheme = when (mode) {
        ThemeMode.DARK -> SymphotificDarkScheme
        ThemeMode.AMOLED -> SymphotificAmoledScheme
        ThemeMode.LIGHT -> SymphotificLightScheme
    }
    val extended = when (mode) {
        ThemeMode.DARK -> SymphoDarkExtended
        ThemeMode.AMOLED -> SymphoAmoledExtended
        ThemeMode.LIGHT -> SymphoLightExtended
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val isLight = mode == ThemeMode.LIGHT
            controller.isAppearanceLightStatusBars = isLight
            controller.isAppearanceLightNavigationBars = isLight
        }
    }

    CompositionLocalProvider(LocalSymphoColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            content = content,
        )
    }
}
