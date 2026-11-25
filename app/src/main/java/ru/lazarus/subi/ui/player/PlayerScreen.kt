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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import ru.lazarus.subi.feature.player.LyricsUiState
import java.util.Locale

/** Порог свайпа вниз, закрывающего плеер (px). */
private const val CLOSE_SWIPE_THRESHOLD = 140f

/** Порог свайпа влево/вправо — следующий/предыдущий трек (px). */
private const val TRACK_SWIPE_THRESHOLD = 120f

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
    // Жесты на обложке: вниз — свернуть, влево/вправо — следующий/предыдущий
    var closeDragY by remember { mutableFloatStateOf(0f) }
    var trackDragX by remember { mutableFloatStateOf(0f) }
    var showLyrics by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Явный отступ под статус-бар и навигацию. В отличие от statusBarsPadding(),
                // не зависит от того, потребил ли инсеты родитель.
                .padding(WindowInsets.systemBars.asPaddingValues())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Верхняя панель
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Свернуть")
                }
                Text(
                    text = "Сейчас играет",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        showSpeed = true
                        onSpeedClick()
                    }) {
                        Icon(
                            Icons.Rounded.Speed,
                            contentDescription = stringResource(R.string.player_speed),
                            tint = if (state.speed != 1f) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(onClick = {
                        showSleepTimer = true
                        onSleepTimerClick()
                    }) {
                        Icon(
                            Icons.Rounded.Bedtime,
                            contentDescription = stringResource(R.string.player_sleep_timer),
                            tint = if (state.sleepTimer != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(onClick = onMoreClick) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Ещё")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Обложка
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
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
                // Размытый фон из цветов обложки — тот же URL, увеличенный и
                // размытый (docs/UX.md §1.3: обложка с тенью/фоном)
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
                Box(Modifier.fillMaxSize().padding(20.dp)) {
                    cover()
                }
            }

            Spacer(Modifier.height(32.dp))

            // Название, исполнитель, лайк
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                        modifier = if (onArtistClick != null) {
                            Modifier.clickable(onClick = onArtistClick)
                        } else {
                            Modifier
                        },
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
                        contentDescription = "В избранное",
                        tint = if (state.isLiked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Прогресс
            SeekBar(
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                onSeek = onSeek,
            )

            Spacer(Modifier.height(8.dp))

            // Управление
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Перемешать",
                        tint = if (state.shuffleEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = "Предыдущий",
                        modifier = Modifier.size(36.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Пауза" else "Играть",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp),
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "Следующий",
                        modifier = Modifier.size(36.dp),
                    )
                }
                IconButton(onClick = onToggleRepeat) {
                    Icon(
                        Icons.Rounded.Repeat,
                        contentDescription = "Повтор",
                        tint = if (state.repeatEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Второй ряд действий: похожие треки, текст песни, очередь
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onSimilarClick, enabled = !similarLoading) {
                    if (similarLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = stringResource(R.string.player_similar),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = {
                    showLyrics = true
                    onLyricsClick()
                }) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = "Текст песни",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onQueueClick) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Очередь",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Ошибка подбора похожих треков — не роняет плеер, только подсказка
            if (similarErrorRes != null) {
                Text(
                    text = stringResource(similarErrorRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Текст песни",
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
                text = lyrics.error ?: "Текст не найден",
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
private fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val shownFraction = if (dragging) dragValue else positionMs.toFloat() / safeDuration
    val shownPositionMs = if (dragging) (dragValue * safeDuration).toLong() else positionMs

    Column(modifier = modifier.fillMaxWidth()) {
        Slider(
            value = shownFraction.coerceIn(0f, 1f),
            onValueChange = {
                dragging = true
                dragValue = it
            },
            onValueChangeFinished = {
                onSeek((dragValue * safeDuration).toLong())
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
                text = formatTime(durationMs),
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
                        contentDescription = if (state.isPlaying) "Пауза" else "Играть",
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Следующий")
                }
            }
            LinearProgressIndicator(
                progress = { state.positionMs.toFloat() / state.durationMs.coerceAtLeast(1L) },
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
            contentDescription = "Обложка трека",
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
                title = "Название трека",
                artist = "Исполнитель",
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
                title = "Название трека",
                artist = "Исполнитель",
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
