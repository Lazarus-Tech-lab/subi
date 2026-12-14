package ru.lazarus.subi.domain.model

import ru.lazarus.subi.subsonic.Child
import ru.lazarus.subi.subsonic.Song
import ru.lazarus.subi.subsonic.Album as ServerAlbum
import ru.lazarus.subi.subsonic.Artist as ServerArtist
import ru.lazarus.subi.subsonic.Playlist as ServerPlaylist

/*
 * «Итоги года»: всё, что можно честно посчитать по данным Subsonic-сервера.
 *
 * У сервера нет разметки прослушиваний по датам: `playCount` — накопительный
 * счётчик, а у плейлиста его нет вовсе. Поэтому часы здесь — оценка
 * `∑ playCount × duration`, а плейлист ранжируется по сумме прослушиваний
 * входящих в него треков. VM/UI обязаны подписывать эти цифры как оценку.
 */

/** Один слайд-«рекорд»: кто/что, подпись и обложка. */
data class ReviewHighlight(
    val id: String?,
    val title: String,
    val subtitle: String?,
    val coverArt: String?,
    val plays: Long = 0,
)

/** Готовый результат для экрана итогов. */
data class YearInReview(
    val year: Int,
    val artist: ReviewHighlight?,
    val album: ReviewHighlight?,
    val playlist: ReviewHighlight?,
    val track: ReviewHighlight?,
    /** Примерное число прослушанных минут; null — данных нет. */
    val minutesEstimate: Long?,
) {
    val hasData: Boolean
        get() = artist != null || album != null || playlist != null || track != null
}

/** Нормализованный трек: Song и Child (из плейлиста) приводятся к одному виду. */
data class ReviewSong(
    val id: String,
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val coverArt: String? = null,
    val durationSec: Int? = null,
    val playCount: Long = 0,
)

fun Song.toReviewSong(): ReviewSong = ReviewSong(
    id = id,
    title = title,
    artist = artist,
    album = album,
    coverArt = coverArt,
    durationSec = duration,
    playCount = playCount ?: 0,
)

fun Child.toReviewSong(): ReviewSong = ReviewSong(
    id = id,
    title = title,
    artist = artist,
    album = album,
    coverArt = coverArt,
    durationSec = duration,
    playCount = playCount ?: 0,
)

/** Сырые данные сервера, собранные [YearInReviewViewModel]. */
data class YearInReviewInput(
    val year: Int,
    val starredArtists: List<ServerArtist> = emptyList(),
    val albums: List<ServerAlbum> = emptyList(),
    val songs: List<ReviewSong> = emptyList(),
    val playlists: List<ServerPlaylist> = emptyList(),
    /** Треки плейлиста по id плейлиста (только первые N плейлистов). */
    val playlistEntries: Map<String, List<ReviewSong>> = emptyMap(),
)

/** Чистый расчёт итогов: без Android, сети и Compose. */
object YearInReviewCalculator {
    fun calculate(input: YearInReviewInput): YearInReview {
        val songs = input.songs
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }

        return YearInReview(
            year = input.year,
            artist = favoriteArtist(input),
            album = favoriteAlbum(input.albums),
            playlist = favoritePlaylist(input),
            track = favoriteTrack(songs),
            minutesEstimate = estimateMinutes(songs),
        )
    }

    private fun favoriteArtist(input: YearInReviewInput): ReviewHighlight? {
        val playsByArtist =
            input.albums
                .mapNotNull { album ->
                    val key = artistKey(album.artistId, album.artist) ?: return@mapNotNull null
                    key to album
                }
                .groupingBy { it.first }
                .fold(0L) { total, (_, album) -> total + (album.playCount ?: 0) }

        val best =
            playsByArtist.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.let { (key, plays) ->
                val artist =
                    input.starredArtists.firstOrNull { it.id == key || it.name.equals(key, true) }
                        ?: input.albums.firstOrNull { artistKey(it.artistId, it.artist) == key }?.let {
                            ServerArtist(
                                id = it.artistId ?: key,
                                name = it.artist ?: key,
                                coverArt = it.coverArt,
                            )
                        } ?: return@let null
                artist to plays
            }
        // Нет счётчиков по альбомам — берём самого свежо добавленного в избранное.
        val starred = input.starredArtists.maxByOrNull { it.starred.orEmpty() }
        return when {
            best != null -> {
                val (artist, plays) = best
                ReviewHighlight(
                    id = artist.id,
                    title = artist.name,
                    subtitle = null,
                    coverArt = artist.coverArt,
                    plays = plays,
                )
            }

            starred != null ->
                ReviewHighlight(
                    id = starred.id,
                    title = starred.name,
                    subtitle = null,
                    coverArt = starred.coverArt,
                )

            else -> null
        }
    }

    private fun favoriteAlbum(albums: List<ServerAlbum>): ReviewHighlight? {
        val best = albums.filter { (it.playCount ?: 0) > 0 }.maxByOrNull { it.playCount ?: 0 } ?: return null
        return ReviewHighlight(
            id = best.id,
            title = best.name,
            subtitle = best.artist,
            coverArt = best.coverArt,
            plays = best.playCount ?: 0,
        )
    }

    private fun favoritePlaylist(input: YearInReviewInput): ReviewHighlight? {
        val ranked =
            input.playlists.map { playlist ->
                val entries = input.playlistEntries[playlist.id].orEmpty()
                playlist to entries.sumOf { it.playCount }
            }
        val (playlist, plays) = ranked.maxByOrNull { (_, total) -> total } ?: return null
        return if (plays > 0 || playlist.songCount > 0) {
            ReviewHighlight(
                id = playlist.id,
                title = playlist.name,
                subtitle = null,
                coverArt =
                playlist.coverArt
                    ?: input.playlistEntries[playlist.id].orEmpty().firstOrNull { it.coverArt != null }?.coverArt,
                plays = plays,
            )
        } else {
            null
        }
    }

    private fun favoriteTrack(songs: List<ReviewSong>): ReviewHighlight? {
        val best = songs.filter { it.playCount > 0 }.maxByOrNull { it.playCount } ?: return null
        return ReviewHighlight(
            id = best.id,
            title = best.title,
            subtitle = listOfNotNull(best.artist, best.album).distinct().joinToString(" · "),
            coverArt = best.coverArt,
            plays = best.playCount,
        )
    }

    private fun estimateMinutes(songs: List<ReviewSong>): Long? {
        if (songs.isEmpty()) return null
        val seconds = songs.sumOf { it.playCount * (it.durationSec ?: 0).toLong() }
        return if (seconds > 0) seconds / 60 else null
    }

    private fun artistKey(id: String?, name: String?): String? = id?.takeIf { it.isNotBlank() } ?: name?.takeIf { it.isNotBlank() }
}
