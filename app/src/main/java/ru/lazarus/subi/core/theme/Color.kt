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
 * Палитры Vim: тёмная и светлая вариации собираются из шести базовых цветов,
 * остальные роли M3 выводятся из них (docs/UI.md §1.1).
 */
private fun vimDarkPalette(
    background: Long,
    surface: Long,
    variant: Long,
    foreground: Long,
    primary: Long,
    secondary: Long,
    tertiary: Long,
    error: Long,
) = darkColorScheme(
    primary = Color(primary),
    onPrimary = Color(background),
    primaryContainer = Color(variant),
    onPrimaryContainer = Color(foreground),
    inversePrimary = Color(secondary),
    secondary = Color(secondary),
    onSecondary = Color(background),
    secondaryContainer = Color(surface),
    onSecondaryContainer = Color(foreground),
    tertiary = Color(tertiary),
    onTertiary = Color(background),
    tertiaryContainer = Color(variant),
    onTertiaryContainer = Color(foreground),
    error = Color(error),
    onError = Color(background),
    errorContainer = Color(variant),
    onErrorContainer = Color(foreground),
    background = Color(background),
    onBackground = Color(foreground),
    surface = Color(surface),
    onSurface = Color(foreground),
    surfaceVariant = Color(variant),
    onSurfaceVariant = Color(foreground),
    outline = Color(foreground),
    outlineVariant = Color(variant),
    scrim = Color(0xFF000000),
    inverseSurface = Color(foreground),
    inverseOnSurface = Color(background),
    surfaceDim = Color(background),
    surfaceBright = Color(surface),
    surfaceContainerLowest = Color(background),
    surfaceContainerLow = Color(surface),
    surfaceContainer = Color(surface),
    surfaceContainerHigh = Color(variant),
    surfaceContainerHighest = Color(variant),
)

private fun vimLightPalette(
    background: Long,
    surface: Long,
    variant: Long,
    foreground: Long,
    primary: Long,
    secondary: Long,
    tertiary: Long,
    error: Long,
) = lightColorScheme(
    primary = Color(primary),
    onPrimary = Color(background),
    primaryContainer = Color(variant),
    onPrimaryContainer = Color(foreground),
    inversePrimary = Color(primary),
    secondary = Color(secondary),
    onSecondary = Color(background),
    secondaryContainer = Color(surface),
    onSecondaryContainer = Color(foreground),
    tertiary = Color(tertiary),
    onTertiary = Color(background),
    tertiaryContainer = Color(variant),
    onTertiaryContainer = Color(foreground),
    error = Color(error),
    onError = Color(background),
    errorContainer = Color(variant),
    onErrorContainer = Color(foreground),
    background = Color(background),
    onBackground = Color(foreground),
    surface = Color(surface),
    onSurface = Color(foreground),
    surfaceVariant = Color(variant),
    onSurfaceVariant = Color(foreground),
    outline = Color(foreground),
    outlineVariant = Color(variant),
    scrim = Color(0xFF000000),
    inverseSurface = Color(foreground),
    inverseOnSurface = Color(background),
    surfaceDim = Color(variant),
    surfaceBright = Color(background),
    surfaceContainerLowest = Color(background),
    surfaceContainerLow = Color(surface),
    surfaceContainer = Color(surface),
    surfaceContainerHigh = Color(variant),
    surfaceContainerHighest = Color(variant),
)

// Nord — холодные синие тона (nordtheme.com).
private val NordDark = vimDarkPalette(
    0xFF2E3440,
    0xFF3B4252,
    0xFF434C5E,
    0xFFECEFF4,
    0xFF88C0D0,
    0xFF81A1C1,
    0xFFB48EAD,
    0xFFBF616A,
)
private val NordLight = vimLightPalette(
    0xFFECEFF4,
    0xFFE5E9F0,
    0xFFD8DEE9,
    0xFF2E3440,
    0xFF5E81AC,
    0xFF81A1C1,
    0xFFB48EAD,
    0xFFBF616A,
)

// Solarized (ethanschoonover.com/solarized).
private val SolarizedDark = vimDarkPalette(
    0xFF002B36,
    0xFF073642,
    0xFF586E75,
    0xFFEEE8D5,
    0xFF268BD2,
    0xFF2AA198,
    0xFFB58900,
    0xFFDC322F,
)
private val SolarizedLight = vimLightPalette(
    0xFFFDF6E3,
    0xFFEEE8D5,
    0xFF93A1A1,
    0xFF073642,
    0xFF268BD2,
    0xFF2AA198,
    0xFFB58900,
    0xFFDC322F,
)

// Dracula (dracula-theme.com).
private val DraculaDark = vimDarkPalette(
    0xFF282A36,
    0xFF44475A,
    0xFF6272A4,
    0xFFF8F8F2,
    0xFFBD93F9,
    0xFF50FA7B,
    0xFFFF79C6,
    0xFFFF5555,
)
private val DraculaLight = vimLightPalette(
    0xFFF8F8F2,
    0xFFE8E8F0,
    0xFFD0D0E0,
    0xFF282A36,
    0xFF7C5CFF,
    0xFF1E9E5B,
    0xFFC2189B,
    0xFFD21F3C,
)

// Tokyo Night.
private val TokyoNightDark = vimDarkPalette(
    0xFF1A1B26,
    0xFF24283B,
    0xFF414868,
    0xFFC0CAF5,
    0xFF7AA2F7,
    0xFFBB9AF7,
    0xFF7DCFFF,
    0xFFF7768E,
)
private val TokyoNightLight = vimLightPalette(
    0xFFD5D8F0,
    0xFFE9E9F4,
    0xFFB4B7D4,
    0xFF343B58,
    0xFF34548F,
    0xFF8459A8,
    0xFF4772A8,
    0xFFB9415C,
)

// Catppuccin Mocha / Latte (catppuccin.com).
private val CatppuccinDark = vimDarkPalette(
    0xFF1E1E2E,
    0xFF313244,
    0xFF45475A,
    0xFFCDD6F4,
    0xFFCBA6F7,
    0xFF94E2D5,
    0xFFF5B8E3,
    0xFFF38BA8,
)
private val CatppuccinLight = vimLightPalette(
    0xFFEFF1F5,
    0xFFE6E9EF,
    0xFFCCD0DA,
    0xFF4C4F69,
    0xFF8839EF,
    0xFF1E8A70,
    0xFFEA76CB,
    0xFFD20F39,
)

// Everforest (github.com/sainnhe/everforest).
private val EverforestDark = vimDarkPalette(
    0xFF2D353B,
    0xFF3D484D,
    0xFF4F5B5F,
    0xFFD3C6AA,
    0xFFA7C080,
    0xFF83C092,
    0xFFDBBC7F,
    0xFFE67E80,
)
private val EverforestLight = vimLightPalette(
    0xFFFDF6E3,
    0xFFF2EBC9,
    0xFFDFD9BE,
    0xFF5C6A72,
    0xFF8DA101,
    0xFF559689,
    0xFFB58447,
    0xFFE67E80,
)

/**
 * Цветовая схема приложения:
 * - dynamic color (Material You) на Android 12+ — только для палитры Material;
 * - иначе — выбранная палитра: Material 3, Gruvbox или одна из палитр Vim.
 */
@Composable
internal fun subiColorScheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    palette: PaletteMode,
): ColorScheme {
    val context = LocalContext.current
    // Палитры Vim — осознанный выбор пользователя, цветами обоев не подменяются
    val useDynamic = dynamicColor && palette == PaletteMode.MATERIAL &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic -> dynamicLightColorScheme(context)
        else -> paletteColors(palette, darkTheme)
    }
}

/** Выбор статичной палитры (без dynamic color). */
private val darkPalettes =
    mapOf(
        PaletteMode.MATERIAL to DarkColors,
        PaletteMode.GRUVBOX to GruvboxDarkColors,
        PaletteMode.NORD to NordDark,
        PaletteMode.SOLARIZED to SolarizedDark,
        PaletteMode.DRACULA to DraculaDark,
        PaletteMode.TOKYO_NIGHT to TokyoNightDark,
        PaletteMode.CATPPUCCIN to CatppuccinDark,
        PaletteMode.EVERFOREST to EverforestDark,
    )

private val lightPalettes =
    mapOf(
        PaletteMode.MATERIAL to LightColors,
        PaletteMode.GRUVBOX to GruvboxLightColors,
        PaletteMode.NORD to NordLight,
        PaletteMode.SOLARIZED to SolarizedLight,
        PaletteMode.DRACULA to DraculaLight,
        PaletteMode.TOKYO_NIGHT to TokyoNightLight,
        PaletteMode.CATPPUCCIN to CatppuccinLight,
        PaletteMode.EVERFOREST to EverforestLight,
    )

private fun paletteColors(
    palette: PaletteMode,
    darkTheme: Boolean,
): ColorScheme = (if (darkTheme) darkPalettes else lightPalettes).getValue(palette)
