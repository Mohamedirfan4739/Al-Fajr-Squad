package com.fajrchampions.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.fajrchampions.domain.model.AppTheme

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightFajrColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = PureWhite,
    primaryContainer = DeepNavyLight,
    onPrimaryContainer = PureWhite,
    secondary = EmeraldGreen,
    onSecondary = PureWhite,
    secondaryContainer = EmeraldGreenSoft,
    onSecondaryContainer = EmeraldGreen,
    tertiary = SubtleGold,
    onTertiary = DeepNavyDark,
    tertiaryContainer = SubtleGoldSoft,
    onTertiaryContainer = SubtleGoldDark,
    background = WarmSurface,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFEFF3F8),
    onSurfaceVariant = TextSecondary,
    outline = SoftBorder,
    error = StatusAbsentFg,
    onError = PureWhite,
)

private val DarkFajrColorScheme = darkColorScheme(
    primary = Color(0xFF7FAEF5),
    onPrimary = Color(0xFF051329),
    primaryContainer = DeepNavyLight,
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFF26C299),
    onSecondary = Color(0xFF00382A),
    secondaryContainer = Color(0xFF0A4F3E),
    onSecondaryContainer = Color(0xFFAAF2D8),
    tertiary = Color(0xFFF3D267),
    onTertiary = Color(0xFF3D2F00),
    tertiaryContainer = Color(0xFF4A3A00),
    onTertiaryContainer = Color(0xFFFFDF89),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = StatusAbsentFgDark,
    onError = Color(0xFF690005)
)

@Composable
fun FajrChampionsTheme(
    appTheme: AppTheme = AppTheme.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (appTheme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkFajrColorScheme else LightFajrColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FajrTypography,
            content = content
        )
    }
}
