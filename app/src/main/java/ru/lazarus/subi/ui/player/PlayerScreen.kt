package ru.lazarus.subi.ui.player

/*
 * ЗАДАЧА ДЛЯ АГЕНТА
 * -----------------
 * 1. Добавить файл в модуль приложения, поправить package под проект.
 * 2. Зависимости: androidx.compose.material3, androidx.compose.material:material-icons-extended,
 *    Coil 3 (io.coil-kt.coil3:coil-compose) для CoverImage.
 * 3. Связать PlayerScreen с ViewModel / MediaController:
 *      - PlayerUiState заполнять из текущего трека и состояния плеера;
 *      - onPlayPause, onNext, onPrevious, onSeek, onToggleShuffle, onToggleRepeat,
 *        onToggleLike, onQueueClick, onCollapse, onMoreClick привязать к реальным действиям.
 * 4. В параметр `cover` передать CoverImage(url) или свою загрузку обложки.
 * 5. MiniPlayer показывать внизу основного экрана, по клику раскрывать PlayerScreen.
 * 6. Не менять внешний вид без необходимости; цвета брать из MaterialTheme.
 *
 * ОТСТУПЫ ПОД СИСТЕМНЫЕ ПАНЕЛИ
 * ----------------------------
 * PlayerScreen сам отступает от статус-бара и панели навигации через
 * WindowInsets.systemBars.asPaddingValues(). Этот способ работает, даже если родитель
 * (Scaffold, consumeWindowInsets) уже «потребил» инсеты.
 * Если PlayerScreen лежит внутри Scaffold и передаётся innerPadding, не добавляйте его
 * поверх, иначе верхний отступ удвоится: либо innerPadding, либо этот встроенный отступ.
 * В MainActivity должен быть вызван enableEdgeToEdge().
 */

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AdaptiveMetrics
import ru.lazarus.subi.core.ui.rememberAdaptiveMetrics
import ru.lazarus.subi.feature.player.LyricsUiState
import java.util.Locale

/** Порог свайпа вниз, закрывающего плеер (px). */
internal const val CLOSE_SWIPE_THRESHOLD = 140f

/** Порог свайпа влево/вправо — следующий/предыдущий трек (px). */
internal const val TRACK_SWIPE_THRESHOLD = 120f

/** Порог свайпа вниз, скрывающего мини-плеер (px). */
private const val MINI_HIDE_SWIPE_THRESHOLD = 96f

/** Состояние экрана плеера. Всё, что нужно для отрисовки. */
data class PlayerUiState(
    val title: String,
    val artist: String,
    /** Id исполнителя — тап по имени ведёт на его экран (docs/UX.md §1.3). */
    val artistId: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val isPlaying: Boolean,
    val isLiked: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatEnabled: Boolean = false,
    /** Формат аудио (MP3, OPUS, FLAC…) — показывается под исполнителем. */
    val format: String? = null,
    val speed: Float = 1f,
    /** Оставшееся время таймера сна («5:30») или null, если он выключен. */
    val sleepTimer: String? = null,
)

/** Полноэкранный плеер. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    lyrics: LyricsUiState = LyricsUiState(),
    onLyricsClick: () -> Unit = {},
    onCollapse: () -> Unit,
    onMoreClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (positionMs: Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    /** Открыть выбор скорости воспроизведения. */
    onSpeedClick: () -> Unit = {},
    /** Открыть выбор таймера сна. */
    onSleepTimerClick: () -> Unit = {},
    onSpeedSelect: (Float) -> Unit = {},
    onSleepTimerSelect: (Long) -> Unit = {},
    onSleepTimerCancel: () -> Unit = {},
    onToggleLike: () -> Unit,
    onQueueClick: () -> Unit,
    /** Поставить похожие треки (getSimilarSongs2) после текущего — не прерывая его. */
    onSimilarClick: () -> Unit,
    /** Идёт подбор похожих треков — кнопка показывает индикатор. */
    similarLoading: Boolean = false,
    /** Ресурс сообщения об ошибке подбора; null — ошибки нет. */
    @StringRes similarErrorRes: Int? = null,
    onArtistClick: (() -> Unit)? = null,
    /** URL обложки — размытый фон под ней строится из тех же цветов. */
    artworkUrl: String? = null,
    modifier: Modifier = Modifier,
    cover: @Composable () -> Unit = { CoverPlaceholder() },
) {
    var showLyrics by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }

    val metrics = rememberAdaptiveMetrics()
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(WindowInsets.systemBars.asPaddingValues())
                .padding(horizontal = if (metrics.isWide) 32.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PlayerTopBar(
                speed = state.speed,
                sleepTimer = state.sleepTimer,
                onCollapse = onCollapse,
                onSpeed = {
                    showSpeed = true
                    onSpeedClick()
                },
                onSleepTimer = {
                    showSleepTimer = true
                    onSleepTimerClick()
                },
                onMore = onMoreClick,
            )
            Spacer(Modifier.height(if (metrics.isShortHeight) 8.dp else 16.dp))
            if (metrics.twoPane) {
                // Планшет или ландшафт: обложка слева, управление справа
                Row(Modifier.fillMaxSize().weight(1f)) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlayerCover(
                            artworkUrl = artworkUrl,
                            cover = cover,
                            onCollapse = onCollapse,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            constrained = true,
                        )
                    }
                    Spacer(Modifier.width(if (metrics.isExpanded) 32.dp else 16.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PlayerDetails(
                            state = state,
                            metrics = metrics,
                            onSeek = onSeek,
                            onToggleLike = onToggleLike,
                            onArtistClick = onArtistClick,
                            onToggleShuffle = onToggleShuffle,
                            onToggleRepeat = onToggleRepeat,
                            onPlayPause = onPlayPause,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onSimilarClick = onSimilarClick,
                            onLyricsClick = {
                                showLyrics = true
                                onLyricsClick()
                            },
                            onQueueClick = onQueueClick,
                            similarLoading = similarLoading,
                            similarErrorRes = similarErrorRes,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().weight(1f).widthIn(max = 720.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PlayerCover(
                        artworkUrl = artworkUrl,
                        cover = cover,
                        onCollapse = onCollapse,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        constrained = false,
                    )
                    Spacer(Modifier.height(24.dp))
                    PlayerDetails(
                        state = state,
                        metrics = metrics,
                        onSeek = onSeek,
                        onToggleLike = onToggleLike,
                        onArtistClick = onArtistClick,
                        onToggleShuffle = onToggleShuffle,
                        onToggleRepeat = onToggleRepeat,
                        onPlayPause = onPlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onSimilarClick = onSimilarClick,
                        onLyricsClick = {
                            showLyrics = true
                            onLyricsClick()
                        },
                        onQueueClick = onQueueClick,
                        similarLoading = similarLoading,
                        similarErrorRes = similarErrorRes,
                    )
                }
            }
        }
    }

    if (showLyrics) {
        LyricsSheet(
            lyrics = lyrics,
            positionMs = state.positionMs,
            onDismiss = { showLyrics = false },
        )
    }
    if (showSpeed) {
        SpeedSheet(
            current = state.speed,
            onSelect = { speed ->
                onSpeedSelect(speed)
                showSpeed = false
            },
            onDismiss = { showSpeed = false },
        )
    }
    if (showSleepTimer) {
        SleepTimerSheet(
            current = state.sleepTimer,
            onSelect = { minutes ->
                onSleepTimerSelect(minutes)
                showSleepTimer = false
            },
            onCancel = {
                onSleepTimerCancel()
                showSleepTimer = false
            },
            onDismiss = { showSleepTimer = false },
        )
    }
}

/** Выбор скорости воспроизведения (0.75×–2×). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedSheet(
    current: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(sheetMaxWidth = 480.dp, onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.player_speed),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
            val label = String.format(Locale.US, "%.2f", speed).trimEnd('0', '.') + "×"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { onSelect(speed) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (speed == current) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Таймер сна: выключить или через 5/15/30/60 минут. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerSheet(
    current: String?,
    onSelect: (Long) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(sheetMaxWidth = 480.dp, onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.player_sleep_timer),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onCancel)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.player_sleep_timer_off),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            if (current == null) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        listOf(5L, 15L, 30L, 60L).forEach { minutes ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { onSelect(minutes) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.player_sleep_timer_min, minutes),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Текст песни — доступен только из полноэкранного плеера. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LyricsSheet(
    lyrics: LyricsUiState,
    positionMs: Long,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(sheetMaxWidth = 480.dp, onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.player_lyrics),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        when {
            lyrics.loading -> Box(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            lyrics.lines.isNotEmpty() -> LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                itemsIndexed(lyrics.lines) { index, line ->
                    val start = line.start
                    val nextStart = lyrics.lines.getOrNull(index + 1)?.start ?: Long.MAX_VALUE
                    val active = start != null && positionMs >= start && positionMs < nextStart
                    Text(
                        text = line.value,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                    )
                }
            }

            lyrics.plain != null -> Text(
                text = lyrics.plain!!,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            else -> Text(
                text = lyrics.error ?: stringResource(R.string.player_lyrics_not_found),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Ползунок перемотки с временем. Во время перетаскивания показывает локальное значение. */
@Composable
internal fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    // Длительность неизвестна (данные ещё не подготовлены или поток без
    // размера): ползунок выключен, seek не вызывается — иначе перемотка
    // увела бы позицию в начало трека.
    val knownDuration = durationMs > 0
    val safeDuration = durationMs.coerceAtLeast(1L)
    val shownFraction =
        when {
            !knownDuration -> 0f
            dragging -> dragValue
            else -> positionMs.toFloat() / safeDuration
        }
    val shownPositionMs =
        if (dragging && knownDuration) (dragValue * safeDuration).toLong() else positionMs

    Column(modifier = modifier.fillMaxWidth()) {
        Slider(
            value = shownFraction.coerceIn(0f, 1f),
            enabled = knownDuration,
            onValueChange = {
                dragging = true
                dragValue = it
            },
            onValueChangeFinished = {
                if (knownDuration) onSeek((dragValue * safeDuration).toLong())
                dragging = false
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatTime(shownPositionMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (knownDuration) formatTime(durationMs) else "--:--",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Мини-плеер для нижней части главного экрана. */
@Composable
fun MiniPlayer(
    state: PlayerUiState,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onHide: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    cover: @Composable () -> Unit = { CoverPlaceholder() },
) {
    // Свайп вниз скрывает мини-плеер (остаётся бейдж восстановления)
    var hideDragY by remember { mutableFloatStateOf(0f) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (onHide != null && hideDragY >= MINI_HIDE_SWIPE_THRESHOLD) onHide()
                        hideDragY = 0f
                    },
                    onVerticalDrag = { _, delta -> hideDragY += delta },
                )
            },
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp)),
                ) {
                    cover()
                }
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = state.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription =
                        if (state.isPlaying) {
                            stringResource(R.string.player_pause)
                        } else {
                            stringResource(R.string.player_play)
                        },
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.player_next))
                }
            }
            LinearProgressIndicator(
                progress = {
                    if (state.durationMs > 0) {
                        (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            )
        }
    }
}

/** Заглушка обложки. Показывается, пока нет картинки. */
@Composable
fun CoverPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
    }
}

/** Обложка трека из сети. Если url нет, показывает заглушку. */
@Composable
fun CoverImage(
    url: String?,
    modifier: Modifier = Modifier,
) {
    if (url != null) {
        AsyncImage(
            model = url,
            contentDescription = stringResource(R.string.player_track_art),
            modifier = modifier.fillMaxSize(),
        )
    } else {
        CoverPlaceholder(modifier)
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun PlayerScreenPreview() {
    MaterialTheme {
        PlayerScreen(
            state = PlayerUiState(
                title = stringResource(R.string.player_track_title),
                artist = stringResource(R.string.player_track_artist),
                positionMs = 72_000,
                durationMs = 215_000,
                isPlaying = true,
                isLiked = true,
            ),
            onCollapse = {}, onMoreClick = {}, onPlayPause = {}, onNext = {},
            onPrevious = {}, onSeek = {}, onToggleShuffle = {}, onToggleRepeat = {},
            onToggleLike = {}, onQueueClick = {}, onSimilarClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MiniPlayerPreview() {
    MaterialTheme {
        MiniPlayer(
            state = PlayerUiState(
                title = stringResource(R.string.player_track_title),
                artist = stringResource(R.string.player_track_artist),
                positionMs = 72_000,
                durationMs = 215_000,
                isPlaying = true,
            ),
            onClick = {},
            onPlayPause = {},
            onNext = {},
        )
    }
}
