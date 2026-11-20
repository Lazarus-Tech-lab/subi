package ru.lazarus.subi.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Запись о скачанном треке (docs/PLAN.md, фаза 6 — офлайн).
 *
 * Сам аудиофайл лежит в `filesDir/offline_audio`, здесь — метаданные
 * и путь к файлу. `id` совпадает с id трека Subsonic.
 */
@Entity(tableName = "cached_tracks")
data class CachedTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val coverArt: String?,
    val durationSec: Int?,
    val filePath: String,
    val sizeBytes: Long,
    /** Трек лайкнут отдельно — треки из кэша альбома таковыми не считаются. */
    val starred: Boolean = false,
    val downloadedAt: Long = System.currentTimeMillis(),
)
