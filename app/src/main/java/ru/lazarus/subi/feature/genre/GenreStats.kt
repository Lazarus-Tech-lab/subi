package ru.lazarus.subi.feature.genre

import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.subsonic.Song

/**
 * Жанр из библиотеки пользователя: название, число избранных треков,
 * случайная обложка и счётчик исполнителей (с сервера).
 */
data class UserGenre(
    val name: String,
    /** Число избранных треков — ранжирует топ жанров, на экране не показываем. */
    val trackCount: Int,
    /** Случайная обложка одного из избранных треков жанра. */
    val coverArt: String? = null,
    /** Число исполнителей жанра по альбомам с сервера; `null` — ещё не загружено. */
    val artistCount: Int? = null,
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
        .mapNotNull { song ->
            song.genre
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?.let { it to song }
        }.groupBy({ (name, _) -> name.lowercase() }, { (_, song) -> song })
        .values
        .map { group ->
            UserGenre(
                name = group.first().genre!!.trim(),
                trackCount = group.size,
                coverArt =
                group
                    .mapNotNull { song -> song.coverArt?.takeIf { it.isNotBlank() } }
                    .shuffled()
                    .firstOrNull(),
            )
        }
        .sortedWith(compareByDescending<UserGenre> { it.trackCount }.thenBy { it.name })
        .take(limit)

    /** Случайная обложка альбома для каждого жанра из избранных альбомов. */
    fun coversByGenre(albums: List<ru.lazarus.subi.subsonic.Album>): Map<String, String> = albums
        .mapNotNull { album ->
            val genre = album.genre?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val cover = album.coverArt?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            genre.lowercase() to cover
        }.groupBy({ it.first }, { it.second })
        .mapValues { (_, covers) -> covers.shuffled().first() }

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

    /**
     * Число исполнителей по именам из альбомов жанра — ровно размер
     * [artistsFromAlbums] (та же нормализация имён), только без построения списка.
     */
    fun artistCount(artists: List<String?>): Int = artists
        .mapNotNull { it?.trim()?.takeIf(String::isNotBlank)?.lowercase() }
        .distinct()
        .count()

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
