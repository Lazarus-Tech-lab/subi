package ru.lazarus.subi.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.model.PlayerState
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.LyricsLine

/** Состояние текста песни в плеере (только по требованию). */
data class LyricsUiState(
    val loading: Boolean = false,
    val lines: List<LyricsLine> = emptyList(),
    val plain: String? = null,
    val error: String? = null,
)

/**
 * Фасад плеера для Compose (docs/ARCHITECTURE.md §4.2).
 *
 * Хранит состояния не сама: делегирует [PlayerController] — состоянию
 * плеера принадлежит процесс, а не экран. Здесь только типизированные
 * команды и поток [state] для мини-плеера/полноэкранного плеера/очереди.
 */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val controller: PlayerController,
    private val musicCache: MusicCacheRepository,
    private val clientFactory: SubsonicClientFactory,
) : ViewModel() {

    /** Глобальное состояние плеера. */
    val state: StateFlow<PlayerState> = controller.state

    /** id скачанных треков — чтобы меню плеера знает, что показывать. */
    val cachedIds: StateFlow<Set<String>> = musicCache.cachedTracks()
        .map { tracks -> tracks.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _lyrics = MutableStateFlow(LyricsUiState())
    val lyrics: StateFlow<LyricsUiState> = _lyrics.asStateFlow()
    private var lyricsForTrackId: String? = null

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
            val result = runCatching {
                val client = clientFactory.get() ?: error("Нет активной сессии сервера")
                // OpenSubsonic может отсутствовать на стороннем сервере —
                // ошибку этого вызова не считаем фатальной
                val structured = runCatching { client.getLyricsBySongId(track.id) }
                    .getOrNull()
                    ?.structuredLyrics
                    ?.firstOrNull { it.line.isNotEmpty() }
                when {
                    structured != null -> LyricsUiState(lines = structured.line)
                    else -> {
                        val text = runCatching { client.getLyrics(track.artist, track.title) }
                            .getOrNull()?.value
                        if (text.isNullOrBlank()) {
                            LyricsUiState(error = "Текст не найден")
                        } else {
                            LyricsUiState(plain = text)
                        }
                    }
                }
            }.getOrElse { error ->
                android.util.Log.w("SubiLyrics", "Не удалось загрузить текст: ${error.message}")
                LyricsUiState(error = error.message ?: "Ошибка загрузки")
            }
            // Не перезаписываем результат, если за время запроса сменился трек
            if (state.value.current?.id == track.id) _lyrics.value = result
        }
    }

    init {
        // Подключаемся сразу: если сервис уже играет — восстанавливаем UI
        controller.connect()
    }

    fun play(tracks: List<PlaybackTrack>, startIndex: Int = 0) =
        controller.play(tracks, startIndex)

    fun togglePlayPause() = controller.togglePlayPause()

    fun next() = controller.next()

    fun previous() = controller.previous()

    fun seekTo(positionMs: Long) = controller.seekTo(positionMs)

    fun jumpTo(index: Int) = controller.jumpTo(index)

    fun setShuffle(enabled: Boolean) = controller.setShuffle(enabled)

    fun cycleRepeat() = controller.cycleRepeat()

    fun removeAt(index: Int) = controller.removeAt(index)

    fun insertAt(index: Int, track: PlaybackTrack) = controller.insertAt(index, track)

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
