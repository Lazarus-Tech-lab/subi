package ru.lazarus.subi.feature.year

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.AlbumArt
import ru.lazarus.subi.domain.model.ReviewHighlight
import ru.lazarus.subi.domain.model.YearInReview

/** Количество слайдов: четыре рекорда и финальная оценка времени. */
private const val SLIDE_COUNT = 5

/** Длительность одного слайда в режиме автоперелистывания, сек. */
private const val SLIDE_DURATION_MS: Float = 5_000f

/**
 * «Итоги года» — вертикальная история из карточек (docs/UX.md): слайды
 * листаются сами, как в сторисах, ручной свайп или тап по полоске сверху
 * переключает сразу. Все цифры приходят с сервера; подпись об оценке —
 * на финальном слайде.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YearReviewScreen(
    onBack: () -> Unit,
    viewModel: YearReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val review = state.review
    val pagerState = rememberPagerState(pageCount = { SLIDE_COUNT })
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.year_review_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.loading -> CircularProgressIndicator()

                state.error -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.year_review_error),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = viewModel::load) {
                        Text(stringResource(R.string.retry))
                    }
                }

                review != null -> {
                    val progress = rememberStoryProgress(pagerState)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .wrapContentWidth(Alignment.CenterHorizontally)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        StoryProgress(
                            count = SLIDE_COUNT,
                            currentPage = pagerState.currentPage,
                            progress = progress,
                            onSelected = { index ->
                                scope.launch { pagerState.animateScrollToPage(index) }
                            },
                        )
                        Spacer(Modifier.height(8.dp))

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) { page ->
                            ReviewSlide(
                                page = page,
                                review = review,
                                coverUrl = viewModel::coverUrl,
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

/**
 * Полоски-история: сколько процентов текущего слайда прошло.
 *
 * Тикают только когда пользователь не листает; по завершении последнего
 * отрезка экран сам переключается на следующий слайд. Обратный свайб
 * сбрасывает счётчик — история начинается заново с нового слайда.
 */
@Composable
private fun rememberStoryProgress(pagerState: PagerState): Float {
    var progress by remember { mutableFloatStateOf(0f) }
    val page = pagerState.currentPage
    val scope = rememberCoroutineScope()
    LaunchedEffect(page) {
        progress = 0f
        var lastFrameNanos = 0L
        val slideDurationSec = SLIDE_DURATION_MS
        while (progress < 1f) {
            val now = withFrameNanos { it }
            if (lastFrameNanos != 0L && !pagerState.isScrollInProgress) {
                val elapsedSec = (now - lastFrameNanos).toFloat() / 1_000_000f
                progress = (progress + elapsedSec / slideDurationSec).coerceAtMost(1f)
            }
            lastFrameNanos = now
            if (progress >= 1f) break
        }
        if (page < pagerState.pageCount - 1 && pagerState.currentPage == page) {
            scope.launch { pagerState.animateScrollToPage(page + 1) }
        }
    }
    return progress
}

/** Ряд сегментов сверху, как в сторисах: залитые — уже пройдено, тап — переход. */
@Composable
private fun StoryProgress(
    count: Int,
    currentPage: Int,
    progress: Float,
    onSelected: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { index ->
            val fraction =
                when {
                    index < currentPage -> 1f
                    index > currentPage -> 0f
                    else -> progress
                }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelected(index) },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .background(
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(2.dp),
                        ),
                )
            }
        }
    }
}

@Composable
private fun ReviewSlide(
    page: Int,
    review: YearInReview,
    coverUrl: (String?) -> String?,
) {
    when (page) {
        0 -> HighlightSlide(
            headline = stringResource(R.string.year_review_artist),
            highlight = review.artist,
            coverUrl = coverUrl,
        )

        1 -> HighlightSlide(
            headline = stringResource(R.string.year_review_album),
            highlight = review.album,
            coverUrl = coverUrl,
        )

        2 -> HighlightSlide(
            headline = stringResource(R.string.year_review_playlist),
            highlight = review.playlist,
            coverUrl = coverUrl,
        )

        3 -> HighlightSlide(
            headline = stringResource(R.string.year_review_track),
            highlight = review.track,
            coverUrl = coverUrl,
        )

        else -> TotalSlide(review = review, coverUrl = coverUrl)
    }
}

@Composable
private fun HighlightSlide(
    headline: String,
    highlight: ReviewHighlight?,
    coverUrl: (String?) -> String?,
) {
    val scheme = MaterialTheme.colorScheme
    val cover = coverUrl(highlight?.coverArt)
    Card(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainer),
        shape = RoundedCornerShape(28.dp),
    ) {
        CoverLavaBackground(coverUrl = cover) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))

                AlbumArt(
                    model = cover,
                    contentDescription = null,
                    modifier = Modifier.size(220.dp),
                    cornerRadius = 24.dp,
                )
                Spacer(Modifier.height(24.dp))

                Text(
                    text = highlight?.title ?: stringResource(R.string.year_review_no_data),
                    style = MaterialTheme.typography.headlineMedium,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                highlight?.subtitle?.let { subtitle ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                    )
                }
                if (highlight != null && highlight.plays > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = pluralStringResource(R.plurals.year_review_plays, highlight.plays.toInt(), highlight.plays),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun TotalSlide(
    review: YearInReview,
    coverUrl: (String?) -> String?,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainer),
        shape = RoundedCornerShape(28.dp),
    ) {
        CoverLavaBackground(coverUrl = coverUrl(review.track?.coverArt)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.year_review_total),
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))

                val minutes = review.minutesEstimate
                Text(
                    text =
                    if (minutes == null) {
                        stringResource(R.string.year_review_no_data)
                    } else if (minutes >= 60) {
                        stringResource(R.string.year_review_hours_minutes, minutes / 60, minutes % 60)
                    } else {
                        stringResource(R.string.year_review_minutes, minutes)
                    },
                    style = MaterialTheme.typography.displayMedium,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.year_review_estimate_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurface.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
