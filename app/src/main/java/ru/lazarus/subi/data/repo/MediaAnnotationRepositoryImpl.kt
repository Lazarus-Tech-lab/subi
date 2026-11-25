package ru.lazarus.subi.data.repo

import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.MediaAnnotationRepository
import ru.lazarus.subi.subsonic.EmptyPayload
import ru.lazarus.subi.subsonic.SubsonicClient
import javax.inject.Inject
import javax.inject.Singleton

/** Делегат star/unstar сохранённой сессии. */
@Singleton
class MediaAnnotationRepositoryImpl
@Inject
constructor(
    private val clientFactory: SubsonicClientFactory,
) : MediaAnnotationRepository {
    override suspend fun star(
        ids: List<String>?,
        albumIds: List<String>?,
        artistIds: List<String>?,
    ): EmptyPayload = client().star(ids, albumIds, artistIds)

    override suspend fun unstar(
        ids: List<String>?,
        albumIds: List<String>?,
        artistIds: List<String>?,
    ): EmptyPayload = client().unstar(ids, albumIds, artistIds)

    private fun client(): SubsonicClient = clientFactory.get() ?: error("Нет активной сессии сервера")
}
