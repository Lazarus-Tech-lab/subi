package ru.lazarus.subi.feature.genre

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AdaptiveMetrics
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.core.ui.SectionHeader
import ru.lazarus.subi.core.ui.rememberAdaptiveMetrics
import ru.lazarus.subi.domain.model.Album

/** Сколько жанров показываем в карусели на главной. */
private const val HOME_GENRE_COUNT = 8

/** Карусель популярных жанров пользователя для главной (docs/UX.md §2.1). */
@Composable
fun GenresCarousel(
    onAllClick: () -> Unit,
    onGenreClick: (String) -> Unit,
    viewModel: GenresViewModel = hiltViewModel(),
    metrics: AdaptiveMetrics = rememberAdaptiveMetrics(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val genres = state.genres.take(HOME_GENRE_COUNT)
    if (genres.isEmpty()) return

    Column {
        SectionHeader(
            title = stringResource(R.string.home_genres),
            onAllClick = onAllClick,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        if (metrics.isWide) {
            val columns = if (metrics.isExpanded) 4 else 3
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                genres.chunked(columns).forEach { chunk ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chunk.forEach { genre ->
                            GenreTile(
                                genre = genre,
                                coverModel = viewModel::coverArtModel,
                                previewModel = viewModel::coverPreviewModel,
                                onClick = { onGenreClick(genre.name) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(genres, key = { it.name }) { genre ->
                    GenreTile(
                        genre = genre,
                        coverModel = viewModel::coverArtModel,
                        previewModel = viewModel::coverPreviewModel,
                        onClick = { onGenreClick(genre.name) },
                        modifier = Modifier.width(140.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GenreTile(
    genre: UserGenre,
    coverModel: (String?) -> Any?,
    previewModel: (String?) -> Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.primaryContainer)
    val seed = genre.name.fold(0) { acc, char -> acc * 31 + char.code }
    // Подложка приглушена к чёрному: цвета светлой темы (primaryContainer и
    // др.) светлые, и белый текст на них сливался бы с фоном.
    val gradient =
        Brush.linearGradient(
            listOf(
                lerp(palette[seed.mod(palette.size)], Color.Black, 0.5f),
                lerp(palette[(seed / 7).mod(palette.size)], Color.Black, 0.65f),
            ),
        )
    // Scrim лежит поверх фона (и градиента, и обложки) и сильнее там, где
    // текст: наверху у названия, внизу у счётчика. Обложка остаётся видна
    // в середине плитки.
    val scrim =
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.86f),
            0.35f to Color.Black.copy(alpha = 0.58f),
            0.65f to Color.Black.copy(alpha = 0.58f),
            1f to Color.Black.copy(alpha = 0.86f),
        )
    val textColor = Color.White
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 140.dp),
        colors =
        CardDefaults.cardColors(
            containerColor = scheme.primaryContainer,
            contentColor = textColor,
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            // Градиент из цветов темы — стабильный для названия жанра.
            // Если по id нашёлся URL обложки, она ложится поверх градиента.
            Box(Modifier.fillMaxSize().background(gradient))
            // Пока полная обложка в пути, показываем её маленькую копию:
            // растянутая на плитку, она выглядит размытой (blur-up без
            // Modifier.blur — он не работает до Android 12, docs/UX.md §2.1).
            val preview = previewModel(genre.coverArt)
            if (preview != null) {
                AsyncImage(
                    model = preview,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Полная обложка ложится поверх и сменяет размытое превью.
            val artwork = coverModel(genre.coverArt)
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(Modifier.fillMaxSize().background(scrim))
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = genre.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = textColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                genre.artistCount?.let { count ->
                    Text(
                        text = pluralStringResource(R.plurals.genre_artists_count, count, count),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor,
                    )
                }
            }
        }
    }
}

/** Полный список жанров с поиском по названию. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenresScreen(
    onBack: () -> Unit,
    onGenreClick: (String) -> Unit,
    viewModel: GenresViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val genres = GenreStats.search(state.genres, query)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_genres)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)
                .widthIn(max = 840.dp)
                .wrapContentWidth(Alignment.CenterHorizontally),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.genres_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                state.error != null && genres.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::refresh) { Text(stringResource(R.string.retry)) }
                }

                genres.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.genres_empty))
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(genres, key = { it.name }) { genre ->
                        GenreListRow(
                            genre = genre,
                            artwork = viewModel.coverArtModel(genre.coverArt),
                            onClick = { onGenreClick(genre.name) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Строка жанра в полном списке — как строки «Избранного» (docs/UI.md §3.1):
 * обложка 48 → название + число исполнителей.
 */
@Composable
private fun GenreListRow(
    genre: UserGenre,
    artwork: Any?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            model = artwork,
            contentDescription = genre.name,
            modifier = Modifier.size(48.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                text = genre.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            genre.artistCount?.let { count ->
                Text(
                    text = pluralStringResource(R.plurals.genre_artists_count, count, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Исполнители выбранного жанра — список, не сетка. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenreArtistsScreen(
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit,
    viewModel: GenreArtistsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(viewModel.genre) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier =
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)
                .widthIn(max = 840.dp)
                .wrapContentWidth(Alignment.CenterHorizontally),
        ) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                state.error != null -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                        Button(onClick = viewModel::refresh) { Text(stringResource(R.string.retry)) }
                    }
                }

                state.artists.isEmpty() -> Text(
                    text = stringResource(R.string.genre_artists_empty),
                    modifier = Modifier.align(Alignment.Center),
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(state.artists, key = { it.id }) { artist ->
                        GenreArtistRow(
                            artist = artist,
                            artwork = viewModel.coverArtModel(artist.coverArt),
                            onClick = { onArtistClick(artist.id) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Строка исполнителя жанра — как строки «Избранного» (docs/UI.md §3.1):
 * аватар 48 кругом → имя + число альбомов.
 */
@Composable
private fun GenreArtistRow(
    artist: GenreArtist,
    artwork: Any?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (artwork != null) {
            AlbumArt(
                model = artwork,
                contentDescription = artist.name,
                cornerRadius = 24.dp,
                modifier = Modifier.size(48.dp),
            )
        } else {
            // Фолбэк: круглая плашка с иконкой — как у артиста в «Избранном»
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(R.plurals.genre_albums_count, artist.albumCount, artist.albumCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
