package ru.lazarus.subi.service

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import ru.lazarus.subi.MainActivity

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
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    /** Кэш аудиопотока: прослушанное не скачивается повторно. */
    @Inject
    lateinit var cacheDataSourceFactory: CacheDataSource.Factory

    override fun onCreate() {
        super.onCreate()

        val player = ExoPlayer.Builder(this)
            // Кэш потока (docs/PLAN.md, фаза 6): SimpleCache + сеть как upstream
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheDataSourceFactory))
            // Наушники/гарнитура вытащены — ставим на паузу (docs/UX.md §1.3)
            .setHandleAudioBecomingNoisy(true)
            .build()

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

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
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    /** Тап по нотификации возвращает в приложение (плеер открыт поверх). */
    private fun pendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
