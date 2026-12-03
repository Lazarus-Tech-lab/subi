package ru.lazarus.subi.feature.player

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.model.PlayerState
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.domain.repository.PlayerExtrasRepository
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.LyricsLine
import javax.inject.Inject

/** Состояние текста песни в плеере (только по требованию). */
data class LyricsUiState(
    val loading: Boolean = false,
    val lines: List<LyricsLine> = emptyList(),
    val plain: String? = null,
    val error: String? = null,
)

/** Состояние подбора похожих треков (getSimilarSongs2, docs/UX.md §1.3). */
data class SimilarUiState(
    val loading: Boolean = false,
    /** Ресурс сообщения об ошибке подбора; null — ошибки нет. */
    @StringRes val errorRes: Int? = null,
)

/** Сколько похожих треков запрашиваем у сервера — «небольшая» очередь. */
private const val SIMILAR_COUNT = 20

/**
 * Фасад плеера для Compose (docs/ARCHITECTURE.md §4.2).
 *
 * Хранит состояния не сама: делегирует [PlayerController] — состоянию
 * плеера принадлежит процесс, а не экран. Здесь только типизированные
 * команды и поток [state] для мини-плеера/полноэкранного плеера/очереди.
 */
@HiltViewModel
class PlayerViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val controller: PlayerController,
    private val musicCache: MusicCacheRepository,
    private val extras: PlayerExtrasRepository,
) : ViewModel() {
    /** Глобальное состояние плеера. */
    val state: StateFlow<PlayerState> = controller.state

    /** id скачанных треков — чтобы меню плеера знает, что показывать. */
    val cachedIds: StateFlow<Set<String>> =
        musicCache
            .cachedTracks()
            .map { tracks -> tracks.map { it.id }.toSet() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _lyrics = MutableStateFlow(LyricsUiState())
    val lyrics: StateFlow<LyricsUiState> = _lyrics.asStateFlow()
    private var lyricsForTrackId: String? = null

    private val _similar = MutableStateFlow(SimilarUiState())
    val similar: StateFlow<SimilarUiState> = _similar.asStateFlow()

    /**
     * Загрузить текст текущего трека (OpenSubsonic → обычный getLyrics).
     * Вызывается только по запросу пользователя из плеера.
     */
    fun loadLyrics() {
        val track = state.value.current ?: return
        if (lyricsForTrackId == track.id) return
        lyricsForTrackId = track.id
        _lyrics.value = LyricsUiState(loading = true)
        viewModelScope.launch {
            val result =
                runCatching {
                    // OpenSubsonic может отсутствовать на стороннем сервере —
                    // ошибку этого вызова не считаем фатальной
                    val structured =
                        runCatching { extras.getLyricsBySongId(track.id) }
                            .getOrNull()
                            ?.structuredLyrics
                            ?.firstOrNull { it.line.isNotEmpty() }
                    when {
                        structured != null -> {
                            LyricsUiState(lines = structured.line)
                        }

                        else -> {
                            val text =
                                runCatching { extras.getLyrics(track.artist, track.title) }
                                    .getOrNull()
                                    ?.value
                            if (text.isNullOrBlank()) {
                                LyricsUiState(error = context.getString(R.string.player_lyrics_not_found))
                            } else {
                                LyricsUiState(plain = text)
                            }
                        }
                    }
                }.getOrElse { error ->
                    android.util.Log.w("SubiLyrics", "Не удалось загрузить текст: ${error.message}")
                    LyricsUiState(error = error.message ?: context.getString(R.string.player_lyrics_error))
                }
            // Не перезаписываем результат, если за время запроса сменился трек
            if (state.value.current?.id == track.id) _lyrics.value = result
        }
    }

    init {
        // Подключаемся сразу: если сервис уже играет — восстанавливаем UI
        controller.connect()
        // Ошибка/загрузка подбора живёт только до смены трека
        viewModelScope.launch {
            state.map { it.current?.id }.distinctUntilChanged().collect {
                _similar.value = SimilarUiState()
            }
        }
    }

    /**
     * Добавить похожие треки [SIMILAR_COUNT] штук после текущего.
     *
     * Текущий трек не прерывается: всё, что идёт после него в очереди,
     * заменяется на похожие (getSimilarSongs2). Сервер отдаёт до
     * [SIMILAR_COUNT] треков, сам текущий из них исключается. Ошибка
     * подбора не роняет плеер — только показывается под рядом кнопок.
     */
    fun playSimilar() {
        val track = state.value.current ?: return
        if (_similar.value.loading) return
        _similar.value = SimilarUiState(loading = true)
        viewModelScope.launch {
            val result =
                runCatching {
                    // ID3-версия основная, но некоторые серверы отдают только getSimilarSongs
                    val songs =
                        runCatching { extras.getSimilarSongs2(track.id, SIMILAR_COUNT) }
                            .getOrNull()
                            ?.song
                            ?.takeIf { it.isNotEmpty() }
                            ?: extras.getSimilarSongs(track.id, SIMILAR_COUNT).song
                    songs.map { it.toPlaybackTrack() }.filter { it.id != track.id }
                }
            // За время запроса трек мог смениться — подбор уже неактуален
            if (state.value.current?.id != track.id) return@launch
            val similarTracks = result.getOrNull()
            when {
                result.isFailure -> {
                    android.util.Log.w(
                        "SubiPlayer",
                        "Не удалось подобрать похожие треки: ${result.exceptionOrNull()?.message}",
                    )
                    _similar.value = SimilarUiState(errorRes = R.string.player_similar_error)
                }

                similarTracks.isNullOrEmpty() -> {
                    _similar.value = SimilarUiState(errorRes = R.string.player_similar_empty)
                }

                else -> {
                    _similar.value = SimilarUiState()
                    // Текущий трек не прерываем: похожие встают после него
                    controller.replaceAfterCurrent(similarTracks)
                }
            }
        }
    }

    fun play(
        tracks: List<PlaybackTrack>,
        startIndex: Int = 0,
    ) = controller.play(tracks, startIndex)

    fun togglePlayPause() = controller.togglePlayPause()

    fun pause() = controller.pause()

    fun next() = controller.next()

    fun previous() = controller.previous()

    fun seekTo(positionMs: Long) = controller.seekTo(positionMs)

    fun jumpTo(index: Int) = controller.jumpTo(index)

    fun setShuffle(enabled: Boolean) = controller.setShuffle(enabled)

    fun cycleRepeat() = controller.cycleRepeat()

    fun setSpeed(speed: Float) = controller.setSpeed(speed)

    fun setSleepTimer(durationMs: Long) = controller.setSleepTimer(durationMs)

    fun cancelSleepTimer() = controller.cancelSleepTimer()

    fun removeAt(index: Int) = controller.removeAt(index)

    fun insertAt(
        index: Int,
        track: PlaybackTrack,
    ) = controller.insertAt(index, track)

    fun clear() = controller.clear()

    fun toggleFavorite() = controller.toggleFavorite()

    /** Подписанный URL обложки трека (для очереди и мини-плеера). */
    fun artworkUrl(coverArtId: String?): String? = controller.artworkUrl(coverArtId)

    /** Скачать текущий трек в офлайн-кэш (docs/PLAN.md, фаза 6). */
    fun downloadCurrent() {
        val track = state.value.current ?: return
        viewModelScope.launch { runCatching { musicCache.download(track) } }
    }

    /** Удалить текущий трек из офлайн-кэша. */
    fun removeDownloadCurrent() {
        val id = state.value.current?.id ?: return
        viewModelScope.launch { runCatching { musicCache.remove(id) } }
    }
}
