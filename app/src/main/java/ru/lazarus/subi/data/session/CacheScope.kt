package ru.lazarus.subi.data.session

import java.security.MessageDigest
import java.util.Locale

/**
 * Идентификатор области кэша: пара (сервер, пользователь).
 *
 * Используется и как префикс строк в Room, и как часть имени файла на диске,
 * чтобы кэш разных аккаунтов/серверов не пересекался. Хранится только хеш —
 * ни URL, ни логин не попадают в имена файлов.
 */
const val LEGACY_SCOPE = ""

/** Scope активной сессии; пустой, если сессии нет (ценности не кэшируем). */
fun cacheScope(session: StoredSession?): String = session?.let { scopeId(it.serverUrl, it.username) } ?: LEGACY_SCOPE

/** Стабильный короткий хеш пары (сервер, логин). */
fun scopeId(
    serverUrl: String,
    username: String,
): String {
    val raw = "${serverUrl.trimEnd('/')}\n$username"
    val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(Locale.ROOT, it) }.take(SCOPE_LENGTH)
}

private const val SCOPE_LENGTH = 16
