package ru.lazarus.subi.domain.repository

import ru.lazarus.subi.subsonic.SearchResult3Payload

/** Поиск по каталогу (Subsonic search3, ID3-based). */
interface SearchRepository {
    suspend fun search3(
        query: String,
        artistCount: Int? = null,
        artistOffset: Int? = null,
        albumCount: Int? = null,
        albumOffset: Int? = null,
        songCount: Int? = null,
        songOffset: Int? = null,
        musicFolderId: String? = null,
    ): SearchResult3Payload
}
