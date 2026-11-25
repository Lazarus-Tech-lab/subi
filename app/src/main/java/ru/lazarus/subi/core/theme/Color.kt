package ru.lazarus.subi.core.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Стандартные палитры Material 3 (baseline) — фолбэк там, где dynamic color
 * недоступен (Android ≤ 11).
 */
private val LightColors = lightColorScheme()
private val DarkColors = darkColorScheme()

/**
 * Gruvbox, тёмная вариация (morhetz/gruvbox): угольный фон `#282828`,
 * бежевый текст `#ebdbb2`, акценты — охра `#d79921`, рыжий `#d65d0e`,
 * приглушённый зелёный `#689d6a`. Роли M3 расставлены вручную по
 * таблице палитры (docs/UI.md §1.1).
 */
private val GruvboxDarkColors = darkColorScheme(
    primary = Color(0xFFD79921),
    onPrimary = Color(0xFF282828),
    primaryContainer = Color(0xFF504945),
    onPrimaryContainer = Color(0xFFFBF1C7),
    inversePrimary = Color(0xFFCC241D),
    secondary = Color(0xFF689D6A),
    onSecondary = Color(0xFF282828),
    secondaryContainer = Color(0xFF3C3836),
    onSecondaryContainer = Color(0xFFB8BB26),
    tertiary = Color(0xFFD65D0E),
    onTertiary = Color(0xFF282828),
    tertiaryContainer = Color(0xFF665C54),
    onTertiaryContainer = Color(0xFFFBF1C7),
    error = Color(0xFFFB4934),
    onError = Color(0xFF282828),
    errorContainer = Color(0xFF9D0006),
    onErrorContainer = Color(0xFFFBF1C7),
    background = Color(0xFF282828),
    onBackground = Color(0xFFEBDBB2),
    surface = Color(0xFF282828),
    onSurface = Color(0xFFEBDBB2),
    surfaceVariant = Color(0xFF3C3836),
    onSurfaceVariant = Color(0xFFD5C4A1),
    outline = Color(0xFF7C6F64),
    outlineVariant = Color(0xFF504945),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFEBDBB2),
    inverseOnSurface = Color(0xFF282828),
    surfaceDim = Color(0xFF1D2021),
    surfaceBright = Color(0xFF3C3836),
    surfaceContainerLowest = Color(0xFF1D2021),
    surfaceContainerLow = Color(0xFF282828),
    surfaceContainer = Color(0xFF282828),
    surfaceContainerHigh = Color(0xFF3C3836),
    surfaceContainerHighest = Color(0xFF504945),
)

/**
 * Gruvbox, светлая вариация: кремовый фон `#fbf1c7`, тёмно-коричневый
 * текст `#3c3836`, акценты — рыжий `#d65d0e`, охра `#d79921`,
 * тёмно-красный `#9d0006` (см. docs/UI.md §1.1).
 */
private val GruvboxLightColors = lightColorScheme(
    primary = Color(0xFFD65D0E),
    onPrimary = Color(0xFF282828),
    primaryContainer = Color(0xFFD5C4A1),
    onPrimaryContainer = Color(0xFF3C3836),
    inversePrimary = Color(0xFFFE8019),
    secondary = Color(0xFF98971A),
    onSecondary = Color(0xFF282828),
    secondaryContainer = Color(0xFFEBDBB2),
    onSecondaryContainer = Color(0xFF504945),
    tertiary = Color(0xFFD79921),
    onTertiary = Color(0xFF3C3836),
    tertiaryContainer = Color(0xFFEBDBB2),
    onTertiaryContainer = Color(0xFF3C3836),
    error = Color(0xFFCC241D),
    onError = Color(0xFFFBF1C7),
    errorContainer = Color(0xFFD5C4A1),
    onErrorContainer = Color(0xFF9D0006),
    background = Color(0xFFFBF1C7),
    onBackground = Color(0xFF3C3836),
    surface = Color(0xFFFBF1C7),
    onSurface = Color(0xFF3C3836),
    surfaceVariant = Color(0xFFEBDBB2),
    onSurfaceVariant = Color(0xFF504945),
    outline = Color(0xFF7C6F64),
    outlineVariant = Color(0xFFBDAE93),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF3C3836),
    inverseOnSurface = Color(0xFFFBF1C7),
    surfaceDim = Color(0xFFEBDBB2),
    surfaceBright = Color(0xFFFBF1C7),
    surfaceContainerLowest = Color(0xFFF9F5D7),
    surfaceContainerLow = Color(0xFFFBF1C7),
    surfaceContainer = Color(0xFFFBF1C7),
    surfaceContainerHigh = Color(0xFFEBDBB2),
    surfaceContainerHighest = Color(0xFFD5C4A1),
)

/**
 * Цветовая схема приложения:
 * - dynamic color (Material You) на Android 12+ — только для палитры Material;
 * - иначе — выбранная палитра: baseline Material 3 или Gruvbox.
 */
@Composable
internal fun subiColorScheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    palette: PaletteMode,
): ColorScheme {
    val context = LocalContext.current
    // Gruvbox — осознанный выбор пользователя, цветами обоев не подменяется
    val useDynamic = dynamicColor && palette == PaletteMode.MATERIAL &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic -> dynamicLightColorScheme(context)
        palette == PaletteMode.GRUVBOX && darkTheme -> GruvboxDarkColors
        palette == PaletteMode.GRUVBOX -> GruvboxLightColors
        darkTheme -> DarkColors
        else -> LightColors
    }
}
