package ru.lazarus.subi.domain.repository

import ru.lazarus.subi.subsonic.EmptyPayload

/** Аннотации медиа: «звёздочка» у треков/альбомов/артистов (Subsonic star/unstar). */
interface MediaAnnotationRepository {
    suspend fun star(
        ids: List<String>? = null,
        albumIds: List<String>? = null,
        artistIds: List<String>? = null,
    ): EmptyPayload

    suspend fun unstar(
        ids: List<String>? = null,
        albumIds: List<String>? = null,
        artistIds: List<String>? = null,
    ): EmptyPayload
}
