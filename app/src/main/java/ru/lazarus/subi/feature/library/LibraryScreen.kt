package ru.lazarus.subi.feature.library

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ru.lazarus.subi.feature.favorites.FavoritesScreen
import ru.lazarus.subi.feature.favorites.FavoritesViewModel

/** Таб «Библиотека» (docs/UX.md §5): экран «Избранное». */
@Composable
fun LibraryScreen(
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    onAddToPlaylist: (String, String) -> Unit = { _, _ -> },
    onAlbumsAllClick: () -> Unit = {},
    onPlaylistsAllClick: () -> Unit = {},
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    FavoritesScreen(
        onArtistClick = onArtistClick,
        onAlbumClick = onAlbumClick,
        onPlaylistClick = onPlaylistClick,
        onAddToPlaylist = onAddToPlaylist,
        onAlbumsAllClick = onAlbumsAllClick,
        onPlaylistsAllClick = onPlaylistsAllClick,
        viewModel = viewModel,
    )
}
