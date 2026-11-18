package ru.lazarus.subi.feature.playlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.feature.album.CatalogDetailScreen
import ru.lazarus.subi.feature.album.DetailTrack

/** Экран плейлиста (docs/UX.md §3.3). */
@Composable
fun PlaylistScreen(
    onBack: () -> Unit,
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
        loading = state.loading,
        error = state.error,
    )
}
