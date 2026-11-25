package ru.lazarus.subi.feature.search

import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.subsonic.Song

/** Чистая логика поиска по скачанным трекам (без сети и БД). */
internal object LocalSearch {
    /** Совпадение по названию, исполнителю или альбому (без учёта регистра). */
    fun matches(
        track: PlaybackTrack,
        query: String,
    ): Boolean = listOfNotNull(track.title, track.artist, track.album)
        .any { it.contains(query, ignoreCase = true) }

    /** Скачанный трек → DTO трека, чтобы переиспользовать выдачу поиска. */
    fun toSong(track: PlaybackTrack): Song = Song(
        id = track.id,
        title = track.title,
        album = track.album,
        artist = track.artist,
        coverArt = track.coverArt,
        duration = track.durationSec,
        starred = if (track.starred) "1" else null,
    )
}
