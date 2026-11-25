package ru.lazarus.subi.data.repo

import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.PlaylistRepository
import ru.lazarus.subi.subsonic.EmptyPayload
import ru.lazarus.subi.subsonic.PlaylistWithSongs
import ru.lazarus.subi.subsonic.PlaylistsPayload
import ru.lazarus.subi.subsonic.SubsonicClient
import javax.inject.Inject
import javax.inject.Singleton

/** Делегат плейлистов сохранённой сессии. */
@Singleton
class PlaylistRepositoryImpl
@Inject
constructor(
    private val clientFactory: SubsonicClientFactory,
) : PlaylistRepository {
    override suspend fun getPlaylists(username: String?): PlaylistsPayload = client().getPlaylists(username)

    override suspend fun getPlaylist(id: String): PlaylistWithSongs = client().getPlaylist(id)

    override suspend fun createPlaylist(
        playlistId: String?,
        name: String?,
        songIds: List<String>?,
    ): PlaylistWithSongs = client().createPlaylist(playlistId, name, songIds)

    override suspend fun updatePlaylist(
        playlistId: String,
        name: String?,
        comment: String?,
        public: Boolean?,
        songIdsToAdd: List<String>?,
        songIndicesToRemove: List<Int>?,
    ): EmptyPayload = client().updatePlaylist(
        playlistId,
        name,
        comment,
        public,
        songIdsToAdd,
        songIndicesToRemove,
    )

    override suspend fun deletePlaylist(id: String): EmptyPayload = client().deletePlaylist(id)

    private fun client(): SubsonicClient = clientFactory.get() ?: error("Нет активной сессии сервера")
}
