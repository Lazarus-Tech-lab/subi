package ru.lazarus.subi.feature.home

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.Song
import javax.inject.Inject

/** Состояние компонента «Моя волна» (docs/UX.md §2.1). */
data class MyWaveUiState(
    val loading: Boolean = true,
    /** Сервер недоступен — можем использовать только скачанное избранное. */
    val offline: Boolean = false,
    val genres: List<String> = emptyList(),
    val selectedGenre: String? = null,
    val selectedPreset: WavePreset = WavePreset.FAVORITES,
    /** Пресет очереди, которая реально играет (может отличаться от выбранного). */
    val activePreset: WavePreset? = null,
    val activeGenre: String? = null,
    val error: String? = null,
)

/**
 * «Моя волна»: очереди из избранного с подпиткой с сервера.
 *
 * Жанры считаются по тегам избранных треков (топ-4). Если сервер
 * недоступен, волна строится только из скачанных лайкнутых треков;
 * жанров в этом случае нет — у кэша их нет в БД.
 */
@HiltViewModel
class MyWaveViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val catalog: CatalogRepository,
    private val musicCache: MusicCacheRepository,
    private val playerController: PlayerController,
) : ViewModel() {
    private val _state = MutableStateFlow(MyWaveUiState())
    val state: StateFlow<MyWaveUiState> = _state.asStateFlow()

    /** Избранные треки с сервера или converted из локального кэша. */
    private var starred: List<Song> = emptyList()

    /** Порядок треков последней очереди волны. Сравниваем всю очередь, а не
     * один текущий трек: его id может совпасть с треком из любого альбома. */
    private var waveQueueIds: List<String> = emptyList()
    private var playJob: Job? = null

    /** Играет ли сейчас именно наша очередь (даже если пользователь ушёл
     * в избранное и запустил другой трек — становится false). */
    val isWaveQueue: StateFlow<Boolean> =
        playerController.state
            .map { it.items.isNotEmpty() && it.items.map { track -> track.id } == waveQueueIds }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Играет ли сейчас именно волна. */
    val playing: StateFlow<Boolean> =
        playerController.state
            .map { it.items.isNotEmpty() && it.items.map { track -> track.id } == waveQueueIds && it.isPlaying }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private fun isOurQueue(items: List<PlaybackTrack>): Boolean = items.isNotEmpty() && items.map { it.id } == waveQueueIds
    private val artistCache = mutableMapOf<String, List<PlaybackTrack>>()

    init {
        refresh()
    }

    /** Перечитать избранное и жанры (в том числе по pull-to-refresh главной). */
    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val cached =
                runCatching {
                    musicCache.cachedTracks().first().filter { it.starred }.map { it.toSong() }
                }.getOrDefault(emptyList())
            val fromServer = runCatching { catalog.getStarred2().song }.getOrNull()
            starred = fromServer ?: cached
            val genres = if (fromServer != null) WaveQueue.topGenres(fromServer) else emptyList()
            val genre = _state.value.selectedGenre?.takeIf { it in genres }
            _state.update {
                it.copy(
                    loading = false,
                    offline = fromServer == null,
                    genres = genres,
                    selectedGenre = genre,
                )
            }
        }
    }

    /**
     * Тап по карточке: запустить волну, поставить на паузу или продолжить.
     * Если сейчас играет другая музыка — её не трогаем, строим свою очередь.
     */
    fun toggle() {
        when {
            // Настройки изменились во время игры — перезапускаем волну с ними
            hasPendingChanges(_state.value) -> play()

            playing.value -> playerController.pause()

            isOurQueue(playerController.state.value.items) -> playerController.togglePlayPause()

            else -> play()
        }
    }

    /** Выбрать пресет — только настройка; запуск по кнопке или тапу по карточке. */
    fun selectPreset(preset: WavePreset) {
        _state.update { it.copy(selectedPreset = preset) }
    }

    /** Выбрать жанр (null — все) — только настройка, без перезапуска плеера. */
    fun selectGenre(genre: String?) {
        _state.update { it.copy(selectedGenre = genre) }
    }

    private fun play() {
        playJob?.cancel()
        playJob =
            viewModelScope.launch {
                _state.update { it.copy(loading = true, error = null) }
                val current = _state.value
                val songs = WaveQueue.byGenre(starred, current.selectedGenre)
                val queue =
                    runCatching {
                        buildQueue(current.selectedPreset, songs, current.offline, current.selectedGenre)
                    }.onFailure { Log.w("SubiWave", "Очередь волны: ${it.message}") }.getOrNull()
                if (queue.isNullOrEmpty()) {
                    _state.update {
                        it.copy(loading = false, error = context.getString(R.string.wave_no_tracks))
                    }
                    return@launch
                }
                waveQueueIds = queue.map { it.id }
                playerController.play(queue)
                _state.update {
                    it.copy(
                        loading = false,
                        activePreset = current.selectedPreset,
                        activeGenre = current.selectedGenre,
                    )
                }
            }
    }

    private suspend fun buildQueue(
        preset: WavePreset,
        songs: List<Song>,
        offline: Boolean,
        genre: String?,
    ): List<PlaybackTrack> = when (preset) {
        WavePreset.FAVORITES -> WaveQueue.favorites(songs)

        WavePreset.RANDOM_ARTIST -> {
            val artist = randomArtist(songs)
            val own = songs.filter { it.artist.equals(artist, ignoreCase = true) }
            WaveQueue.mix(own, if (artist == null || offline) emptyList() else topFor(artist, 20))
        }

        WavePreset.MIX -> {
            val artists = artists(songs).shuffled().take(3)
            val popular = if (offline) emptyList() else artists.flatMap { topFor(it, 10) }
            WaveQueue.mix(songs, popular)
        }

        WavePreset.THREE_PLUS_ONE -> {
            val groups = (songs.size + WaveQueue.GROUP_SIZE - 1) / WaveQueue.GROUP_SIZE
            val fresh =
                if (offline) {
                    emptyList()
                } else {
                    runCatching {
                        catalog.getRandomSongs(size = groups, genre = genre).song.map { it.toPlaybackTrack() }
                    }.getOrDefault(emptyList())
                }
            WaveQueue.threePlusOne(songs, fresh)
        }
    }

    private fun artists(songs: List<Song>): List<String> = songs.mapNotNull { it.artist?.trim()?.takeIf(String::isNotBlank) }.distinct()

    private fun randomArtist(songs: List<Song>): String? = artists(songs).shuffled().firstOrNull()

    /** Популярные треки исполнителя; ответ кэшируется на время жизни экрана. */
    private suspend fun topFor(
        artist: String,
        count: Int,
    ): List<PlaybackTrack> = artistCache[artist]
        ?: runCatching { catalog.getTopSongs(artist, count).song.map { it.toPlaybackTrack() } }
            .getOrDefault(emptyList())
            .also { artistCache[artist] = it }

    private fun PlaybackTrack.toSong() = Song(
        id = id,
        title = title,
        album = album,
        artist = artist,
        coverArt = coverArt,
        duration = durationSec,
        starred = if (starred) "1" else null,
    )
}
