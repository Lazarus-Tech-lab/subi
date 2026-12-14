package ru.lazarus.subi.feature.artist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.core.ui.TrackActionsSheet
import ru.lazarus.subi.core.ui.TrackArt
import ru.lazarus.subi.subsonic.Child

/** Экран исполнителя: шапка, альбомы и топ-треки (docs/UX.md §3.2). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistScreen(
    artistId: String,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit = {},
    /** Исполнитель открыт через «Случайный исполнитель» — показываем «Далее». */
    randomMode: Boolean = false,
    /** Переход к следующему случайному исполнителю (только в [randomMode]). */
    onNextArtist: ((String) -> Unit)? = null,
    /** Тап «Добавить в плейлист» из меню трека. */
    onAddToPlaylist: (String, String) -> Unit = { _, _ -> },
    viewModel: ArtistViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var actionsIndex by remember { mutableIntStateOf(-1) }

    Scaffold(
        topBar = {
            TopAppBar(
                // Название уже есть в шапке контента — в топбаре не дублируем
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    // Кнопка «Далее» — только если открыт через случайного исполнителя
                    if (randomMode) {
                        TextButton(onClick = { onNextArtist?.let { next -> viewModel.nextRandomArtist(next) } }) {
                            Icon(
                                Icons.Filled.SkipNext,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.size(4.dp))
                            Text(stringResource(R.string.home_random_artist_next))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                state.error != null -> Text(
                    text = state.error ?: stringResource(R.string.common_error),
                    modifier = Modifier.align(Alignment.Center),
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).wrapContentWidth(Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Шапка
                    item(key = "artist_header") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val art = viewModel.coverArtUrl(state.coverArt)
                            if (art != null) {
                                AlbumArt(
                                    model = art,
                                    contentDescription = state.name,
                                    // Квадрат со скруглением, а не круг (docs/UX.md §3.2)
                                    cornerRadius = 16.dp,
                                    modifier = Modifier.size(160.dp),
                                )
                            } else {
                                Icon(
                                    Icons.Filled.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(96.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth()) {
                                Text(
                                    text = state.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center,
                                    // Симметричный отступ: заголовок остаётся по центру
                                    // и не уходит под сердечко (docs/UX.md §3.2)
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .fillMaxWidth()
                                        .padding(horizontal = 56.dp),
                                )
                                IconButton(
                                    onClick = viewModel::toggleStar,
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                ) {
                                    Icon(
                                        if (state.starred) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription =
                                        if (state.starred) {
                                            stringResource(R.string.favorites_remove)
                                        } else {
                                            stringResource(R.string.player_add_favorite)
                                        },
                                        tint = if (state.starred) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.playTopSongs() }) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(stringResource(R.string.favorites_play))
                                }
                                FilledTonalButton(onClick = viewModel::shuffleTopSongs) {
                                    Icon(
                                        Icons.Filled.Shuffle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(stringResource(R.string.favorites_shuffle))
                                }
                            }
                        }
                    }

                    // Биография из getArtistInfo2 — только если она есть
                    if (!state.biography.isNullOrBlank()) {
                        item(key = "artist_bio") {
                            ArtistBiography(text = state.biography!!)
                        }
                    }

                    if (state.topSongs.isNotEmpty()) {
                        item(key = "top_title") {
                            Text(
                                text = stringResource(R.string.artist_top_songs),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        itemsIndexed(state.topSongs, key = { _, s -> "top_${s.id}" }) { index, song ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.playTopSongs(index) }
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TrackArt(
                                    model = viewModel.coverArtUrl(song.coverArt),
                                    contentDescription = song.title,
                                    modifier = Modifier.size(48.dp),
                                    trackId = song.id,
                                )
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(
                                        song.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        song.artist ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { actionsIndex = index }) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = stringResource(R.string.track_actions),
                                    )
                                }
                            }
                        }
                    }

                    if (state.albums.isNotEmpty()) {
                        item(key = "albums_title") {
                            Text(
                                text = stringResource(R.string.favorites_albums),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        itemsIndexed(state.albums, key = { _, a -> "album_${a.id}" }) { _, album ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    // Тап открывает альбом, а не запускает его (docs/UX.md §3.2)
                                    .clickable { onAlbumClick(album.id) }
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AlbumArt(
                                    model = viewModel.coverArtUrl(album.coverArt),
                                    contentDescription = album.name,
                                    modifier = Modifier.size(56.dp),
                                )
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(
                                        album.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        stringResource(R.string.home_songs_count, album.songCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "artist_end_spacer") { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }

    ArtistTrackActions(
        track = state.topSongs.getOrNull(actionsIndex),
        onAddToPlaylist = { track -> onAddToPlaylist(track.id, track.title) },
        onPlayNext = { viewModel.playNext(actionsIndex) },
        onDismiss = { actionsIndex = -1 },
    )
}

/** Контекстное меню трека исполнителя. */
@Composable
private fun ArtistTrackActions(
    track: Child?,
    onAddToPlaylist: (Child) -> Unit,
    onPlayNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (track == null) return
    TrackActionsSheet(
        title = track.title,
        onAddToPlaylist = { onAddToPlaylist(track) },
        onPlayNext = onPlayNext,
        onDismiss = onDismiss,
    )
}

/** Свёрнутая биография с раскрытием по кнопке (docs/UX.md §3.2). */
@Composable
private fun ArtistBiography(text: String) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = stringResource(R.string.artist_biography),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (text.length > 180) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) stringResource(R.string.common_collapse) else stringResource(R.string.artist_expand))
            }
        }
    }
}
