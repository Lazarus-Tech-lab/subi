package ru.lazarus.subi.feature.library

import androidx.compose.runtime.Composable
import ru.lazarus.subi.feature.favorites.FavoritesScreen

/** Таб «Библиотека» (docs/UX.md §5): экран «Избранное». */
@Composable
fun LibraryScreen(
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    onAddToPlaylist: (String, String) -> Unit = { _, _ -> },
) {
    FavoritesScreen(
        onArtistClick = onArtistClick,
        onAlbumClick = onAlbumClick,
        onPlaylistClick = onPlaylistClick,
        onAddToPlaylist = onAddToPlaylist,
    )
}
