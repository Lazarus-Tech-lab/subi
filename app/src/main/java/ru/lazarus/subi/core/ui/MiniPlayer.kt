package ru.lazarus.subi.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.R
import ru.lazarus.subi.domain.model.PlayerState
import ru.lazarus.subi.domain.model.formatDuration

/** Порог свайпа, после которого срабатывает действие (px). */
private const val SWIPE_THRESHOLD = 96f

/**
 * Плавающий мини-плеер над нижней навигацией (docs/UX.md §1.2).
 *
 * Жесты: свайп влево — следующий трек, вправо — предыдущий, вниз —
 * скрыть (с бейджем-восстановления), тап — открыть полноэкранный плеер.
 *
 * @param state состояние плеера
 * @param onOpen открыть полноэкранный плеер
 * @param onHide скрыть мини-плеер (остаётся бейдж восстановления)
 * @param onNext перейти к следующему треку
 * @param onPrev перейти к предыдущему треку
 * @param onTogglePlayPause пауза/продолжить
 * @param onToggleFavorite поставить/снять «звезду» с текущего трека
 */
@Composable
fun MiniPlayer(
    state: PlayerState,
    onOpen: () -> Unit,
    onHide: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.current ?: return
    var dragX by rememberDragOffset()
    var dragY by rememberDragOffset()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            // Тап — открыть плеер; свайпы — управление
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onOpen() })
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            dragX <= -SWIPE_THRESHOLD -> onNext()
                            dragX >= SWIPE_THRESHOLD -> onPrev()
                        }
                        dragX = 0f
                    },
                    onHorizontalDrag = { _, delta -> dragX += delta },
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragY >= SWIPE_THRESHOLD) onHide()
                        dragY = 0f
                    },
                    onVerticalDrag = { _, delta -> dragY += delta },
                )
            },
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArt(
                    model = state.currentArtwork,
                    contentDescription = track.title,
                    modifier = Modifier.size(48.dp),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist
                            ?: track.album
                            ?: stringResource(R.string.mini_player_unknown_artist),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Оставшееся время — справа, до кнопок
                Text(
                    text = state.remainingFormatted,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (state.isFavorite) {
                            Icons.Filled.Favorite
                        } else {
                            Icons.Filled.FavoriteBorder
                        },
                        contentDescription = stringResource(
                            if (state.isFavorite) {
                                R.string.player_remove_favorite
                            } else {
                                R.string.player_add_favorite
                            },
                        ),
                        tint = if (state.isFavorite) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (state.isPlaying) R.string.player_pause else R.string.player_play,
                        ),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            // Тонкая полоса прогресса: только индикация, без клика (docs/UX.md §1.2)
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * Бейдж-восстановление: показывается в правом верхнем углу, когда
 * мини-плеер скрыт свайпом вниз (docs/UX.md §1.2).
 */
@Composable
fun MiniPlayerRestoreBadge(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.mini_player_restore),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Вспомогательный счётчик накопленного смещения свайпа (px). */
@Composable
private fun rememberDragOffset() = androidx.compose.runtime.remember {
    mutableFloatStateOf(0f)
}
