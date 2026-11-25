package ru.lazarus.subi.feature.snippets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.rememberAdaptiveMetrics
import java.util.Locale
import kotlin.math.abs

/**
 * Лента 30-секундных сниппетов (docs/UX.md §1.5): вертикальный пейджер,
 * свайп вверх/вниз — следующий трек, двойной тап — лайк.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SnippetsScreen(
    onClose: () -> Unit,
    viewModel: SnippetsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(pageCount = { state.items.size.coerceAtLeast(1) })
    var likeBurst by remember { mutableIntStateOf(0) }

    // Закрытие (в т.ч. системной «назад») всегда сначала останавливает звук,
    // не дожидаясь окончания анимации выезда оверлея
    val close: () -> Unit = {
        viewModel.stopPlayback()
        onClose()
    }
    BackHandler(enabled = true, onBack = close)

    // Сворачивание приложения (Home/Recents/экран блокировки) должно
    // остановить звук сниппетов — иначе ExoPlayer продолжает играть в фоне
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) viewModel.stopPlayback()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Автолистание по окончании отрывка (инициатива ViewModel → пейджер)
    LaunchedEffect(state.page) {
        val target = state.page
        if (target == pagerState.currentPage) return@LaunchedEffect
        if (abs(target - pagerState.currentPage) > 1) {
            pagerState.scrollToPage(target) // переход через 0 без длинной прокрутки
        } else {
            pagerState.animateScrollToPage(target)
        }
    }
    // Свайп пользователя (пейджер → ViewModel)
    LaunchedEffect(pagerState.currentPage) {
        viewModel.onPageChanged(pagerState.currentPage)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
        Box(Modifier.fillMaxSize()) {
            // Размытый фон — ОДИН слой под всем пейджером: у каждой страницы
            // свой блюр и между сниппетами виден шов по верхней/нижней границе
            if (state.items.isNotEmpty()) {
                SnippetBackground(
                    artworkUrl = viewModel.artworkUrl(state.items[state.page].coverArt),
                )
            }

            if (state.loading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            }

            if (!state.loading && state.items.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = state.error ?: stringResource(R.string.snippets_empty),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = viewModel::reload) {
                        Text(stringResource(R.string.snippets_retry))
                    }
                }
            }

            if (state.items.isNotEmpty()) {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                ) { page ->
                    val track = state.items[page]
                    SnippetPage(
                        track = track,
                        progress = if (page == state.page) {
                            state.elapsedMs.toFloat() / SNIPPET_LENGTH_MS
                        } else {
                            0f
                        },
                        isPlaying = page == state.page && state.isPlaying,
                        artworkUrl = viewModel::artworkUrl,
                        onDoubleTap = {
                            viewModel.like()
                            likeBurst++
                        },
                        onToggleLike = viewModel::toggleLike,
                        onTogglePlayPause = viewModel::togglePlayPause,
                    )
                }
            }

            // Двойной тап — короткий «всплеск» сердца по центру, как в TikTok
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LikeBurst(trigger = likeBurst)
            }

            // Шапка поверх ленты
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(top = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = close) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.snippets_close),
                        tint = Color.White,
                    )
                }
                Text(
                    text = stringResource(R.string.snippets_title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

/**
 * Размытый фон ленты: один полноэкранный слой с кроссфейдом между треками,
 * чтобы не было швов на границах страниц VerticalPager.
 */
@Composable
private fun SnippetBackground(artworkUrl: String?) {
    AnimatedContent(
        targetState = artworkUrl,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            fadeIn(tween(400)) togetherWith fadeOut(tween(400))
        },
        label = "snippet_background",
    ) { url ->
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.2f
                        scaleY = 1.2f
                        alpha = 0.8f
                    }
                    .blur(36.dp),
            )
        } else {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
        }
    }
    // Затемнение для читаемого текста — поверх фона, вне кроссфейда
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
}

/** Одна карточка ленты: обложка, название, прогресс и кнопки. */
@Composable
private fun SnippetPage(
    track: SnippetTrack,
    progress: Float,
    isPlaying: Boolean,
    artworkUrl: (String?) -> String?,
    onDoubleTap: () -> Unit,
    onToggleLike: () -> Unit,
    onTogglePlayPause: () -> Unit,
) {
    val url = artworkUrl(track.coverArt)
    val metrics = rememberAdaptiveMetrics()
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    // Одиночный тап — пауза/продолжить; двойной — лайк
                    // (Compose не вызовет onTap, если распознан двойной тап)
                    onTap = { onTogglePlayPause() },
                    onDoubleTap = { onDoubleTap() },
                )
            },
    ) {
        // Сама обложка трека по центру — как была
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (metrics.isShortHeight) 72.dp else 140.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(
                        if (metrics.isShortHeight) {
                            150.dp
                        } else if (metrics.isWide) {
                            300.dp
                        } else {
                            260.dp
                        },
                    )
                    .shadow(16.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (url != null) {
                    AsyncImage(
                        model = url,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(64.dp),
                    )
                }
            }
        }

        // Информация и прогресс снизу
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding() + 24.dp),
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f),
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${formatSnippetTime((progress * SNIPPET_LENGTH_MS).toLong())} / 00:30",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.snippets_pause else R.string.snippets_play,
                        ),
                        tint = Color.White,
                    )
                }
                IconButton(onClick = onToggleLike) {
                    Icon(
                        imageVector = if (track.liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(
                            if (track.liked) R.string.snippets_unlike else R.string.snippets_like,
                        ),
                        tint = if (track.liked) Color.Red else Color.White,
                    )
                }
            }
        }
    }
}

/** Анимация сердца при двойном тапе. */
@Composable
private fun LikeBurst(trigger: Int) {
    if (trigger == 0) return
    val scale = remember { Animatable(0.4f) }
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        scale.snapTo(0.4f)
        alpha.snapTo(1f)
        scale.animateTo(1.25f, tween(160))
        scale.animateTo(1f, tween(100))
        delay(200)
        alpha.animateTo(0f, tween(220))
    }
    Icon(
        imageVector = Icons.Filled.Favorite,
        contentDescription = null,
        tint = Color.Red,
        modifier = Modifier
            .size(120.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            },
    )
}

private fun formatSnippetTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
}
