package ru.lazarus.subi.feature.genre

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.subsonic.Song

/** Жанры считаются только из избранных треков, без внешних сервисов. */
class GenreStatsTest {
    @Test
    fun `топ жанров по числу треков без дублей по регистру`() {
        val songs =
            listOf("Rock", "rock", "Jazz", "Jazz", "Jazz", "Pop", "Metal", "Ambient")
                .mapIndexed { index, genre -> Song(id = "s$index", title = "Песня", genre = genre) }

        assertEquals(
            listOf(
                UserGenre("Jazz", 3),
                UserGenre("Rock", 2),
                UserGenre("Ambient", 1),
                UserGenre("Metal", 1),
            ),
            GenreStats.topGenres(songs, limit = 4),
        )
    }

    @Test
    fun `пустые и отсутствующие жанры игнорируются`() {
        val songs =
            listOf(
                Song(id = "s1", title = "1", genre = null),
                Song(id = "s2", title = "2", genre = "  "),
                Song(id = "s3", title = "3", genre = " Rock "),
            )
        assertEquals(listOf(UserGenre("Rock", 1)), GenreStats.topGenres(songs))
    }

    @Test
    fun `обложки жанров берутся из избранных альбомов`() {
        val albums =
            listOf(
                ru.lazarus.subi.subsonic.Album(id = "a1", name = "A", genre = "Rock", coverArt = "c1"),
                ru.lazarus.subi.subsonic.Album(id = "a2", name = "B", genre = "rock", coverArt = "c2"),
                ru.lazarus.subi.subsonic.Album(id = "a3", name = "C", genre = "Jazz", coverArt = null),
            )
        val covers = GenreStats.coversByGenre(albums)
        assertTrue(covers["rock"] in setOf("c1", "c2"))
        assertTrue("jazz" !in covers)
    }

    @Test
    fun `обложка жанра берётся из одного из треков этого жанра`() {
        val songs =
            listOf(
                Song(id = "s1", title = "1", genre = "Rock", coverArt = "c1"),
                Song(id = "s2", title = "2", genre = "rock", coverArt = "c2"),
                Song(id = "s3", title = "3", genre = "Jazz", coverArt = "c3"),
            )
        val rock = GenreStats.topGenres(songs).first { it.name == "Rock" }
        assertTrue(rock.coverArt in setOf("c1", "c2"))
    }

    @Test
    fun `счётчик исполнителей равен размеру списка исполнителей`() {
        val albums =
            listOf(
                Album(id = "a1", name = "A", artist = "Битлз", artistId = "ar1"),
                Album(id = "a2", name = "B", artist = "битлз", artistId = "ar1"),
                Album(id = "a3", name = "C", artist = "  Роллинг Стоунз ", artistId = "ar2"),
                Album(id = "a4", name = "D", artist = null),
                Album(id = "a5", name = "E", artist = "  "),
            )
        val artists = albums.map { it.artist }
        assertEquals(2, GenreStats.artistCount(artists))
        assertEquals(GenreStats.artistsFromAlbums(albums).size, GenreStats.artistCount(artists))
    }

    @Test
    fun `исполнители жанра объединяются по имени и сортируются по числу альбомов`() {
        val albums =
            listOf(
                Album(id = "a1", name = "A", artist = "Битлз", artistId = "ar1", coverArt = "c1"),
                Album(id = "a2", name = "B", artist = "Битлз", artistId = "ar1"),
                Album(id = "a3", name = "C", artist = "Роллинг Стоунз", artistId = "ar2"),
                Album(id = "a4", name = "D", artist = null),
            )

        assertEquals(
            listOf(
                GenreArtist(id = "ar1", name = "Битлз", albumCount = 2, coverArt = "c1"),
                GenreArtist(id = "ar2", name = "Роллинг Стоунз", albumCount = 1, coverArt = null),
            ),
            GenreStats.artistsFromAlbums(albums),
        )
    }

    @Test
    fun `поиск по жанрам не зависит от регистра`() {
        val genres = listOf(UserGenre("Rock", 5), UserGenre("Jazz", 2))
        assertEquals(listOf(UserGenre("Rock", 5)), GenreStats.search(genres, "roc"))
        assertEquals(genres, GenreStats.search(genres, ""))
    }
}
