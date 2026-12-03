package ru.lazarus.subi.feature.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.core.ui.TrackActionsSheet
import ru.lazarus.subi.core.ui.TrackArt
import ru.lazarus.subi.feature.album.AlbumActionTarget
import ru.lazarus.subi.feature.album.AlbumActionsSheet
import ru.lazarus.subi.subsonic.Album
import ru.lazarus.subi.subsonic.Artist
import ru.lazarus.subi.subsonic.Song

/** Задержка дебауна поиска (мс). */
private const val SEARCH_DEBOUNCE_MILLIS = 500L

/** Размер обложки (`getCoverArt?size=`) для результатов поиска. */
private const val COVER_ART_SIZE = 300

@Composable
fun SearchScreen(
    viewModel: SearchViewModel = hiltViewModel(),
    onAlbumClick: (Album) -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
    // По умолчанию тап по треку запускает очередь из результатов поиска
    onSongClick: (Song) -> Unit = { viewModel.playSong(it) },
    onAddToPlaylist: (String, String) -> Unit = { _, _ -> },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var albumActions by remember { mutableStateOf<AlbumActionTarget?>(null) }
    var actionsSong by remember { mutableStateOf<Song?>(null) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }

    // Автофокус при открытии убран: клавиатура появлялась сразу и закрывала
    // выдачу (docs/UX.md §3.4). Поле фокусируется по тапу.

    // Debounced search: ждём 500 мс после последнего ввода,
    // затем выполняем поиск (LaunchedEffect перезапускается при каждом изменении query,
    // поэтому предыдущий отложенный запуск отменяется)
    LaunchedEffect(state.query) {
        if (state.query.isBlank()) return@LaunchedEffect

        delay(SEARCH_DEBOUNCE_MILLIS)
        viewModel.search()
    }

    Scaffold(
        topBar = {
            SearchTopBar(
                query = state.query,
                onQueryChange = viewModel::onQueryChange,
                onClear = {
                    viewModel.onQueryChange("")
                    viewModel.clearResult()
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },
                onSearch = {
                    if (state.query.isNotBlank()) {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        viewModel.search()
                    }
                },
                focusRequester = searchFocusRequester,
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                FilterChip(
                    selected = state.source == SearchSource.SERVER,
                    onClick = { viewModel.onSourceChange(SearchSource.SERVER) },
                    label = { Text(stringResource(R.string.search_source_server)) },
                )
                Spacer(Modifier.size(8.dp))
                FilterChip(
                    selected = state.source == SearchSource.LOCAL,
                    onClick = { viewModel.onSourceChange(SearchSource.LOCAL) },
                    label = { Text(stringResource(R.string.search_source_local)) },
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                val currentError = state.error
                val currentResult = state.result

                when {
                    state.loading -> {
                        CircularProgressIndicator()
                    }

                    currentError != null -> {
                        SearchErrorView(
                            error = currentError,
                            onRetry = { viewModel.search() },
                        )
                    }

                    currentResult is SearchResult.Empty -> {
                        // Поиск завершился, но ничего не найдено
                        SearchNoResultsView()
                    }

                    currentResult != null -> {
                        val result = currentResult
                        SearchResultsView(
                            result = result,
                            onAlbumClick = onAlbumClick,
                            onArtistClick = onArtistClick,
                            onSongClick = onSongClick,
                            getCoverArt = viewModel::coverArtModel,
                            onAlbumLongClick = { album ->
                                albumActions = AlbumActionTarget(
                                    id = album.id,
                                    title = album.name,
                                    starred = album.starred != null,
                                )
                            },
                            onTrackMore = { actionsSong = it },
                        )
                    }

                    state.query.isBlank() -> {
                        if (state.history.isNotEmpty()) {
                            SearchHistoryView(
                                history = state.history,
                                onSelect = viewModel::applyHistory,
                                onRemove = viewModel::removeHistory,
                                onClear = viewModel::clearHistory,
                            )
                        } else {
                            SearchEmptyView()
                        }
                    }

                    else -> {
                        // Запрос введён, но debounce ещё не сработал
                        SearchEmptyView()
                    }
                }

                albumActions?.let { target ->
                    AlbumActionsSheet(target = target, onDismiss = { albumActions = null })
                }
                SearchTrackActions(
                    song = actionsSong,
                    onAddToPlaylist = { song -> onAddToPlaylist(song.id, song.title) },
                    onPlayNext = viewModel::playNext,
                    onDismiss = { actionsSong = null },
                )
            }
        }
    }
}

/** Контекстное меню найденного трека. */
@Composable
private fun SearchTrackActions(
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
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        SearchTextField(
            query = query,
            onQueryChange = onQueryChange,
            onClear = onClear,
            onSearch = onSearch,
            focusRequester = focusRequester,
        )
    }
}

@Composable
private fun SearchTextField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .wrapContentWidth(Alignment.CenterHorizontally)
            .focusRequester(focusRequester),
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = stringResource(R.string.search_placeholder),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(24.dp),
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        Icons.Default.Clear,
                        contentDescription = stringResource(R.string.clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Search,
        ),
        keyboardActions = KeyboardActions(
            onSearch = { onSearch() },
        ),
        colors = androidx.compose.material3.TextFieldDefaults.colors(
            cursorColor = MaterialTheme.colorScheme.primary,
            focusedIndicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            unfocusedIndicatorColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
            disabledIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    )
}

@Composable
private fun SearchResultsView(
    result: SearchResult,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onSongClick: (Song) -> Unit,
    getCoverArt: (String?, Int) -> Any?,
    onAlbumLongClick: (Album) -> Unit,
    onTrackMore: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().widthIn(max = 840.dp).wrapContentWidth(Alignment.CenterHorizontally),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
    ) {
        if (result is SearchResult.Success) {
            if (result.artists.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.search_artists),
                        count = result.artists.size,
                    )
                }
                items(result.artists, key = { it.id }) { artist ->
                    SearchResultItem(
                        icon = Icons.Default.Search,
                        title = artist.name,
                        subtitle = stringResource(R.string.search_artist),
                        onClick = { onArtistClick(artist) },
                        artworkModel = getCoverArt(artist.coverArt, COVER_ART_SIZE),
                    )
                }
            }

            if (result.albums.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.search_albums),
                        count = result.albums.size,
                    )
                }
                items(result.albums, key = { it.id }) { album ->
                    SearchResultItem(
                        icon = Icons.Default.Search,
                        title = album.name,
                        subtitle = album.artist ?: "",
                        onClick = { onAlbumClick(album) },
                        onLongClick = { onAlbumLongClick(album) },
                        artworkModel = getCoverArt(album.coverArt, COVER_ART_SIZE),
                    )
                }
            }

            if (result.songs.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.search_songs),
                        count = result.songs.size,
                    )
                }
                items(result.songs, key = { it.id }) { song ->
                    SearchResultItem(
                        icon = Icons.Default.Search,
                        title = song.title,
                        subtitle = buildString {
                            if (song.artist != null) append(song.artist)
                            if (song.album != null) {
                                if (isNotEmpty()) append(" · ")
                                append(song.album)
                            }
                        },
                        onClick = { onSongClick(song) },
                        artworkModel = getCoverArt(song.coverArt, COVER_ART_SIZE),
                        isTrack = true,
                        onMore = { onTrackMore(song) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchNoResultsView(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.search_no_results),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
) {
    Text(
        text = "$title ($count)",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(top = 8.dp, bottom = 4.dp, start = 16.dp, end = 16.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchResultItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    artworkModel: Any? = null,
    isTrack: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (artworkModel != null) {
            if (isTrack) {
                TrackArt(
                    model = artworkModel,
                    contentDescription = title,
                    modifier = Modifier.size(48.dp),
                )
            } else {
                AlbumArt(
                    model = artworkModel,
                    contentDescription = title,
                    modifier = Modifier.size(48.dp),
                )
            }
        } else {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            modifier = Modifier
                .padding(start = 12.dp)
                .weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (onMore != null) {
            IconButton(onClick = onMore) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.track_actions))
            }
        }
    }
}

@Composable
private fun SearchErrorView(
    error: SearchError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            Icons.Default.Clear,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.error,
        )
        Text(
            text = when (error) {
                is SearchError.Network -> stringResource(R.string.error_network)
                is SearchError.Server -> "${stringResource(R.string.error_generic)} (${error.code})"
                is SearchError.Unknown -> stringResource(R.string.error_generic)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.material3.Button(onClick = onRetry) {
            Text(stringResource(R.string.retry))
        }
    }
}

/** История запросов: тап повторяет поиск, крестик удаляет запись. */
@Composable
private fun SearchHistoryView(
    history: List<String>,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.search_history_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            androidx.compose.material3.TextButton(
                onClick = onClear,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.search_history_clear_all))
            }
        }
        LazyColumn {
            items(history, key = { it }) { query ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(query) }
                        .heightIn(min = 48.dp)
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = query,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                    )
                    IconButton(onClick = { onRemove(query) }) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = stringResource(R.string.remove_from_history),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyView(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        )
        Text(
            text = stringResource(R.string.search_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}
