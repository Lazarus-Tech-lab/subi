package ru.lazarus.subi.data.image

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.data.session.StoredSession
import ru.lazarus.subi.data.session.cacheScope
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Постоянный кэш обложек в `filesDir/covers`.
 *
 * В отличие от `cacheDir` (Coil), эти файлы не удаляются системой при нехватке
 * памяти. Имя файла — по `coverArt`-идентификатору, поэтому ключ стабилен и
 * не зависит от одноразового токена Subsonic. Префикс области (сервер, логин)
 * не даёт обложкам разных аккаунтов пересекаться.
 *
 * [localUri] вызывается из композиции для каждой строки списка, поэтому
 * вычисление scope и безопасного имени файла кэшируется: раньше тут на
 * главном потоке каждый раз создавался SHA-256 и компилировался regex.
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
    private val names = ConcurrentHashMap<String, String>()

    /**
     * Результат проверки файла обложки: [Local] либо [ABSENT].
     *
     * `localFile()`/`localUri()` вызываются из композиции для каждой строки,
     * и пока результат не закэширован, здесь выполняется disk-чтение
     * (а StrictMode показывал единичные `File.exists()` до ~90 мс на главном
     * потоке). Кэш обновляется в [ensure] (скачивание) и [clear].
     */
    private val localFiles = ConcurrentHashMap<String, Any>()

    @Volatile
    private var scopeOwner: StoredSession? = null

    @Volatile
    private var scopeValue: String = ""

    private fun currentScope(): String {
        val session = sessionStore.get()
        if (session !== scopeOwner) {
            scopeValue = cacheScope(session)
            scopeOwner = session
        }
        return scopeValue
    }

    private fun scopedFile(coverArtId: String): File = File(dir, "${currentScope()}_${safeName(coverArtId)}.img")

    private fun legacyFile(coverArtId: String): File = File(dir, "${safeName(coverArtId)}.img")

    private fun cacheKey(coverArtId: String): String = "${currentScope()}|$coverArtId"

    fun localFile(coverArtId: String?): File? {
        if (coverArtId.isNullOrBlank()) return null
        return local(coverArtId)?.file
    }

    fun localUri(coverArtId: String?): String? {
        if (coverArtId.isNullOrBlank()) return null
        return local(coverArtId)?.uri
    }

    private fun local(coverArtId: String): Local? {
        val key = cacheKey(coverArtId)
        val known = localFiles[key]
        if (known != null) return known as? Local

        val found =
            sequenceOf(scopedFile(coverArtId), legacyFile(coverArtId))
                .firstOrNull { it.exists() && it.length() > 0 }
        val local = found?.let { Local(it, it.toURI().toString()) }
        localFiles[key] = local ?: ABSENT
        return local
    }

    private fun rememberLocal(coverArtId: String, file: File) {
        localFiles[cacheKey(coverArtId)] = Local(file, file.toURI().toString())
    }

    /** Скачать обложку, если её ещё нет на диске. */
    suspend fun ensure(
        coverArtId: String?,
        size: Int? = null,
    ) = withContext(Dispatchers.IO) {
        val id = coverArtId?.takeIf { it.isNotBlank() } ?: return@withContext
        val target = scopedFile(id)
        if (target.exists() && target.length() > 0) {
            rememberLocal(id, target)
            return@withContext
        }

        // Обложка скачана до появления scope-префикса — переезжает без повторной загрузки
        val legacy = legacyFile(id)
        if (legacy.exists() && legacy.length() > 0 && legacy.renameTo(target)) {
            rememberLocal(id, target)
            return@withContext
        }

        val bytes = runCatching { clientFactory.coverArtBytes(id, size) }.getOrNull() ?: return@withContext
        val partial = File(dir, "${safeName(id)}.part")
        runCatching {
            partial.writeBytes(bytes)
            if (!target.exists() && !partial.renameTo(target)) partial.delete()
        }.onFailure { partial.delete() }
        if (target.exists() && target.length() > 0) rememberLocal(id, target)
    }

    /** Удалить все сохранённые обложки (для настройки «Очистить кэш»). */
    fun clear() {
        localFiles.clear()
        if (dir.exists()) {
            dir.deleteRecursively()
            dir.mkdirs()
        }
    }

    private fun safeName(id: String): String = names.getOrPut(id) { SAFE_NAME.replace(id, "_").take(120) }

    private class Local(
        val file: File,
        val uri: String,
    )

    private companion object {
        const val COVERS_DIR = "covers"
        val SAFE_NAME = Regex("[^A-Za-z0-9._-]")

        /** Маркер «файла нет»: `ConcurrentHashMap` не хранит `null`. */
        val ABSENT = Any()
    }
}
