package ru.lazarus.subi.feature.playlist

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
import ru.lazarus.subi.feature.album.CatalogDetailScreen
import ru.lazarus.subi.feature.album.DetailTrack

/** Экран плейлиста (docs/UX.md §3.3): играть, редактировать, скачать. */
@Composable
fun PlaylistScreen(
    onBack: () -> Unit,
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var deleteOpen by remember { mutableStateOf(false) }
    var addOpen by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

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
        tracks = state.tracks.map {
            DetailTrack(
                id = it.id,
                title = it.title,
                subtitle = it.artist,
                coverArtId = it.coverArt,
            )
        },
        coverArtUrl = { id, size -> viewModel.coverArtUrl(id, size) },
        onPlay = { viewModel.play(it) },
        onShuffle = viewModel::shuffle,
        onBack = onBack,
        loading = state.loading || state.busy,
        error = state.error,
        topBarActions = {
            IconButton(onClick = { editing = !editing }) {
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
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.playlist_rename)) },
                    onClick = {
                        menuOpen = false
                        renameText = state.name
                        renameOpen = true
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.playlist_add_tracks)) },
                    onClick = {
                        menuOpen = false
                        selected.clear()
                        addOpen = true
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.playlist_download)) },
                    onClick = {
                        menuOpen = false
                        viewModel.download()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.playlist_delete)) },
                    onClick = {
                        menuOpen = false
                        deleteOpen = true
                    },
                )
            }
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
    )
}
