package ru.lazarus.subi.domain.model

import ru.lazarus.subi.subsonic.Song

/**
 * Трек в очереди воспроизведения — то, что умеет плеер (docs/ARCHITECTURE.md §4.2).
 *
 * Отличается от [Track]: не привязан к конкретному экрану каталога и
 * несёт только то, что нужно для построения `MediaItem` и UI.
 *
 * @param coverArt идентификатор обложки (`coverArt` из API) — не URL;
 *   URL формирует `SubsonicClientFactory.coverArtUrl`
 * @param starred признак «в избранном» (звезда на сервере)
 */
data class PlaybackTrack(
    val id: String,
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val coverArt: String? = null,
    val durationSec: Int? = null,
    val starred: Boolean = false,
) {
    val durationFormatted: String?
        get() = durationSec?.let { formatDuration(it) }
}

/** Трек из Subsonic API → модель плеера. */
fun Song.toPlaybackTrack(): PlaybackTrack = PlaybackTrack(
    id = id,
    title = title,
    artist = artist,
    album = album,
    coverArt = coverArt,
    durationSec = duration,
    starred = starred != null,
)

/** Трек каталога → модель плеера. */
fun Track.toPlaybackTrack(): PlaybackTrack = PlaybackTrack(
    id = id,
    title = title,
    artist = artist,
    album = album,
    coverArt = coverArt,
    durationSec = duration,
    starred = starred != null,
)
