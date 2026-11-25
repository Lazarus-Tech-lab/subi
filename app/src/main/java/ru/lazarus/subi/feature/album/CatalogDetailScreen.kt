package ru.lazarus.subi.feature.album

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.core.ui.TrackArt

/** Универсальная строка трека для экранов альбома и плейлиста. */
data class DetailTrack(
    val id: String,
    val title: String,
    val subtitle: String?,
    val coverArtId: String? = null,
)

/** Общий каркас detal-экрана каталога: шапка, обложка, ▶ / 🔀, список треков. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogDetailScreen(
    title: String,
    subtitle: String?,
    coverArtId: String?,
    tracks: List<DetailTrack>,
    coverArtUrl: (String?, Int) -> String?,
    onPlay: (Int) -> Unit,
    onShuffle: () -> Unit,
    onBack: () -> Unit,
    loading: Boolean,
    error: String?,
    showTitleInTopBar: Boolean = true,
    starred: Boolean = false,
    onToggleStar: (() -> Unit)? = null,
    /** Тап по имени исполнителя в подзаголовке — переход на его страницу. */
    onArtistClick: (() -> Unit)? = null,
    /** Дополнительные кнопки в шапке (редактирование плейлиста). */
    topBarActions: @Composable RowScope.() -> Unit = {},
    /** Дополнительный элемент справа в строке трека (удаление из плейлиста). */
    trackTrailing: @Composable (index: Int) -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (showTitleInTopBar) {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = topBarActions,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                error != null -> Text(error, modifier = Modifier.align(Alignment.Center))

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).wrapContentWidth(Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AlbumArt(
                                model = coverArtUrl(coverArtId, 400),
                                contentDescription = title,
                                modifier = Modifier.size(200.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth()) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center,
                                    // Симметричный отступ под сердечко: длинное название
                                    // не перекрывается кнопкой (docs/UX.md §3.3)
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = if (onToggleStar != null) 56.dp else 0.dp,
                                        ),
                                )
                                if (onToggleStar != null) {
                                    IconButton(
                                        onClick = onToggleStar,
                                        modifier = Modifier.align(Alignment.CenterEnd),
                                    ) {
                                        Icon(
                                            if (starred) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                            contentDescription = if (starred) "Убрать из избранного" else "В избранное",
                                            tint = if (starred) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (onArtistClick != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = if (onArtistClick != null) {
                                        Modifier.clickable(onClick = onArtistClick)
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onPlay(0) }) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(stringResource(R.string.favorites_play))
                                }
                                FilledTonalButton(onClick = onShuffle) {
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
                    itemsIndexed(tracks, key = { index, _ -> index }) { index, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlay(index) }
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TrackArt(
                                model = coverArtUrl(track.coverArtId, 120),
                                contentDescription = track.title,
                                modifier = Modifier.size(48.dp),
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (track.subtitle != null) {
                                    Text(
                                        track.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            trackTrailing(index)
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}
