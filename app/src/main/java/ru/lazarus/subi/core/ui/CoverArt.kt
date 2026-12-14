package ru.lazarus.subi.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import ru.lazarus.subi.R

/** Бейдж «сейчас играет» занимает эту долю стороны обложки. */
private const val NOW_PLAYING_BADGE_SCALE = 0.6f

/**
 * Обложка для альбома/трека: картинка через Coil (`getCoverArt`) с фолбэком
 * на иконку «музыка» и скруглением (docs/UI.md §3.1: карточки/обложки — 12 dp).
 *
 * @param trackId id трека: если он совпадает с треком из [LocalNowPlaying],
 * поверх обложки рисуется анимированный эквалайзер (docs/UI.md §3.1).
 */
@Composable
fun AlbumArt(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    trackId: String? = null,
) = Artwork(
    model = model,
    contentDescription = contentDescription,
    modifier = modifier,
    cornerRadius = cornerRadius,
    trackId = trackId,
)

/** Обложка для трека в списке: скругление меньше, чем у обложки альбома. */
@Composable
fun TrackArt(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    trackId: String? = null,
) = Artwork(
    model = model,
    contentDescription = contentDescription,
    modifier = modifier,
    cornerRadius = cornerRadius,
    trackId = trackId,
)

/**
 * @param trackId id трека в списке; `null` — бейдж не показывается и
 * `LocalNowPlaying` даже не читается (обложки альбомов/артистов не
 * перекомпонируются при смене играющего трека).
 * Внешний [modifier] должен задавать размер: картинка занимает Box целиком.
 */
@Composable
private fun Artwork(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp,
    contentScale: ContentScale = ContentScale.Crop,
    trackId: String? = null,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val placeholder = rememberVectorPainter(Icons.Filled.MusicNote)
    val nowPlaying = if (trackId != null) LocalNowPlaying.current else null
    val showBadge = trackId != null && nowPlaying?.trackId == trackId

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (model == null) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        } else {
            // Используем SingletonImageLoader для кэширования (настроен через Hilt)
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                modifier = Modifier.matchParentSize(),
                contentScale = contentScale,
                placeholder = placeholder,
                error = placeholder,
            )
        }

        if (showBadge) {
            NowPlayingBadge(
                active = nowPlaying?.playing == true,
                contentDescription = stringResource(R.string.queue_playing),
                modifier = Modifier.fillMaxSize(NOW_PLAYING_BADGE_SCALE),
            )
        }
    }
}
