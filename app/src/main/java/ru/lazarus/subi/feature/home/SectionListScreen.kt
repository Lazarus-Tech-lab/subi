package ru.lazarus.subi.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.domain.model.HomeSectionContent

/** Полный список секции главной — открывается кнопкой «Все» (docs/UX.md §2.1). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionListScreen(
    homeViewModel: HomeViewModel,
    sectionType: String,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
) {
    val state by homeViewModel.state.collectAsStateWithLifecycle()
    val section = state.sections.find { it.type.javaClass.simpleName == sectionType }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(section?.title ?: stringResource(R.string.section_list_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).widthIn(max = 840.dp).wrapContentWidth(Alignment.CenterHorizontally),
        ) {
            when (val content = section?.content) {
                is HomeSectionContent.Albums -> items(content.items, key = { it.id }) { album ->
                    ListRow(
                        title = album.name,
                        subtitle = album.artist,
                        coverArt = homeViewModel.coverArtUrl(album.coverArt),
                        onClick = { onAlbumClick(album.id) },
                    )
                }

                is HomeSectionContent.Tracks -> items(content.items, key = { it.id }) { track ->
                    ListRow(
                        title = track.title,
                        subtitle = listOfNotNull(track.artist, track.album).joinToString(" · "),
                        coverArt = homeViewModel.coverArtUrl(track.coverArt),
                        onClick = { homeViewModel.playTrack(track) },
                        trackId = track.id,
                    )
                }

                is HomeSectionContent.Playlists -> items(content.items, key = { it.id }) { playlist ->
                    ListRow(
                        title = playlist.name,
                        subtitle = stringResource(R.string.home_songs_count, playlist.songCount),
                        coverArt = homeViewModel.playlistCoverUrl(playlist.id, playlist.coverArt),
                        onClick = { onPlaylistClick(playlist.id) },
                    )
                }

                null -> item { Text(stringResource(R.string.section_unavailable)) }
            }
        }
    }
}

@Composable
private fun ListRow(
    title: String,
    subtitle: String?,
    coverArt: String?,
    onClick: () -> Unit,
    /** id трека — по нему обложка показывает индикатор «сейчас играет». */
    trackId: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            model = coverArt,
            contentDescription = title,
            modifier = Modifier.size(56.dp),
            trackId = trackId,
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
