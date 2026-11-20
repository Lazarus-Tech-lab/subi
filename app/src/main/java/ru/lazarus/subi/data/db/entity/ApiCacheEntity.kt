package ru.lazarus.subi.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Закэшированный ответ Subsonic API (для работы каталога без сети). */
@Entity(tableName = "api_cache")
data class ApiCacheEntity(
    @PrimaryKey val key: String,
    val body: String,
    val cachedAt: Long = System.currentTimeMillis(),
)
