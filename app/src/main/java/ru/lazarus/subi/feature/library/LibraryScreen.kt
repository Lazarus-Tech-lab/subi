package ru.lazarus.subi.feature.library

import androidx.compose.runtime.Composable
import ru.lazarus.subi.feature.favorites.FavoritesScreen

/**
 * Таб «Библиотека» (docs/UX.md §5): в MVP открывает экран
 * «Избранное» — понравившиеся треки/альбомы/артисты.
 */
@Composable
fun LibraryScreen(onArtistClick: (String) -> Unit = {}) {
    FavoritesScreen(onArtistClick = onArtistClick)
}
