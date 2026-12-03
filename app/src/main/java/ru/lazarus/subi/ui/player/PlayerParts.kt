package ru.lazarus.subi.ui.player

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AdaptiveMetrics
import java.util.Locale

/** Верхняя панель плеера: общая для портрета и двухпанельного режима. */
@Composable
internal fun PlayerTopBar(
    speed: Float,
    sleepTimer: String?,
    onCollapse: () -> Unit,
    onSpeed: () -> Unit,
    onSleepTimer: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onCollapse) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.common_collapse))
        }
        Text(
            text = stringResource(R.string.player_now_playing),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSpeed) {
                Icon(
                    Icons.Rounded.Speed,
                    contentDescription = stringResource(R.string.player_speed),
                    tint = if (speed != 1f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onSleepTimer) {
                Icon(
                    Icons.Rounded.Bedtime,
                    contentDescription = stringResource(R.string.player_sleep_timer),
                    tint = if (sleepTimer != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onMore) {
                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.common_more))
            }
        }
    }
}

/** Обложка с жестами: свайп вниз — закрыть, влево/вправо — трек. */
@Composable
internal fun PlayerCover(
    artworkUrl: String?,
    cover: @Composable () -> Unit,
    onCollapse: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    constrained: Boolean,
) {
    var closeDragY by remember { mutableFloatStateOf(0f) }
    var trackDragX by remember { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(20.dp)
    val modifier =
        if (constrained) {
            Modifier.fillMaxHeight(0.9f).aspectRatio(1f)
        } else {
            Modifier.fillMaxWidth().aspectRatio(1f)
        }
    Box(
        modifier = modifier
            .clip(shape)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (closeDragY >= CLOSE_SWIPE_THRESHOLD) onCollapse()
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
        if (artworkUrl != null) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.5f
                        scaleY = 1.5f
                        alpha = 0.7f
                    }
                    .blur(36.dp),
            )
        }
        Box(Modifier.fillMaxSize().padding(if (constrained) 12.dp else 20.dp)) {
            cover()
        }
    }
}

/** Шапка трека, прогресс, транспорт и дополнительные действия. */
@Suppress("CyclomaticComplexMethod")
@Composable
internal fun PlayerDetails(
    state: PlayerUiState,
    metrics: AdaptiveMetrics,
    onSeek: (Long) -> Unit,
    onToggleLike: () -> Unit,
    onArtistClick: (() -> Unit)?,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSimilarClick: () -> Unit,
    onLyricsClick: () -> Unit,
    onQueueClick: () -> Unit,
    similarLoading: Boolean,
    similarErrorRes: Int?,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = state.artist,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (onArtistClick != null) Modifier.clickable(onClick = onArtistClick) else Modifier,
            )
            if (state.format != null) {
                Text(
                    text = state.format,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val speedText =
                if (state.speed == 1f) {
                    null
                } else {
                    String.format(Locale.US, "%.2f", state.speed).trimEnd('0', '.') + "×"
                }
            val statuses =
                listOfNotNull(
                    speedText,
                    state.sleepTimer?.let { stringResource(R.string.player_sleep_timer_active, it) },
                )
            if (statuses.isNotEmpty()) {
                Text(
                    text = statuses.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        IconButton(onClick = onToggleLike) {
            Icon(
                imageVector = if (state.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(R.string.player_add_favorite),
                tint = if (state.isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    SeekBar(positionMs = state.positionMs, durationMs = state.durationMs, onSeek = onSeek)
    Spacer(Modifier.height(12.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onToggleShuffle) {
            Icon(
                Icons.Rounded.Shuffle,
                contentDescription = stringResource(R.string.player_shuffle),
                tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onPrevious) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.player_previous), modifier = Modifier.size(32.dp))
        }
        Box(
            modifier = Modifier
                .size(if (metrics.isShortHeight) 56.dp else 72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(if (metrics.isShortHeight) 32.dp else 40.dp),
            )
        }
        IconButton(onClick = onNext) {
            Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.player_next), modifier = Modifier.size(32.dp))
        }
        IconButton(onClick = onToggleRepeat) {
            Icon(
                Icons.Rounded.Repeat,
                contentDescription = stringResource(R.string.player_repeat_all),
                tint = if (state.repeatEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(Modifier.height(if (metrics.isShortHeight) 8.dp else 24.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onSimilarClick, enabled = !similarLoading) {
            if (similarLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
            } else {
                Icon(
                    Icons.Rounded.Radio,
                    contentDescription = stringResource(R.string.player_similar),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onLyricsClick) {
            Icon(
                Icons.Rounded.Lyrics,
                contentDescription = stringResource(R.string.player_lyrics),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onQueueClick) {
            Icon(
                Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = stringResource(R.string.player_queue),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (similarErrorRes != null) {
        Text(
            text = stringResource(similarErrorRes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}
