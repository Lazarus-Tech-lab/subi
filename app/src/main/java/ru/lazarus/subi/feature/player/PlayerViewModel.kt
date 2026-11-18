package ru.lazarus.subi.feature.player

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.model.PlayerState
import ru.lazarus.subi.service.PlayerController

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
) : ViewModel() {

    /** Глобальное состояние плеера. */
    val state: StateFlow<PlayerState> = controller.state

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
}
