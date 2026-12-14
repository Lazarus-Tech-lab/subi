package ru.lazarus.subi.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.R
import ru.lazarus.subi.domain.model.Playlist
import ru.lazarus.subi.domain.model.Track

/**
 * Строка трека для карусели на Главной (docs/UI.md §3.1).
 *
 * Состав: обложка 40×40 → название (оттенок) + артист + звёздочка.
 */
@Composable
fun TrackListItem(
    track: Track,
    isPlaying: Boolean = false,
    onTrackClick: (Track) -> Unit,
    modifier: Modifier = Modifier,
    artworkUrl: String? = null,
    /** Сколько строк отводить названию (2 — для карусели случайных треков). */
    maxLines: Int = 1,
    /** Горизонтальный отступ строки. */
    horizontalPadding: Dp = 16.dp,
    /** Иконка контекстного меню трека (добавить в плейлист, играть следующим). */
    onMore: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (maxLines > 1) 72.dp else 56.dp)
            .clickable { onTrackClick(track) }
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Обложка
        AlbumArt(
            model = artworkUrl ?: track.coverArt,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            // У играющего трека — анимированный эквалайзер поверх обложки
            trackId = track.id,
        )
        // Тексты
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
            track.artist?.let { artist ->
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Звёздочка (starred)
        if (track.starred != null) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = stringResource(R.string.home_starred),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        } else if (isPlaying) {
            Icon(
                imageVector = Icons.Filled.Equalizer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        if (onMore != null) {
            IconButton(onClick = onMore) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.track_actions),
                )
            }
        }
    }
}

/**
 * Строка плейлиста для карусели на Главной (docs/UI.md §3.1).
 *
 * Состав: обложка 48×48 → название + автор + кол-во треков.
 */
@Composable
fun PlaylistListItem(
    playlist: Playlist,
    onPlaylistClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
    artworkUrl: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable { onPlaylistClick(playlist) }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            model = artworkUrl ?: playlist.coverArt,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${playlist.songCount} треков · ${playlist.durationFormatted}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
