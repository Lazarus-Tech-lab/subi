package ru.lazarus.subi.feature.favorites

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.core.ui.TrackArt
import ru.lazarus.subi.feature.album.AlbumActionTarget
import ru.lazarus.subi.feature.album.AlbumActionsSheet
import ru.lazarus.subi.feature.playlist.PlaylistActionTarget
import ru.lazarus.subi.feature.playlist.PlaylistActionsSheet
import ru.lazarus.subi.service.FavoriteCacheService
import ru.lazarus.subi.subsonic.Album
import ru.lazarus.subi.subsonic.Artist
import ru.lazarus.subi.subsonic.Playlist
import ru.lazarus.subi.subsonic.Song

/** Размер обложки (`getCoverArt?size=`) на экране избранного. */
private const val COVER_ART_SIZE = 300

/**
 * Экран «Избранное» — то, что открывает таб «Библиотека»
 * (docs/UX.md §5, docs/PLAN.md Фаза 4).
 *
 * Секции: понравившиеся треки (тап — воспроизведение с этого трека),
 * альбомы и артисты. У каждого элемента — «звезда» для снятия с
 * избранного.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var albumActions by remember { mutableStateOf<AlbumActionTarget?>(null) }
    var playlistActions by remember { mutableStateOf<PlaylistActionTarget?>(null) }
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.favorites_title)) },
                actions = {
                    IconButton(onClick = viewModel::toggleOnlyDownloaded) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Только скачанное",
                            tint = if (state.onlyDownloaded) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(onClick = viewModel::refresh) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.home_refresh),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )

                state.error != null -> ErrorState(
                    message = state.error ?: "",
                    onRetry = viewModel::refresh,
                )

                state.isEmpty ||
                    (state.onlyDownloaded && state.songs.none { it.id in state.downloadedIds }) -> EmptyState()

                else -> FavoritesContent(
                    state = state,
                    viewModel = viewModel,
                    onArtistClick = onArtistClick,
                    onAlbumClick = onAlbumClick,
                    onPlaylistClick = onPlaylistClick,
                    onAlbumLongClick = { album ->
                        albumActions = AlbumActionTarget(
                            id = album.id,
                            title = album.name,
                            starred = true,
                        )
                    },
                    onPlaylistLongClick = { playlist ->
                        playlistActions = PlaylistActionTarget(playlist.id, playlist.name)
                    },
                )
            }

            albumActions?.let { target ->
                AlbumActionsSheet(target = target, onDismiss = { albumActions = null })
            }
            playlistActions?.let { target ->
                PlaylistActionsSheet(
                    target = target,
                    onDownload = { FavoriteCacheService.startPlaylist(context, target.id) },
                    onDismiss = { playlistActions = null },
                )
            }
        }
    }
}

@Composable

private fun FavoritesContent(
    state: FavoritesUiState,
    viewModel: FavoritesViewModel,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
    onPlaylistLongClick: (ru.lazarus.subi.subsonic.Playlist) -> Unit,
) {
    val songs = if (state.onlyDownloaded) {
        state.songs.filter { it.id in state.downloadedIds }
    } else {
        state.songs
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // ─── Верхние подкатегории: альбомы и плейлисты ──────────────────
        if (state.albums.isNotEmpty() && !state.onlyDownloaded) {
            item { SectionTitle(stringResource(R.string.favorites_albums)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.albums, key = { _, a -> "top_album_${a.id}" }) { _, album ->
                        CoverTile(
                            title = album.name,
                            subtitle = album.artist,
                            artworkUrl = viewModel.coverArtUrl(album.coverArt, COVER_ART_SIZE),
                            onClick = { onAlbumClick(album.id) },
                            onLongClick = { onAlbumLongClick(album) },
                        )
                    }
                }
            }
        }
        if (state.playlists.isNotEmpty() && !state.onlyDownloaded) {
            item { SectionTitle(stringResource(R.string.favorites_playlists)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.playlists, key = { _, p -> "top_playlist_${p.id}" }) { _, p ->
                        CoverTile(
                            title = p.name,
                            subtitle = "${p.songCount} треков",
                            artworkUrl = viewModel.coverArtUrl(p.coverArt, COVER_ART_SIZE),
                            onClick = { onPlaylistClick(p.id) },
                            onLongClick = { onPlaylistLongClick(p) },
                        )
                    }
                }
            }
        }

        // ─── Скачанные альбомы и плейлисты ─────────────────────────────
        if (state.downloadedAlbums.isNotEmpty()) {
            item {
                SectionTitle(if (state.onlyDownloaded) "Альбомы" else "Скачанные альбомы")
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(
                        state.downloadedAlbums,
                        key = { _, a -> "dl_album_${a.id}" },
                    ) { _, album ->
                        CoverTile(
                            title = album.name,
                            subtitle = "${album.trackCount} треков",
                            artworkUrl = viewModel.coverArtUrl(album.coverArt, COVER_ART_SIZE),
                            onClick = { onAlbumClick(album.id) },
                        )
                    }
                }
            }
        }
        if (state.downloadedPlaylists.isNotEmpty()) {
            item {
                SectionTitle(if (state.onlyDownloaded) "Плейлисты" else "Скачанные плейлисты")
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(
                        state.downloadedPlaylists,
                        key = { _, p -> "dl_playlist_${p.id}" },
                    ) { _, playlist ->
                        CoverTile(
                            title = playlist.name,
                            subtitle = "${playlist.trackCount} треков",
                            artworkUrl = viewModel.coverArtUrl(playlist.coverArt, COVER_ART_SIZE),
                            onClick = { onPlaylistClick(playlist.id) },
                        )
                    }
                }
            }
        }

        // В режиме «только скачанное» альбомы должны быть видны так же,
        // как в онлайне — даже если реестр загрузок ещё пуст
        if (state.onlyDownloaded && state.downloadedAlbums.isEmpty() && state.albums.isNotEmpty()) {
            item { SectionTitle("Альбомы") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.albums, key = { _, a -> "offline_album_${a.id}" }) { _, album ->
                        CoverTile(
                            title = album.name,
                            subtitle = album.artist,
                            artworkUrl = viewModel.coverArtUrl(album.coverArt, COVER_ART_SIZE),
                            onClick = { onAlbumClick(album.id) },
                        )
                    }
                }
            }
        }

        // ─── Понравившиеся треки ───────────────────────────────────────
        if (songs.isNotEmpty()) {
            item {
                SectionTitle(
                    if (state.onlyDownloaded) "Скачанные треки"
                    else stringResource(R.string.favorites_songs),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.playSongs(0) }) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.favorites_play))
                    }
                    FilledTonalButton(onClick = viewModel::shuffleSongs) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.favorites_shuffle))
                    }
                }
            }
            itemsIndexed(songs, key = { _, song -> "song_${song.id}" }) { _, song ->
                SongRow(
                    song = song,
                    artworkUrl = viewModel.coverArtUrl(song.coverArt, COVER_ART_SIZE),
                    onClick = { viewModel.playSong(song) },
                    onUnstar = { viewModel.unstarSong(song) },
                )
            }
        }

        // ─── Понравившиеся артисты ─────────────────────────────────────
        if (state.artists.isNotEmpty() && !state.onlyDownloaded) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionTitle(stringResource(R.string.favorites_artists))
            }
            itemsIndexed(state.artists, key = { _, artist -> "artist_${artist.id}" }) { _, artist ->
                ArtistRow(
                    artist = artist,
                    artworkUrl = viewModel.coverArtUrl(artist.coverArt, COVER_ART_SIZE)
                        ?: artist.artistImageUrl,
                    onClick = { onArtistClick(artist.id) },
                    onUnstar = { viewModel.unstarArtist(artist) },
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** Плитка альбома/плейлиста в верхней подкатегории. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverTile(
    title: String,
    subtitle: String?,
    artworkUrl: String?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .width(140.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        AlbumArt(
            model = artworkUrl,
            contentDescription = title,
            modifier = Modifier.size(140.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun SongRow(
    song: Song,
    artworkUrl: String?,
    onClick: () -> Unit,
    onUnstar: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArt(
            model = artworkUrl,
            contentDescription = song.title,
            modifier = Modifier.size(48.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        UnstarButton(onUnstar)
    }
}

@Composable
private fun AlbumRow(
    album: Album,
    artworkUrl: String?,
    onUnstar: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            model = artworkUrl,
            contentDescription = album.name,
            modifier = Modifier.size(48.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = album.artist ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        UnstarButton(onUnstar)
    }
}

@Composable
private fun ArtistRow(
    artist: Artist,
    artworkUrl: String?,
    onClick: () -> Unit,
    onUnstar: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (artworkUrl != null) {
            AlbumArt(
                model = artworkUrl,
                contentDescription = artist.name,
                cornerRadius = 24.dp,
                modifier = Modifier.size(48.dp),
            )
        } else {
            // Фолбэк: круглая плашка с иконкой
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = artist.name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        )
        UnstarButton(onUnstar)
    }
}

@Composable
private fun UnstarButton(onUnstar: () -> Unit) {
    IconButton(onClick = onUnstar) {
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = stringResource(R.string.favorites_remove),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.FavoriteBorder,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        )
        Text(
            text = stringResource(R.string.favorites_empty),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            text = stringResource(R.string.favorites_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message.ifBlank { stringResource(R.string.error_generic) },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onRetry, modifier = Modifier.padding(top = 16.dp)) {
            Text(stringResource(R.string.retry))
        }
    }
}
