package ru.lazarus.subi.data.subsonic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthSignerTest {

    @Test
    fun `md5 - известные векторы`() {
        assertEquals("5d41402abc4b2a76b9719d911017c592", AuthSigner.md5("hello"))
        assertEquals("619f5a76b225b9f3dacaf578775bdd2c", AuthSigner.md5("passwordf00dcafe"))
    }

    @Test
    fun `token - это md5 пароля плюс соль`() {
        assertEquals(
            "619f5a76b225b9f3dacaf578775bdd2c",
            AuthSigner.token("password", "f00dcafe"),
        )
        // Совпадает с md5 от конкатенации — порядок аргументов важен
        assertEquals(AuthSigner.md5("secret" + "abc"), AuthSigner.token("secret", "abc"))
    }

    @Test
    fun `newSalt - 32 hex-символа и уникальность`() {
        val salt = AuthSigner.newSalt()
        assertEquals(32, salt.length)
        assertTrue(salt.matches(Regex("[0-9a-f]{32}")))
        assertNotEquals(salt, AuthSigner.newSalt())
    }

    @Test
    fun `константы клиента соответствуют docs-API`() {
        assertEquals("1.16.1", AuthSigner.API_VERSION)
        assertEquals("subi", AuthSigner.CLIENT_NAME)
    }
}
