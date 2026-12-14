package ru.lazarus.subi.service

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.data.image.CoverCache
import ru.lazarus.subi.data.prefs.CrossfadeStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.CrossfadeSource
import ru.lazarus.subi.domain.model.EXTRA_CROSSFADE_MS
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.model.PlayerState
import ru.lazarus.subi.domain.model.RepeatMode
import ru.lazarus.subi.domain.model.crossfadeMs
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.PlayerNotificationActions.EXTRA_LIKED
import ru.lazarus.subi.service.PlayerNotificationActions.EXTRA_LIKED_TRACK_ID
import ru.lazarus.subi.service.PlayerNotificationActions.EXTRA_STARRED
import ru.lazarus.subi.service.PlayerNotificationActions.EXTRA_STOPPED
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import androidx.media3.session.MediaController.Listener as ControllerListener

/** Период обновления позиции в UI (мс). */
private const val TICK_INTERVAL_MS = 500L

/** Размер обложки в MediaItem (px) — для нотификации и экрана плеера. */
private const val ARTWORK_SIZE = 600

/**
 * Контроллер плеера: единственная точка управления воспроизведением
 * (docs/ARCHITECTURE.md §4.2, docs/UX.md §1.2–1.4).
 *
 * Оборачивает `MediaController` Media3 и живёт столько же, сколько
 * процесс (Hilt `@Singleton`): очередь и состояние переживают переходы
 * между экранами. Состояние отдаётся наружу одним потоком [state];
 * мини-плеер, полноэкранный плеер, очередь и нотификация — только
 * подписчики.
 *
 * Всё взаимодействие с `MediaController` происходит на главном потоке
 * (диспетчер корутины [scope]), как того требует Media3.
 */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@Singleton
class PlayerController
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val clientFactory: SubsonicClientFactory,
    private val musicCache: MusicCacheRepository,
    private val coverArtResolver: CoverArtResolver,
    private val coverCache: CoverCache,
    private val crossfadeStore: CrossfadeStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlayerState())

    /** Глобальное состояние плеера (docs/ARCHITECTURE.md §4.2). */
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val connectMutex = Mutex()
    private var controller: MediaController? = null

    /**
     * Очередь в порядке timeline'а Media3. Индексы UI ([PlayerState.items],
     * [PlayerState.currentIndex]) всегда соответствуют индексам контроллера.
     */
    private var tracks: List<PlaybackTrack> = emptyList()

    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sleepDeadlineMs: Long? = null

    /** id трека, по которому уже отправлен scrobble-подтверждение. */
    private var scrobbledForId: String? = null

    // ─── Подключение ────────────────────────────────────────────────────────

    /**
     * Подключиться к [PlaybackService] (неблокирующе, из [PlayerViewModel]).
     *
     * Вызывается при старте UI: если сервис уже играет (например, процесс
     * приложения пересоздан), состояние восстановится из него.
     */
    fun connect() {
        scope.launch {
            runCatching { obtainController() }
        }
    }

    private suspend fun obtainController(): MediaController {
        controller?.let { return it }
        return connectMutex.withLock {
            controller?.let { return@withLock it }

            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val future =
                MediaController
                    .Builder(context, token)
                    .setListener(controllerListener)
                    .buildAsync()
            val connected =
                suspendCancellableCoroutine<MediaController> { cont ->
                    future.addListener(
                        {
                            try {
                                if (cont.isActive) cont.resume(future.get())
                            } catch (e: Exception) {
                                if (cont.isActive) cont.resumeWithException(e)
                            }
                        },
                        ContextCompat.getMainExecutor(context),
                    )
                    // Отмена до завершения — не оставляем сервис повисшим
                    cont.invokeOnCancellation { MediaController.releaseFuture(future) }
                }
            connected.addListener(playerListener)
            controller = connected
            _state.update { it.copy(connected = true) }
            startTicker()
            syncFrom(connected)
            connected
        }
    }

    // ─── Основные команды ───────────────────────────────────────────────────

    /**
     * Запустить воспроизведение новой очереди с трека [startIndex].
     *
     * @param newTracks очередь в порядке воспроизведения
     * @param startIndex индекс трека, с которого начать
     * @param source источник очереди: определяет длительность плавного перехода
     *   (глобальная, избранное, конкретный альбом или плейлист)
     */
    fun play(
        newTracks: List<PlaybackTrack>,
        startIndex: Int = 0,
        source: CrossfadeSource = CrossfadeSource.Global,
    ) {
        if (newTracks.isEmpty()) return
        scope.launch {
            val player = obtainController()
            // Настройка едет вместе с очередью: сервис читает её из MediaItem
            val fadeMs = crossfadeStore.durationMs(source)
            tracks = newTracks
            val items = newTracks.map { toMediaItem(it, fadeMs) }
            val index = startIndex.coerceIn(0, items.lastIndex)
            scrobbledForId = null
            player.setMediaItems(items, index, 0)
            player.prepare()
            player.play()
            syncFrom(player)
        }
    }

    fun togglePlayPause() = withController { it.playWhenReady = !it.playWhenReady }

    /** Поставить основной плеер на паузу (например, на время ленты сниппетов). */
    fun pause() = withController { it.playWhenReady = false }

    /**
     * Заменить всё, что идёт после текущего трека, на [newTracks].
     *
     * Текущий трек не прерывается: позиция и воспроизведение сохраняются,
     * очередь просто продолжается с первого трека из [newTracks]
     * (похожие треки из плеера, docs/UX.md §1.3). Если же сейчас ничего
     * не играет — очередь начинается с новой.
     */
    fun replaceAfterCurrent(newTracks: List<PlaybackTrack>) {
        if (newTracks.isEmpty()) return
        withControllerSuspend { player ->
            val index = player.currentMediaItemIndex
            if (index == C.INDEX_UNSET) {
                play(newTracks)
                return@withControllerSuspend
            }
            val items = newTracks.map { toMediaItem(it, player.currentCrossfadeMs()) }
            val tailStart = index + 1
            val count = player.mediaItemCount
            player.removeMediaItems(tailStart, count)
            player.addMediaItems(tailStart, items)
            tracks = tracks.take(tailStart) + newTracks
            syncFrom(player)
        }
    }

    fun next() = withController { player ->
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    /**
     * Поставить трек сразу после текущего, не очищая и не прерывая очередь.
     * Если плеер пуст — трек запускается как одиночная очередь.
     */
    fun playNext(track: PlaybackTrack) = withControllerSuspend { player ->
        val index = player.currentMediaItemIndex
        if (index == C.INDEX_UNSET) {
            play(listOf(track))
        } else {
            val position = index + 1
            player.addMediaItem(position, toMediaItem(track, player.currentCrossfadeMs()))
            tracks = tracks.toMutableList().apply { add(position.coerceIn(0, size), track) }
            syncFrom(player)
        }
    }

    fun previous() = withController { player ->
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
    }

    /** Перемотка в позицию (мс) — ползунок полноэкранного плеера. */
    fun seekTo(positionMs: Long) = withController { player ->
        val duration = player.duration
        val target = positionMs.coerceAtLeast(0)
        // Не выходим за конец трека: точность CBR-перемотки приблизительная
        player.seekTo(if (duration > 0) target.coerceAtMost(duration) else target)
    }

    /** Перейти к треку очереди по индексу (тап в экране очереди). */
    fun jumpTo(index: Int) = withController { it.seekTo(index, 0) }

    fun setShuffle(enabled: Boolean) = withController { it.shuffleModeEnabled = enabled }

    /** Циклическое переключение повтора: выкл → весь список → один трек. */
    fun cycleRepeat() = withController { player ->
        player.repeatMode =
            when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
    }

    /** Скорость воспроизведения (Media3 сам применит её к потоку). */
    fun setSpeed(speed: Float) = withController { it.setPlaybackSpeed(speed.coerceIn(0.5f, 2f)) }

    /**
     * Таймер сна: через [durationMs] ставим плеер на паузу. Оставшееся время
     * публикуется в [state] раз в секунду — UI показывает обратный отсчёт.
     */
    fun setSleepTimer(durationMs: Long) {
        sleepTimerJob?.cancel()
        val deadline = SystemClock.elapsedRealtime() + durationMs
        sleepDeadlineMs = deadline
        _state.update { it.copy(sleepTimerTotalMs = durationMs, sleepTimerRemainingMs = durationMs) }
        sleepTimerJob =
            scope.launch {
                var active = true
                while (isActive && active) {
                    delay(1_000L)
                    val remaining = (sleepDeadlineMs ?: 0L) - SystemClock.elapsedRealtime()
                    if (remaining <= 0L) {
                        pause()
                        sleepDeadlineMs = null
                        _state.update { it.copy(sleepTimerRemainingMs = null, sleepTimerTotalMs = null) }
                        active = false
                    } else {
                        _state.update { it.copy(sleepTimerRemainingMs = remaining) }
                    }
                }
            }
    }

    /** Выключить таймер сна, не останавливая воспроизведение. */
    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepDeadlineMs = null
        _state.update { it.copy(sleepTimerRemainingMs = null, sleepTimerTotalMs = null) }
    }

    /** Убрать трек из очереди (свайп в экране очереди). */
    fun removeAt(index: Int) = withController { player ->
        if (index in 0 until player.mediaItemCount) {
            player.removeMediaItem(index)
            tracks = tracks.filterIndexed { i, _ -> i != index }
            syncFrom(player)
        }
    }

    /**
     * Вернуть удалённый трек на прежнюю позицию (отмена в snackbar,
     * docs/UX.md §1.4).
     */
    fun insertAt(
        index: Int,
        track: PlaybackTrack,
    ) = withControllerSuspend { player ->
        val position = index.coerceIn(0, player.mediaItemCount)
        player.addMediaItem(position, toMediaItem(track, player.currentCrossfadeMs()))
        tracks = tracks.toMutableList().apply { add(position.coerceIn(0, size), track) }
        syncFrom(player)
    }

    /** Очистить очередь. */
    fun clear() = withController { player ->
        cancelSleepTimer()
        player.stop()
        player.clearMediaItems()
        tracks = emptyList()
        scrobbledForId = null
        syncFrom(player)
    }

    /**
     * Поставить/снять «звезду» с текущего трека (docs/UX.md §1.3).
     *
     * Запрос идёт на сервер, затем локальное состояние обновляется —
     * UI сразу реагирует, ошибку пока логируем.
     */
    fun toggleFavorite() {
        val current = _state.value.current ?: return
        val starred = current.starred
        scope.launch(Dispatchers.IO) {
            val client = clientFactory.get() ?: return@launch
            try {
                if (starred) {
                    client.unstar(ids = listOf(current.id))
                } else {
                    client.star(ids = listOf(current.id))
                }
                tracks = tracks.map { if (it.id == current.id) it.copy(starred = !starred) else it }
                musicCache.setTrackStarred(current.id, !starred)
                _state.update { it.copy(items = tracks) }
            } catch (e: Exception) {
                // Не роняем плеер: звезда вернётся при следующем обновлении
                android.util.Log.w(TAG, "Не удалось изменить избранное: ${e.message}")
            }
        }
    }

    /**
     * URL обложки для Coil — для очереди и других мест, где нужна картинка
     * по `coverArt`-идентификатору. Неподписанный: это стабильный кэш-ключ,
     * авторизацию добавляет `SubsonicCoverArtFetcher`.
     *
     * @return `null`, если обложки или сессии нет.
     */
    fun artworkUrl(coverArtId: String?): String? = coverArtResolver.model(coverArtId, ARTWORK_SIZE)

    // ─── Внутреннее ─────────────────────────────────────────────────────────

    /** Выполнить команду, подключившись к сервису при необходимости. */
    private fun withController(block: (MediaController) -> Unit) {
        scope.launch {
            runCatching { block(obtainController()) }
        }
    }

    /** Как [withController], но команда сама может приостанавливаться (кэш трека). */
    private fun withControllerSuspend(block: suspend (MediaController) -> Unit) {
        scope.launch {
            runCatching { block(obtainController()) }
        }
    }

    /** Длительность перехода текущей очереди — для добавляемых в неё треков. */
    private fun Player.currentCrossfadeMs(): Int = currentMediaItem?.crossfadeMs() ?: 0

    private suspend fun toMediaItem(
        track: PlaybackTrack,
        crossfadeMs: Int,
    ): MediaItem {
        // Обложку докачиваем в фоне и не ждём: без сети ensure висит на
        // 15-секундном таймауте OkHttp, и старт воспроизведения из кэша
        // откладывается на десятки секунд. Локальная копия (если есть)
        // и так ляжет в artworkUri ниже.
        if (coverCache.localFile(track.coverArt) == null) {
            scope.launch { coverArtResolver.ensure(track.coverArt, ARTWORK_SIZE) }
        }
        return MediaItem
            .Builder()
            .setMediaId(track.id)
            // Скачанный трек играем с диска — работает без сети (docs/PLAN.md, фаза 6)
            .setUri(musicCache.localUri(track.id) ?: clientFactory.streamUrl(track.id))
            .setMediaMetadata(
                MediaMetadata
                    .Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    // Для скачанного трека обложка лежит на диске — она нужна
                    // в уведомлении и на экране блокировки без сети
                    .setArtworkUri(
                        coverArtResolver
                            .model(track.coverArt, ARTWORK_SIZE)
                            ?.let(android.net.Uri::parse),
                    )
                    // Звезда — для сердца в нотификации, длительность перехода —
                    // для сервиса: она привязана к очереди, а не к одному треку
                    .setExtras(
                        Bundle().apply {
                            putBoolean(EXTRA_STARRED, track.starred)
                            putInt(EXTRA_CROSSFADE_MS, crossfadeMs)
                        },
                    )
                    .build(),
            ).build()
    }

    /** Скопировать состояние контроллера в [PlayerState]. */
    private fun syncFrom(player: Player) {
        val index = player.currentMediaItemIndex
        val duration =
            player.duration
                .takeIf { it != C.TIME_UNSET && it > 0 }
                ?: tracks.getOrNull(index)?.durationSec?.times(1000L)
                ?: -1L

        _state.update {
            it.copy(
                items = tracks,
                currentIndex = index,
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0),
                durationMs = duration,
                shuffle = player.shuffleModeEnabled,
                repeatMode =
                when (player.repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                    else -> RepeatMode.OFF
                },
                connected = true,
                currentArtwork =
                player.currentMediaItem
                    ?.mediaMetadata
                    ?.artworkUri
                    ?.toString(),
                speed = player.playbackParameters.speed,
            )
        }
    }

    private val playerListener =
        object : Player.Listener {
            override fun onEvents(
                player: Player,
                events: Player.Events,
            ) {
                syncFrom(player)
            }

            override fun onMediaItemTransition(
                mediaItem: MediaItem?,
                reason: Int,
            ) {
                // Сменился трек: новый «сейчас играет» + сброс отметки scrobble
                scrobbledForId = null
                val id = mediaItem?.mediaId ?: return
                if (controller?.playWhenReady == true) {
                    scrobble(id, submission = false)
                }
            }
        }

    private val controllerListener =
        object : ControllerListener {
            override fun onDisconnected(controller: MediaController) {
                if (this@PlayerController.controller === controller) {
                    this@PlayerController.controller = null
                    tickerJob?.cancel()
                    tickerJob = null
                    cancelSleepTimer()
                    _state.update { it.copy(connected = false) }
                }
            }

            /** Состояние из нотификации (лайк/стоп) синхронизируем обратно в UI. */
            override fun onExtrasChanged(
                controller: MediaController,
                extras: Bundle,
            ) {
                super.onExtrasChanged(controller, extras)
                if (extras.getBoolean(EXTRA_STOPPED, false)) {
                    tracks = emptyList()
                    scrobbledForId = null
                    _state.update { it.copy(items = tracks, currentIndex = -1) }
                    return
                }
                val id = extras.getString(EXTRA_LIKED_TRACK_ID) ?: return
                val liked = extras.getBoolean(EXTRA_LIKED, false)
                if (tracks.none { it.id == id && it.starred != liked }) return
                tracks = tracks.map { if (it.id == id) it.copy(starred = liked) else it }
                _state.update { it.copy(items = tracks) }
            }
        }

    /**
     * Тикер позиции: обновляет прогресс для UI и шлёт scrobble
     * на 50% трека (docs/UX.md §1.3, docs/subsonic-api.md — scrobble).
     */
    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob =
            scope.launch {
                while (isActive) {
                    val player = controller ?: break
                    if (player.isPlaying) {
                        val position = player.currentPosition
                        val duration =
                            player.duration
                                .takeIf { it != C.TIME_UNSET && it > 0 }
                                ?: tracks.getOrNull(player.currentMediaItemIndex)?.durationSec?.times(1000L)
                                ?: -1L
                        _state.update { it.copy(positionMs = position.coerceAtLeast(0), durationMs = duration) }

                        val id = player.currentMediaItem?.mediaId
                        if (id != null && scrobbledForId != id &&
                            duration > 0 && position * 2 >= duration
                        ) {
                            scrobbledForId = id
                            scrobble(id, submission = true)
                        }
                    }
                    delay(TICK_INTERVAL_MS)
                }
            }
    }

    /**
     * Отправить скроббл на сервер (fire-and-forget).
     *
     * @param submission `false` — «сейчас играет», `true` — подтверждение
     *   прослушивания (половина трека).
     */
    private fun scrobble(
        id: String,
        submission: Boolean,
    ) {
        scope.launch(Dispatchers.IO) {
            val client = clientFactory.get() ?: return@launch
            try {
                client.scrobble(ids = listOf(id), submission = submission)
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Scrobble ($submission) не отправлен: ${e.message}")
            }
        }
    }

    private companion object {
        const val TAG = "SubiPlayer"
    }
}
