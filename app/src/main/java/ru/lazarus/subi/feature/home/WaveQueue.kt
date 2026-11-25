package ru.lazarus.subi.feature.home

import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.subsonic.Song

/**
 * Чистая логика «Моей волны»: избранные треки + подпитка с сервера.
 * Вынесена из ViewModel, чтобы правила можно было проверить JVM-тестами.
 */
internal object WaveQueue {
    /** Сколько избранных треков перед одним «новым» в пресете 3+1. */
    const val GROUP_SIZE = 3

    /** Сколько жанров показываем в выпадающем списке. */
    const val GENRE_LIMIT = 4

    /** Топ жанров избранного: по числу треков, без дублей по регистру. */
    fun topGenres(
        songs: List<Song>,
        limit: Int = GENRE_LIMIT,
    ): List<String> = songs
        .mapNotNull { it.genre?.trim()?.takeIf(String::isNotBlank) }
        .groupBy { it.lowercase() }
        .values
        .sortedByDescending { it.size }
        .map { it.first() }
        .take(limit)

    /** Фильтр по выбранному жанру (null — все жанры). */
    fun byGenre(
        songs: List<Song>,
        genre: String?,
    ): List<Song> = if (genre == null) {
        songs
    } else {
        songs.filter { it.genre.equals(genre, ignoreCase = true) }
    }

    /** Всё избранное в случайном порядке. */
    fun favorites(songs: List<Song>): List<PlaybackTrack> = songs.shuffled().map { it.toPlaybackTrack() }

    /**
     * Избранные исполнители вперемешку с их популярными треками.
     * [artistTracks] — уже загруженные с сервера треки топ-исполнителей.
     */
    fun mix(
        songs: List<Song>,
        artistTracks: List<PlaybackTrack>,
    ): List<PlaybackTrack> = (songs.map { it.toPlaybackTrack() } + artistTracks).shuffled()

    /**
     * Цикл «3 избранных + 1 новый»: после каждых [GROUP_SIZE] избранных
     * вставляем один случайный трек с сервера. Если новых нет — играем
     * только избранное (офлайн).
     */
    fun threePlusOne(
        songs: List<Song>,
        fresh: List<PlaybackTrack>,
    ): List<PlaybackTrack> {
        val starred = songs.shuffled()
        val starredIds = starred.map { it.id }.toSet()
        val newTracks = fresh.filterNot { it.id in starredIds }.shuffled()
        val result = mutableListOf<PlaybackTrack>()
        var nextFresh = 0
        starred.forEachIndexed { index, song ->
            result += song.toPlaybackTrack()
            if ((index + 1) % GROUP_SIZE == 0 && nextFresh < newTracks.size) {
                result += newTracks[nextFresh++]
            }
        }
        return result
    }
}
