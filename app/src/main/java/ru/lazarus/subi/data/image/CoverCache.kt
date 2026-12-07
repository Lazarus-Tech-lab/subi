package ru.lazarus.subi.data.image

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.data.session.cacheScope
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Постоянный кэш обложек в `filesDir/covers`.
 *
 * В отличие от `cacheDir` (Coil), эти файлы не удаляются системой при нехватке
 * памяти. Имя файла — по `coverArt`-идентификатору, поэтому ключ стабилен и
 * не зависит от одноразового токена Subsonic. Префикс области (сервер, логин)
 * не даёт обложкам разных аккаунтов пересекаться.
 */
@Singleton
class CoverCache
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val clientFactory: SubsonicClientFactory,
    private val sessionStore: SessionStore,
) {
    private val dir: File by lazy { File(context.filesDir, COVERS_DIR).apply { mkdirs() } }

    private fun scopedFile(coverArtId: String): File = File(dir, "${cacheScope(sessionStore.get())}_${safeName(coverArtId)}.img")

    private fun legacyFile(coverArtId: String): File = File(dir, "${safeName(coverArtId)}.img")

    fun localFile(coverArtId: String?): File? {
        if (coverArtId.isNullOrBlank()) return null
        return listOf(scopedFile(coverArtId), legacyFile(coverArtId))
            .firstOrNull { it.exists() && it.length() > 0 }
    }

    fun localUri(coverArtId: String?): String? = localFile(coverArtId)?.toURI()?.toString()

    /** Скачать обложку, если её ещё нет на диске. */
    suspend fun ensure(
        coverArtId: String?,
        size: Int? = null,
    ) = withContext(Dispatchers.IO) {
        val id = coverArtId?.takeIf { it.isNotBlank() } ?: return@withContext
        val target = scopedFile(id)
        if (target.exists() && target.length() > 0) return@withContext

        // Обложка скачана до появления scope-префикса — переезжает без повторной загрузки
        val legacy = legacyFile(id)
        if (legacy.exists() && legacy.length() > 0 && legacy.renameTo(target)) return@withContext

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
