package ru.lazarus.subi.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AdaptiveMetrics
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.core.ui.AlbumCard
import ru.lazarus.subi.core.ui.AlbumCardSkeleton
import ru.lazarus.subi.core.ui.PlaylistListItem
import ru.lazarus.subi.core.ui.SectionHeader
import ru.lazarus.subi.core.ui.TrackListItem
import ru.lazarus.subi.core.ui.rememberAdaptiveMetrics
import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.domain.model.HomeSection
import ru.lazarus.subi.domain.model.HomeSectionContent
import ru.lazarus.subi.domain.model.HomeSectionType
import ru.lazarus.subi.domain.model.Playlist
import ru.lazarus.subi.domain.model.Track
import ru.lazarus.subi.feature.album.AlbumActionTarget
import ru.lazarus.subi.feature.album.AlbumActionsSheet
import ru.lazarus.subi.feature.genre.GenresCarousel
import ru.lazarus.subi.feature.genre.GenresViewModel

/**
 * Экран «Главная» (docs/UX.md §2.1): секции-карусели по образцу Wavio.
 * Данные приходят с Subsonic-сервера через [HomeViewModel].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    waveViewModel: MyWaveViewModel = hiltViewModel(),
    genreViewModel: GenresViewModel = hiltViewModel(),
    onAlbumClick: ((Album) -> Unit)? = null,
    onTrackClick: ((Track) -> Unit)? = null,
    onPlaylistClick: ((Playlist) -> Unit)? = null,
    onAllClick: ((HomeSectionType) -> Unit)? = null,
    onRandomArtistClick: (String) -> Unit = {},
    onSnippetsClick: () -> Unit = {},
    onGenresAll: () -> Unit = {},
    onGenreClick: (String) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val metrics = rememberAdaptiveMetrics()
    val sectionSettings by viewModel.sectionSettings.collectAsStateWithLifecycle()
    val username by viewModel.username.collectAsStateWithLifecycle()
    val homeOrder by viewModel.homeOrder.collectAsStateWithLifecycle()
    var albumActions by remember { mutableStateOf<AlbumActionTarget?>(null) }
    var sectionsSheetVisible by remember { mutableStateOf(false) }
    val playAlbum = onAlbumClick ?: { album: Album -> viewModel.playAlbum(album) }
    val playTrack = onTrackClick ?: { track: Track -> viewModel.playTrack(track) }
    val playPlaylist = onPlaylistClick ?: { playlist: Playlist -> viewModel.playPlaylist(playlist) }

    // Карточка «Случайный исполнитель» перекатывается каждые 5 секунд, пока
    // главная видна (LaunchedEffect живёт ровно столько, сколько композиция)
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            viewModel.rollRandomArtist()
        }
    }

    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = {
                viewModel.refresh()
                waveViewModel.refresh()
            },
            indicator = {
                Box(
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.refreshing) {
                        CircularProgressIndicator()
                    }
                }
            },
        ) {
            when {
                state.loading -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    items(6) {
                        SectionHeaderSkeleton()
                        AlbumCardRowSkeleton()
                    }
                }

                else -> {
                    val sectionsByKey = state.sections.associateBy { it.type.javaClass.simpleName }
                    val disabledHomeSections = sectionSettings
                        .filter { !it.enabled }
                        .map { it.typeName }
                        .toSet()
                    LazyColumn(
                        modifier =
                        Modifier.fillMaxSize()
                            .widthIn(max = metrics.contentMaxWidth)
                            .wrapContentWidth(Alignment.CenterHorizontally),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        // Ошибка каталога не скрывает офлайн-элементы: волна
                        // работает на скачанном избранном и без сервера
                        if (state.error != null) {
                            item(key = "error") {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(state.error ?: "Ошибка", color = MaterialTheme.colorScheme.error)
                                    IconButton(
                                        onClick = {
                                            viewModel.refresh()
                                            waveViewModel.refresh()
                                        },
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.retry))
                                    }
                                }
                            }
                        }

                        homeOrder.forEach { key ->
                            if (key in disabledHomeSections) return@forEach
                            when (key) {
                                "greeting" -> item(key = key) {
                                    HomeGreeting(username = username)
                                }

                                "genres" -> item(key = key) {
                                    GenresCarousel(
                                        viewModel = genreViewModel,
                                        metrics = metrics,
                                        onAllClick = onGenresAll,
                                        onGenreClick = onGenreClick,
                                    )
                                }

                                "my_wave" -> item(key = key) {
                                    MyWaveCard(viewModel = waveViewModel)
                                }

                                "snippets" -> item(key = key) {
                                    SnippetCard(onClick = onSnippetsClick)
                                }

                                "random_artist" -> item(key = key) {
                                    val card by viewModel.randomArtistCard.collectAsStateWithLifecycle()
                                    RandomArtistCardView(
                                        artist = card,
                                        artworkUrl = { id -> viewModel.coverArtUrl(id) },
                                        onClick = { card?.let { current -> onRandomArtistClick(current.id) } },
                                        onRoll = viewModel::rollRandomArtist,
                                    )
                                }

                                else -> sectionsByKey[key]?.let { section ->
                                    item(key = key) {
                                        HomeSectionView(
                                            metrics = metrics,
                                            section = section,
                                            artworkUrl = { id -> viewModel.coverArtUrl(id) },
                                            onAlbumClick = playAlbum,
                                            onTrackClick = playTrack,
                                            onPlaylistClick = playPlaylist,
                                            onAllClick = { onAllClick?.invoke(section.type) },
                                            onAlbumLongClick = { album ->
                                                albumActions = AlbumActionTarget(
                                                    id = album.id,
                                                    title = album.name,
                                                    starred = album.starred != null,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        item(key = "customize") {
                            OutlinedButton(
                                onClick = { sectionsSheetVisible = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.size(8.dp))
                                Text(stringResource(R.string.home_customize))
                            }
                        }
                    }
                }
            }
        }
        albumActions?.let { target ->
            AlbumActionsSheet(target = target, onDismiss = { albumActions = null })
        }

        // Настройка состава главной — в MVP только выключение секций (docs/UX.md §2.1)
        if (sectionsSheetVisible) {
            ModalBottomSheet(sheetMaxWidth = 480.dp, onDismissRequest = { sectionsSheetVisible = false }) {
                Text(
                    text = stringResource(R.string.home_customize),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                // Порядок элементов: стрелки вверх/вниз; список прокручивается целиком
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    itemsIndexed(sectionSettings, key = { _, setting -> setting.key }) { index, setting ->
                        ListItem(
                            headlineContent = { Text(setting.title) },
                            leadingContent = {
                                Column {
                                    IconButton(
                                        onClick = {
                                            val current = homeOrder.toMutableList()
                                            if (index > 0 && index < current.size) {
                                                java.util.Collections.swap(current, index - 1, index)
                                                viewModel.setHomeOrder(current)
                                            }
                                        },
                                        enabled = index > 0,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.ArrowDropUp,
                                            contentDescription = stringResource(R.string.home_move_up),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val current = homeOrder.toMutableList()
                                            if (index < current.size - 1) {
                                                java.util.Collections.swap(current, index, index + 1)
                                                viewModel.setHomeOrder(current)
                                            }
                                        },
                                        enabled = index < sectionSettings.lastIndex,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.ArrowDropDown,
                                            contentDescription = stringResource(R.string.home_move_down),
                                        )
                                    }
                                }
                            },
                            trailingContent = {
                                Switch(
                                    checked = setting.enabled,
                                    onCheckedChange = {
                                        viewModel.setSectionEnabled(setting.typeName, it)
                                    },
                                )
                            },
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * Карточка «Случайный исполнитель» (по образцу Aonsoku): показывает случайного
 * исполнителя, сама меняет его каждые несколько секунд; тап открывает экран
 * исполнителя с кнопкой «Далее».
 */
@Composable
private fun RandomArtistCardView(
    artist: RandomArtistCard?,
    artworkUrl: (String?) -> String?,
    onClick: () -> Unit,
    onRoll: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = artist,
                transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(400)) },
                label = "random_artist_art",
            ) { current ->
                AlbumArt(
                    model = current?.let { artworkUrl(it.coverArt) },
                    contentDescription = current?.name,
                    modifier = Modifier.size(64.dp),
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_random_artist),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                AnimatedContent(
                    targetState = artist?.name,
                    transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(400)) },
                    label = "random_artist_name",
                ) { name ->
                    Text(
                        text = name ?: "…",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onRoll) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.home_random_artist_roll),
                )
            }
        }
    }
}

/** Карточка ленты 30-секундных сниппетов на главной (docs/UX.md §1.5). */
@Composable
private fun SnippetCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_snippets_title),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.home_snippets_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.home_snippets_title),
                // По аналогии с «Случайным исполнителем»: у него иконка лежит
                // в IconButton (48.dp) и отстоит от края карточки на 24.dp —
                // здесь компенсируем те же 12.dp внутреннего отступа
                modifier = Modifier.padding(end = 12.dp),
            )
        }
    }
}

/** Скелетон заголовка секции. */
@Composable
private fun SectionHeaderSkeleton() {
    Box(modifier = Modifier.height(32.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.4f)
                .height(24.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    MaterialTheme.shapes.medium,
                ),
        )
    }
}

/** Скелетон горизонтальной карусели карточек. */
@Composable
private fun AlbumCardRowSkeleton() {
    LazyRow(
        contentPadding = PaddingValues(start = 4.dp),
    ) {
        items(5) { AlbumCardSkeleton() }
    }
}

/** Рендер одной секции главной. */
@Suppress("CyclomaticComplexMethod")
@Composable
private fun HomeSectionView(
    metrics: AdaptiveMetrics,
    section: HomeSection,
    artworkUrl: (String?) -> String?,
    onAlbumClick: (Album) -> Unit,
    onTrackClick: (Track) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onAllClick: () -> Unit,
    onAlbumLongClick: (Album) -> Unit,
) {
    Column {
        SectionHeader(
            title = section.title,
            onAllClick = onAllClick,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        val columns = if (metrics.isExpanded) 4 else 3
        when (val content = section.content) {
            is HomeSectionContent.Albums -> {
                if (metrics.isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        content.items.chunked(columns).forEach { chunk ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                chunk.forEach { album ->
                                    AlbumCard(
                                        album = album,
                                        onAlbumClick = onAlbumClick,
                                        artworkUrl = artworkUrl(album.coverArt),
                                        onLongClick = { onAlbumLongClick(album) },
                                        width = metrics.cardWidth,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyRow(contentPadding = PaddingValues(start = 4.dp)) {
                        items(content.items, key = { it.id }) { album ->
                            AlbumCard(
                                album = album,
                                onAlbumClick = onAlbumClick,
                                artworkUrl = artworkUrl(album.coverArt),
                                onLongClick = { onAlbumLongClick(album) },
                            )
                        }
                    }
                }
            }

            is HomeSectionContent.Tracks -> {
                if (metrics.isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        content.items.chunked(if (metrics.isExpanded) 3 else 2).forEach { chunk ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                chunk.forEach { track ->
                                    Box(Modifier.weight(1f)) {
                                        TrackListItem(
                                            track = track,
                                            onTrackClick = onTrackClick,
                                            artworkUrl = artworkUrl(track.coverArt),
                                            maxLines = 2,
                                            horizontalPadding = 0.dp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyRow(contentPadding = PaddingValues(horizontal = 4.dp)) {
                        items(content.items, key = { it.id }) { track ->
                            Box(Modifier.width(280.dp)) {
                                TrackListItem(
                                    track = track,
                                    onTrackClick = onTrackClick,
                                    artworkUrl = artworkUrl(track.coverArt),
                                    maxLines = 2,
                                    horizontalPadding = 0.dp,
                                )
                            }
                        }
                    }
                }
            }

            is HomeSectionContent.Playlists -> {
                if (metrics.isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        content.items.chunked(if (metrics.isExpanded) 3 else 2).forEach { chunk ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                chunk.forEach { playlist ->
                                    Box(Modifier.weight(1f)) {
                                        PlaylistListItem(
                                            playlist = playlist,
                                            onPlaylistClick = onPlaylistClick,
                                            artworkUrl = artworkUrl(playlist.coverArt),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyRow(contentPadding = PaddingValues(horizontal = 4.dp)) {
                        items(content.items, key = { it.id }) { playlist ->
                            Box(Modifier.width(260.dp)) {
                                PlaylistListItem(
                                    playlist = playlist,
                                    onPlaylistClick = onPlaylistClick,
                                    artworkUrl = artworkUrl(playlist.coverArt),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
