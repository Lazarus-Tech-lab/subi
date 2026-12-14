package ru.lazarus.subi.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.DownloadedCollection
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.subsonic.Song
import java.util.Locale
import javax.inject.Inject

/**
 * Фоновая загрузка избранных треков с уведомлением о прогрессе.
 *
 * Запускается при включении авто-кэша в настройках, при старте приложения
 * (если настройка включена) и при обновлении избранного. Уже скачанные треки
 * пропускаются — повторно сеть не трогаем.
 *
 * «Тихие» запросы ([Request.silent]) используются для фоновой сверки на входе:
 * если скачивать нечего, уведомление «кэш уже есть» не показывается — сервис
 * просто снимает foreground и гаснет.
 */
@AndroidEntryPoint
class FavoriteCacheService : Service() {

    @Inject lateinit var clientFactory: SubsonicClientFactory

    @Inject lateinit var musicCache: MusicCacheRepository

    // Загрузка — сетевой/дисковый IO, главный поток должен оставаться свободным
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var cancelled = false

    /** Очередь запросов: не теряем «Скачать альбом», если сервис уже занят. */
    private var workerActive = false
    private var currentNotification: Notification? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createChannel()
        ensureForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            cancelled = true
            synchronized(queue) { queue.clear() }
            retryQueue = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        // Кнопка «Повторить» в уведомлении: доскачать неудавшиеся треки
        if (intent?.action == ACTION_RETRY && retryQueue != null) {
            synchronized(queue) { queue.addLast(Request(retryFailed = true)) }
        }

        // Повторный startForegroundService на работающем сервисе: подтверждаем
        // foreground (иначе система ждёт startForeground в течение 5 секунд).
        ensureForeground()
        drain()
        return START_NOT_STICKY
    }

    /**
     * Подтверждаем foreground. После тихой остановки [currentNotification]
     * может быть null — тогда создаём уведомление заново.
     */
    private fun ensureForeground() {
        val notification = currentNotification
            ?: buildNotification("Кэширование избранного", 0, 0, 0, 0).also { currentNotification = it }
        startForeground(NOTIFICATION_ID, notification)
    }

    /** Выполняет запросы из очереди по одному, пока есть работа. */
    private fun drain() {
        if (workerActive) return
        workerActive = true
        scope.launch {
            try {
                while (!cancelled) {
                    val request = synchronized(queue) { queue.removeFirstOrNull() } ?: break
                    // После предыдущей задачи foreground был снят — восстанавливаем
                    ensureForeground()
                    lastSummary = getString(R.string.cache_done)
                    val result = runCatching {
                        when {
                            request.albumId != null ->
                                cacheCollection(request.albumId, isAlbum = true)

                            request.playlistId != null ->
                                cacheCollection(request.playlistId, isAlbum = false)

                            request.favoritePlaylists -> cacheFavoritePlaylists()

                            request.favoriteAlbums -> cacheFavoriteAlbums()

                            request.retryFailed -> retryFailedTracks()

                            else -> cacheFavorites()
                        }
                    }
                    result.onFailure { error ->
                        android.util.Log.e(TAG, "Кэширование: ${error.message}")
                        notifyFinal("Ошибка кэширования: ${error.message ?: "неизвестно"}")
                    }
                    if (result.isSuccess && !cancelled) {
                        val work = result.getOrNull() ?: continue
                        val nothingNew = work.downloaded == 0 && work.failed == 0
                        // Тихая фоновая сверка: скачивать нечего — уведомление
                        // «кэш уже есть» не показываем, просто гасим foreground
                        if (request.silent && nothingNew) {
                            silentStop()
                        } else {
                            notifyFinal(work.text)
                        }
                    }
                }
            } finally {
                workerActive = false
                if (!cancelled) {
                    if (synchronized(queue) { queue.isEmpty() }) {
                        stopLater()
                    } else {
                        // Запрос пришёл, пока цикл выходил — не оставляем его висеть
                        drain()
                    }
                }
            }
        }
    }

    /** Последняя сводка, чтобы показать её, если новый запрос пришёл во время паузы. */
    private var lastSummary: String = ""

    /** Результат задачи: текст сводки, счётчики и объём в байтах. */
    private data class WorkResult(
        val text: String,
        val downloaded: Int = 0,
        val failed: Int = 0,
        val downloadedBytes: Long = 0,
        val totalBytes: Long = 0,
    )

    /** Неудавшиеся треки, чтобы доскачать их по кнопке в уведомлении. */
    private data class RetryQueue(
        val tracks: List<ru.lazarus.subi.domain.model.PlaybackTrack>,
        val collection: DownloadedCollection,
    )

    /** Скачать альбом или плейлист целиком (контекстное меню). */
    private suspend fun cacheCollection(id: String, isAlbum: Boolean): WorkResult {
        val client = clientFactory.get() ?: error("Нет активной сессии сервера")
        val tracks: List<ru.lazarus.subi.domain.model.PlaybackTrack>
        val name: String
        val coverArt: String?
        var metadataSaved = false
        if (isAlbum) {
            val album = client.getAlbum(id)
            // Сохраняем шапку и список треков отдельной таблицей — иначе
            // скачанный альбом нельзя открыть без сети
            metadataSaved = musicCache.saveAlbum(album)
            tracks = album.song.map { it.toPlaybackTrack() }
            name = album.name
            coverArt = album.coverArt
        } else {
            val playlist = client.getPlaylist(id)
            // Как у альбомов: сохраняем данные плейлиста, чтобы открыть без сети
            metadataSaved = musicCache.savePlaylist(playlist)
            tracks = playlist.entry.map { it.toPlaybackTrack() }
            name = playlist.name
            coverArt = playlist.coverArt
        }

        val collection = DownloadedCollection(id, name, coverArt, tracks.size, isAlbum)
        val pending = tracks.filterNot { musicCache.isCached(it.id) }
        val totalBytes = tracks.sumOf { it.sizeBytes ?: 0L }
        val pendingIds = pending.map { it.id }.toSet()
        var doneBytes = tracks.filterNot { it.id in pendingIds }.sumOf { it.sizeBytes ?: 0L }
        val failedTracks = mutableListOf<ru.lazarus.subi.domain.model.PlaybackTrack>()
        retryQueue = null

        pending.forEachIndexed { index, track ->
            if (cancelled) return WorkResult(lastSummary)
            updateNotification(index + 1, pending.size, track.title, doneBytes, totalBytes)
            runCatching { musicCache.download(track) }
                .onSuccess { doneBytes += track.sizeBytes ?: 0L }
                .onFailure {
                    failedTracks += track
                    android.util.Log.w(TAG, getString(R.string.cache_track_error, track.title, it.message))
                }
        }
        if (cancelled) return WorkResult(lastSummary)

        // В реестр попадает только коллекция, которую реально можно открыть
        // без сети: метаданные сохранены и не все треки провалились.
        // coerceAtLeast(1) покрывает случай, когда все треки уже скачаны раньше:
        // коллекцию всё равно нужно (пере)зарегистрировать в «Скачанном».
        if (metadataSaved && failedTracks.size < pending.size.coerceAtLeast(1)) {
            musicCache.markCollection(collection)
        }
        retryQueue = failedTracks.takeIf { it.isNotEmpty() }?.let { RetryQueue(it, collection) }

        val failed = failedTracks.size
        lastSummary =
            when {
                !metadataSaved -> getString(R.string.cache_metadata_error, name)
                failed == 0 -> getString(R.string.cache_done_summary, formatBytes(doneBytes), name)
                else -> getString(R.string.cache_downloaded_summary, pending.size - failed, pending.size, name)
            }
        return WorkResult(
            lastSummary,
            downloaded = pending.size - failed,
            failed = failed,
            downloadedBytes = doneBytes,
            totalBytes = totalBytes,
        )
    }

    /** Доскачать треки, которые не удались в прошлый раз. */
    @Suppress("ReturnCount")
    private suspend fun retryFailedTracks(): WorkResult {
        val retry = retryQueue ?: return WorkResult(getString(R.string.cache_nothing_to_retry))
        val pending = retry.tracks.filterNot { musicCache.isCached(it.id) }
        if (pending.isEmpty()) {
            musicCache.markCollection(retry.collection)
            retryQueue = null
            return WorkResult(getString(R.string.cache_all_downloaded))
        }
        val totalBytes = pending.sumOf { it.sizeBytes ?: 0L }
        var doneBytes = 0L
        val stillFailed = mutableListOf<ru.lazarus.subi.domain.model.PlaybackTrack>()
        pending.forEachIndexed { index, track ->
            if (cancelled) return WorkResult(lastSummary)
            updateNotification(index + 1, pending.size, track.title, doneBytes, totalBytes)
            runCatching { musicCache.download(track) }
                .onSuccess { doneBytes += track.sizeBytes ?: 0L }
                .onFailure {
                    stillFailed += track
                    android.util.Log.w(TAG, "Повтор ${track.title}: ${it.message}")
                }
        }
        if (cancelled) return WorkResult(lastSummary)
        retryQueue = stillFailed.takeIf { it.isNotEmpty() }?.let { RetryQueue(it, retry.collection) }
        if (retryQueue == null) musicCache.markCollection(retry.collection)
        lastSummary =
            if (stillFailed.isEmpty()) {
                "Готово: ${formatBytes(doneBytes)} — ${retry.collection.name}"
            } else {
                "Не удалось: ${stillFailed.size} треков — ${retry.collection.name}"
            }
        return WorkResult(
            lastSummary,
            downloaded = pending.size - stillFailed.size,
            failed = stillFailed.size,
            downloadedBytes = doneBytes,
            totalBytes = totalBytes,
        )
    }

    /**
     * Шапки альбомов нужны офлайн только если оттуда скачан хотя бы один трек.
     * Раньше здесь последовательно опрашивались все albumId из избранного —
     * на большом списке это давало десятки лишних getAlbum подряд.
     * Остальные альбомы сохранятся при открытии экрана или скачивании коллекции.
     */
    private suspend fun saveStarredAlbumMetadata(songs: List<Song>) {
        val cachedIds = musicCache.cachedTracks().first().map { it.id }.toSet()
        val client = clientFactory.get() ?: return
        songs
            .mapNotNull { it.albumId }
            .distinct()
            .filter { albumId -> songs.any { it.albumId == albumId && it.id in cachedIds } }
            .forEach { albumId ->
                runCatching { musicCache.saveAlbum(client.getAlbum(albumId)) }
            }
    }

    private suspend fun cacheFavorites(): WorkResult {
        val client = clientFactory.get() ?: error("Нет активной сессии сервера")
        val all = client.getStarred2().song
        // Фиксируем серверный порядок избранного до загрузки: строки кэша
        // получат позицию сразу при записи и в офлайне пойдут в том же
        // порядке, что и на сервере
        musicCache.updateStarredIds(all.map { it.id })
        // Сохраняем шапки только реально нужных офлайн альбомов
        saveStarredAlbumMetadata(all)
        val pending = all.filterNot { musicCache.isCached(it.id) }

        if (pending.isEmpty()) {
            lastSummary = "Все избранные треки уже скачаны"
            return WorkResult(lastSummary)
        }

        val totalBytes = pending.sumOf { it.size ?: 0L }
        var doneBytes = 0L
        var failedCount = 0
        pending.forEachIndexed { index, song ->
            if (cancelled) return WorkResult(lastSummary)
            updateNotification(index + 1, pending.size, song.title, doneBytes, totalBytes)
            runCatching { musicCache.download(song.toPlaybackTrack()) }
                .onSuccess { doneBytes += song.size ?: 0L }
                .onFailure {
                    failedCount++
                    android.util.Log.w(TAG, "Трек ${song.title}: ${it.message}")
                }
        }

        lastSummary = if (failedCount == 0) {
            "Готово: ${formatBytes(doneBytes)}"
        } else {
            "Скачано ${pending.size - failedCount} из ${pending.size} треков"
        }
        return WorkResult(
            lastSummary,
            downloaded = pending.size - failedCount,
            failed = failedCount,
            downloadedBytes = doneBytes,
            totalBytes = totalBytes,
        )
    }

    /**
     * Скачать избранные альбомы целиком. Каждый альбом добавляется в реестр
     * загруженных коллекций, поэтому появится в разделе «Скачанное».
     */
    private suspend fun cacheFavoriteAlbums(): WorkResult {
        val client = clientFactory.get() ?: error("Нет активной сессии сервера")
        val albums = client.getStarred2().album
        if (albums.isEmpty()) {
            lastSummary = "В избранном нет альбомов"
            return WorkResult(lastSummary)
        }

        var failedCount = 0
        var downloadedTracks = 0
        albums.forEach { album ->
            if (cancelled) return WorkResult(lastSummary)
            runCatching { cacheCollection(album.id, isAlbum = true) }
                .onSuccess { downloadedTracks += it.downloaded }
                .onFailure {
                    failedCount++
                    android.util.Log.w(TAG, "Альбом ${album.name}: ${it.message}")
                }
        }
        lastSummary = if (failedCount == 0) {
            "Избранные альбомы скачаны: ${albums.size}"
        } else {
            "Альбомы: скачано ${albums.size - failedCount} из ${albums.size}"
        }
        return WorkResult(lastSummary, downloaded = downloadedTracks, failed = failedCount)
    }

    private suspend fun cacheFavoritePlaylists(): WorkResult {
        val client = clientFactory.get() ?: error("Нет активной сессии сервера")
        val playlists = client.getPlaylists().playlist
        if (playlists.isEmpty()) {
            lastSummary = getString(R.string.cache_no_favorite_playlists)
            return WorkResult(lastSummary)
        }

        var failedCount = 0
        var downloadedTracks = 0
        for (playlist in playlists) {
            if (cancelled) break
            runCatching { cacheCollection(playlist.id, isAlbum = false) }
                .onSuccess { downloadedTracks += it.downloaded }
                .onFailure {
                    failedCount++
                    android.util.Log.w(TAG, "Плейлист ${playlist.name}: ${it.message}")
                }
        }
        lastSummary =
            if (failedCount == 0) {
                getString(R.string.cache_done)
            } else {
                getString(R.string.cache_failed_playlists, failedCount, playlists.size)
            }
        return WorkResult(lastSummary, downloaded = downloadedTracks, failed = failedCount)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.cache_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = getString(R.string.cache_channel_desc) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(
        title: String,
        done: Int,
        total: Int,
        doneBytes: Long,
        totalBytes: Long,
    ): Notification {
        val cancel = PendingIntent.getService(
            this,
            0,
            Intent(this, FavoriteCacheService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val volume =
            if (totalBytes > 0) {
                " • ${formatBytes(doneBytes)} / ${formatBytes(totalBytes)}"
            } else {
                ""
            }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(if (total > 0) getString(R.string.cache_progress, done, total, volume) else getString(R.string.cache_preparing))
            .setProgress(total, done, total == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_delete, getString(R.string.playlist_cancel), cancel)
            .build()
    }

    private fun updateNotification(
        done: Int,
        total: Int,
        currentTitle: String,
        doneBytes: Long,
        totalBytes: Long,
    ) {
        val notification = buildNotification(getString(R.string.cache_in_progress, currentTitle), done, total, doneBytes, totalBytes)
        currentNotification = notification
        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
    }

    /** Итоговое уведомление (успех / частичный успех / ошибка). */
    private fun notifyFinal(text: String) {
        if (cancelled) return
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(getString(R.string.cache_title))
            .setContentText(text)
            .setOngoing(false)
        if (retryQueue != null) {
            val retry = PendingIntent.getService(
                this,
                1,
                Intent(this, FavoriteCacheService::class.java).setAction(ACTION_RETRY),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            builder.addAction(android.R.drawable.ic_popup_sync, getString(R.string.retry), retry)
        }
        val notification = builder.build()
        currentNotification = notification
        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        stopForeground(STOP_FOREGROUND_DETACH)
    }

    /** Тихая остановка: сверка показала, что скачивать нечего — уведомления нет. */
    private fun silentStop() {
        currentNotification = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    /** Гасим сервис через паузу — но не если за это время пришла новая работа. */
    private fun stopLater() {
        scope.launch {
            delay(3000)
            val hasWork = synchronized(queue) { queue.isNotEmpty() } || workerActive
            if (!hasWork && !cancelled) stopSelf()
        }
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "SubiCacheService"
        private const val CHANNEL_ID = "music_cache"
        private const val NOTIFICATION_ID = 2001
        private const val ACTION_CANCEL = "ru.lazarus.subi.action.CANCEL_CACHE"
        private const val ACTION_RETRY = "ru.lazarus.subi.action.RETRY_CACHE"

        /** Неудавшиеся треки последней загрузки — живут между уведомлениями. */
        @Volatile
        private var retryQueue: RetryQueue? = null

        private data class Request(
            val albumId: String? = null,
            val playlistId: String? = null,
            val favoritePlaylists: Boolean = false,
            val favoriteAlbums: Boolean = false,
            val retryFailed: Boolean = false,
            /**
             * Фоновая сверка без участия пользователя: если скачивать нечего,
             * итоговое уведомление «кэш уже есть» не показываем.
             */
            val silent: Boolean = false,
        )

        /** Очередь запросов: сервис один, запросов может быть несколько. */
        private val queue = ArrayDeque<Request>()

        @Volatile
        var isRunning: Boolean = false
            private set

        /** Авто-кэш при старте/обновлении — тихо: уведомление только если есть что скачать. */
        fun start(context: Context) = start(context, Request(silent = true))

        /** Скачать альбом по id с тем же уведомлением о прогрессе. */
        fun startAlbum(context: Context, albumId: String, silent: Boolean = false) = start(context, Request(albumId = albumId, silent = silent))

        /** Скачать плейлист по id. */
        fun startPlaylist(context: Context, playlistId: String, silent: Boolean = false) = start(context, Request(playlistId = playlistId, silent = silent))

        /** Авто-кэш избранных плейлистов: сохраняем каждый плейлист из списка. */
        fun startFavoritePlaylists(context: Context) = start(context, Request(favoritePlaylists = true))

        /** Скачать все избранные альбомы целиком (настройка «Кэшировать избранные альбомы»). */
        fun startFavoriteAlbums(context: Context) = start(context, Request(favoriteAlbums = true))

        private fun start(context: Context, request: Request) {
            synchronized(queue) { queue.addLast(request) }
            val intent = Intent(context, FavoriteCacheService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        private fun formatBytes(bytes: Long): String = when {
            bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f МБ", bytes / (1024f * 1024f))
            bytes >= 1024L -> String.format(Locale.US, "%.0f КБ", bytes / 1024f)
            else -> "$bytes Б"
        }
    }
}
