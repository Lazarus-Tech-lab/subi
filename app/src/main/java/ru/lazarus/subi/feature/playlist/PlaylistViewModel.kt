package ru.lazarus.subi.feature.playlist

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.data.image.PlaylistCoverStore
import ru.lazarus.subi.data.navidrome.NavidromeClient
import ru.lazarus.subi.data.prefs.CrossfadeStore
import ru.lazarus.subi.domain.model.CrossfadeSetting
import ru.lazarus.subi.domain.model.CrossfadeSource
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.domain.repository.PlaylistRepository
import ru.lazarus.subi.service.FavoriteCacheService
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.Child
import ru.lazarus.subi.subsonic.PlaylistWithSongs
import ru.lazarus.subi.subsonic.Song
import javax.inject.Inject

data class PlaylistUiState(
    val loading: Boolean = true,
    val name: String = "",
    val owner: String? = null,
    val coverArt: String? = null,
    /** Своя картинка пользователя (file://), если задана. */
    val customCover: String? = null,
    val tracks: List<Child> = emptyList(),
    val error: String? = null,
    /** Операция редактирования/скачивания в процессе. */
    val busy: Boolean = false,
    val actionError: String? = null,
    /** Плейлист удалён — экран нужно закрыть. */
    val deleted: Boolean = false,
    /** Кандидаты для добавления (избранные треки). */
    val candidates: List<Song> = emptyList(),
    val candidatesLoading: Boolean = false,
    /** Порядок треков менялся в режиме редактирования и ждёт сохранения. */
    val orderChanged: Boolean = false,
    val crossfade: CrossfadeSetting = CrossfadeSetting.INHERIT,
)

/** Экран плейлиста (docs/UX.md §3.3): воспроизведение, редактирование, офлайн. */
@HiltViewModel
class PlaylistViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val playlists: PlaylistRepository,
    private val catalog: CatalogRepository,
    private val playerController: PlayerController,
    private val coverArtResolver: CoverArtResolver,
    private val playlistCovers: PlaylistCoverStore,
    private val navidrome: NavidromeClient,
    private val musicCache: MusicCacheRepository,
    private val crossfadeStore: CrossfadeStore,
) : ViewModel() {
    private val playlistId: String = savedStateHandle["playlistId"] ?: ""
    private val crossfadeSource = CrossfadeSource.Playlist(playlistId)

    /** Порядок на момент входа в режим редактирования (до перетаскиваний). */
    private var orderSnapshot: List<String>? = null

    private val _state = MutableStateFlow(PlaylistUiState())
    val state: StateFlow<PlaylistUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            crossfadeStore.settingFlow(crossfadeSource).collect { setting ->
                _state.update { it.copy(crossfade = setting) }
            }
        }
        viewModelScope.launch {
            // Как у альбомов: скачанный плейлист открывается из кэша сразу,
            // а сервер только обновляет данные в фоне
            val local = runCatching { musicCache.offlinePlaylist(playlistId) }.getOrNull()
            if (local != null) {
                show(local)
                runCatching { playlists.getPlaylist(playlistId) }
                    .onSuccess { fresh ->
                        musicCache.savePlaylist(fresh)
                        show(fresh)
                    }
                return@launch
            }

            runCatching { playlists.getPlaylist(playlistId) }
                .onSuccess { playlist ->
                    musicCache.savePlaylist(playlist)
                    show(playlist)
                }
                .onFailure { e ->
                    android.util.Log.w("SubiPlaylist", "getPlaylist: ${e.message}")
                    _state.update {
                        it.copy(loading = false, error = context.getString(R.string.playlist_unavailable))
                    }
                }
        }
    }

    private fun show(playlist: PlaylistWithSongs) {
        _state.update {
            it.copy(
                loading = false,
                error = null,
                name = playlist.name,
                owner = playlist.owner,
                coverArt = playlist.coverArt,
                customCover = playlistCovers.model(playlistId),
                tracks = playlist.entry,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            coverArtResolver.ensure(playlist.coverArt)
            playlist.entry.forEach { coverArtResolver.ensure(it.coverArt) }
        }
    }

    fun play(fromIndex: Int = 0) {
        val tracks = _state.value.tracks.map { it.toPlaybackTrack() }
        if (tracks.isNotEmpty()) playerController.play(tracks, fromIndex, crossfadeSource)
    }

    /** Индивидуальная настройка плавного перехода для этого плейлиста. */
    fun setCrossfade(setting: CrossfadeSetting) = viewModelScope.launch {
        crossfadeStore.setSetting(crossfadeSource, setting)
    }

    /** Поставить трек следующим в текущую очередь, не очищая её. */
    fun playNext(index: Int) {
        val track = _state.value.tracks.getOrNull(index) ?: return
        playerController.playNext(track.toPlaybackTrack())
    }

    fun shuffle() {
        val tracks =
            _state.value.tracks
                .map { it.toPlaybackTrack() }
                .shuffled()
        if (tracks.isNotEmpty()) playerController.play(tracks, source = crossfadeSource)
    }

    /** Вход в режим редактирования: запоминаем исходный порядок треков. */
    fun beginEdit() {
        orderSnapshot = _state.value.tracks.map { it.id }
        _state.update { it.copy(orderChanged = false, actionError = null) }
    }

    /** Перетаскивание меняет только локальный список — запрос идёт при выходе из режима. */
    fun moveTrack(
        from: Int,
        to: Int,
    ) {
        val before = _state.value.tracks
        if (from !in before.indices || to !in before.indices || from == to) return
        val moved = before.toMutableList().apply { add(to, removeAt(from)) }
        val changed = orderSnapshot?.let { it != moved.map { track -> track.id } } ?: true
        _state.update { it.copy(tracks = moved, orderChanged = changed) }
    }

    /** Отправить накопленный порядок на сервер одним проходом. */
    fun commitOrder(
        onDone: () -> Unit = {},
    ) {
        val snapshot = orderSnapshot ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val desired = _state.value.tracks
            var failure: Throwable? = null
            if (snapshot != desired.map { track -> track.id }) {
                val working = snapshot.toMutableList()
                for ((index, track) in desired.withIndex()) {
                    val at = working.indexOf(track.id)
                    if (at >= 0 && at != index && failure == null) {
                        failure =
                            runCatching { navidrome.reorderPlaylistTrack(playlistId, at, index) }
                                .exceptionOrNull()
                        if (failure == null) working.add(index, working.removeAt(at))
                    }
                }
            }
            if (failure != null) restoreOrder(snapshot, desired)
            orderSnapshot = null
            _state.update {
                it.copy(
                    busy = false,
                    orderChanged = false,
                    actionError = failure?.let { error -> context.getString(R.string.playlist_order_error, error.message) },
                )
            }
            if (failure == null) {
                refreshCache()?.let { fresh -> _state.update { current -> current.copy(tracks = fresh.entry) } }
                onDone()
            }
        }
    }

    /** Вернуть порядок, который был до режима редактирования. */
    fun discardOrder() {
        val snapshot = orderSnapshot ?: return
        restoreOrder(snapshot, _state.value.tracks)
        orderSnapshot = null
        _state.update { it.copy(orderChanged = false) }
    }

    /** Восстановить исходный порядок, сохранив треки, добавленные за это время. */
    private fun restoreOrder(snapshot: List<String>, current: List<Child>) {
        val buckets = current.groupBy { it.id }.mapValues { it.value.toMutableList() }
        val restored = snapshot.mapNotNull { buckets[it]?.removeFirstOrNull() }
        val extra = buckets.values.flatMap { it.toList() }
        _state.update { it.copy(tracks = restored + extra) }
    }

    /** Скачать все треки плейлиста и сохранить его данные для офлайн-открытия. */
    fun download() = FavoriteCacheService.startPlaylist(context, playlistId)

    fun clearActionError() = _state.update { it.copy(actionError = null) }

    /** Переименовать плейлист на сервере. */
    fun rename(newName: String) = edit {
        val name = newName.trim()
        if (name.isEmpty()) error(context.getString(R.string.playlist_enter_name))
        playlists.updatePlaylist(playlistId, name = name)
        _state.update { it.copy(name = name) }
        refreshCache()
    }

    /** Поставить свою обложку: в Navidrome — на сервер, плюс локальная копия. */
    fun setCover(uri: Uri) = edit {
        if (!playlistCovers.save(playlistId, uri)) error(context.getString(R.string.playlist_read_image_error))
        val uploaded =
            runCatching {
                navidrome.uploadPlaylistImage(playlistId, playlistCovers.file(playlistId))
                true
            }.getOrDefault(false)
        val fresh = refreshCache()
        _state.update {
            it.copy(
                coverArt = fresh?.coverArt ?: it.coverArt,
                customCover = playlistCovers.model(playlistId),
                actionError =
                if (uploaded) {
                    null
                } else {
                    context.getString(R.string.playlist_local_only)
                },
            )
        }
    }

    /** Вернуть обложку с сервера (удалив и серверную, и локальную картинку). */
    fun resetCover() = edit {
        val removed = runCatching {
            navidrome.removePlaylistImage(playlistId)
            true
        }.getOrDefault(false)
        playlistCovers.delete(playlistId)
        val fresh = refreshCache()
        _state.update {
            it.copy(
                coverArt = fresh?.coverArt ?: it.coverArt,
                customCover = null,
                actionError =
                if (removed) {
                    null
                } else {
                    context.getString(R.string.playlist_remove_server_error)
                },
            )
        }
    }

    /** Удалить трек по позиции в плейлисте. */
    fun removeTrack(index: Int) = edit {
        playlists.updatePlaylist(playlistId, songIndicesToRemove = listOf(index))
        _state.update { state -> state.copy(tracks = state.tracks.filterIndexed { i, _ -> i != index }) }
        refreshCache()
    }

    /** Добавить выбранные треки (из избранного) в конец плейлиста. */
    fun addTracks(ids: List<String>) = edit {
        if (ids.isEmpty()) return@edit
        playlists.updatePlaylist(playlistId, songIdsToAdd = ids)
        val updated = refreshCache()
        if (updated != null) _state.update { it.copy(tracks = updated.entry) }
    }

    /** Загрузить список треков, которые можно добавить (избранные). */
    fun loadCandidates() {
        if (_state.value.candidatesLoading || _state.value.candidates.isNotEmpty()) return
        _state.update { it.copy(candidatesLoading = true) }
        viewModelScope.launch {
            runCatching {
                catalog
                    .getStarred2()
                    .song
                    .filterNot { candidate -> _state.value.tracks.any { it.id == candidate.id } }
            }.onSuccess { songs ->
                _state.update { it.copy(candidates = songs, candidatesLoading = false) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        candidatesLoading = false,
                        actionError = error.message ?: context.getString(R.string.playlist_load_tracks_error),
                    )
                }
            }
        }
    }

    /** Удалить плейлист: сначала на сервере, потом локальный кэш. */
    fun delete() = edit {
        playlists.deletePlaylist(playlistId)
        playlistCovers.delete(playlistId)
        musicCache.deletePlaylistCache(playlistId)
        musicCache.removeCollection(playlistId)
        _state.update { it.copy(deleted = true) }
    }

    /** Общая обёртка для операций редактирования. */
    private inline fun edit(crossinline block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, actionError = null) }
            runCatching { block() }
                .onFailure { error ->
                    _state.update {
                        it.copy(actionError = error.message ?: context.getString(R.string.playlist_operation_error))
                    }
                }
            _state.update { it.copy(busy = false) }
        }
    }

    /** Обновить сохранённые данные плейлиста после изменений на сервере. */
    private suspend fun refreshCache(): PlaylistWithSongs? = runCatching {
        playlists.getPlaylist(playlistId).also { musicCache.savePlaylist(it) }
    }.getOrNull()

    fun coverArtUrl(
        id: String?,
        size: Int = 400,
    ): String? = coverArtResolver.model(id, size)
}
