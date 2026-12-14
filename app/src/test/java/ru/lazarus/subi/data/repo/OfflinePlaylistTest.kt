package ru.lazarus.subi.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.lazarus.subi.data.db.entity.CachedTrackEntity
import ru.lazarus.subi.data.db.entity.DownloadedCollectionEntity

/** Проверка офлайн-открытия плейлиста без полных данных в кэше. */
class OfflinePlaylistTest {
    private val collection =
        DownloadedCollectionEntity(
            id = "playlist-1",
            type = "playlist",
            name = "Road Trip",
            coverArt = "cover-pl",
            trackCount = 2,
        )

    @Test
    fun `восстанавливает плейлист из скачанных треков`() {
        val playlist =
            buildOfflinePlaylist(
                collection,
                listOf(
                    track("t1", "First", 200),
                    track("t2", "Second", 120, starred = true),
                ),
            )

        assertEquals("playlist-1", playlist?.id)
        assertEquals("Road Trip", playlist?.name)
        assertEquals("cover-pl", playlist?.coverArt)
        assertEquals(2, playlist?.songCount)
        assertEquals(320, playlist?.duration)
        assertEquals(listOf("t1", "t2"), playlist?.entry?.map { it.id })
        assertEquals(null, playlist?.entry?.first()?.starred)
        assertEquals("1", playlist?.entry?.last()?.starred)
    }

    @Test
    fun `возвращает null когда в кэше нет треков`() {
        assertNull(buildOfflinePlaylist(collection, emptyList()))
    }

    private fun track(
        id: String,
        title: String,
        durationSec: Int,
        starred: Boolean = false,
    ) = CachedTrackEntity(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        coverArt = "cover-$id",
        durationSec = durationSec,
        filePath = "/offline/$id.audio",
        sizeBytes = 1024,
        starred = starred,
    )
}
