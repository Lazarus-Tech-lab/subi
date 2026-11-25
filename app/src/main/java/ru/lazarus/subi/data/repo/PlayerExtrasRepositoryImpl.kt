package ru.lazarus.subi.data.repo

import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.PlayerExtrasRepository
import ru.lazarus.subi.subsonic.LyricsListPayload
import ru.lazarus.subi.subsonic.LyricsPayload
import ru.lazarus.subi.subsonic.SimilarSongsPayload
import ru.lazarus.subi.subsonic.SubsonicClient
import javax.inject.Inject
import javax.inject.Singleton

/** Делегат текстов песен и похожих треков сохранённой сессии. */
@Singleton
class PlayerExtrasRepositoryImpl
@Inject
constructor(
    private val clientFactory: SubsonicClientFactory,
) : PlayerExtrasRepository {
    override suspend fun getLyrics(
        artist: String?,
        title: String?,
    ): LyricsPayload = client().getLyrics(artist, title)

    override suspend fun getLyricsBySongId(id: String): LyricsListPayload = client().getLyricsBySongId(id)

    override suspend fun getSimilarSongs(
        id: String,
        count: Int?,
    ): SimilarSongsPayload = client().getSimilarSongs(id, count)

    override suspend fun getSimilarSongs2(
        id: String,
        count: Int?,
    ): SimilarSongsPayload = client().getSimilarSongs2(id, count)

    private fun client(): SubsonicClient = clientFactory.get() ?: error("Нет активной сессии сервера")
}
