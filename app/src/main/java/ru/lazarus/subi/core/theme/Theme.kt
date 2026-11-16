package ru.lazarus.subi.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Тема приложения (Material 3).
 *
 * - по умолчанию тёмная тема (настройка «Системная / Светлая / Тёмная» — Фаза 5);
 * - dynamic color (Material You) включён по умолчанию, фолбэк — стандартная
 *   палитра Material 3 (см. docs/UI.md §1.1).
 */
@Composable
fun SubiTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = subiColorScheme(darkTheme = darkTheme, dynamicColor = dynamicColor),
        typography = SubiTypography,
        content = content,
    )
}
