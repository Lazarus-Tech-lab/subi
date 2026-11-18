package ru.lazarus.subi.data.repo

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.lazarus.subi.data.db.dao.CachedTrackDao
import ru.lazarus.subi.data.db.entity.CachedTrackEntity
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.repository.MusicCacheRepository

/**
 * Реализация офлайн-кэша музыки.
 *
 * Файл сначала пишется во временный `.part`, а после успешной загрузки
 * переименовывается — при обрыве сети реестр не содержит битых записей.
 */
@Singleton
class MusicCacheRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: CachedTrackDao,
    private val clientFactory: SubsonicClientFactory,
) : MusicCacheRepository {

    private val downloadDir by lazy {
        File(context.filesDir, OFFLINE_DIR).apply { mkdirs() }
    }

    override fun cachedTracks(): Flow<List<PlaybackTrack>> =
        dao.observeAll().map { items -> items.map { it.toPlaybackTrack() } }

    override suspend fun isCached(id: String): Boolean = dao.count(id) > 0

    override suspend fun localUri(id: String): String? {
        val entity = dao.get(id) ?: return null
        val file = File(entity.filePath)
        return if (file.exists() && file.length() > 0) file.toURI().toString() else null
    }

    override suspend fun download(track: PlaybackTrack) {
        val client = clientFactory.get()
            ?: error("Нет активной сессии сервера — скачивание невозможно")

        val target = File(downloadDir, "${safeName(track.id)}${extensionFor(track)}")
        val partial = File(downloadDir, "${target.name}.part")

        try {
            client.download(track.id).use { body ->
                partial.outputStream().use { output ->
                    body.byteStream().use { input -> input.copyTo(output) }
                }
            }
            if (partial.length() == 0L) error("Сервер вернул пустой файл")
            if (!target.exists() && !partial.renameTo(target)) {
                error("Не удалось сохранить файл в кэш")
            }
        } finally {
            partial.delete()
        }

        dao.insert(
            CachedTrackEntity(
                id = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                coverArt = track.coverArt,
                durationSec = track.durationSec,
                filePath = target.absolutePath,
                sizeBytes = target.length(),
            ),
        )
    }

    override suspend fun remove(id: String) {
        dao.get(id)?.let { File(it.filePath).delete() }
        dao.delete(id)
    }

    /** Идентификатор трека может содержать символы, недопустимые в имени файла. */
    private fun safeName(id: String): String =
        id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)

    /** Расширение не важно для ExoPlayer — формат определяется по содержимому. */
    private fun extensionFor(@Suppress("UNUSED_PARAMETER") track: PlaybackTrack): String = ".audio"

    private fun CachedTrackEntity.toPlaybackTrack() = PlaybackTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        coverArt = coverArt,
        durationSec = durationSec,
    )

    private companion object {
        const val OFFLINE_DIR = "offline_audio"
    }
}
