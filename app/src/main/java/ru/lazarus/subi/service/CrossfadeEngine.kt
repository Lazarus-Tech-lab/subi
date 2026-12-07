package ru.lazarus.subi.service

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.lazarus.subi.core.util.AudioExtractors
import ru.lazarus.subi.domain.model.EXTRA_CROSSFADE_MS
import ru.lazarus.subi.domain.model.crossfadeContinuationMs
import ru.lazarus.subi.domain.model.crossfadeMs

/**
 * Локальный плавный переход между треками.
 *
 * Media3 (как и Navidrome/Subsonic API) не умеет crossfade из коробки, поэтому
 * держим второй `ExoPlayer` без аудиофокуса. Он заблаговременно готовит следующий
 * трек, затем за выбранное время плавно заменяет звук основного плеера. На
 * автоматической смене трека основной догоняется до позиции второго и забирает
 * звук обратно — слушатель слышит непрерывный звук, а сессия, уведомление и
 * очередь остаются на основном плеере.
 *
 * Ручной пропуск, пауза и перемотка отменяют переход.
 */
@Suppress("TooManyFunctions")
internal class CrossfadeEngine(
    private val context: Context,
    private val mainPlayer: ExoPlayer,
    private val dataSourceFactory: CacheDataSource.Factory,
    private val scope: CoroutineScope,
) {
    private var fadePlayer: ExoPlayer? = null
    private var ticker: Job? = null
    private var handoffJob: Job? = null
    private var state = State.IDLE
    private var fadeMs = 0
    private var fadeItemId: String? = null
    private var lastMediaId: String? = null
    private var startedAt = 0L

    private enum class State { IDLE, PREPARING, FADING, HANDOFF }

    /** Второй плеер должен успеть буферизовать трек до начала затухания. */
    private val prepareLeadMs = 3_000L

    /** Подмена громкостей после выравнивания позиции (мс). */
    private val handoffMs = 150L

    /** Задержка перед seek: даём ExoPlayer завершить автоматический переход. */
    private val seekDelayMs = 100L

    fun start() {
        if (ticker?.isActive == true) return
        ticker =
            scope.launch {
                while (isActive) {
                    runCatching { tick() }.onFailure { log("tick error: ${it.message}") }
                    delay(if (state == State.FADING || state == State.HANDOFF) 50L else 250L)
                }
            }
    }

    fun release() {
        ticker?.cancel()
        handoffJob?.cancel()
        mainPlayer.removeListener(mainListener)
        mainPlayer.volume = 1f
        fadePlayer?.release()
        fadePlayer = null
        fadeItemId = null
        state = State.IDLE
    }

    private fun tick() {
        when (state) {
            State.IDLE -> maybePrepare()
            State.PREPARING -> checkFadeStart()
            State.FADING -> updateRamp()
            State.HANDOFF -> Unit
        }
    }

    /** Заранее запускаем следующий трек в неслышимом плеере. */
    private fun maybePrepare() {
        val player = mainPlayer
        val fade = playableFadeMs(player)
        val next = fade?.let { nextMediaItem(player) }
        if (fade == null || next == null) return

        val remaining = player.duration - player.currentPosition
        if (remaining <= 0 || remaining > fade + prepareLeadMs) return

        val secondary = obtainFadePlayer()
        fadeMs = fade
        fadeItemId = next.mediaId
        state = State.PREPARING
        log(
            "PREPARING fadeMs=$fade remaining=${remaining}ms duration=${player.duration} " +
                "pos=${player.currentPosition} next=${next.mediaId}",
        )
        secondary.apply {
            playWhenReady = false
            volume = 0f
            setMediaItem(next)
            prepare()
            playWhenReady = true
        }
    }

    /** Когда до конца осталось [fadeMs], обнуляем позицию второго и начинаем переход. */
    private fun checkFadeStart() {
        val player = mainPlayer
        val fade = playableFadeMs(player)
        val secondary = fadePlayer
        if (fade == null || secondary == null) {
            cancelFade("checkFadeStart: fade=$fade secondary=${secondary != null}")
            return
        }
        val nextId = nextMediaItem(player)?.mediaId
        if (nextId != fadeItemId) {
            cancelFade("checkFadeStart: nextId=$nextId != fadeItemId=$fadeItemId")
            return
        }
        val remaining = player.duration - player.currentPosition
        when {
            remaining <= 0 -> cancelFade("checkFadeStart: remaining=$remaining <= 0")

            remaining <= fade -> {
                secondary.seekTo(0L)
                state = State.FADING
                startedAt = SystemClock.elapsedRealtime()
                log(
                    "FADING start remaining=${remaining}ms fadeMs=$fadeMs " +
                        "secondaryPos=${secondary.currentPosition} secondaryPlaying=${secondary.isPlaying} " +
                        "secondaryState=${secondary.playbackState}",
                )
                updateRamp()
            }
        }
    }

    /** Длительность перехода, если переход возможен сейчас. */
    private fun playableFadeMs(player: ExoPlayer): Int? {
        val rawExtras = player.currentMediaItem?.mediaMetadata?.extras
        val rawCrossfade = rawExtras?.getInt(EXTRA_CROSSFADE_MS, -1) ?: -1
        val result = computeFadeMs(player)
        if (result == null && player.isPlaying) {
            log(
                "no fade: playing=${player.isPlaying} pwr=${player.playWhenReady} " +
                    "repeat=${player.repeatMode} crossfadeMs=${player.currentMediaItem?.crossfadeMs()} " +
                    "rawExtra=$rawCrossfade extras=${rawExtras?.keySet()?.joinToString()} " +
                    "duration=${player.duration} id=${player.currentMediaItem?.mediaId}",
            )
        }
        return result
    }

    private fun computeFadeMs(player: ExoPlayer): Int? = player
        .takeIf { it.isPlaying && it.playWhenReady && it.repeatMode != Player.REPEAT_MODE_ONE }
        ?.currentMediaItem
        ?.crossfadeMs()
        ?.takeIf { it > 0 }
        ?.let { configured ->
            val duration = player.duration
            if (duration == C.TIME_UNSET || duration <= 0) {
                null
            } else {
                // Короткий трек не должен целиком исчезнуть в переходе
                val effective = minOf(configured, (duration / 2).toInt())
                effective.takeIf { it >= 500 }
            }
        }

    /** Следующий в таймлайне трек (с учётом повтора). */
    private fun nextMediaItem(player: ExoPlayer): MediaItem? {
        val timeline = player.currentTimeline
        val nextIndex = player.nextMediaItemIndex
        val window = Timeline.Window()
        return if (nextIndex == C.INDEX_UNSET || nextIndex >= timeline.windowCount) {
            null
        } else {
            timeline
                .getWindow(nextIndex, window)
                .mediaItem
                .takeIf { !window.isPlaceholder && it.mediaId.isNotBlank() }
        }
    }

    /** Второй плеер создаём лениво и только когда переход действительно нужен. */
    private fun obtainFadePlayer(): ExoPlayer {
        fadePlayer?.let { return it }
        val player =
            ExoPlayer
                .Builder(context)
                .setMediaSourceFactory(
                    DefaultMediaSourceFactory(dataSourceFactory, AudioExtractors.factory()),
                )
                // Второй плеер не должен забирать аудиофокус у основного
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    false,
                ).setHandleAudioBecomingNoisy(false)
                .build()
        player.volume = 0f
        player.addListener(secondaryListener)
        fadePlayer = player
        log("secondary created")
        return player
    }

    private val secondaryListener =
        object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                log("secondary playbackState=$playbackState")
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                log("secondary isPlaying=$isPlaying")
            }

            override fun onPlayerError(error: PlaybackException) {
                log("secondary ERROR ${error.errorCodeName} ${error.message}")
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                log("secondary discontinuity reason=$reason newPos=${newPosition.positionMs}")
            }
        }

    /** Линейная громкость: сумма коэффициентов равна 1 — без клиппинга. */
    private fun updateRamp() {
        val secondary = fadePlayer ?: return
        val progress =
            ((SystemClock.elapsedRealtime() - startedAt).toFloat() / fadeMs).coerceIn(0f, 1f)
        mainPlayer.volume = 1f - progress
        secondary.volume = progress
    }

    private val mainListener =
        object : Player.Listener {
            override fun onMediaItemTransition(
                mediaItem: MediaItem?,
                reason: Int,
            ) {
                log(
                    "onMediaItemTransition reason=$reason state=$state id=${mediaItem?.mediaId} " +
                        "fadeItemId=$fadeItemId mainPos=${mainPlayer.currentPosition}",
                )
                if (state == State.HANDOFF) return
                // Пропуск overlap делаем на ЛЮБОЙ автоматической смене трека,
                // когда у очереди включён переход — состояние движка может быть
                // IDLE/PREPARING (переход не успел подготовиться), но начинать
                // следующий трек с нуля всё равно нельзя. Первый трек очереди
                // не трогаем: у него ещё нет предыдущего.
                val previousId = lastMediaId
                lastMediaId = mediaItem?.mediaId
                val configured = mediaItem?.crossfadeMs() ?: 0
                val advanced = previousId != null && previousId != mediaItem?.mediaId
                val hasFade = configured > 0 && mainPlayer.repeatMode != Player.REPEAT_MODE_ONE
                // У onMediaItemTransition свои константы (MEDIA_ITEM_TRANSITION_REASON_*),
                // а не DISCONTINUITY_REASON_*: авто-переход — это 1, а 0 — REPEAT
                val autoAdvance = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                if (autoAdvance && advanced && hasFade) {
                    handoff(configured)
                } else {
                    cancelFade("onMediaItemTransition reason=$reason state=$state id=${mediaItem?.mediaId}")
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (state != State.HANDOFF && state != State.IDLE &&
                    reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                ) {
                    cancelFade("onPositionDiscontinuity reason=$reason")
                }
            }

            override fun onPlayWhenReadyChanged(
                playWhenReady: Boolean,
                reason: Int,
            ) {
                if (!playWhenReady && (state == State.PREPARING || state == State.FADING)) {
                    cancelFade("onPlayWhenReadyChanged pwr=false reason=$reason")
                }
            }
        }

    init {
        mainPlayer.addListener(mainListener)
    }

    /**
     * Основной плеер переключился на следующий трек: после завершения перехода
     * выравниваем позиции и за 150 мс возвращаем звук основному плееру.
     *
     * Позицию берём из длительности перехода, а не из второго плеера: он может
     * не успеть проиграть overlap из-за буферизации, и тогда трек начинался
     * заново с нуля. Теперь следующий трек всегда продолжается с позиции
     * «начало + длительность перехода».
     */
    private fun handoff(configuredFadeMs: Int) {
        val secondary = fadePlayer
        val wasFading = state == State.FADING
        if (configuredFadeMs > 0) fadeMs = configuredFadeMs
        val target = overlapPositionMs()
        state = State.HANDOFF
        log(
            "HANDOFF target=${target}ms configured=$configuredFadeMs fadeMs=$fadeMs wasFading=$wasFading " +
                "secondaryPos=${secondary?.currentPosition} secondaryPlaying=${secondary?.isPlaying} " +
                "mainPos=${mainPlayer.currentPosition} mainPlaying=${mainPlayer.isPlaying}",
        )
        // Звук основного плеера к этому моменту выключен рэмпом — двигаем
        // позицию сразу, не дожидаясь готовности следующего media period
        mainPlayer.seekTo(target)
        handoffJob?.cancel()
        handoffJob =
            scope.launch {
                delay(seekDelayMs)
                // ExoPlayer мог отложить seek до буферизации — повторяем,
                // пока трек всё ещё в начале
                for (attempt in 0 until 5) {
                    if (mainPlayer.currentPosition >= target / 2) break
                    mainPlayer.seekTo(target)
                    delay(seekDelayMs)
                }
                if (wasFading && secondary != null && secondary.isPlaying) {
                    mainPlayer.volume = 0f
                    secondary.volume = 1f

                    val start = SystemClock.elapsedRealtime()
                    while (isActive) {
                        val progress =
                            ((SystemClock.elapsedRealtime() - start).toFloat() / handoffMs).coerceIn(0f, 1f)
                        mainPlayer.volume = progress
                        secondary.volume = 1f - progress
                        if (progress >= 1f) break
                        delay(20L)
                    }
                    mainPlayer.volume = 1f
                    secondary.volume = 0f
                } else {
                    // Переход не прозвучал (второй плеер буферизовался/ошибся) —
                    // всё равно продолжаем с начала + overlap, без тишины
                    mainPlayer.volume = 1f
                    secondary?.volume = 0f
                }
                secondary?.run {
                    playWhenReady = false
                    stop()
                    clearMediaItems()
                }
                fadeItemId = null
                state = State.IDLE
                log("handoff done mainPos=${mainPlayer.currentPosition} mainVol=${mainPlayer.volume}")
            }
    }

    /** Позиция продолжения: не меньше перехода, но не дальше половины трека. */
    private fun overlapPositionMs(): Long {
        val nextDuration =
            fadePlayer?.duration?.takeIf { it != C.TIME_UNSET && it > 0 }
                ?: mainPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0 }
                ?: Long.MAX_VALUE
        return crossfadeContinuationMs(fadeMs, fadePlayer?.currentPosition ?: 0L, nextDuration)
    }

    /** Отменить незавершённый переход и вернуть громкость основного плеера. */
    private fun cancelFade(reason: String) {
        if (state != State.IDLE) log("cancelFade: $reason (was $state)")
        handoffJob?.cancel()
        handoffJob = null
        mainPlayer.volume = 1f
        fadePlayer?.run {
            playWhenReady = false
            volume = 0f
            stop()
            clearMediaItems()
        }
        fadeItemId = null
        state = State.IDLE
    }

    private fun log(message: String) {
        Log.d(TAG, message)
    }

    private companion object {
        const val TAG = "Crossfade"
    }
}
