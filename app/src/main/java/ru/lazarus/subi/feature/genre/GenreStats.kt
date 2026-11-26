package ru.lazarus.subi.feature.genre

import ru.lazarus.subi.subsonic.Song

/** Жанр из библиотеки пользователя: название и число лайкнутых треков. */
data class UserGenre(
    val name: String,
    val trackCount: Int,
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
