package ru.lazarus.subi.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ConnectionResult
import androidx.media3.session.MediaSession.ControllerInfo
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ru.lazarus.subi.MainActivity
import ru.lazarus.subi.R
import ru.lazarus.subi.core.util.AudioExtractors
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.PlayerNotificationActions.EXTRA_LIKED
import ru.lazarus.subi.service.PlayerNotificationActions.EXTRA_LIKED_TRACK_ID
import ru.lazarus.subi.service.PlayerNotificationActions.EXTRA_STARRED
import ru.lazarus.subi.service.PlayerNotificationActions.EXTRA_STOPPED
import ru.lazarus.subi.service.PlayerNotificationActions.LIKE
import ru.lazarus.subi.service.PlayerNotificationActions.STOP
import javax.inject.Inject

/**
 * Фоновый сервис воспроизведения (docs/PLAN.md Фаза 3, docs/ARCHITECTURE.md §4.2).
 *
 * Владелец [ExoPlayer] и [MediaSession]: нотификация в шторке, кнопки на
 * экране блокировки и в Bluetooth-кнопках обслуживает Media3-сессия.
 * UI общается с сервисом через `MediaController` ([PlayerController]).
 *
 * Управление очередью/состоянием происходит только на стороне сервиса;
 * клиент (приложение) подключается заново при каждом открытии.
 */
@AndroidEntryPoint
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    /** Плавный переход: работает на главном потоке, как и сам ExoPlayer. */
    private val playbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var crossfadeEngine: CrossfadeEngine? = null

    /** Кэш аудиопотока: прослушанное не скачивается повторно. */
    @Inject
    lateinit var cacheDataSourceFactory: CacheDataSource.Factory

    /** Для лайка из нотификации: ставим/снимаем звезду на сервере. */
    @Inject
    lateinit var clientFactory: SubsonicClientFactory

    @Inject
    lateinit var musicCache: MusicCacheRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Состояние «нравится» текущего трека — для иконки сердца в нотификации. */
    @Volatile
    private var likedTrackId: String? = null

    @Volatile
    private var liked = false

    override fun onCreate() {
        super.onCreate()

        val player =
            ExoPlayer
                .Builder(this)
                // Кэш потока (docs/PLAN.md, фаза 6): SimpleCache + сеть как upstream
                // + экстракторы с перемоткой ADTS/VBR-MP3 (см. AudioExtractors)
                .setMediaSourceFactory(
                    DefaultMediaSourceFactory(cacheDataSourceFactory, AudioExtractors.factory()),
                )
                // Наушники/гарнитура вытащены — ставим на паузу (docs/UX.md §1.3)
                .setHandleAudioBecomingNoisy(true)
                // Фокус аудио: звонок/другое приложение забирает фокус — ставим на
                // паузу, а по окончании возобновляем (docs/UX.md §1.3)
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    // handleAudioFocus =
                    true,
                ).build()

        player.addListener(
            object : Player.Listener {
                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    likedTrackId = mediaItem?.mediaId
                    liked = mediaItem
                        ?.mediaMetadata
                        ?.extras
                        ?.getBoolean(EXTRA_STARRED, false) ?: false
                    refreshNotificationButtons()
                    publishSessionExtras(stopped = false)
                }
            },
        )

        crossfadeEngine =
            CrossfadeEngine(this, player, cacheDataSourceFactory, playbackScope).also { it.start() }

        mediaSession =
            MediaSession
                .Builder(this, player)
                .setSessionActivity(pendingIntent())
                .setCallback(sessionCallback)
                // Compact view: prev / play-pause / next. В развёрнутом виде
                // справа добавляются ♥ и ✕
                .setMediaButtonPreferences(notificationButtons())
                .build()
    }

    override fun onGetSession(controllerInfo: ControllerInfo): MediaSession? = mediaSession

    private val sessionCallback =
        object : MediaSession.Callback {
            override fun onConnectAsync(
                session: MediaSession,
                controller: ControllerInfo,
            ): ListenableFuture<ConnectionResult> {
                val commands =
                    SessionCommands
                        .Builder()
                        .addSessionCommands(ConnectionResult.DEFAULT_SESSION_COMMANDS.commands)
                        .add(SessionCommand(LIKE, Bundle.EMPTY))
                        .add(SessionCommand(STOP, Bundle.EMPTY))
                        .build()
                return Futures.immediateFuture(
                    ConnectionResult
                        .AcceptedResultBuilder(session, controller)
                        .setAvailableSessionCommands(commands)
                        .build(),
                )
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    LIKE -> onLikeCommand()
                    STOP -> onStopCommand()
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

    /** Сердце в нотификации: тот же star/unstar, что и в приложении. */
    private fun onLikeCommand() {
        val id = likedTrackId ?: return
        val wasLiked = liked
        scope.launch {
            runCatching {
                val client =
                    clientFactory.get()
                        ?: error("Нет активной сессии сервера")
                if (wasLiked) {
                    client.unstar(ids = listOf(id))
                } else {
                    client.star(ids = listOf(id))
                }
                musicCache.setTrackStarred(id, !wasLiked)
                liked = !wasLiked
                refreshNotificationButtons()
                publishSessionExtras(stopped = false)
            }.onFailure { error ->
                Log.w(TAG, "Не удалось изменить избранное из нотификации: ${error.message}")
            }
        }
    }

    /** Крестик в нотификации: остановить трек и убрать плеер. */
    private fun onStopCommand() {
        mediaSession?.player?.run {
            stop()
            clearMediaItems()
        }
        publishSessionExtras(stopped = true)
        stopSelf()
    }

    /** prev / play-pause / next (compact) + like / stop (overflow, справа). */
    private fun notificationButtons(): List<CommandButton> = listOf(
        CommandButton
            .Builder(CommandButton.ICON_PREVIOUS)
            .setPlayerCommand(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .setDisplayName(getString(R.string.player_previous))
            .setSlots(CommandButton.SLOT_BACK)
            .build(),
        CommandButton
            .Builder(CommandButton.ICON_NEXT)
            .setPlayerCommand(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .setDisplayName(getString(R.string.player_next))
            .setSlots(CommandButton.SLOT_FORWARD)
            .build(),
        likeButton(),
        stopButton(),
    )

    private fun likeButton(): CommandButton = CommandButton
        .Builder(
            if (liked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED,
        ).setSessionCommand(SessionCommand(LIKE, Bundle.EMPTY))
        .setDisplayName(
            getString(
                if (liked) R.string.player_remove_favorite else R.string.player_add_favorite,
            ),
        ).setSlots(CommandButton.SLOT_OVERFLOW)
        .build()

    private fun stopButton(): CommandButton = CommandButton
        .Builder(CommandButton.ICON_STOP)
        .setSessionCommand(SessionCommand(STOP, Bundle.EMPTY))
        .setDisplayName(getString(R.string.player_stop))
        .setSlots(CommandButton.SLOT_OVERFLOW)
        .build()

    private fun refreshNotificationButtons() {
        mediaSession?.setMediaButtonPreferences(notificationButtons())
    }

    /** Клиент подписывается на extras, чтобы сердечко в UI не расходилось с нотификацией. */
    private fun publishSessionExtras(stopped: Boolean) {
        mediaSession?.setSessionExtras(
            Bundle().apply {
                putString(EXTRA_LIKED_TRACK_ID, likedTrackId)
                putBoolean(EXTRA_LIKED, liked)
                putBoolean(EXTRA_STOPPED, stopped)
            },
        )
    }

    /**
     * Приложение вычищено из списка задач: если ничего не играет —
     * гасим сервис вместе с нотификацией; если играет — продолжаем
     * воспроизведение в фоне (как у большинства музыкальных плееров).
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        crossfadeEngine?.release()
        crossfadeEngine = null
        playbackScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    /** Тап по нотификации возвращает в приложение (плеер открыт поверх). */
    private fun pendingIntent(): PendingIntent {
        val intent =
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val TAG = "SubiPlayback"
    }
}
