package ru.lazarus.subi.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.domain.model.PlayerState
import ru.lazarus.subi.domain.model.RepeatMode
import ru.lazarus.subi.domain.model.formatDuration

/** Порог свайпа вниз, закрывающего плеер (px). */
private const val CLOSE_SWIPE_THRESHOLD = 140f

/** Порог свайпа влево/вправо — следующий/предыдущий трек (px). */
private const val TRACK_SWIPE_THRESHOLD = 120f

/**
 * Полноэкранный плеер (docs/UX.md §1.3, docs/UI.md §4).
 *
 * Открывается тапом по мини-плееру, закрывается свайпом вниз или
 * системной «назад» (свернуть в мини-плеер, не останавливать).
 *
 * @param state состояние плеера
 * @param onClose свернуть в мини-плеер
 * @param onOpenQueue открыть экран очереди
 */
@Composable
fun PlayerScreen(
    state: PlayerState,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onSetShuffle: (Boolean) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.current
    var closeDragY by remember { mutableFloatStateOf(0f) }
    var trackDragX by remember { mutableFloatStateOf(0f) }
    var seeking by remember { mutableStateOf(false) }
    var seekPosition by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // ─── Шапка ──────────────────────────────────────────────────────
        PlayerHeader(
            onCollapse = onClose,
            onOpenQueue = onOpenQueue,
        )

        Spacer(Modifier.height(8.dp))

        // ─── Обложка ────────────────────────────────────────────────────
        // Жесты живут только на обложке (docs/UX.md §1.3): свайп вниз —
        // закрыть, влево/вправо — следующий/предыдущий трек. Остальной
        // контент при этом можно свободно скроллить.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (closeDragY >= CLOSE_SWIPE_THRESHOLD) onClose()
                            closeDragY = 0f
                        },
                        onVerticalDrag = { _, delta -> closeDragY += delta },
                    )
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                trackDragX <= -TRACK_SWIPE_THRESHOLD -> onNext()
                                trackDragX >= TRACK_SWIPE_THRESHOLD -> onPrevious()
                            }
                            trackDragX = 0f
                        },
                        onHorizontalDrag = { _, delta -> trackDragX += delta },
                    )
                },
        ) {
            AlbumArt(
                model = state.currentArtwork,
                contentDescription = track?.title,
                cornerRadius = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(horizontal = 8.dp)
                    .shadow(8.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onTogglePlayPause),
            )
        }

        Spacer(Modifier.height(24.dp))

        // ─── Название + избранное ───────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = track?.title ?: stringResource(R.string.player_empty_queue),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track?.artist ?: track?.album ?: "",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (state.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (state.isFavorite) R.string.player_remove_favorite else R.string.player_add_favorite,
                    ),
                    tint = if (state.isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // ─── Слайдер прогресса ──────────────────────────────────────────
        val duration = state.durationMs.takeIf { it > 0 } ?: 0L
        val sliderPosition = if (seeking) seekPosition else state.positionMs.toFloat()
        Slider(
            value = sliderPosition,
            onValueChange = { value ->
                seeking = true
                seekPosition = value
            },
            onValueChangeFinished = {
                onSeek(seekPosition.toLong())
                seeking = false
            },
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            enabled = duration > 0,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration((sliderPosition / 1000).toLong().toInt()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (duration > 0) {
                    "-${formatDuration(((duration - sliderPosition) / 1000).toLong().toInt())}"
                } else {
                    "--:--"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(16.dp))

        // ─── Транспортный ряд ───────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onSetShuffle(!state.shuffle) }) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = stringResource(R.string.player_shuffle),
                    tint = if (state.shuffle) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onPrevious, enabled = state.currentIndex > 0) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.player_previous),
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            FilledIconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.size(64.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (state.isPlaying) R.string.player_pause else R.string.player_play,
                    ),
                    modifier = Modifier.size(36.dp),
                )
            }
            IconButton(
                onClick = onNext,
                enabled = state.currentIndex < state.items.lastIndex,
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.player_next),
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (state.repeatMode == RepeatMode.ONE) {
                        Icons.Filled.RepeatOne
                    } else {
                        Icons.Filled.Repeat
                    },
                    contentDescription = when (state.repeatMode) {
                        RepeatMode.OFF -> stringResource(R.string.player_repeat_off)
                        RepeatMode.ALL -> stringResource(R.string.player_repeat_all)
                        RepeatMode.ONE -> stringResource(R.string.player_repeat_one)
                    },
                    tint = if (state.repeatMode != RepeatMode.OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        // Подсказка состояния повтора/перемешивания — строкой под рядом
        Text(
            text = buildString {
                if (state.shuffle) append(stringResource(R.string.player_shuffle_on))
                if (state.shuffle && state.repeatMode != RepeatMode.OFF) append(" · ")
                if (state.repeatMode != RepeatMode.OFF) {
                    append(
                        stringResource(
                            when (state.repeatMode) {
                                RepeatMode.ALL -> R.string.player_repeat_all
                                RepeatMode.ONE -> R.string.player_repeat_one
                                RepeatMode.OFF -> R.string.player_repeat_off
                            },
                        ),
                    )
                }
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )

        Spacer(Modifier.height(8.dp))
    }
}

/** Шапка плеера: свернуть — «Сейчас играет», справа — очередь. */
@Composable
private fun PlayerHeader(
    onCollapse: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onCollapse) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.player_collapse),
                modifier = Modifier.size(32.dp),
            )
        }
        Text(
            text = stringResource(R.string.player_now_playing),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        IconButton(onClick = onOpenQueue) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.List,
                contentDescription = stringResource(R.string.player_queue),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
