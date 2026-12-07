package ru.lazarus.subi.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Полные данные альбома (включая список треков) для открытия без сети.
 *
 * Хранится отдельной таблицей: в `cached_tracks` есть только метаданные
 * аудиофайлов, а шапка экрана альбома (исполнитель, год, жанр, обложка)
 * без сервера взять было негде.
 */
@Entity(tableName = "cached_albums")
data class CachedAlbumEntity(
    @PrimaryKey val id: String,
    /** Сериализованный `ru.lazarus.subi.subsonic.AlbumWithSongs`. */
    val json: String,
    val cachedAt: Long = System.currentTimeMillis(),
    /** Область кэша: хеш пары (сервер, логин). */
    val serverKey: String = "",
)
