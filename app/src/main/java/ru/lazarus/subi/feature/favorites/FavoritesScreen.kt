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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.core.ui.SectionHeader
import ru.lazarus.subi.core.ui.TrackActionsSheet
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

/** Строки 48 dp: 160 px достаточно и заметно легче для новых страниц списка. */
private const val ROW_COVER_SIZE = 160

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
    onAddToPlaylist: (String, String) -> Unit = { _, _ -> },
    onAlbumsAllClick: () -> Unit = {},
    onPlaylistsAllClick: () -> Unit = {},
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var albumActions by remember { mutableStateOf<AlbumActionTarget?>(null) }
    var playlistActions by remember { mutableStateOf<PlaylistActionTarget?>(null) }
    var actionsSong by remember { mutableStateOf<Song?>(null) }
    var createPlaylistOpen by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Возврат с экрана альбома/плейлиста после лайка/анлайка должен сразу
    // показывать актуальный список, а не ждать ручного pull-to-refresh.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.favorites_title)) },
                actions = {
                    IconButton(onClick = {
                        newPlaylistName = ""
                        createPlaylistOpen = true
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.playlist_create),
                        )
                    }
                    IconButton(onClick = viewModel::toggleOnlyDownloaded) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = stringResource(R.string.favorites_offline_only),
                            tint = if (state.onlyDownloaded) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(onClick = { viewModel.refresh(force = true) }) {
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
                state.loading && !state.hasCachedContent -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )

                state.error != null && !state.hasCachedContent -> ErrorState(
                    message = state.error ?: "",
                    onRetry = { viewModel.refresh(force = true) },
                )

                state.isEmpty ||
                    (state.onlyDownloaded && !state.hasCachedContent) -> EmptyState()

                else -> FavoritesContent(
                    state = state,
                    viewModel = viewModel,
                    onArtistClick = onArtistClick,
                    onAlbumClick = onAlbumClick,
                    onPlaylistClick = onPlaylistClick,
                    onAlbumsAllClick = onAlbumsAllClick,
                    onPlaylistsAllClick = onPlaylistsAllClick,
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
                    onTrackMore = { actionsSong = it },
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
            FavoritesTrackActions(
                song = actionsSong,
                onAddToPlaylist = { song -> onAddToPlaylist(song.id, song.title) },
                onPlayNext = viewModel::playNext,
                onDismiss = { actionsSong = null },
            )

            if (createPlaylistOpen) {
                AlertDialog(
                    onDismissRequest = { createPlaylistOpen = false },
                    title = { Text(stringResource(R.string.playlist_create)) },
                    text = {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            label = { Text(stringResource(R.string.playlist_name)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val name = newPlaylistName
                            createPlaylistOpen = false
                            scope.launch {
                                viewModel.createPlaylist(name)?.let(onPlaylistClick)
                            }
                        }) { Text(stringResource(R.string.playlist_save)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { createPlaylistOpen = false }) {
                            Text(stringResource(R.string.playlist_cancel))
                        }
                    },
                )
            }
        }
    }
}

/** Контекстное меню трека избранного (показываем, когда трек выбран). */
@Composable
private fun FavoritesTrackActions(
    song: Song?,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onDismiss: () -> Unit,
) {
    if (song == null) return
    TrackActionsSheet(
        title = song.title,
        onAddToPlaylist = { onAddToPlaylist(song) },
        onPlayNext = { onPlayNext(song) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun FavoritesContent(
    state: FavoritesUiState,
    viewModel: FavoritesViewModel,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onAlbumsAllClick: () -> Unit,
    onPlaylistsAllClick: () -> Unit,
    onAlbumLongClick: (Album) -> Unit,
    onPlaylistLongClick: (ru.lazarus.subi.subsonic.Playlist) -> Unit,
    onTrackMore: (Song) -> Unit,
) {
    val songs = state.visibleSongs
    // Скачанное показываем сразу, не дожидаясь ответа/ошибки сервера
    val showCached = state.showCached
    // Баннер «Нет сети» — только когда сервер наверняка недоступен
    val offline = state.offline
    val listState = rememberLazyListState()

    // Догружаем страницу, когда до конца треков осталось меньше пяти строк.
    // Раньше триггером служил отдельный item со спиннером: при быстром свайпе
    // он мог не появиться в композиции, и индикатор «висел» без загрузки.
    LaunchedEffect(state.hasMoreSongs, songs.size) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            val lastSong = visible.lastOrNull { (it.key as? String)?.startsWith("song_") == true }
            lastSong != null && lastSong.index >= songs.lastIndex - 4
        }
            .distinctUntilChanged()
            .collectLatest { nearBottom ->
                if (nearBottom && state.hasMoreSongs) viewModel.loadMore()
            }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).wrapContentWidth(Alignment.CenterHorizontally),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (offline) {
            item {
                Text(
                    text = stringResource(R.string.favorites_offline_banner),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ─── Верхние подкатегории: альбомы и плейлисты ──────────────────
        if (state.albums.isNotEmpty() && !showCached) {
            item {
                SectionHeader(
                    title = stringResource(R.string.favorites_albums),
                    onAllClick = onAlbumsAllClick,
                )
            }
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
        if (state.playlists.isNotEmpty() && !showCached) {
            item {
                SectionHeader(
                    title = stringResource(R.string.favorites_playlists),
                    onAllClick = onPlaylistsAllClick,
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.playlists, key = { _, p -> "top_playlist_${p.id}" }) { _, p ->
                        CoverTile(
                            title = p.name,
                            subtitle = stringResource(R.string.home_songs_count, p.songCount),
                            artworkUrl = viewModel.playlistCoverUrl(p.id, p.coverArt, COVER_ART_SIZE),
                            onClick = { onPlaylistClick(p.id) },
                            onLongClick = { onPlaylistLongClick(p) },
                        )
                    }
                }
            }
        }

        // ─── Скачанные альбомы и плейлисты ─────────────────────────────
        if (showCached && state.downloadedAlbums.isNotEmpty()) {
            item {
                SectionTitle(stringResource(R.string.favorites_downloaded_albums))
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(
                        state.downloadedAlbums,
                        key = { _, a -> "dl_album_${a.id}" },
                    ) { _, album ->
                        CoverTile(
                            title = album.name,
                            subtitle = stringResource(R.string.home_songs_count, album.trackCount),
                            artworkUrl = viewModel.cachedArtworkUrl(album.coverArt, ROW_COVER_SIZE),
                            onClick = { onAlbumClick(album.id) },
                        )
                    }
                }
            }
        }
        if (showCached && state.downloadedPlaylists.isNotEmpty()) {
            item {
                SectionTitle(stringResource(R.string.favorites_downloaded_playlists))
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(
                        state.downloadedPlaylists,
                        key = { _, p -> "dl_playlist_${p.id}" },
                    ) { _, playlist ->
                        CoverTile(
                            title = playlist.name,
                            subtitle = stringResource(R.string.home_songs_count, playlist.trackCount),
                            artworkUrl = viewModel.cachedPlaylistCoverUrl(playlist.id, playlist.coverArt),
                            onClick = { onPlaylistClick(playlist.id) },
                        )
                    }
                }
            }
        }

        // ─── Понравившиеся треки ───────────────────────────────────────
        if (songs.isNotEmpty()) {
            item {
                SectionTitle(
                    if (showCached) {
                        stringResource(R.string.favorites_downloaded_songs)
                    } else {
                        stringResource(R.string.favorites_songs)
                    },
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
                    artworkUrl = viewModel.cachedArtworkUrl(song.coverArt, ROW_COVER_SIZE),
                    onClick = { viewModel.playSong(song) },
                    onUnstar = { viewModel.unstarSong(song) },
                    onMore = { onTrackMore(song) },
                )
            }
        }

        // ─── Понравившиеся артисты ─────────────────────────────────────
        if (state.artists.isNotEmpty() && !showCached) {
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
    onMore: () -> Unit,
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
            trackId = song.id,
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
        IconButton(onClick = onMore) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.track_actions),
            )
        }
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
