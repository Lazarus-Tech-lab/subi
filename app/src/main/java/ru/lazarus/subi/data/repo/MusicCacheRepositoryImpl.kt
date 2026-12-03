package ru.lazarus.subi.data.repo

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ru.lazarus.subi.data.db.dao.CachedAlbumDao
import ru.lazarus.subi.data.db.dao.CachedPlaylistDao
import ru.lazarus.subi.data.db.dao.CachedTrackDao
import ru.lazarus.subi.data.db.dao.DownloadedCollectionDao
import ru.lazarus.subi.data.db.entity.CachedAlbumEntity
import ru.lazarus.subi.data.db.entity.CachedPlaylistEntity
import ru.lazarus.subi.data.db.entity.CachedTrackEntity
import ru.lazarus.subi.data.db.entity.DownloadedCollectionEntity
import ru.lazarus.subi.data.image.CoverCache
import ru.lazarus.subi.data.prefs.CacheLocation
import ru.lazarus.subi.data.prefs.SettingsStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.DownloadedCollection
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.subsonic.AlbumWithSongs
import ru.lazarus.subi.subsonic.Child
import ru.lazarus.subi.subsonic.PlaylistWithSongs
import ru.lazarus.subi.subsonic.Song
import java.io.File
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Реализация офлайн-кэша музыки (docs/PLAN.md, фаза 6).
 *
 * Хранилище выбирается в настройках: папка приложения (`filesDir`) или
 * пользовательская папка через SAF (content:// URI с сохранённым доступом).
 * Файл пишется во временный `.part` и переименовывается только после
 * успешной загрузки — при обрыве сети реестр не содержит битых записей.
 */
@Singleton
class MusicCacheRepositoryImpl
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val dao: CachedTrackDao,
    private val albumDao: CachedAlbumDao,
    private val playlistDao: CachedPlaylistDao,
    private val collectionsDao: DownloadedCollectionDao,
    private val clientFactory: SubsonicClientFactory,
    private val settingsStore: SettingsStore,
    private val coverCache: CoverCache,
    private val json: Json,
) : MusicCacheRepository {
    private val downloadDir by lazy {
        File(context.filesDir, OFFLINE_DIR).apply { mkdirs() }
    }

    override fun cachedTracks(): Flow<List<PlaybackTrack>> = dao.observeAll().map { items -> items.map { it.toPlaybackTrack() } }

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

    /**
     * Порядок серверного списка избранного (`getStarred2`) — чтобы строки,
     * созданные после сверки (новые загрузки), сразу получили позицию.
     */
    @Volatile
    private var starredOrder: List<String> = emptyList()

    /** Сеть и диск — только на IO, иначе главный поток «залипает». */
    override suspend fun download(track: PlaybackTrack) = withContext(Dispatchers.IO) {
        downloadBlocking(track)
    }

    private suspend fun downloadBlocking(track: PlaybackTrack) {
        val client =
            clientFactory.get()
                ?: error("Нет активной сессии сервера — скачивание невозможно")

        // Обложку тоже сохраняем на диск: в офлайне её негде будет загрузить.
        // Неудачная загрузка обложки не должна ронять скачивание трека.
        runCatching { coverCache.ensure(track.coverArt, COVER_ART_SIZE) }

        val settings = settingsStore.settings.first()
        val name = "${safeName(track.id)}${extensionFor(track)}"
        val target: String
        val openOutput: () -> OutputStream
        val partialName: String

        // Выбранная папка SAF может потерять разрешение (перезагрузка, сброс
        // настроек) — тогда пишем в папку приложения, а не падаем.
        val customUri =
            settings.customCacheUri
                ?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val useCustom =
            settings.cacheLocation == CacheLocation.CUSTOM && customUri != null &&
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
                val dirUri =
                    DocumentsContract.buildDocumentUriUsingTree(
                        treeUri,
                        DocumentsContract.getTreeDocumentId(treeUri),
                    )
                val partial =
                    DocumentsContract.createDocument(
                        resolver,
                        dirUri,
                        "application/octet-stream",
                        "$name.part",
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
        } catch (t: Throwable) {
            // При ошибке подчищаем временный файл папки приложения;
            // при успехе он остаётся — переименовываем его ниже.
            if (partialName.isNotEmpty()) File(downloadDir, partialName).delete()
            throw t
        }

        // Для SAF переименовать无法通过 path: создаём итоговый документ и копируем
        if (useCustom) {
            val treeUri = customUri!!
            val resolver = context.contentResolver
            val dirUri =
                DocumentsContract.buildDocumentUriUsingTree(
                    treeUri,
                    DocumentsContract.getTreeDocumentId(treeUri),
                )
            val finalDoc =
                DocumentsContract.createDocument(resolver, dirUri, "audio/mpeg", name)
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
        when {
            finalFile.exists() -> {
                partial.delete()
            }

            partial.renameTo(finalFile) -> {
                Unit
            }

            else -> {
                partial.delete()
                error("Не удалось сохранить файл в кэш")
            }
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

    override fun downloadedAlbums(): Flow<List<DownloadedCollection>> = collectionsDao.observeByType("album").map { items -> items.map { it.toDomain() } }

    override fun downloadedPlaylists(): Flow<List<DownloadedCollection>> = collectionsDao.observeByType("playlist").map { items -> items.map { it.toDomain() } }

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

    override suspend fun saveAlbum(album: AlbumWithSongs): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            albumDao.insert(CachedAlbumEntity(id = album.id, json = json.encodeToString(album)))
            true
        }.getOrElse { error ->
            android.util.Log.w("SubiCache", "Не удалось кэшировать альбом ${album.id}: ${error.message}")
            false
        }
    }

    override suspend fun cachedAlbum(id: String): AlbumWithSongs? = withContext(Dispatchers.IO) {
        albumDao.get(id)?.let { entity ->
            runCatching { json.decodeFromString<AlbumWithSongs>(entity.json) }
                .getOrNull()
        }
    }

    override suspend fun offlineAlbum(id: String): AlbumWithSongs? = withContext(Dispatchers.IO) {
        cachedAlbum(id) ?: run {
            // Альбом мог быть скачан до появления таблицы полных данных
            // (или сохранение шапки не прошло) — восстанавливаем его из
            // реестра загруженных альбомов и самих аудиофайлов
            val collection = collectionsDao.get(id)?.takeIf { it.type == "album" }
                ?: return@withContext null
            buildOfflineAlbum(collection, dao.all())
        }
    }

    override suspend fun savePlaylist(playlist: PlaylistWithSongs): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            playlistDao.insert(CachedPlaylistEntity(id = playlist.id, json = json.encodeToString(playlist)))
            true
        }.getOrElse { error ->
            android.util.Log.w("SubiCache", "Не удалось кэшировать плейлист ${playlist.id}: ${error.message}")
            false
        }
    }

    override suspend fun cachedPlaylist(id: String): PlaylistWithSongs? = withContext(Dispatchers.IO) {
        playlistDao.get(id)?.let { entity ->
            runCatching { json.decodeFromString<PlaylistWithSongs>(entity.json) }
                .getOrNull()
        }
    }

    override suspend fun offlinePlaylist(id: String): PlaylistWithSongs? = withContext(Dispatchers.IO) {
        cachedPlaylist(id) ?: run {
            val collection = collectionsDao.get(id)?.takeIf { it.type == "playlist" }
                ?: return@withContext null
            buildOfflinePlaylist(collection, dao.all())
        }
    }

    override suspend fun deletePlaylistCache(id: String) = withContext(Dispatchers.IO) {
        playlistDao.delete(id)
        Unit
    }

    override suspend fun setTrackStarred(
        id: String,
        starred: Boolean,
    ) = withContext(Dispatchers.IO) {
        dao.get(id)?.let { track ->
            dao.update(
                track.copy(
                    starred = starred,
                    // Свежий лайк встаёт впереди списка; точный порядок
                    // сервера выставит следующая сверка updateStarredIds
                    starredIndex = if (!starred) null else track.starredIndex ?: NEW_STARRED_INDEX,
                ),
            )
        }
        Unit
    }

    override suspend fun updateStarredIds(ids: List<String>) = withContext(Dispatchers.IO) {
        // ids — в порядке сервера: позиция в этом списке и есть порядок
        // отображения избранного (с последнего лайкнутого)
        starredOrder = ids
        val indexById = ids.withIndex().associate { (index, id) -> id to index }
        dao.all().forEach { track ->
            val index = indexById[track.id]
            if (track.starred != (index != null) || track.starredIndex != index) {
                dao.update(track.copy(starred = index != null, starredIndex = index))
            }
        }
    }

    override suspend fun clearAll() = withContext(Dispatchers.IO) {
        runCatching {
            if (downloadDir.exists()) downloadDir.deleteRecursively()
            downloadDir.mkdirs()
        }.onFailure { error ->
            android.util.Log.w("SubiCache", "Очистка аудиофайлов: ${error.message}")
        }
        dao.clear()
        albumDao.clear()
        playlistDao.clear()
        collectionsDao.clear()
    }

    private fun DownloadedCollectionEntity.toDomain() = DownloadedCollection(
        id = id,
        name = name,
        coverArt = coverArt,
        trackCount = trackCount,
        isAlbum = type == "album",
    )

    private suspend fun commit(
        track: PlaybackTrack,
        path: String,
        size: Long,
    ) {
        // INSERT … REPLACE перезаписывает строку: лайк и позицию в избранном
        // сохраняем из прежней записи либо берём из последнего серверного списка
        val existing = dao.get(track.id)
        val orderIndex = starredOrder.indexOf(track.id).takeIf { it >= 0 }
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
                starred = track.starred || existing?.starred == true || orderIndex != null,
                starredIndex = existing?.starredIndex ?: orderIndex,
            ),
        )
    }

    private fun sizeOf(
        resolver: ContentResolver,
        uri: Uri,
    ): Long = resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L

    /** Идентификатор трека может содержать символы, недопустимые в имени файла. */
    private fun safeName(id: String): String = id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)

    /** Расширение не важно для ExoPlayer — формат определяется по содержимому. */
    private fun extensionFor(
        @Suppress("UNUSED_PARAMETER") track: PlaybackTrack,
    ): String = ".audio"

    private fun CachedTrackEntity.toPlaybackTrack() = PlaybackTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        coverArt = coverArt,
        durationSec = durationSec,
        starred = starred,
        sizeBytes = sizeBytes,
    )

    private companion object {
        const val OFFLINE_DIR = "offline_audio"
        const val COVER_ART_SIZE = 300

        /** Позиция свежего лайка: меньше любых серверных (сервер уточнит при сверке). */
        const val NEW_STARRED_INDEX = -1
    }
}

/**
 * Собрать данные альбома из реестра скачанных коллекций и кэша треков.
 * Треки сопоставляются по названию альбома — id альбома в записи трека
 * не сохраняется (обратная совместимость с уже скачанными файлами).
 */
internal fun buildOfflineAlbum(
    collection: DownloadedCollectionEntity,
    tracks: List<CachedTrackEntity>,
): AlbumWithSongs? {
    val albumTracks = tracks.filter { it.album.equals(collection.name, ignoreCase = true) }
    if (albumTracks.isEmpty()) return null
    return AlbumWithSongs(
        id = collection.id,
        name = collection.name,
        coverArt = collection.coverArt,
        songCount = albumTracks.size,
        duration = albumTracks.sumOf { it.durationSec ?: 0 },
        song =
        albumTracks.map { track ->
            Song(
                id = track.id,
                title = track.title,
                album = track.album,
                artist = track.artist,
                albumId = collection.id,
                coverArt = track.coverArt,
                duration = track.durationSec,
                // В кэше хранится только факт лайка, а не timestamp —
                // для UI важна только не-null метка
                starred = if (track.starred) "1" else null,
            )
        },
    )
}

/**
 * Восстановить плейлист из реестра скачанных коллекций и самих аудиофайлов.
 * Порядок строк в этом фолбэке — порядок загрузки треков: точный порядок
 * серверного плейлиста есть только в сохранённом JSON.
 */
internal fun buildOfflinePlaylist(
    collection: DownloadedCollectionEntity,
    tracks: List<CachedTrackEntity>,
): PlaylistWithSongs? {
    if (tracks.isEmpty()) return null
    return PlaylistWithSongs(
        id = collection.id,
        name = collection.name,
        coverArt = collection.coverArt,
        songCount = tracks.size,
        duration = tracks.sumOf { it.durationSec ?: 0 },
        created = "",
        changed = "",
        entry = tracks.map { track ->
            Child(
                id = track.id,
                isDir = false,
                title = track.title,
                album = track.album,
                artist = track.artist,
                coverArt = track.coverArt,
                duration = track.durationSec,
                starred = if (track.starred) "1" else null,
            )
        },
    )
}
