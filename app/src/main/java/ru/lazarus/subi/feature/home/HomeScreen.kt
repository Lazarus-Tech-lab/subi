package ru.lazarus.subi.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import ru.lazarus.subi.core.ui.AlbumCard
import ru.lazarus.subi.core.ui.AlbumCardSkeleton
import ru.lazarus.subi.core.ui.PlaylistListItem
import ru.lazarus.subi.core.ui.SectionHeader
import ru.lazarus.subi.core.ui.TrackListItem
import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.domain.model.HomeSection
import ru.lazarus.subi.domain.model.HomeSectionContent
import ru.lazarus.subi.domain.model.HomeSectionType
import ru.lazarus.subi.domain.model.Playlist
import ru.lazarus.subi.domain.model.Track

/**
 * Экран «Главная» (Фаза 4, docs/UX.md §2.1).
 *
 * Вертикальный список секций, каждая секция — заголовок + горизонтальная
 * карусель (альбомы / треки / плейлисты). Pull-to-refresh обновляет
 * динамические секции.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    onAlbumClick: (Album) -> Unit = {},
    onTrackClick: (Track) -> Unit = {},
    onPlaylistClick: (Playlist) -> Unit = {},
) {
    var isRefreshing by remember { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            isRefreshing = true
            viewModel.onRefresh()
            isRefreshing = false
        },
        indicator = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator()
                } else {
                    IconButton(
                        onClick = {
                            isRefreshing = true
                            viewModel.onRefresh()
                            isRefreshing = false
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Обновить",
                        )
                    }
                }
            }
        },
    ) {
        if (viewModel.isLoading) {
            // Скелетоны секций
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 16.dp,
                    vertical = 8.dp,
                ),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
            ) {
                items(7) { _ ->
                    SectionHeaderSkeleton()
                    AlbumCardRowSkeleton()
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 16.dp,
                    vertical = 8.dp,
                ),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
            ) {
                items(viewModel.sections, key = { section -> section.type.javaClass.name }) { section ->
                    HomeSectionView(
                        section = section,
                        onAlbumClick = onAlbumClick,
                        onTrackClick = onTrackClick,
                        onPlaylistClick = onPlaylistClick,
                        onAllClick = { /* TODO: navigate to full list */ },
                    )
                }
            }
        }
    }
}

/** Скелетон заголовка секции. */
@Composable
private fun SectionHeaderSkeleton() {
    Box(modifier = Modifier.height(32.dp)) {
        androidx.compose.foundation.layout.Box(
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
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 4.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(0.dp),
    ) {
        items(5) { _ ->
            AlbumCardSkeleton()
        }
    }
}

/**
 * Рендер одной секции главной.
 */
@Composable
private fun HomeSectionView(
    section: HomeSection,
    onAlbumClick: (Album) -> Unit,
    onTrackClick: (Track) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onAllClick: () -> Unit,
) {
    Column {
        // Заголовок секции
        SectionHeader(
            title = section.title,
            onAllClick = onAllClick,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        // Горизонтальная карусель
        when (val content = section.content) {
            is HomeSectionContent.Albums -> {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 4.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(0.dp),
                ) {
                    items(content.items, key = { it.id }) { album ->
                        AlbumCard(
                            album = album,
                            onAlbumClick = onAlbumClick,
                        )
                    }
                }
            }
            is HomeSectionContent.Tracks -> {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 4.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(0.dp),
                ) {
                    items(content.items, key = { it.id }) { track ->
                        TrackListItem(
                            track = track,
                            onTrackClick = onTrackClick,
                        )
                    }
                }
            }
            is HomeSectionContent.Playlists -> {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 4.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(0.dp),
                ) {
                    items(content.items, key = { it.id }) { playlist ->
                        PlaylistListItem(
                            playlist = playlist,
                            onPlaylistClick = onPlaylistClick,
                        )
                    }
                }
            }
        }
    }
}
