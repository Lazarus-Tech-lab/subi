package ru.lazarus.subi.domain.repository

import ru.lazarus.subi.subsonic.AlbumList2Payload
import ru.lazarus.subi.subsonic.AlbumWithSongs
import ru.lazarus.subi.subsonic.ArtistInfo2Payload
import ru.lazarus.subi.subsonic.ArtistWithAlbums
import ru.lazarus.subi.subsonic.ArtistsPayload
import ru.lazarus.subi.subsonic.RandomSongsPayload
import ru.lazarus.subi.subsonic.Starred2Payload
import ru.lazarus.subi.subsonic.TopSongsPayload

/**
 * Каталог сервера: списки, альбомы, артисты (Subsonic browsing/lists).
 *
 * Также собирает URL для «внешних» потребителей (Coil, Media3) —
 * они не делают запрос, но подписывают его сохранённой сессией.
 */
interface CatalogRepository {
    suspend fun getAlbumList2(
        type: String,
        size: Int? = null,
        offset: Int? = null,
        fromYear: Int? = null,
        toYear: Int? = null,
        genre: String? = null,
        musicFolderId: String? = null,
    ): AlbumList2Payload

    suspend fun getRandomSongs(
        size: Int? = null,
        genre: String? = null,
        fromYear: Int? = null,
        toYear: Int? = null,
        musicFolderId: String? = null,
    ): RandomSongsPayload

    suspend fun getArtists(musicFolderId: String? = null): ArtistsPayload

    suspend fun getArtist(id: String): ArtistWithAlbums

    suspend fun getAlbum(id: String): AlbumWithSongs

    suspend fun getStarred2(musicFolderId: String? = null): Starred2Payload

    suspend fun getTopSongs(
        artist: String,
        count: Int? = null,
    ): TopSongsPayload

    suspend fun getArtistInfo2(
        id: String,
        count: Int? = null,
        includeNotPresent: Boolean? = null,
    ): ArtistInfo2Payload

    /** Полный URL `getCoverArt` — для Coil (без запроса к серверу). */
    fun coverArtUrl(
        coverArtId: String?,
        size: Int? = null,
        signed: Boolean = false,
    ): String?

    /** URL потока `stream` с авторизацией — для Media3 (без запроса). */
    fun streamUrl(id: String): String?
}
