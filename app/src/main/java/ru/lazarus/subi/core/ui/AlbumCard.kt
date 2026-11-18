package ru.lazarus.subi.core.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.domain.model.Album

/**
 * Карточка альбома для карусели на Главной (docs/UI.md §3.1).
 *
 * Размеры: ширина фиксированная (140–160 dp), обложка 1:1,
 * скругление 12 dp.
 *
 * @param album данные альбома
 * @param onAlbumClick клик по карточке
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumCard(
    album: Album,
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 140.dp,
    /** Готовый URL обложки; если null — используется id из модели. */
    artworkUrl: String? = null,
    onLongClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .size(width = width, height = Dp.Unspecified)
            .combinedClickable(
                onClick = { onAlbumClick(album) },
                onLongClick = onLongClick,
            )
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier
                .size(width, width)
                .padding(bottom = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            shape = MaterialTheme.shapes.medium,
        ) {
            AlbumArt(
                model = artworkUrl ?: album.coverArt,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        album.artist?.let { artist ->
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp),
            )
        }
    }
}
