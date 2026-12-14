package ru.lazarus.subi.feature.album

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.core.ui.TrackArt

/** Универсальная строка трека для экранов альбома и плейлиста. */
data class DetailTrack(
    val id: String,
    val title: String,
    val subtitle: String?,
    val coverArtId: String? = null,
    /** Стабильный ключ строки в LazyColumn (при перетаскивании не меняется). */
    val key: String = id,
)

/** Своя картинка плейлиста имеет приоритет над обложкой с сервера. */
private fun headerArtwork(
    custom: String?,
    coverArtId: String?,
    coverArtUrl: (String?, Int) -> String?,
): String? = custom ?: coverArtUrl(coverArtId, 400)

/** Общий каркас detal-экрана каталога: шапка, обложка, ▶ / 🔀, список треков. */
@Suppress("CyclomaticComplexMethod")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogDetailScreen(
    title: String,
    subtitle: String?,
    coverArtId: String?,
    /** Своя обложка шапки (например, выбранная пользователем для плейлиста). */
    headerCoverUrl: String? = null,
    tracks: List<DetailTrack>,
    coverArtUrl: (String?, Int) -> String?,
    onPlay: (Int) -> Unit,
    onShuffle: () -> Unit,
    onBack: () -> Unit,
    loading: Boolean,
    error: String?,
    showTitleInTopBar: Boolean = true,
    starred: Boolean = false,
    onToggleStar: (() -> Unit)? = null,
    /** Тап по имени исполнителя в подзаголовке — переход на его страницу. */
    onArtistClick: (() -> Unit)? = null,
    /** Дополнительные кнопки в шапке (редактирование плейлиста). */
    topBarActions: @Composable RowScope.() -> Unit = {},
    /** Дополнительный элемент справа в строке трека (удаление из плейлиста). */
    trackTrailing: @Composable (index: Int) -> Unit = {},
    /** Тап по «⋯» у трека — контекстное меню снизу. */
    onTrackMore: (Int) -> Unit = {},
    /** Перетаскивание треков (только у редактируемого плейлиста Navidrome). */
    onTrackReorder: ((Int, Int) -> Unit)? = null,
) {
    // Перетаскиваемая строка едет за пальцем, остальные плавно занимают новые места.
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val dragOffsetDp = with(LocalDensity.current) { dragOffset.toDp() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (showTitleInTopBar) {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = topBarActions,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                error != null -> Text(error, modifier = Modifier.align(Alignment.Center))

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).wrapContentWidth(Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AlbumArt(
                                model = headerArtwork(headerCoverUrl, coverArtId, coverArtUrl),
                                contentDescription = title,
                                modifier = Modifier.size(200.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth()) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center,
                                    // Симметричный отступ под сердечко: длинное название
                                    // не перекрывается кнопкой (docs/UX.md §3.3)
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = if (onToggleStar != null) 56.dp else 0.dp,
                                        ),
                                )
                                if (onToggleStar != null) {
                                    IconButton(
                                        onClick = onToggleStar,
                                        modifier = Modifier.align(Alignment.CenterEnd),
                                    ) {
                                        Icon(
                                            if (starred) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                            contentDescription = if (starred) "Убрать из избранного" else "В избранное",
                                            tint = if (starred) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (onArtistClick != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = if (onArtistClick != null) {
                                        Modifier.clickable(onClick = onArtistClick)
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onPlay(0) }) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(stringResource(R.string.favorites_play))
                                }
                                FilledTonalButton(onClick = onShuffle) {
                                    Icon(
                                        Icons.Filled.Shuffle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(stringResource(R.string.favorites_shuffle))
                                }
                            }
                        }
                    }
                    itemsIndexed(tracks, key = { _, track -> track.key }) { index, track ->
                        Row(
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .clickable { onPlay(index) }
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .then(dragOffsetModifier(index == draggingIndex, dragOffsetDp)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TrackArt(
                                model = coverArtUrl(track.coverArtId, 120),
                                contentDescription = track.title,
                                modifier = Modifier.size(48.dp),
                                trackId = track.id,
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (track.subtitle != null) {
                                    Text(
                                        track.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            trackTrailing(index)
                            TrackReorderHandle(
                                onTrackReorder,
                                index,
                                tracks.size,
                                onDragStart = { draggingIndex = index },
                                onDragDelta = { dragOffset += it },
                                onDragEnd = {
                                    draggingIndex = -1
                                    dragOffset = 0f
                                },
                                onMoved = { _, to ->
                                    draggingIndex = to
                                    dragOffset = 0f
                                },
                            )
                            IconButton(onClick = { onTrackMore(index) }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.track_actions),
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

/** Смещение перетаскиваемой строки под пальцем; остальные строки не двигаем. */
private fun dragOffsetModifier(
    active: Boolean,
    offsetY: Dp,
): Modifier = if (active) Modifier.offset(y = offsetY) else Modifier

/** Ручка перетаскивания показывается только у редактируемого плейлиста. */
@Composable
private fun TrackReorderHandle(
    onTrackReorder: ((Int, Int) -> Unit)?,
    index: Int,
    count: Int,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onMoved: (Int, Int) -> Unit,
) {
    if (onTrackReorder == null) return
    ReorderHandle(
        index,
        count,
        onStart = onDragStart,
        onDelta = onDragDelta,
        onFinish = onDragEnd,
    ) { from, to ->
        onTrackReorder(from, to)
        onMoved(from, to)
    }
}

/**
 * Ручка перетаскивания: строка едет за пальцем, при переходе через высоту
 * строки вызывается перенос на новую позицию.
 */
@Composable
private fun ReorderHandle(
    index: Int,
    count: Int,
    onStart: () -> Unit,
    onDelta: (Float) -> Unit,
    onFinish: () -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    val currentIndex by rememberUpdatedState(index)
    val currentCount by rememberUpdatedState(count)
    val currentDelta by rememberUpdatedState(onDelta)
    val currentMove by rememberUpdatedState(onMove)
    var accumulated by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { 64.dp.toPx() }
    Icon(
        imageVector = Icons.Filled.DragIndicator,
        contentDescription = stringResource(R.string.playlist_drag_handle),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
        Modifier
            .size(24.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        accumulated = 0f
                        onStart()
                    },
                    onDragEnd = onFinish,
                    onDragCancel = onFinish,
                ) { change, dragAmount ->
                    change.consume()
                    accumulated += dragAmount.y
                    currentDelta(dragAmount.y)
                    val steps = (accumulated / rowHeightPx).toInt()
                    if (steps != 0) {
                        val from = currentIndex
                        val to = (from + steps).coerceIn(0, currentCount - 1)
                        if (from != to) currentMove(from, to)
                        accumulated = 0f
                    }
                }
            },
    )
}
