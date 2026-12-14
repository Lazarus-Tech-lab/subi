package ru.lazarus.subi.feature.favorites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt

/** Размер обложки (`getCoverArt?size=`) в полном списке избранного. */
private const val COVER_ART_SIZE = 300

/** Вид полного списка избранного: альбомы или плейлисты. */
enum class FavoritesAllKind { ALBUMS, PLAYLISTS }

/**
 * Полный список альбомов/плейлистов избранного с поиском по названию —
 * открывается кнопкой «Все» в секциях экрана «Избранное» (как у жанров:
 * поиск + вертикальный список).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesAllScreen(
    kind: FavoritesAllKind,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val title = stringResource(
        if (kind == FavoritesAllKind.ALBUMS) R.string.favorites_albums else R.string.favorites_playlists,
    )
    val q = query.trim()

    // Фильтр по подстроке без учёта регистра: у альбомов ищем ещё и по исполнителю
    val albums = state.albums.filter { album ->
        q.isBlank() ||
            album.name.contains(q, ignoreCase = true) ||
            album.artist?.contains(q, ignoreCase = true) == true
    }
    val playlists = state.playlists.filter { it.name.contains(q, ignoreCase = true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .widthIn(max = 840.dp)
                .wrapContentWidth(Alignment.CenterHorizontally),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.search_field_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            val empty = if (kind == FavoritesAllKind.ALBUMS) albums.isEmpty() else playlists.isEmpty()
            when {
                state.loading && empty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                empty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(
                            if (q.isBlank()) R.string.favorites_empty else R.string.search_no_results,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (kind == FavoritesAllKind.ALBUMS) {
                        items(albums, key = { it.id }) { album ->
                            AllListRow(
                                title = album.name,
                                subtitle = album.artist,
                                artworkUrl = viewModel.coverArtUrl(album.coverArt, COVER_ART_SIZE),
                                onClick = { onAlbumClick(album.id) },
                            )
                        }
                    } else {
                        items(playlists, key = { it.id }) { playlist ->
                            AllListRow(
                                title = playlist.name,
                                subtitle = stringResource(R.string.home_songs_count, playlist.songCount),
                                artworkUrl = viewModel.playlistCoverUrl(playlist.id, playlist.coverArt, COVER_ART_SIZE),
                                onClick = { onPlaylistClick(playlist.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Строка полного списка: обложка 48 → название + подзаголовок (как у жанров). */
@Composable
private fun AllListRow(
    title: String,
    subtitle: String?,
    artworkUrl: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            model = artworkUrl,
            contentDescription = title,
            modifier = Modifier.size(48.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
