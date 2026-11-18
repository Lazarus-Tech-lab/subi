package ru.lazarus.subi.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/**
 * Обложка для альбома/трека: картинка через Coil (`getCoverArt`) с фолбэком
 * на иконку «музыка» и скруглением (docs/UI.md §3.1: карточки/обложки — 12 dp).
 */
@Composable
fun AlbumArt(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
) = Artwork(
    model = model,
    contentDescription = contentDescription,
    modifier = modifier,
    cornerRadius = cornerRadius,
)

/** Обложка для трека в списке: скругление меньше, чем у обложки альбома. */
@Composable
fun TrackArt(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
) = Artwork(
    model = model,
    contentDescription = contentDescription,
    modifier = modifier,
    cornerRadius = cornerRadius,
)

@Composable
private fun Artwork(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val placeholder = rememberVectorPainter(Icons.Filled.MusicNote)

    if (model == null) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        return
    }

    // Используем SingletonImageLoader для кэширования (уже настроен через Hilt)
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape),
        contentScale = contentScale,
        placeholder = placeholder,
        error = placeholder,
        // Используем SingletonImageLoader для кэширования
    )
}
