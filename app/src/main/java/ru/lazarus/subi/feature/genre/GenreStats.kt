package ru.lazarus.subi.feature.genre

import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.subsonic.Song

/** Жанр из библиотеки пользователя: название и число лайкнутых треков. */
data class UserGenre(
    val name: String,
    val trackCount: Int,
)

/** Исполнитель жанра: сводка по альбомам жанра. */
data class GenreArtist(
    val id: String,
    val name: String,
    val albumCount: Int,
    val coverArt: String?,
)

/** Чистая статистика жанров по избранным трекам — без сети и Android. */
internal object GenreStats {
    /** Топ жанров по числу треков; дубли по регистру объединяются. */
    fun topGenres(
        songs: List<Song>,
        limit: Int = 8,
    ): List<UserGenre> = songs
        .mapNotNull { it.genre?.trim()?.takeIf(String::isNotBlank) }
        .groupBy { it.lowercase() }
        .values
        .map { values -> UserGenre(name = values.first(), trackCount = values.size) }
        .sortedWith(compareByDescending<UserGenre> { it.trackCount }.thenBy { it.name })
        .take(limit)

    /** Уникальные исполнители альбомов жанра: по числу альбомов, затем по имени. */
    fun artistsFromAlbums(albums: List<Album>): List<GenreArtist> = albums
        .mapNotNull { album -> album.artist?.trim()?.takeIf(String::isNotBlank)?.let { album to it } }
        .groupBy { (_, name) -> name.lowercase() }
        .values
        .map { entries ->
            val first = entries.first().first
            GenreArtist(
                id = first.artistId ?: entries.first().second,
                name = entries.first().second,
                albumCount = entries.size,
                coverArt = first.coverArt,
            )
        }.sortedWith(compareByDescending<GenreArtist> { it.albumCount }.thenBy { it.name })

    /** Фильтр жанров по строке поиска (без учёта регистра). */
    fun search(
        genres: List<UserGenre>,
        query: String,
    ): List<UserGenre> = if (query.isBlank()) {
        genres
    } else {
        genres.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }
}
