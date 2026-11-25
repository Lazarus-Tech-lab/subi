package ru.lazarus.subi.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Тема приложения (Material 3).
 *
 * - палитра: Material (по умолчанию) или Gruvbox — настройка «Палитра»;
 * - по умолчанию тёмная тема (настройка «Системная / Светлая / Тёмная» — Фаза 5);
 * - dynamic color (Material You) включён по умолчанию, применяется только к
 *   палитре Material; фолбэк — стандартная палитра Material 3 (docs/UI.md §1.1).
 */
@Composable
fun SubiTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = true,
    palette: PaletteMode = PaletteMode.MATERIAL,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = subiColorScheme(
            darkTheme = darkTheme,
            dynamicColor = dynamicColor,
            palette = palette,
        ),
        typography = SubiTypography,
        content = content,
    )
}
