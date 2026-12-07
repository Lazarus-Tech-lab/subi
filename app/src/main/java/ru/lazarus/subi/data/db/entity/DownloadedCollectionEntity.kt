package ru.lazarus.subi.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Загруженный альбом или плейлист (для раздела «Скачанное» в Избранном). */
@Entity(tableName = "downloaded_collections")
data class DownloadedCollectionEntity(
    @PrimaryKey val id: String,
    val type: String, // "album" | "playlist"
    val name: String,
    val coverArt: String?,
    val trackCount: Int,
    val downloadedAt: Long = System.currentTimeMillis(),
    /** Область кэша: хеш пары (сервер, логин). */
    val serverKey: String = "",
)
