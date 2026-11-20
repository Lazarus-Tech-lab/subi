package ru.lazarus.subi.feature.album

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Экран альбома (docs/UX.md §3.1). */
@Composable
fun AlbumScreen(
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit = {},
    viewModel: AlbumViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
    )
}
