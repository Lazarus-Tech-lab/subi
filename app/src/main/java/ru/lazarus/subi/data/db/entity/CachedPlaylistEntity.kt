package ru.lazarus.subi.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Полные данные плейлиста (шапка + список треков) для открытия без сети —
 * аналог [CachedAlbumEntity] (docs/UX.md §3.3).
 */
@Entity(tableName = "cached_playlists")
data class CachedPlaylistEntity(
    @PrimaryKey val id: String,
    /** Сериализованный `ru.lazarus.subi.subsonic.PlaylistWithSongs`. */
    val json: String,
    val cachedAt: Long = System.currentTimeMillis(),
    /** Область кэша: хеш пары (сервер, логин). */
    val serverKey: String = "",
)
