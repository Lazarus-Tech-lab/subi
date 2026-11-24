package ru.lazarus.subi.core.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Стандартные палитры Material 3 (baseline) — фолбэк там, где dynamic color
 * недоступен (Android ≤ 11). Кастомных палитр нет (см. docs/UI.md).
 */
private val LightColors = lightColorScheme()
private val DarkColors = darkColorScheme()

/**
 * Цветовая схема приложения:
 * - dynamic color (Material You) на Android 12+;
 * - иначе — стандартная палитра Material 3.
 */
@Composable
internal fun subiColorScheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
): ColorScheme {
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic -> dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
}
