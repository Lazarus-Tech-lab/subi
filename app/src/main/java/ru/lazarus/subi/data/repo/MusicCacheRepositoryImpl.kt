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
import ru.lazarus.subi.data.db.dao.ApiCacheDao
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
import ru.lazarus.subi.data.session.LEGACY_SCOPE
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.data.session.StoredSession
import ru.lazarus.subi.data.session.cacheScope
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
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Реализация офлайн-кэша музыки (docs/CACHE.md).
 *
 * Хранилище выбирается в настройках: папка приложения (`filesDir`) или
 * пользовательская папка через SAF (content:// URI с сохранённым доступом).
 * Файл пишется во временный `.part` и переименовывается только после
 * успешной загрузки — при обрыве сети реестр не содержит битых записей.
 *
 * Все записи и файлы привязаны к области `cacheScope` — паре (сервер, логин).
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
    private val apiCacheDao: ApiCacheDao,
    private val clientFactory: SubsonicClientFactory,
    private val settingsStore: SettingsStore,
    private val sessionStore: SessionStore,
    private val coverCache: CoverCache,
    private val json: Json,
) : MusicCacheRepository {
    @Volatile
    private var scopeOwner: StoredSession? = null

    @Volatile
    private var scopeValue: String = ""

    /** Хеш считаем только при смене сессии: Flows читают scope на главном потоке. */
    private fun currentScope(): String {
        val session = sessionStore.get()
        if (session !== scopeOwner) {
            scopeValue = cacheScope(session)
            scopeOwner = session
        }
        return scopeValue
    }

    private val safeNames = ConcurrentHashMap<String, String>()

    /** Перенести записи старой схемы (без привязки к серверу) один раз. */
    private var adoptedScope: String? = null

    private suspend fun scope(): String {
        val scope = currentScope()
        if (scope != LEGACY_SCOPE && adoptedScope != scope) {
            dao.adoptLegacy(scope)
            albumDao.adoptLegacy(scope)
            playlistDao.adoptLegacy(scope)
            collectionsDao.adoptLegacy(scope)
            adoptedScope = scope
        }
        return scope
    }

    override fun cachedTracks(): Flow<List<PlaybackTrack>> {
        val scope = currentScope()
        return dao.observeAll(scope).map { items -> items.map { it.toPlaybackTrack() } }
    }

    override suspend fun isCached(id: String): Boolean = withContext(Dispatchers.IO) {
        dao.count(id, scope()) > 0
    }

    override suspend fun ensureCached(track: PlaybackTrack) {
        if (!isCached(track.id)) runCatching { download(track) }
    }

    override suspend fun localUri(id: String): String? = withContext(Dispatchers.IO) {
        val entity = dao.get(id, scope()) ?: return@withContext null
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

        val scope = scope()

        // Обложку тоже сохраняем на диск: в офлайне её негде будет загрузить.
        // Неудачная загрузка обложки не должна ронять скачивание трека.
        runCatching { coverCache.ensure(track.coverArt, COVER_ART_SIZE) }

        val settings = settingsStore.settings.first()
        val name = "${scope}_${safeName(track.id)}${extensionFor(track)}"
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
                val file = File(downloadDir(), name)
                target = file.absolutePath
                partialName = "$name.part"
                openOutput = { File(downloadDir(), partialName).outputStream() }
            }

            else -> {
                val treeUri = customUri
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
                        partialNameOf(name),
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
            if (partialName.isNotEmpty()) File(downloadDir(), partialName).delete()
            throw t
        }

        // Для SAF переименовать无法通过 path: создаём итоговый документ и копируем
        if (useCustom) {
            val treeUri = customUri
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
            commit(track, finalDoc.toString(), sizeOf(resolver, finalDoc), scope)
            return
        }

        // Папка приложения: переименовываем .part → итоговый файл
        val partial = File(downloadDir(), partialName)
        val finalFile = File(target)
        if (finalFile.exists()) {
            partial.delete()
        } else if (!partial.renameTo(finalFile)) {
            partial.delete()
            error("Не удалось сохранить файл в кэш")
        }
        commit(track, finalFile.absolutePath, finalFile.length(), scope)
    }

    override suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        val scope = scope()
        val entity = dao.get(id, scope) ?: return@withContext
        deletePath(entity.filePath)
        dao.delete(id, scope)
    }

    override fun downloadedAlbums(): Flow<List<DownloadedCollection>> {
        val scope = currentScope()
        return collectionsDao.observeByType("album", scope).map { items -> items.map { it.toDomain() } }
    }

    override fun downloadedPlaylists(): Flow<List<DownloadedCollection>> {
        val scope = currentScope()
        return collectionsDao.observeByType("playlist", scope).map { items -> items.map { it.toDomain() } }
    }

    override suspend fun markCollection(collection: DownloadedCollection) {
        val scope = scope()
        collectionsDao.insert(
            DownloadedCollectionEntity(
                id = collection.id,
                type = if (collection.isAlbum) "album" else "playlist",
                name = collection.name,
                coverArt = collection.coverArt,
                trackCount = collection.trackCount,
                serverKey = scope,
            ),
        )
    }

    override suspend fun removeCollection(id: String) = collectionsDao.delete(id, scope())

    override suspend fun saveAlbum(album: AlbumWithSongs): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            albumDao.insert(
                CachedAlbumEntity(
                    id = album.id,
                    json = json.encodeToString(album),
                    serverKey = scope(),
                ),
            )
            true
        }.getOrElse { error ->
            android.util.Log.w("SubiCache", "Не удалось кэшировать альбом ${album.id}: ${error.message}")
            false
        }
    }

    override suspend fun cachedAlbum(id: String): AlbumWithSongs? = withContext(Dispatchers.IO) {
        val scope = scope()
        albumDao.get(id, scope)
            ?.takeIf { isFresh(it.cachedAt) }
            ?.let(::decodeAlbum)
    }

    override suspend fun offlineAlbum(id: String): AlbumWithSongs? = withContext(Dispatchers.IO) {
        val scope = scope()
        cachedAlbum(id) ?: run {
            // Альбом мог быть скачан до появления таблицы полных данных
            // (или сохранение шапки не прошло) — восстанавливаем его из
            // реестра загруженных альбомов и самих аудиофайлов.
            // Просроченный JSON — последний шанс: лучше stale-данные, чем пусто.
            val fromTracks =
                collectionsDao.get(id, scope)
                    ?.takeIf { it.type == "album" }
                    ?.let { buildOfflineAlbum(it, dao.all(scope)) }
            fromTracks ?: albumDao.get(id, scope)?.let(::decodeAlbum)
        }
    }

    override suspend fun savePlaylist(playlist: PlaylistWithSongs): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            playlistDao.insert(
                CachedPlaylistEntity(
                    id = playlist.id,
                    json = json.encodeToString(playlist),
                    serverKey = scope(),
                ),
            )
            true
        }.getOrElse { error ->
            android.util.Log.w("SubiCache", "Не удалось кэшировать плейлист ${playlist.id}: ${error.message}")
            false
        }
    }

    override suspend fun cachedPlaylist(id: String): PlaylistWithSongs? = withContext(Dispatchers.IO) {
        val scope = scope()
        playlistDao.get(id, scope)
            ?.takeIf { isFresh(it.cachedAt) }
            ?.let(::decodePlaylist)
    }

    override suspend fun offlinePlaylist(id: String): PlaylistWithSongs? = withContext(Dispatchers.IO) {
        val scope = scope()
        cachedPlaylist(id) ?: run {
            val fromTracks =
                collectionsDao.get(id, scope)
                    ?.takeIf { it.type == "playlist" }
                    ?.let { buildOfflinePlaylist(it, dao.all(scope)) }
            fromTracks ?: playlistDao.get(id, scope)?.let(::decodePlaylist)
        }
    }

    override suspend fun setAlbumStarred(
        id: String,
        starred: Boolean,
    ) = withContext(Dispatchers.IO) {
        val scope = scope()
        val entity = albumDao.get(id, scope) ?: return@withContext
        val album = decodeAlbum(entity) ?: return@withContext
        albumDao.insert(
            entity.copy(
                json = json.encodeToString(album.copy(starred = if (starred) album.starred ?: LOCAL_STARRED else null)),
                cachedAt = System.currentTimeMillis(),
                serverKey = scope,
            ),
        )
    }

    override suspend fun deletePlaylistCache(id: String) = withContext(Dispatchers.IO) {
        playlistDao.delete(id, scope())
        Unit
    }

    override suspend fun setTrackStarred(
        id: String,
        starred: Boolean,
    ) = withContext(Dispatchers.IO) {
        val scope = scope()
        dao.get(id, scope)?.let { track ->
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
        // Одна транзакция вместо сотен одиночных UPDATE: на 165 лайкнутых
        // треках это убирает заметный простой при каждом refresh избранного
        val changed =
            dao.all(scope()).mapNotNull { track ->
                val index = indexById[track.id]
                if (track.starred != (index != null) || track.starredIndex != index) {
                    track.copy(starred = index != null, starredIndex = index)
                } else {
                    null
                }
            }
        if (changed.isNotEmpty()) dao.updateAll(changed)
    }

    /** Очистить только текущую область кэша (другие серверы не трогаем). */
    override suspend fun clearAll() = withContext(Dispatchers.IO) {
        val scope = scope()
        val paths = dao.paths(scope)
        runCatching {
            val dir = File(context.filesDir, OFFLINE_DIR)
            dir.listFiles()
                ?.filter { it.name.startsWith("${scope}_") || it.name.endsWith(".part") }
                ?.forEach { it.delete() }
        }.onFailure { error ->
            android.util.Log.w("SubiCache", "Очистка аудиофайлов: ${error.message}")
        }
        paths.forEach(::deletePath)
        dao.clear(scope)
        albumDao.clear(scope)
        playlistDao.clear(scope)
        collectionsDao.clear(scope)
        apiCacheDao.clear()
    }

    private fun DownloadedCollectionEntity.toDomain() = DownloadedCollection(
        id = id,
        name = name,
        coverArt = coverArt,
        trackCount = trackCount,
        isAlbum = type == "album",
    )

    private fun decodeAlbum(entity: CachedAlbumEntity): AlbumWithSongs? = runCatching {
        json.decodeFromString<AlbumWithSongs>(entity.json)
    }.getOrNull()

    private fun decodePlaylist(entity: CachedPlaylistEntity): PlaylistWithSongs? = runCatching {
        json.decodeFromString<PlaylistWithSongs>(entity.json)
    }.getOrNull()

    private fun isFresh(cachedAt: Long): Boolean = System.currentTimeMillis() - cachedAt <= METADATA_TTL_MS

    private suspend fun commit(
        track: PlaybackTrack,
        path: String,
        size: Long,
        scope: String,
    ) {
        // INSERT … REPLACE перезаписывает строку: лайк и позицию в избранном
        // сохраняем из прежней записи либо берём из последнего серверного списка
        val existing = dao.get(track.id, scope)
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
                serverKey = scope,
            ),
        )
        // При смене сервера/папки старый файл мог остаться под прежним именем
        if (existing != null && existing.filePath != path) deletePath(existing.filePath)
    }

    private fun deletePath(path: String) {
        if (path.startsWith("content://")) {
            runCatching {
                DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(path))
            }
        } else {
            File(path).delete()
        }
    }

    private fun downloadDir(): File = File(context.filesDir, OFFLINE_DIR).apply { mkdirs() }

    private fun sizeOf(
        resolver: ContentResolver,
        uri: Uri,
    ): Long = resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L

    /** Идентификатор трека может содержать символы, недопустимые в имени файла. */
    private fun safeName(id: String): String = safeNames.getOrPut(id) { SAFE_NAME.replace(id, "_").take(120) }

    /** SAF: временный документ не должен совпадать с итоговым именем. */
    private fun partialNameOf(name: String): String = "$name.part"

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
        val SAFE_NAME = Regex("[^A-Za-z0-9._-]")
        const val OFFLINE_DIR = "offline_audio"
        const val COVER_ART_SIZE = 300

        /** JSON альбома/плейлиста считается свежим 7 дней; offline — stale-as-last-resort. */
        const val METADATA_TTL_MS = 7L * 24 * 60 * 60 * 1000

        /** В кэше важна только не-null метка лайка, точный timestamp хранит сервер. */
        const val LOCAL_STARRED = "local"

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
