package ru.lazarus.subi.data.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Свои картинки для плейлистов. Subsonic API не умеет менять `coverArt`
 * плейлиста, поэтому выбранное пользователем изображение хранится локально
 * (в `filesDir/playlist_covers`) и подставляется вместо обложки с сервера
 * на экране плейлиста и в списках.
 */
@Singleton
class PlaylistCoverStore
@Inject
constructor(
    @ApplicationContext private val context: Context,
) {
    private val dir = File(context.filesDir, "playlist_covers").apply { mkdirs() }

    /**
     * Закэшированные `file://` URI: значение — строка либо [ABSENT] (картинки нет).
     *
     * [model] вызывается из композиции, поэтому disk-проверка выполняется
     * один раз на плейлист, а не на каждый рекомпозиции.
     */
    private val models = ConcurrentHashMap<String, Any>()

    /** `file://` URI своей картинки плейлиста либо `null`, если её нет. */
    fun model(playlistId: String): String? {
        val key = key(playlistId)
        val known = models[key]
        if (known != null) return known as? String
        val uri = file(playlistId).takeIf(File::exists)?.toURI()?.toString()
        models[key] = uri ?: ABSENT
        return uri
    }

    /** Копирует выбранное изображение в приложение, уменьшая его до [MAX_SIZE] px. */
    suspend fun save(
        playlistId: String,
        uri: Uri,
    ): Boolean = withContext(Dispatchers.IO) {
        val tmp = File(dir, "${key(playlistId)}.tmp")
        val pending = File(dir, "${key(playlistId)}.new")
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            } ?: return@runCatching false
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tmp.path, bounds)
            val longestSide = max(bounds.outWidth, bounds.outHeight)
            val sample = max(1, (longestSide + MAX_SIZE - 1) / MAX_SIZE)
            val bitmap =
                BitmapFactory.decodeFile(
                    tmp.path,
                    BitmapFactory.Options().apply { inSampleSize = sample },
                ) ?: return@runCatching false
            pending.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            bitmap.recycle()
            pending.renameTo(file(playlistId))
        }.getOrDefault(false).also {
            tmp.delete()
            pending.delete()
            rememberModel(playlistId)
        }
    }

    fun delete(playlistId: String) {
        file(playlistId).delete()
        models.remove(key(playlistId))
    }

    private fun rememberModel(playlistId: String) {
        val key = key(playlistId)
        val uri = file(playlistId).takeIf(File::exists)?.toURI()?.toString()
        models[key] = uri ?: ABSENT
    }

    /** Файл с картинкой плейлиста (для загрузки на сервер). */
    fun file(playlistId: String) = File(dir, "${key(playlistId)}.jpg")

    /** id с сервера может содержать что угодно — не даём ему стать путём. */
    private fun key(playlistId: String) = KEY_SAFE.replace(playlistId, "_")

    private companion object {
        const val MAX_SIZE = 1024
        val KEY_SAFE = Regex("[^A-Za-z0-9_-]")

        /** Маркер «картинки нет»: `ConcurrentHashMap` не хранит `null`. */
        val ABSENT = Any()
    }
}
