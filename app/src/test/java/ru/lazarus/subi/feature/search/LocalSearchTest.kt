package ru.lazarus.subi.feature.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.lazarus.subi.domain.model.PlaybackTrack

/** Поиск по скачанным трекам — без сети и Android. */
class LocalSearchTest {
    private val track =
        PlaybackTrack(
            id = "t1",
            title = "Песня",
            artist = "Исполнитель",
            album = "Альбом",
            durationSec = 200,
            starred = true,
        )

    @Test
    fun `совпадение регистронезависимое по названию исполнителю и альбому`() {
        assertTrue(LocalSearch.matches(track, "ПЕСНЯ"))
        assertTrue(LocalSearch.matches(track, "исполнит"))
        assertTrue(LocalSearch.matches(track, "альбом"))
        assertFalse(LocalSearch.matches(track, "другое"))
    }

    @Test
    fun `скачанный трек превращается в DTO без потери метки избранного`() {
        val song = LocalSearch.toSong(track)
        assertEquals("t1", song.id)
        assertEquals("Песня", song.title)
        assertEquals(200, song.duration)
        assertEquals("1", song.starred)
    }
}
