package ru.lazarus.subi.domain.repository

import ru.lazarus.subi.subsonic.LyricsListPayload
import ru.lazarus.subi.subsonic.LyricsPayload
import ru.lazarus.subi.subsonic.SimilarSongsPayload

/** Дополнения плеера: тексты песен и подбор похожих треков. */
interface PlayerExtrasRepository {
    /** Текст песни (обычный Subsonic-метод). */
    suspend fun getLyrics(
        artist: String? = null,
        title: String? = null,
    ): LyricsPayload

    /** Текст песни по id трека (OpenSubsonic) — предпочтительный вариант. */
    suspend fun getLyricsBySongId(id: String): LyricsListPayload

    /** Похожие песни (folder-based). */
    suspend fun getSimilarSongs(
        id: String,
        count: Int? = null,
    ): SimilarSongsPayload

    /** Похожие песни (ID3-based). */
    suspend fun getSimilarSongs2(
        id: String,
        count: Int? = null,
    ): SimilarSongsPayload
}
