package ru.lazarus.subi.feature.album

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.CrossfadeSliderSheet
import ru.lazarus.subi.core.ui.TrackActionsSheet

/** Экран альбома (docs/UX.md §3.1). */
@Composable
fun AlbumScreen(
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit = {},
    onAddToPlaylist: (String, String) -> Unit = { _, _ -> },
    viewModel: AlbumViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var actionsIndex by remember { mutableIntStateOf(-1) }
    var menuOpen by remember { mutableStateOf(false) }
    var showCrossfade by remember { mutableStateOf(false) }
    val actionTrack = state.songs.getOrNull(actionsIndex)
    CatalogDetailScreen(
        title = state.name,
        subtitle = state.artist,
        coverArtId = state.coverArt,
        tracks = state.songs.map {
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
        loading = state.loading,
        error = state.error,
        showTitleInTopBar = false,
        onArtistClick = state.artistId?.let { id -> { onArtistClick(id) } },
        starred = state.starred,
        onToggleStar = viewModel::toggleStar,
        onTrackMore = { actionsIndex = it },
        topBarActions = {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.playlist_more))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.crossfade_title)) },
                    onClick = {
                        menuOpen = false
                        showCrossfade = true
                    },
                )
            }
        },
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

    actionTrack?.let { track ->
        TrackActionsSheet(
            title = track.title,
            onAddToPlaylist = { onAddToPlaylist(track.id, track.title) },
            onPlayNext = { viewModel.playNext(actionsIndex) },
            onDismiss = { actionsIndex = -1 },
        )
    }
}
