package com.example.ui.theme

import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MaxTaskColors(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasBottom: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val inputSurface: Color,
    val subtleSurface: Color,
    val border: Color,
    val borderStrong: Color,
    val divider: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentTint: Color,
    val accentBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val pillBarBg: Color,
    val pillBarBorder: Color,
    val statusPositiveFg: Color,
    val statusPositiveBg: Color,
    val statusWarningFg: Color,
    val statusWarningBg: Color,
    val statusNegativeFg: Color,
    val statusNegativeBg: Color,
    val statusNeutralFg: Color,
    val statusNeutralBg: Color
)

private val DarkExtraColors = MaxTaskColors(
    isDark = true,
    canvasTop = OledBlack,
    canvasBottom = DarkCanvas,
    cardSurface = DarkCardSurface,
    cardElevated = DarkCardElevated,
    inputSurface = DarkInputSurface,
    subtleSurface = DarkSubtleSurface,
    border = DarkBorder,
    borderStrong = DarkBorderStrong,
    divider = DarkBorder,
    accent = TelegramBlue,
    accentSecondary = RoyalBlue,
    accentTint = Color(0x242AABEE),
    accentBorder = Color(0x5C2AABEE),
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textMuted = DarkTextMuted,
    pillBarBg = DarkPillBar,
    pillBarBorder = DarkBorderStrong,
    statusPositiveFg = Color(0xFF4ADE80),
    statusPositiveBg = Color(0x1F22C55E),
    statusWarningFg = Color(0xFFFBBF24),
    statusWarningBg = Color(0x1FF59E0B),
    statusNegativeFg = Color(0xFFF87171),
    statusNegativeBg = Color(0x24EF4444),
    statusNeutralFg = DarkTextSecondary,
    statusNeutralBg = DarkSubtleSurface
)

private val LightExtraColors = MaxTaskColors(
    isDark = false,
    canvasTop = SoftWhite,
    canvasBottom = Color(0xFFEDF2F8),
    cardSurface = PureWhite,
    cardElevated = PureWhite,
    inputSurface = Color(0xFFF1F5F9),
    subtleSurface = SurfaceGrey,
    border = BorderGrey,
    borderStrong = BorderGreyStrong,
    divider = BorderGrey,
    accent = TelegramBlue,
    accentSecondary = RoyalBlue,
    accentTint = Color(0x1A2AABEE),
    accentBorder = Color(0x4D2AABEE),
    textPrimary = DeepBlack,
    textSecondary = DarkGrey,
    textMuted = Color(0xFF7B879B),
    pillBarBg = LightPillBar,
    pillBarBorder = BorderGrey,
    statusPositiveFg = Color(0xFF15803D),
    statusPositiveBg = Color(0x1A22C55E),
    statusWarningFg = Color(0xFFB45309),
    statusWarningBg = Color(0x1FF59E0B),
    statusNegativeFg = Color(0xFFDC2626),
    statusNegativeBg = Color(0x1AEF4444),
    statusNeutralFg = DarkGrey,
    statusNeutralBg = SurfaceGrey
)

val LocalMaxTaskColors = staticCompositionLocalOf { DarkExtraColors }

private val MaxTaskDarkScheme = darkColorScheme(
    primary = TelegramBlue,
    onPrimary = PureWhite,
    primaryContainer = Color(0x262AABEE),
    onPrimaryContainer = SkyBlueSoft,
    secondary = RoyalBlue,
    onSecondary = PureWhite,
    secondaryContainer = DarkSubtleSurface,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = SkyBlueSoft,
    onTertiary = OledBlack,
    tertiaryContainer = DarkCardElevated,
    onTertiaryContainer = SkyBlueSoft,
    background = OledBlack,
    onBackground = DarkTextPrimary,
    surface = DarkCardSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSubtleSurface,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = DarkBorderStrong,
    error = RoseAlert,
    onError = PureWhite,
    errorContainer = Color(0x26EF4444),
    onErrorContainer = Color(0xFFFCA5A5)
)

private val MaxTaskLightScheme = lightColorScheme(
    primary = TelegramBlue,
    onPrimary = PureWhite,
    primaryContainer = Color(0x1F2AABEE),
    onPrimaryContainer = DeepBlue,
    secondary = RoyalBlue,
    onSecondary = PureWhite,
    secondaryContainer = SurfaceGrey,
    onSecondaryContainer = DeepBlack,
    tertiary = RoyalBlue,
    onTertiary = PureWhite,
    tertiaryContainer = Color(0x1F3B82F6),
    onTertiaryContainer = DeepBlue,
    background = SoftWhite,
    onBackground = DeepBlack,
    surface = PureWhite,
    onSurface = DeepBlack,
    surfaceVariant = SurfaceGrey,
    onSurfaceVariant = DarkGrey,
    outline = BorderGrey,
    outlineVariant = BorderGreyStrong,
    error = RoseAlert,
    onError = PureWhite,
    errorContainer = Color(0x1AEF4444),
    onErrorContainer = Color(0xFFB91C1C)
)

val MaxTaskShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

object MaxTaskTheme {
    val colors: MaxTaskColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMaxTaskColors.current
}

object ThemePreferenceStore {
    private const val PREFS_NAME = "maxtask_ui_prefs"
    private const val KEY_DARK_MODE = "dark_mode_enabled"

    fun isDarkModeEnabled(context: Context): Boolean {
        return runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_DARK_MODE, true) // Default sleek Telegram OLED Dark Mode
        }.getOrDefault(true)
    }

    fun setDarkModeEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_DARK_MODE, enabled)
                .apply()
        }
    }
}

@Composable
fun MaxTaskTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MaxTaskDarkScheme else MaxTaskLightScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    CompositionLocalProvider(LocalMaxTaskColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = MaxTaskShapes,
            content = content
        )
    }
}
