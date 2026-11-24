package ru.lazarus.subi.data.image

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Постоянный кэш обложек в `filesDir/covers`.
 *
 * В отличие от `cacheDir` (Coil), эти файлы не удаляются системой при нехватке
 * памяти. Имя файла — по `coverArt`-идентификатору, поэтому ключ стабилен и
 * не зависит от одноразового токена Subsonic. Отдельный «контейнер» не нужен:
 * обложка — это обычный JPEG/PNG.
 */
@Singleton
class CoverCache
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val clientFactory: SubsonicClientFactory,
) {
    private val dir: File by lazy { File(context.filesDir, COVERS_DIR).apply { mkdirs() } }

    fun localFile(coverArtId: String?): File? {
        if (coverArtId.isNullOrBlank()) return null
        val file = File(dir, "${safeName(coverArtId)}.img")
        return file.takeIf { it.exists() && it.length() > 0 }
    }

    fun localUri(coverArtId: String?): String? = localFile(coverArtId)?.toURI()?.toString()

    /** Скачать обложку, если её ещё нет на диске. */
    suspend fun ensure(
        coverArtId: String?,
        size: Int? = null,
    ) = withContext(Dispatchers.IO) {
        val id = coverArtId?.takeIf { it.isNotBlank() } ?: return@withContext
        val target = File(dir, "${safeName(id)}.img")
        if (target.exists() && target.length() > 0) return@withContext

        val bytes = runCatching { clientFactory.coverArtBytes(id, size) }.getOrNull() ?: return@withContext
        val partial = File(dir, "${safeName(id)}.part")
        runCatching {
            partial.writeBytes(bytes)
            if (!target.exists() && !partial.renameTo(target)) partial.delete()
        }.onFailure { partial.delete() }
    }

    /** Удалить все сохранённые обложки (для настройки «Очистить кэш»). */
    fun clear() {
        if (dir.exists()) {
            dir.deleteRecursively()
            dir.mkdirs()
        }
    }

    private fun safeName(id: String): String = id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)

    private companion object {
        const val COVERS_DIR = "covers"
    }
}
