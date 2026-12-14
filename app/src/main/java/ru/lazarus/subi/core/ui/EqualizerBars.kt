package ru.lazarus.subi.core.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Сколько колонок у индикатора. */
private const val BAR_COUNT = 3

/** Разная длина цикла у колонок: фазы расходятся сами, без ручных задержек. */
private val BAR_DURATIONS_MS = intArrayOf(520, 660, 790)

private const val BAR_MIN_FRACTION = 0.28f
private const val BAR_MAX_FRACTION = 1f

/** На паузе колонки замирают на средней высоте — индикатор остаётся видимым. */
private const val BAR_IDLE_FRACTION = 0.55f

/** Колонки занимают часть бейджа, бейдж — часть обложки (fillMaxSize). */
private const val BAR_AREA_SCALE = 0.6f

/**
 * Анимированный эквалайзер поверх обложки трека, который сейчас играет
 * (docs/UI.md §3.1): тёмный скруглённый бейдж + 3 колонки, прыгающие по
 * высоте в бесконечном цикле. На паузе ([active] = false) колонки замирают.
 *
 * Высота колонок читается из [androidx.compose.runtime.State] в фазе draw
 * (`Canvas`), поэтому активный индикатор не перекомпонирует строку списка на
 * каждом кадре — анимируется только draw-слой одного бейджа.
 */
@Composable
fun NowPlayingBadge(
    modifier: Modifier = Modifier,
    active: Boolean = true,
    color: Color = Color.White,
    contentDescription: String? = null,
) {
    val transition = rememberInfiniteTransition(label = "now_playing_equalizer")
    val heights = List(BAR_COUNT) { index ->
        if (active) {
            transition.animateFloat(
                initialValue = BAR_MIN_FRACTION,
                targetValue = BAR_MAX_FRACTION,
                animationSpec =
                infiniteRepeatable(
                    animation = tween(BAR_DURATIONS_MS[index], easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "equalizer_bar_$index",
            )
        } else {
            // Пауза: анимация не создаётся вовсе, колонки замирают
            // на средней высоте — индикатор остаётся видимым
            remember(index) { mutableFloatStateOf(BAR_IDLE_FRACTION) }
        }
    }

    Box(
        modifier =
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize(BAR_AREA_SCALE)) {
            val barWidth = size.width / (BAR_COUNT * 2 - 1)
            heights.forEachIndexed { index, height ->
                val barHeight = size.height * height.value
                drawRoundRect(
                    color = color,
                    topLeft = Offset(index * barWidth * 2f, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f),
                )
            }
        }
    }
}
