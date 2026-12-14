package ru.lazarus.subi.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.TrackArt
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.model.PlayerState

/** Порог свайпа влево по элементу очереди, после которого трек удаляется (px). */
private const val REMOVE_SWIPE_THRESHOLD = 160f

/**
 * Экран очереди воспроизведения (docs/UX.md §1.4).
 *
 * Открывается из полноэкранного плеера поверх него. Текущий трек
 * выделен анимированной иконкой; свайп влево по элементу убирает его
 * из очереди с возможностью отмены (snackbar «Отменить»).
 *
 * @param artworkUrl ссылка на обложку трека (подписанный URL)
 * @param onInsertAt вернуть удалённый трек на прежнюю позицию (отмена)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(
    state: PlayerState,
    artworkUrl: (PlaybackTrack) -> String?,
    onClose: () -> Unit,
    onJumpTo: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onInsertAt: (Int, PlaybackTrack) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clearQueueLabel = stringResource(R.string.queue_clear)
    val undoLabel = stringResource(R.string.queue_undo)
    val removedLabel = stringResource(R.string.queue_removed)

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .wrapContentWidth(Alignment.CenterHorizontally)
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        TopAppBar(
            title = { Text(stringResource(R.string.player_queue)) },
            navigationIcon = {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.back),
                    )
                }
            },
            actions = {
                if (state.items.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Text(clearQueueLabel)
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        )

        if (state.items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.queue_empty),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(state.items, key = { index, track -> "${index}_${track.id}" }) { index, track ->
                    QueueRow(
                        track = track,
                        isCurrent = index == state.currentIndex,
                        artworkUrl = artworkUrl(track),
                        onClick = { onJumpTo(index) },
                        onRemove = {
                            onRemoveAt(index)
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = "${track.title} $removedLabel",
                                    actionLabel = undoLabel,
                                    withDismissAction = true,
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    onInsertAt(index, track)
                                }
                            }
                        },
                    )
                }
            }
        }

        SnackbarHost(hostState = snackbarHostState)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun QueueRow(
    track: PlaybackTrack,
    isCurrent: Boolean,
    artworkUrl: String?,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    var dragX by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragX <= -REMOVE_SWIPE_THRESHOLD) onRemove()
                        dragX = 0f
                    },
                    onHorizontalDrag = { _, delta -> dragX += delta },
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 4.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArt(
                model = artworkUrl,
                contentDescription = track.title,
                modifier = Modifier.size(40.dp),
                trackId = track.id,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist ?: track.album ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isCurrent) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = stringResource(R.string.queue_playing),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.queue_remove),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
