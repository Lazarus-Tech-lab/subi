package ru.lazarus.subi.core.util

/**
 * Нормализация адреса сервера, введённого пользователем.
 *
 * Правила (см. docs/UX.md §6.1 — валидация формата URL):
 * - схема по умолчанию — `https://`, если не указана;
 * - отбрасываются хвовой слэш, query и fragment (пользователь мог
 *   скопировать ссылку из браузера);
 * - путь сохраняется — Navidrome может жить под префиксом (`/music`);
 * - отклоняются пустые значения, пробелы в хосте, не-http(s)-схемы
 *   и URL с userinfo (`user:pass@`).
 *
 * Возвращает нормализованный URL без завершающего слэша или `null`,
 * если формат неприемлем.
 */
object ServerUrl {

    fun normalize(raw: String): String? {
        var url = raw.trim()
        if (url.isEmpty()) return null
        if (!url.contains("://")) url = "https://$url"

        // query/fragment не относятся к адресу API-сервера
        url = url.substringBefore('?').substringBefore('#').trimEnd('/')

        val schemeEnd = url.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = url.substring(0, schemeEnd).lowercase()
        if (scheme != "http" && scheme != "https") return null

        val rest = url.substring(schemeEnd + 3)
        if (rest.isEmpty()) return null
        val authorityEnd = rest.indexOf('/').let { if (it == -1) rest.length else it }
        val authority = rest.substring(0, authorityEnd)
        if (authority.isBlank() || authority.any { it.isWhitespace() }) return null
        if (authority.contains('@')) return null // userinfo в адресе — не поддерживаем

        val path = rest.substring(authorityEnd).trimEnd('/')
        return "$scheme://$authority$path"
    }

    /** Базовый URL REST API: `<serverUrl>/rest/` (для Retrofit baseUrl). */
    fun restUrl(serverUrl: String): String = "${serverUrl.trimEnd('/')}/rest/"
}
