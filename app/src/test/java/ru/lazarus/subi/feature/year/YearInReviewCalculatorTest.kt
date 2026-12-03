package ru.lazarus.subi.feature.year

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.lazarus.subi.domain.model.ReviewSong
import ru.lazarus.subi.domain.model.YearInReviewCalculator
import ru.lazarus.subi.domain.model.YearInReviewInput
import ru.lazarus.subi.subsonic.Album
import ru.lazarus.subi.subsonic.Artist
import ru.lazarus.subi.subsonic.Playlist

/** Итоги считаются только по счётчикам сервера, без локальных данных. */
class YearInReviewCalculatorTest {
    @Test
    fun `топ по счётчикам и примерное время прослушивания`() {
        val albums =
            listOf(
                Album(id = "a1", name = "Лучший", artist = "Артист A", artistId = "ar1", playCount = 12, duration = 600, coverArt = "c1"),
                Album(id = "a2", name = "Простой", artist = "Артист B", artistId = "ar2", playCount = 3, duration = 400),
            )
        val songs =
            listOf(
                ReviewSong(id = "s1", title = "Хит", artist = "Артист A", durationSec = 200, playCount = 10, coverArt = "cs1"),
                ReviewSong(id = "s2", title = "Другой", artist = "Артист B", durationSec = 100, playCount = 2),
            )
        val playlists = listOf(Playlist(id = "p1", name = "Мой плейлист", songCount = 2, duration = 300, created = "", changed = ""))
        val review =
            YearInReviewCalculator.calculate(
                YearInReviewInput(
                    year = 2026,
                    starredArtists = listOf(Artist(id = "ar1", name = "Артист A")),
                    albums = albums,
                    songs = songs,
                    playlists = playlists,
                    playlistEntries = mapOf("p1" to listOf(songs[0], songs[1])),
                ),
            )

        assertEquals("Артист A", review.artist?.title)
        assertEquals(12L, review.artist?.plays)
        assertEquals("Лучший", review.album?.title)
        assertEquals("Мой плейлист", review.playlist?.title)
        assertEquals(12L, review.playlist?.plays)
        assertEquals("Хит", review.track?.title)
        assertEquals(36L, review.minutesEstimate) // 10×200 + 2×100 = 2200 с ≈ 36 мин
        assertTrue(review.hasData)
    }

    @Test
    fun `одинаковые треки из разных источников не считаются дважды`() {
        val song = ReviewSong(id = "s1", title = "Хит", durationSec = 180, playCount = 4)
        val review =
            YearInReviewCalculator.calculate(
                YearInReviewInput(year = 2026, songs = listOf(song, song.copy())),
            )
        assertEquals(12L, review.minutesEstimate)
    }

    @Test
    fun `без данных все слайды пустые`() {
        val review = YearInReviewCalculator.calculate(YearInReviewInput(year = 2026))
        assertNull(review.artist)
        assertNull(review.album)
        assertNull(review.playlist)
        assertNull(review.track)
        assertNull(review.minutesEstimate)
        assertTrue(!review.hasData)
    }

    @Test
    fun `без счётчиков исполнитель берётся из избранного`() {
        val review =
            YearInReviewCalculator.calculate(
                YearInReviewInput(
                    year = 2026,
                    starredArtists =
                    listOf(
                        Artist(id = "ar1", name = "Старый", starred = "2024-01-01T00:00:00"),
                        Artist(id = "ar2", name = "Новый", starred = "2026-06-01T00:00:00"),
                    ),
                ),
            )
        assertEquals("Новый", review.artist?.title)
        assertEquals(0L, review.artist?.plays)
    }

    @Test
    fun `плейлист без прослушиваний не становится лучшим`() {
        val review =
            YearInReviewCalculator.calculate(
                YearInReviewInput(
                    year = 2026,
                    playlists =
                    listOf(
                        Playlist(id = "p1", name = "Пустой", songCount = 0, duration = 0, created = "", changed = ""),
                    ),
                ),
            )
        assertNull(review.playlist)
    }
}
