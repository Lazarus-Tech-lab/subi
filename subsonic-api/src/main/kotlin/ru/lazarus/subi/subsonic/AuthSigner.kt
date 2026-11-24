package ru.lazarus.subi.subsonic

import java.security.MessageDigest
import java.util.UUID

/**
 * Подпись запросов Subsonic (docs/subsonic-api.md §2):
 * `t = md5(пароль + соль)`, соль — случайная строка, новая на каждый запрос.
 *
 * Чистый JVM-класс без Android-зависимостей — покрывается unit-тестами.
 */
object AuthSigner {
    /** Версия Subsonic REST API, которую декларируем. */
    const val API_VERSION = "1.16.1"

    /** Имя клиента (`c=subi`). */
    const val CLIENT_NAME = "subi"

    /** MD5-хеш строки в lowercase hex. */
    fun md5(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Случайная соль: 32 hex-символа (UUID без дефисов). */
    fun newSalt(): String = UUID.randomUUID().toString().replace("-", "")

    /** Токен: `md5(пароль + соль)`. */
    fun token(
        password: String,
        salt: String,
    ): String = md5(password + salt)
}
