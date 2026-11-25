package ru.lazarus.subi.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.lazarus.subi.data.db.entity.CachedTrackEntity
import ru.lazarus.subi.data.db.entity.DownloadedCollectionEntity

/** Проверка офлайн-открытия альбома без полных данных в кэше. */
class OfflineAlbumTest {
    private val collection =
        DownloadedCollectionEntity(
            id = "album-1",
            type = "album",
            name = "Let It Be",
            coverArt = "cover-1",
            trackCount = 2,
        )

    @Test
    fun `восстанавливает альбом из скачанных треков`() {
        val album =
            buildOfflineAlbum(
                collection,
                listOf(
                    track("t1", "Two of Us", "Let It Be", 217),
                    track("t2", "Let It Be", "let it be", 243, starred = true),
                    track("t3", "Чужой альбом", "Another Album", 200),
                ),
            )

        assertEquals("album-1", album?.id)
        assertEquals("Let It Be", album?.name)
        assertEquals("cover-1", album?.coverArt)
        assertEquals(2, album?.songCount)
        assertEquals(460, album?.duration)
        assertEquals(listOf("t1", "t2"), album?.song?.map { it.id })
        assertEquals(null, album?.song?.first()?.starred)
        assertEquals("1", album?.song?.last()?.starred)
    }

    @Test
    fun `возвращает null когда треков альбома нет в кэше`() {
        val album = buildOfflineAlbum(collection, listOf(track("t1", "Песня", "Другой альбом")))
        assertNull(album)
    }

    private fun track(
        id: String,
        title: String,
        album: String,
        durationSec: Int = 100,
        starred: Boolean = false,
    ) = CachedTrackEntity(
        id = id,
        title = title,
        artist = "The Beatles",
        album = album,
        coverArt = "cover-$id",
        durationSec = durationSec,
        filePath = "/offline/$id.audio",
        sizeBytes = 1024,
        starred = starred,
    )
}
