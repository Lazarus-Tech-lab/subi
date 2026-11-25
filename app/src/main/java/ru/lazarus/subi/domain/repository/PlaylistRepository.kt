package ru.lazarus.subi.domain.repository

import ru.lazarus.subi.subsonic.EmptyPayload
import ru.lazarus.subi.subsonic.PlaylistWithSongs
import ru.lazarus.subi.subsonic.PlaylistsPayload

/** Плейлисты сервера: чтение и редактирование (Subsonic playlists). */
interface PlaylistRepository {
    suspend fun getPlaylists(username: String? = null): PlaylistsPayload

    suspend fun getPlaylist(id: String): PlaylistWithSongs

    /** Создать или обновить плейлист (списком id треков). */
    suspend fun createPlaylist(
        playlistId: String? = null,
        name: String? = null,
        songIds: List<String>? = null,
    ): PlaylistWithSongs

    suspend fun updatePlaylist(
        playlistId: String,
        name: String? = null,
        comment: String? = null,
        public: Boolean? = null,
        songIdsToAdd: List<String>? = null,
        songIndicesToRemove: List<Int>? = null,
    ): EmptyPayload

    suspend fun deletePlaylist(id: String): EmptyPayload
}
