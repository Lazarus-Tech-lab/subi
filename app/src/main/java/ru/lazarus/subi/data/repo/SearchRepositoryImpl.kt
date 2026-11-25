package ru.lazarus.subi.data.repo

import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.SearchRepository
import ru.lazarus.subi.subsonic.SearchResult3Payload
import ru.lazarus.subi.subsonic.SubsonicClient
import javax.inject.Inject
import javax.inject.Singleton

/** Делегат поиска сохранённой сессии. */
@Singleton
class SearchRepositoryImpl
@Inject
constructor(
    private val clientFactory: SubsonicClientFactory,
) : SearchRepository {
    override suspend fun search3(
        query: String,
        artistCount: Int?,
        artistOffset: Int?,
        albumCount: Int?,
        albumOffset: Int?,
        songCount: Int?,
        songOffset: Int?,
        musicFolderId: String?,
    ): SearchResult3Payload = client().search3(
        query,
        artistCount,
        artistOffset,
        albumCount,
        albumOffset,
        songCount,
        songOffset,
        musicFolderId,
    )

    private fun client(): SubsonicClient = clientFactory.get() ?: error("Нет активной сессии сервера")
}
