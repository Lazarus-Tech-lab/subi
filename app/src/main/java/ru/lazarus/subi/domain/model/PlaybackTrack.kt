package ru.lazarus.subi.domain.model

import ru.lazarus.subi.subsonic.Child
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
    /** Id артиста — переход к исполнителю из плеера (docs/UX.md §1.3). */
    val artistId: String? = null,
    val album: String? = null,
    val coverArt: String? = null,
    val durationSec: Int? = null,
    val starred: Boolean = false,
    /** Формат аудио из Subsonic (`suffix`/`contentType`): MP3, OPUS, FLAC… */
    val format: String? = null,
    /** Размер файла с сервера — для прогресса скачивания в байтах. */
    val sizeBytes: Long? = null,
) {
    val durationFormatted: String?
        get() = durationSec?.let { formatDuration(it) }
}

/** Трек из Subsonic API → модель плеера. */
fun Song.toPlaybackTrack(): PlaybackTrack = PlaybackTrack(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    coverArt = coverArt,
    durationSec = duration,
    starred = starred != null,
    format = audioFormat(suffix, contentType),
    sizeBytes = size,
)

/** Привести `suffix`/`contentType` Subsonic к короткой подписи формата. */
private fun audioFormat(
    suffix: String?,
    contentType: String?,
): String? {
    val raw =
        suffix?.takeIf { it.isNotBlank() }
            ?: contentType?.substringAfter('/', "")?.takeIf { it.isNotBlank() }
            ?: return null
    return when (raw.lowercase()) {
        "mpeg", "mp3" -> "MP3"
        "mp4", "m4a" -> "M4A"
        else -> raw.uppercase()
    }
}

/** Child из Subsonic (getTopSongs, плейлисты) → модель плеера. */
fun Child.toPlaybackTrack(): PlaybackTrack = PlaybackTrack(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    coverArt = coverArt,
    durationSec = duration,
    starred = starred != null,
    format = audioFormat(suffix, contentType),
    sizeBytes = size,
)

/** Трек каталога → модель плеера. */
fun Track.toPlaybackTrack(): PlaybackTrack = PlaybackTrack(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    coverArt = coverArt,
    durationSec = duration,
    starred = starred != null,
)
