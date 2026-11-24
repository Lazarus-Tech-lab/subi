package ru.lazarus.subi.subsonic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

/**
 * Тесты AuthSigner: MD5-хеш, токен, соль, константы.
 * Векторы взяты из docs/subsonic-api.md §2.
 */
class AuthSignerTest {
    @Test
    fun `md5 - известный вектор "hello"`() {
        assertEquals(
            "5d41402abc4b2a76b9719d911017c592",
            AuthSigner.md5("hello"),
        )
    }

    @Test
    fun `md5 spec vector sesame+c19b2d`() {
        assertEquals(
            "26719a1196d2a940705a59634eb18eab",
            AuthSigner.md5("sesame" + "c19b2d"),
        )
    }

    @Test
    fun `md5 - кириллица и спецсимволы`() {
        // UTF-8 корректно обрабатывается
        val hash = AuthSigner.md5("пароль123!")
        assertEquals(32, hash.length)
        assertTrue(hash.all { it in "0123456789abcdef" })
    }

    @Test
    fun `token - вычисляет md5(пароль + соль)`() {
        val token = AuthSigner.token("sesame", "c19b2d")
        assertEquals("26719a1196d2a940705a59634eb18eab", token)
    }

    @Test
    fun `token - порядок аргументов важен`() {
        // md5(пароль + соль) != md5(соль + пароль)
        assertNotEquals(
            AuthSigner.token("pass", "salt"),
            AuthSigner.token("salt", "pass"),
        )
    }

    @Test
    fun `newSalt - 32 hex-символа`() {
        val salt = AuthSigner.newSalt()
        assertEquals(32, salt.length)
        assertTrue(salt.matches(Regex("[0-9a-f]{32}")))
    }

    @Test
    fun `newSalt - уникальность`() {
        val salts = (1..100).map { AuthSigner.newSalt() }.toSet()
        assertEquals(100, salts.size)
    }

    @Test
    fun `newSalt - не пустая и не одинаковая с "c19b2d"`() {
        assertNotEquals("c19b2d", AuthSigner.newSalt())
        assertFalse(AuthSigner.newSalt().isBlank())
    }

    @Test
    fun `константы соответствуют спецификации`() {
        assertEquals("1.16.1", AuthSigner.API_VERSION)
        assertEquals("subi", AuthSigner.CLIENT_NAME)
    }

    @Test
    fun `md5 - пустая строка`() {
        // md5("") = d41d8cd98f00b204e9800998ecf8427e
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", AuthSigner.md5(""))
    }

    @Test
    fun `token - пустой пароль`() {
        val token = AuthSigner.token("", "salty")
        assertEquals(AuthSigner.md5("salty"), token)
    }

    @Test
    fun `token - длинный пароль`() {
        val longPassword = "a".repeat(10000)
        val token = AuthSigner.token(longPassword, "salt")
        assertEquals(32, token.length)
        // Должен работать без OOM
        runCatching { AuthSigner.token(longPassword, "salt") }.getOrNull()
    }
}
