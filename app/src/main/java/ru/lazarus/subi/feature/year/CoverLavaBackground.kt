package ru.lazarus.subi.feature.year

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor

/**
 * Фон слайда «Итоги года»: мягкие размытые пятна в цветах обложки.
 *
 * Как у «Моей волны»: радиальные градиенты вместо `Modifier.blur` (тот не
 * работает до Android 12), медленное движение по синусоиде и один тик в
 * 100 мс — дешевле покадровой анимации. Цвета достаём из самой обложки
 * через Coil (запрос 96×96), без дополнительной библиотеки палитры.
 */
@Composable
fun CoverLavaBackground(
    coverUrl: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var coverColors by remember(coverUrl) { mutableStateOf(emptyList<Color>()) }

    LaunchedEffect(coverUrl) {
        if (coverUrl == null) {
            coverColors = emptyList()
            return@LaunchedEffect
        }
        // allowHardware(false): иначе Coil возвращает Config.HARDWARE, из него
        // нельзя сделать мутируемый битмап — toBitmap() падает с IllegalArgumentException.
        val result =
            runCatching {
                SingletonImageLoader.get(context).execute(
                    ImageRequest.Builder(context)
                        .data(coverUrl)
                        .size(96, 96)
                        .allowHardware(false)
                        .build(),
                )
            }.getOrNull()
        val bitmap =
            runCatching {
                (result as? SuccessResult)?.image?.toBitmap(96, 96, Bitmap.Config.ARGB_8888)
            }.getOrNull()
        // Цвета — косметика: любой сбой здесь оставляет фон в цветах темы, экран не падает.
        coverColors = bitmap?.let { runCatching { extractColors(it) }.getOrNull() }.orEmpty()
    }

    val blobColors =
        remember(coverColors, scheme.primary, scheme.secondary, scheme.tertiary) {
            coverColors.ifEmpty { listOf(scheme.primary, scheme.secondary, scheme.tertiary) }
        }

    var phase by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            phase += 0.045f
            delay(100)
        }
    }

    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val base = size.minDimension
            blobColors.forEachIndexed { index, color ->
                val dx = base * 0.18f * sin(phase + index * 2.1f)
                val dy = base * 0.14f * cos(phase * 0.8f + index * 1.7f)
                val center = Offset(cx + dx, cy + dy)
                val radius = base * (0.62f + 0.06f * sin(phase + index))
                drawCircle(
                    center = center,
                    radius = radius,
                    brush =
                    Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.52f), color.copy(alpha = 0f)),
                        center = center,
                        radius = radius,
                    ),
                )
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

/** Три заметно разных цвета обложки — по чаще встречающимся пикселям. */
private fun extractColors(bitmap: Bitmap): List<Color> {
    // Запасной случай: если вдруг пришёл Config.HARDWARE — у таких битмапов нет
    // пикселей для getPixel(). Перерисовываем в обычный ARGB_8888 — 24×24, копейки.
    val width = bitmap.width.coerceAtMost(24).coerceAtLeast(1)
    val height = bitmap.height.coerceAtMost(24).coerceAtLeast(1)
    val small = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val matrix =
        Matrix().apply {
            setScale(width / bitmap.width.toFloat(), height / bitmap.height.toFloat())
        }
    AndroidCanvas(small).drawBitmap(bitmap, matrix, null)
    val buckets = mutableMapOf<Int, Int>()
    for (y in 0 until height) {
        for (x in 0 until width) {
            val rgb = small.getPixel(x, y)
            if (AndroidColor.alpha(rgb) < 128) continue
            val key =
                (AndroidColor.red(rgb) shr 5 shl 6) or
                    (AndroidColor.green(rgb) shr 5 shl 3) or
                    (AndroidColor.blue(rgb) shr 5)
            buckets[key] = buckets.getOrDefault(key, 0) + 1
        }
    }

    val picked = mutableListOf<Color>()
    for ((key, _) in buckets.entries.sortedByDescending { it.value }) {
        val rgb =
            AndroidColor.rgb(
                (key shr 6 and 7) * 36 + 18,
                (key shr 3 and 7) * 36 + 18,
                (key and 7) * 36 + 18,
            )
        val color = boost(rgb)
        if (picked.none { similar(it, color) }) picked.add(color)
        if (picked.size == 3) break
    }
    return picked
}

private fun boost(rgb: Int): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(rgb, hsv)
    hsv[1] = hsv[1].coerceAtLeast(0.45f)
    hsv[2] = hsv[2].coerceAtLeast(0.42f)
    val boosted = AndroidColor.HSVToColor(hsv)
    return Color(
        AndroidColor.red(boosted) / 255f,
        AndroidColor.green(boosted) / 255f,
        AndroidColor.blue(boosted) / 255f,
    )
}

/** Грубая проверка «цвет достаточно отличается» (0..765). */
private fun similar(
    a: Color,
    b: Color,
): Boolean {
    val dr = (a.red - b.red) * 255
    val dg = (a.green - b.green) * 255
    val db = (a.blue - b.blue) * 255
    return kotlin.math.abs(dr) + kotlin.math.abs(dg) + kotlin.math.abs(db) < 70f
}
