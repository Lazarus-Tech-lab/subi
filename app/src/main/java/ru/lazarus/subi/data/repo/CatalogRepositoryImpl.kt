package ru.lazarus.subi.data.repo

import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.subsonic.AlbumList2Payload
import ru.lazarus.subi.subsonic.AlbumWithSongs
import ru.lazarus.subi.subsonic.ArtistInfo2Payload
import ru.lazarus.subi.subsonic.ArtistWithAlbums
import ru.lazarus.subi.subsonic.ArtistsPayload
import ru.lazarus.subi.subsonic.RandomSongsPayload
import ru.lazarus.subi.subsonic.Starred2Payload
import ru.lazarus.subi.subsonic.SubsonicClient
import ru.lazarus.subi.subsonic.TopSongsPayload
import javax.inject.Inject
import javax.inject.Singleton

/** Делегат каталога сохранённой сессии (клиент кэшируется фабрикой). */
@Singleton
class CatalogRepositoryImpl
@Inject
constructor(
    private val clientFactory: SubsonicClientFactory,
) : CatalogRepository {
    override suspend fun getAlbumList2(
        type: String,
        size: Int?,
        offset: Int?,
        fromYear: Int?,
        toYear: Int?,
        genre: String?,
        musicFolderId: String?,
    ): AlbumList2Payload = client().getAlbumList2(type, size, offset, fromYear, toYear, genre, musicFolderId)

    override suspend fun getRandomSongs(
        size: Int?,
        genre: String?,
        fromYear: Int?,
        toYear: Int?,
        musicFolderId: String?,
    ): RandomSongsPayload = client().getRandomSongs(size, genre, fromYear, toYear, musicFolderId)

    override suspend fun getArtists(musicFolderId: String?): ArtistsPayload = client().getArtists(musicFolderId)

    override suspend fun getArtist(id: String): ArtistWithAlbums = client().getArtist(id)

    override suspend fun getAlbum(id: String): AlbumWithSongs = client().getAlbum(id)

    override suspend fun getStarred2(musicFolderId: String?): Starred2Payload = client().getStarred2(musicFolderId)

    override suspend fun getTopSongs(
        artist: String,
        count: Int?,
    ): TopSongsPayload = client().getTopSongs(artist, count)

    override suspend fun getArtistInfo2(
        id: String,
        count: Int?,
        includeNotPresent: Boolean?,
    ): ArtistInfo2Payload = client().getArtistInfo2(id, count, includeNotPresent)

    override fun coverArtUrl(
        coverArtId: String?,
        size: Int?,
        signed: Boolean,
    ): String? = clientFactory.coverArtUrl(coverArtId, size, signed)

    override fun streamUrl(id: String): String? = clientFactory.streamUrl(id)

    private fun client(): SubsonicClient = clientFactory.get() ?: error("Нет активной сессии сервера")
}
