package ru.lazarus.subi.data.repo

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ru.lazarus.subi.data.db.dao.CachedTrackDao
import ru.lazarus.subi.data.db.dao.DownloadedCollectionDao
import ru.lazarus.subi.data.db.entity.CachedTrackEntity
import ru.lazarus.subi.data.db.entity.DownloadedCollectionEntity
import ru.lazarus.subi.data.prefs.CacheLocation
import ru.lazarus.subi.data.prefs.SettingsStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.DownloadedCollection
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.repository.MusicCacheRepository

/**
 * Реализация офлайн-кэша музыки (docs/PLAN.md, фаза 6).
 *
 * Хранилище выбирается в настройках: папка приложения (`filesDir`) или
 * пользовательская папка через SAF (content:// URI с сохранённым доступом).
 * Файл пишется во временный `.part` и переименовывается только после
 * успешной загрузки — при обрыве сети реестр не содержит битых записей.
 */
@Singleton
class MusicCacheRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: CachedTrackDao,
    private val collectionsDao: DownloadedCollectionDao,
    private val clientFactory: SubsonicClientFactory,
    private val settingsStore: SettingsStore,
) : MusicCacheRepository {

    private val downloadDir by lazy {
        File(context.filesDir, OFFLINE_DIR).apply { mkdirs() }
    }

    override fun cachedTracks(): Flow<List<PlaybackTrack>> =
        dao.observeAll().map { items -> items.map { it.toPlaybackTrack() } }

    override suspend fun isCached(id: String): Boolean = withContext(Dispatchers.IO) {
        dao.count(id) > 0
    }

    override suspend fun ensureCached(track: PlaybackTrack) {
        if (!isCached(track.id)) runCatching { download(track) }
    }

    override suspend fun localUri(id: String): String? = withContext(Dispatchers.IO) {
        val entity = dao.get(id) ?: return@withContext null
        val stored = entity.filePath
        if (stored.startsWith("content://")) return@withContext stored
        val file = File(stored)
        if (file.exists() && file.length() > 0) file.toURI().toString() else null
    }

    /** Сеть и диск — только на IO, иначе главный поток «залипает». */
    override suspend fun download(track: PlaybackTrack) = withContext(Dispatchers.IO) {
        downloadBlocking(track)
    }

    private suspend fun downloadBlocking(track: PlaybackTrack) {
        val client = clientFactory.get()
            ?: error("Нет активной сессии сервера — скачивание невозможно")

        val settings = settingsStore.settings.first()
        val name = "${safeName(track.id)}${extensionFor(track)}"
        val target: String
        val openOutput: () -> OutputStream
        val partialName: String

        // Выбранная папка SAF может потерять разрешение (перезагрузка, сброс
        // настроек) — тогда пишем в папку приложения, а не падаем.
        val customUri = settings.customCacheUri
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val useCustom = settings.cacheLocation == CacheLocation.CUSTOM && customUri != null &&
            context.contentResolver.persistedUriPermissions.any {
                it.uri == customUri && it.isWritePermission
            }

        when {
            !useCustom -> {
                val file = File(downloadDir, name)
                target = file.absolutePath
                partialName = "$name.part"
                openOutput = { File(downloadDir, partialName).outputStream() }
            }

            else -> {
                val treeUri = customUri!!
                val resolver = context.contentResolver
                // createDocument ждёт document URI, а не tree URI
                val dirUri = DocumentsContract.buildDocumentUriUsingTree(
                    treeUri,
                    DocumentsContract.getTreeDocumentId(treeUri),
                )
                val partial = DocumentsContract.createDocument(
                    resolver, dirUri, "application/octet-stream", "$name.part",
                ) ?: error("Не удалось создать файл в выбранной папке")
                target = partial.toString()
                partialName = ""
                openOutput = {
                    resolver.openOutputStream(partial)
                        ?: error("Нет доступа к файлу в выбранной папке")
                }
            }
        }

        try {
            client.download(track.id).use { body ->
                openOutput().use { output -> body.byteStream().use { input -> input.copyTo(output) } }
            }
        } finally {
            // Временный файл в папке приложения удаляем при любой ошибке
            if (partialName.isNotEmpty()) File(downloadDir, partialName).delete()
        }

        // Для SAF переименовать无法通过 path: создаём итоговый документ и копируем
        if (useCustom) {
            val treeUri = customUri!!
            val resolver = context.contentResolver
            val dirUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri),
            )
            val finalDoc = DocumentsContract.createDocument(resolver, dirUri, "audio/mpeg", name)
                ?: error("Не удалось сохранить трек в выбранной папке")
            resolver.openInputStream(Uri.parse(target))?.use { input ->
                resolver.openOutputStream(finalDoc)?.use { output -> input.copyTo(output) }
            }
            DocumentsContract.deleteDocument(resolver, Uri.parse(target))
            commit(track, finalDoc.toString(), sizeOf(resolver, finalDoc))
            return
        }

        // Папка приложения: переименовываем .part → итоговый файл
        val partial = File(downloadDir, partialName)
        val finalFile = File(target)
        if (!finalFile.exists() && !partial.renameTo(finalFile)) {
            error("Не удалось сохранить файл в кэш")
        }
        commit(track, finalFile.absolutePath, finalFile.length())
    }

    override suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        val entity = dao.get(id) ?: return@withContext
        if (entity.filePath.startsWith("content://")) {
            runCatching {
                DocumentsContract.deleteDocument(
                    context.contentResolver,
                    Uri.parse(entity.filePath),
                )
            }
        } else {
            File(entity.filePath).delete()
        }
        dao.delete(id)
    }

    override fun downloadedAlbums(): Flow<List<DownloadedCollection>> =
        collectionsDao.observeByType("album").map { items -> items.map { it.toDomain() } }

    override fun downloadedPlaylists(): Flow<List<DownloadedCollection>> =
        collectionsDao.observeByType("playlist").map { items -> items.map { it.toDomain() } }

    override suspend fun markCollection(collection: DownloadedCollection) {
        collectionsDao.insert(
            DownloadedCollectionEntity(
                id = collection.id,
                type = if (collection.isAlbum) "album" else "playlist",
                name = collection.name,
                coverArt = collection.coverArt,
                trackCount = collection.trackCount,
            ),
        )
    }

    override suspend fun removeCollection(id: String) = collectionsDao.delete(id)

    private fun DownloadedCollectionEntity.toDomain() = DownloadedCollection(
        id = id,
        name = name,
        coverArt = coverArt,
        trackCount = trackCount,
        isAlbum = type == "album",
    )

    private suspend fun commit(track: PlaybackTrack, path: String, size: Long) {
        dao.insert(
            CachedTrackEntity(
                id = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                coverArt = track.coverArt,
                durationSec = track.durationSec,
                filePath = path,
                sizeBytes = size,
            ),
        )
    }

    private fun sizeOf(resolver: ContentResolver, uri: Uri): Long =
        resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L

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
