package ru.lazarus.subi.feature.snippets

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.core.util.AudioExtractors
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.domain.repository.MediaAnnotationRepository
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.Child
import javax.inject.Inject
import kotlin.random.Random

/** Длина одного сниппета (мс). */
const val SNIPPET_LENGTH_MS = 30_000L
private const val SNIPPET_LENGTH_SEC = SNIPPET_LENGTH_MS / 1000

/** Сколько случайных треков запрашиваем за раз. */
private const val SNIPPET_COUNT = 30

/** За сколько треков до конца начинать догрузку — лента бесконечная. */
private const val PREFETCH_DISTANCE = 8

/** Период обновления прогресса (мс). */
private const val TICK_MS = 200L

private const val TAG = "SubiSnippets"

/** Один трек в ленте: случайный отрывок длиной [SNIPPET_LENGTH_MS]. */
@Immutable
data class SnippetTrack(
    val id: String,
    val title: String,
    val artist: String?,
    val coverArt: String?,
    val durationSec: Int?,
    /** С какого места песни начинается отрывок. */
    val startMs: Long,
    val liked: Boolean,
)

/** Состояние ленты сниппетов. */
@Immutable
data class SnippetsUiState(
    val items: List<SnippetTrack> = emptyList(),
    val page: Int = 0,
    /** Прошло с начала отрывка, мс (для прогресса). */
    val elapsedMs: Long = 0L,
    val isPlaying: Boolean = false,
    val loading: Boolean = true,
    /** Догружаем следующую порцию (лента бесконечная). */
    val loadingMore: Boolean = false,
    val error: String? = null,
)

/**
 *Лента «сниппетов»: случайные 30-секундные отрывки, которые листают
 * вертикально как TikTok. Лента бесконечная: при приближении к концу
 * подгружается новая порция случайных треков. Звук идёт через отдельный
 * [ExoPlayer], чтобы не трогать очередь основного плеера; на время ленты
 * он ставится на паузу и остаётся на паузе после закрытия (docs/UX.md §1.5).
 */
@HiltViewModel
class SnippetsViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val catalog: CatalogRepository,
    private val annotation: MediaAnnotationRepository,
    private val coverArtResolver: CoverArtResolver,
    private val musicCache: MusicCacheRepository,
    private val playerController: PlayerController,
) : ViewModel() {
    private val _state = MutableStateFlow(SnippetsUiState())
    val state: StateFlow<SnippetsUiState> = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var playJob: Job? = null

    /** Ошибка догрузки — чтобы тикер не спамил запросами каждые 200 мс. */
    private var loadMoreFailed = false

    init {
        // Основной плеер ставится на паузу и не возобновляется после ленты
        playerController.pause()

        player =
            ExoPlayer
                .Builder(context)
                // Экстракторы с перемоткой ADTS/VBR-MP3: сниппет начинается
                // не с нуля, а с track.startMs (см. AudioExtractors)
                .setMediaSourceFactory(DefaultMediaSourceFactory(context, AudioExtractors.factory()))
                .build()
                .also { exo ->
                    exo.addListener(
                        object : Player.Listener {
                            override fun onIsPlayingChanged(isPlaying: Boolean) {
                                _state.update { it.copy(isPlaying = isPlaying) }
                            }
                        },
                    )
                }
        load()
        startTicker()
    }

    /** Повторная загрузка после ошибки. */
    fun reload() {
        loadMoreFailed = false
        _state.update { it.copy(loading = true, error = null) }
        load()
    }

    private fun load() {
        viewModelScope.launch {
            runCatching {
                catalog.getRandomSongs(size = SNIPPET_COUNT).song.map { it.toSnippet() }
            }.onSuccess { tracks ->
                loadMoreFailed = false
                _state.update {
                    it.copy(items = tracks, loading = false, error = null)
                }
                if (tracks.isNotEmpty()) playPage(0)
            }.onFailure { error ->
                _state.update {
                    it.copy(loading = false, error = error.message ?: context.getString(R.string.snippets_load_error))
                }
            }
        }
    }

    /**
     * Догрузить ещё случайных треков. Если в библиотеке мало песен и все они
     * уже в ленте — добавляем ту же порцию повторно, чтобы лента не обрывалась.
     */
    private fun loadMore() {
        val state = _state.value
        if (state.loading || state.loadingMore || loadMoreFailed) return
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            runCatching {
                val existing =
                    _state.value.items
                        .map { it.id }
                        .toSet()
                val batch = catalog.getRandomSongs(size = SNIPPET_COUNT).song.map { it.toSnippet() }
                batch.filter { it.id !in existing }.ifEmpty { batch }
            }.onSuccess { more ->
                loadMoreFailed = false
                _state.update { it.copy(items = it.items + more, loadingMore = false) }
            }.onFailure { error ->
                loadMoreFailed = true
                _state.update {
                    it.copy(loadingMore = false, error = error.message ?: context.getString(R.string.snippets_load_more_error))
                }
            }
        }
    }

    private fun playPage(index: Int) {
        playJob?.cancel()
        playJob =
            viewModelScope.launch {
                val track = _state.value.items.getOrNull(index) ?: return@launch
                val uri = musicCache.localUri(track.id) ?: catalog.streamUrl(track.id) ?: return@launch
                val exo = player ?: return@launch
                exo.stop()
                exo.setMediaItem(MediaItem.Builder().setUri(uri).build())
                exo.prepare()
                exo.seekTo(track.startMs)
                exo.playWhenReady = true
                _state.update { it.copy(page = index, elapsedMs = 0L) }
            }
    }

    /** Пользователь листнул страницу — переключаем отрывок и подгружаем вперёд. */
    fun onPageChanged(index: Int) {
        if (index != _state.value.page) playPage(index)
        if (index >= _state.value.items.size - PREFETCH_DISTANCE) loadMore()
    }

    /** По окончании 30 секунд — следующий сниппет; при ошибке догрузки — по кругу. */
    fun next() {
        val state = _state.value
        val next = state.page + 1
        if (next < state.items.size) {
            playPage(next)
        } else if (!loadMoreFailed) {
            loadMore()
        } else if (state.items.isNotEmpty()) {
            playPage(0)
        }
    }

    fun togglePlayPause() {
        player?.let { it.playWhenReady = !it.playWhenReady }
    }

    /** Остановить звук немедленно — при закрытии ленты и уходе приложения в фон. */
    fun stopPlayback() {
        playJob?.cancel()
        player?.playWhenReady = false
        player?.stop()
        _state.update { it.copy(isPlaying = false) }
    }

    /** Двойной тап — всегда «лайк» (как в TikTok), снятие — через кнопку сердца. */
    fun like() {
        val track = _state.value.items.getOrNull(_state.value.page) ?: return
        if (!track.liked) setLiked(track, liked = true)
    }

    fun toggleLike() {
        val track = _state.value.items.getOrNull(_state.value.page) ?: return
        setLiked(track, liked = !track.liked)
    }

    private fun setLiked(
        track: SnippetTrack,
        liked: Boolean,
    ) {
        if (track.liked == liked) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (liked) {
                    annotation.star(ids = listOf(track.id))
                } else {
                    annotation.unstar(ids = listOf(track.id))
                }
                musicCache.setTrackStarred(track.id, liked)
                _state.update { state ->
                    state.copy(
                        items =
                        state.items.map {
                            if (it.id == track.id) it.copy(liked = liked) else it
                        },
                    )
                }
            }.onFailure { error ->
                android.util.Log.w(TAG, "Не удалось поставить лайк: ${error.message}")
            }
        }
    }

    /** Обложка для фона и карточки трека. */
    fun artworkUrl(id: String?): String? = coverArtResolver.model(id, 600)

    private fun startTicker() {
        viewModelScope.launch {
            while (isActive) {
                val exo = player
                val state = _state.value
                val track = state.items.getOrNull(state.page)
                if (exo != null && track != null && state.items.isNotEmpty()) {
                    when {
                        // Короткий трек закончился раньше 30 секунд — листаем дальше
                        exo.playbackState == Player.STATE_ENDED -> {
                            next()
                        }

                        exo.isPlaying -> {
                            val elapsed = (exo.currentPosition - track.startMs).coerceAtLeast(0)
                            _state.update { it.copy(elapsedMs = elapsed) }
                            if (elapsed >= SNIPPET_LENGTH_MS) next()
                        }
                    }
                }
                delay(TICK_MS)
            }
        }
    }

    override fun onCleared() {
        player?.release()
        player = null
        // Основной плеер остаётся на паузе — музыка не продолжается сама
        super.onCleared()
    }

    /** Child из getRandomSongs → сниппет со случайной точкой старта. */
    private fun Child.toSnippet(): SnippetTrack {
        val duration = duration?.takeIf { it > 0 }
        val maxStartMs = duration?.minus(SNIPPET_LENGTH_SEC)?.times(1000L)?.coerceAtLeast(0) ?: 0L
        val startMs = if (maxStartMs > 0) Random.nextLong(0, maxStartMs + 1) else 0L
        return SnippetTrack(
            id = id,
            title = title,
            artist = artist,
            coverArt = coverArt,
            durationSec = duration,
            startMs = startMs,
            liked = starred != null,
        )
    }
}
