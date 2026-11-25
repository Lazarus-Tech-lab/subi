package ru.lazarus.subi.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.subsonic.Song

/** Проверка чистых правил «Моей волны» — без Android и сервера. */
class WaveQueueTest {
    @Test
    fun `жанры из избранного — топ-4 без дублей по регистру`() {
        val songs =
            listOf("Rock", "rock", "Rock", "Jazz", "Jazz", "Pop", "Metal", "Blues", "Ambient")
                .mapIndexed { index, genre -> song("s$index", genre) }

        assertEquals(listOf("Rock", "Jazz", "Pop", "Metal"), WaveQueue.topGenres(songs))
    }

    @Test
    fun `пустые жанры игнорируются`() {
        val songs = listOf(song("s1", "  "), song("s2", "Rock"), song("s3", null))
        assertEquals(listOf("Rock"), WaveQueue.topGenres(songs))
    }

    @Test
    fun `фильтр по жанру не зависит от регистра`() {
        val songs = listOf(song("s1", "Rock"), song("s2", "Jazz"))
        assertEquals(listOf("s1"), WaveQueue.byGenre(songs, "rock").map { it.id })
        assertEquals(songs, WaveQueue.byGenre(songs, null))
    }

    @Test
    fun `три избранных плюс один новый чередуются`() {
        val starred = (1..6).map { song("s$it", "Rock") }
        val fresh = listOf(track("f1"), track("f2"))

        val queue = WaveQueue.threePlusOne(starred, fresh)

        assertEquals(8, queue.size)
        assertTrue(setOf("f1", "f2") == setOf(queue[3].id, queue[7].id))
        assertEquals(2, queue.count { it.id == "f1" || it.id == "f2" })
        assertTrue(queue.map { it.id }.containsAll(listOf("s1", "s2", "s3", "s4", "s5", "s6")))
    }

    @Test
    fun `новый трек не дублирует избранный`() {
        val queue =
            WaveQueue.threePlusOne(
                listOf(song("s1", "Rock"), song("dup", "Rock"), song("s2", "Rock")),
                listOf(track("dup"), track("f2")),
            )
        assertEquals(4, queue.size)
        assertEquals("f2", queue[3].id)
        assertEquals(1, queue.count { it.id == "dup" })
    }

    @Test
    fun `микс содержит и избранное и популярные треки`() {
        val queue = WaveQueue.mix(listOf(song("s1", "Rock")), listOf(track("a1"), track("a2")))
        assertEquals(3, queue.size)
        assertTrue(queue.map { it.id }.containsAll(listOf("s1", "a1", "a2")))
    }

    private fun song(
        id: String,
        genre: String?,
    ) = Song(id = id, title = "Песня $id", genre = genre)

    private fun track(id: String) = PlaybackTrack(id = id, title = "Трек $id")
}
