package ru.lazarus.subi.feature.playlist

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.CrossfadeSliderSheet
import ru.lazarus.subi.core.ui.TrackActionsSheet
import ru.lazarus.subi.feature.album.CatalogDetailScreen
import ru.lazarus.subi.feature.album.DetailTrack
import ru.lazarus.subi.subsonic.Child

/** Экран плейлиста (docs/UX.md §3.3): играть, редактировать, скачать. */
@Suppress("CyclomaticComplexMethod")
@Composable
fun PlaylistScreen(
    onBack: () -> Unit,
    onAddToPlaylist: (String, String) -> Unit = { _, _ -> },
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var actionsIndex by remember { mutableIntStateOf(-1) }
    val actionTrack = state.tracks.getOrNull(actionsIndex)
    // Стабильные ключи строк: у повторяющихся треков они тоже уникальны.
    val keyCounts = mutableMapOf<String, Int>()
    val detailTracks = state.tracks.map { track ->
        val occurrence = keyCounts.getOrDefault(track.id, 0)
        keyCounts[track.id] = occurrence + 1
        DetailTrack(
            id = track.id,
            title = track.title,
            subtitle = track.artist,
            coverArtId = track.coverArt,
            key = "${track.id}#$occurrence",
        )
    }
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var deleteOpen by remember { mutableStateOf(false) }
    var addOpen by remember { mutableStateOf(false) }
    var orderDialog by remember { mutableStateOf(false) }
    var showCrossfade by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    val coverPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) viewModel.setCover(uri)
        }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    PlaylistBackHandler(
        editing = editing,
        orderChanged = state.orderChanged,
        dialogOpen = orderDialog,
        onAsk = { orderDialog = true },
        onCancel = { orderDialog = false },
        onBack = onBack,
    )

    // Диалог переименования
    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text(stringResource(R.string.playlist_rename)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text(stringResource(R.string.playlist_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rename(renameText)
                    renameOpen = false
                }) { Text(stringResource(R.string.playlist_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) {
                    Text(stringResource(R.string.playlist_cancel))
                }
            },
        )
    }

    // Подтверждение удаления
    if (deleteOpen) {
        AlertDialog(
            onDismissRequest = { deleteOpen = false },
            title = { Text(stringResource(R.string.playlist_delete)) },
            text = {
                Text(stringResource(R.string.playlist_delete_confirm, state.name))
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete()
                    deleteOpen = false
                }) { Text(stringResource(R.string.playlist_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteOpen = false }) {
                    Text(stringResource(R.string.playlist_cancel))
                }
            },
        )
    }

    // Добавление треков из избранного
    if (addOpen) {
        LaunchedEffect(Unit) { viewModel.loadCandidates() }
        AlertDialog(
            onDismissRequest = { addOpen = false },
            title = { Text(stringResource(R.string.playlist_add_tracks)) },
            text = {
                if (state.candidatesLoading) {
                    CircularProgressIndicator(Modifier.padding(16.dp))
                } else if (state.candidates.isEmpty()) {
                    Text(stringResource(R.string.playlist_no_candidates))
                } else {
                    LazyColumn {
                        items(state.candidates, key = { it.id }) { track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = track.id in selected,
                                    onCheckedChange = { checked ->
                                        if (checked) selected.add(track.id) else selected.remove(track.id)
                                    },
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        track.artist.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addTracks(selected.toList())
                    addOpen = false
                    selected.clear()
                }) {
                    Text(stringResource(R.string.playlist_add_selected, selected.size))
                }
            },
            dismissButton = {
                TextButton(onClick = { addOpen = false }) {
                    Text(stringResource(R.string.playlist_cancel))
                }
            },
        )
    }

    // Ошибка операции — отдельным диалогом, плеер при этом не страдает
    state.actionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearActionError,
            title = { Text(stringResource(R.string.playlist_error)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = viewModel::clearActionError) {
                    Text(stringResource(R.string.playlist_cancel))
                }
            },
        )
    }

    CatalogDetailScreen(
        title = state.name,
        subtitle = state.owner,
        coverArtId = state.coverArt,
        headerCoverUrl = state.customCover,
        tracks = detailTracks,
        coverArtUrl = { id, size -> viewModel.coverArtUrl(id, size) },
        onPlay = { viewModel.play(it) },
        onShuffle = viewModel::shuffle,
        onBack = backRequest(editing, state.orderChanged, { orderDialog = true }, onBack),
        loading = state.loading || state.busy,
        error = state.error,
        topBarActions = {
            IconButton(onClick = editToggle(editing, viewModel) { editing = it }) {
                Icon(
                    if (editing) Icons.Filled.Close else Icons.Filled.Edit,
                    contentDescription = stringResource(
                        if (editing) R.string.playlist_done else R.string.playlist_edit,
                    ),
                )
            }
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.playlist_more))
            }
            PlaylistActionsMenu(
                expanded = menuOpen,
                hasCustomCover = state.customCover != null,
                onDismiss = { menuOpen = false },
                onRename = {
                    renameText = state.name
                    renameOpen = true
                },
                onSetCover = { coverPicker.launch("image/*") },
                onResetCover = viewModel::resetCover,
                onAddTracks = {
                    selected.clear()
                    addOpen = true
                },
                onCrossfade = { showCrossfade = true },
                onDownload = viewModel::download,
                onDelete = { deleteOpen = true },
            )
        },
        trackTrailing = { index ->
            if (editing) {
                IconButton(onClick = { viewModel.removeTrack(index) }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.playlist_remove_track),
                    )
                }
            }
        },
        onTrackMore = { actionsIndex = it },
        onTrackReorder = reorderHandler(editing, viewModel),
    )

    TrackActionsHost(
        track = actionTrack,
        onAddToPlaylist = { track -> onAddToPlaylist(track.id, track.title) },
        onPlayNext = { viewModel.playNext(actionsIndex) },
        onDismiss = { actionsIndex = -1 },
    )

    if (showCrossfade) {
        CrossfadeSliderSheet(
            title = stringResource(R.string.crossfade_title),
            current = state.crossfade,
            allowInherit = true,
            onSelect = {
                viewModel.setCrossfade(it)
                showCrossfade = false
            },
            onDismiss = { showCrossfade = false },
        )
    }

    SaveOrderDialog(
        visible = orderDialog,
        onSave = {
            orderDialog = false
            viewModel.commitOrder(onBack)
        },
        onDiscard = {
            orderDialog = false
            viewModel.discardOrder()
            onBack()
        },
        onCancel = { orderDialog = false },
    )
}

/** Обработчик «назад»: при изменённом порядке спрашиваем подтверждение. */
private fun backRequest(
    editing: Boolean,
    orderChanged: Boolean,
    onAsk: () -> Unit,
    onBack: () -> Unit,
): () -> Unit = {
    if (editing && orderChanged) onAsk() else onBack()
}

/** Выход из режима редактирования отправляет порядок на сервер одним проходом. */
private fun editToggle(
    editing: Boolean,
    viewModel: PlaylistViewModel,
    onEditingChange: (Boolean) -> Unit,
): () -> Unit = {
    if (editing) {
        onEditingChange(false)
        viewModel.commitOrder()
    } else {
        onEditingChange(true)
        viewModel.beginEdit()
    }
}

/** Системная кнопка/жест «назад» — тот же диалог подтверждения. */
@Composable
private fun PlaylistBackHandler(
    editing: Boolean,
    orderChanged: Boolean,
    dialogOpen: Boolean,
    onAsk: () -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler {
        if (dialogOpen) {
            onCancel()
        } else {
            backRequest(editing, orderChanged, onAsk, onBack)()
        }
    }
}

/** «Сохранить порядок?» — перед выходом с изменённым порядком треков. */
@Composable
private fun SaveOrderDialog(
    visible: Boolean,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onCancel: () -> Unit,
) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.playlist_save_order_title)) },
        text = { Text(stringResource(R.string.playlist_save_order_text)) },
        confirmButton = {
            TextButton(onClick = onSave) { Text(stringResource(R.string.playlist_save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDiscard) {
                    Text(stringResource(R.string.playlist_discard_order))
                }
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.playlist_cancel))
                }
            }
        },
    )
}

/** Показываем меню, только когда трек выбран (индекс из строчки списка). */
@Composable
private fun TrackActionsHost(
    track: Child?,
    onAddToPlaylist: (Child) -> Unit,
    onPlayNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (track == null) return
    TrackActionsSheet(
        title = track.title,
        onAddToPlaylist = { onAddToPlaylist(track) },
        onPlayNext = onPlayNext,
        onDismiss = onDismiss,
    )
}

/** Перетаскивание доступно только в режиме редактирования плейлиста. */
private fun reorderHandler(
    editing: Boolean,
    viewModel: PlaylistViewModel,
): ((Int, Int) -> Unit)? = if (editing) { from, to -> viewModel.moveTrack(from, to) } else null

/** Меню действий плейлиста: редактирование, обложка, треки, офлайн, удаление. */
@Composable
private fun PlaylistActionsMenu(
    expanded: Boolean,
    hasCustomCover: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onSetCover: () -> Unit,
    onResetCover: () -> Unit,
    onAddTracks: () -> Unit,
    onCrossfade: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.playlist_rename)) },
            onClick = {
                onDismiss()
                onRename()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.playlist_set_cover)) },
            onClick = {
                onDismiss()
                onSetCover()
            },
        )
        if (hasCustomCover) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.playlist_reset_cover)) },
                onClick = {
                    onDismiss()
                    onResetCover()
                },
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.playlist_add_tracks)) },
            onClick = {
                onDismiss()
                onAddTracks()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.crossfade_title)) },
            onClick = {
                onDismiss()
                onCrossfade()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.playlist_download)) },
            onClick = {
                onDismiss()
                onDownload()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.playlist_delete)) },
            onClick = {
                onDismiss()
                onDelete()
            },
        )
    }
}
