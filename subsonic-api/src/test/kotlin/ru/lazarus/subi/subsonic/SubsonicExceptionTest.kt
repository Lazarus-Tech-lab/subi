package ru.lazarus.subi.subsonic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Тесты SubsonicException: код, сообщение, kind, stack trace. */
class SubsonicExceptionTest {
    @Test
    fun `constructor - code and message`() {
        val e = SubsonicException(40, "Wrong username or password")
        assertEquals(40, e.code)
        assertEquals("Wrong username or password", e.message)
    }

    @Test
    fun `constructor - message defaults to code`() {
        val e = SubsonicException(40)
        assertEquals("Subsonic error 40", e.message)
    }

    @Test
    fun `constructor - null message defaults to code`() {
        val e = SubsonicException(40, null)
        assertEquals("Subsonic error 40", e.message)
    }

    @Test
    fun `kind - official codes`() {
        assertEquals(ApiErrorKind.Generic, kindForCode(0))
        assertEquals(ApiErrorKind.MissingParameter, kindForCode(10))
        assertEquals(ApiErrorKind.IncompatibleVersion, kindForCode(20))
        assertEquals(ApiErrorKind.IncompatibleVersion, kindForCode(30))
        assertEquals(ApiErrorKind.WrongCredentials, kindForCode(40))
        assertEquals(ApiErrorKind.TokenUnsupported, kindForCode(41))
        assertEquals(ApiErrorKind.Forbidden, kindForCode(50))
        assertEquals(ApiErrorKind.TrialExpired, kindForCode(60))
        assertEquals(ApiErrorKind.NotFound, kindForCode(70))
    }

    @Test
    fun `kind - unknown codes fall back to generic`() {
        assertEquals(ApiErrorKind.Generic, kindForCode(999))
        assertEquals(ApiErrorKind.Generic, kindForCode(-1))
        assertEquals(ApiErrorKind.Generic, kindForCode(100))
    }

    @Test
    fun `isAuthenticated - only for auth-related errors`() {
        assertTrue(SubsonicException(40).isAuthenticated)
        assertTrue(SubsonicException(41).isAuthenticated)
        assertFalse(SubsonicException(50).isAuthenticated)
        assertFalse(SubsonicException(60).isAuthenticated)
        assertFalse(SubsonicException(0).isAuthenticated)
    }

    @Test
    fun `inherits from Exception`() {
        val e = SubsonicException(40)
        assertTrue((e as Any) is Exception)
        assertNull(e.cause)
        assertNotNull(e.stackTrace)
    }

    @Test
    fun `toString includes class name and message`() {
        val e = SubsonicException(40, "test")
        assertTrue(e.toString().contains("SubsonicException"))
        assertTrue(e.toString().contains("test"))
    }

    @Test
    fun `toString with default message includes code`() {
        val e = SubsonicException(40)
        assertTrue(e.toString().contains("40"))
    }

    @Test
    fun `equals - same code and message`() {
        val e1 = SubsonicException(40, "test")
        val e2 = SubsonicException(40, "test")
        // SubsonicException не переопределяет equals — сравниваем по ссылке
        assertNotEquals(e1, e2)
    }

    @Test
    fun `kind - code 10 is MissingParameter`() {
        assertEquals(ApiErrorKind.MissingParameter, kindForCode(10))
    }
}
