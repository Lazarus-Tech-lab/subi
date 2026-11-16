package ru.lazarus.subi.data.subsonic

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.lazarus.subi.domain.repository.ApiErrorKind

/** Маппинг кодов ошибок Subsonic (docs/API.md §4) и разбор тела ошибки. */
class SubsonicErrorTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Test
    fun `official codes map to expected kinds`() {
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
    fun `unknown codes fall back to generic`() {
        assertEquals(ApiErrorKind.Generic, kindForCode(999))
        assertEquals(ApiErrorKind.Generic, kindForCode(-1))
    }

    @Test
    fun `exception exposes code kind and server message`() {
        val e = SubsonicApiException(40, "Wrong username or password.")
        assertEquals(40, e.code)
        assertEquals(ApiErrorKind.WrongCredentials, e.kind)
        assertEquals("Wrong username or password.", e.message)
    }

    @Test
    fun `parseSubsonicError extracts failed envelope`() {
        val body = """
            {"subsonic-response":{"error":{"code":50,"message":"User is not authorized."},"status":"failed"}}
        """.trimIndent()
        val error = parseSubsonicError(json, body)
        requireNotNull(error)
        assertEquals(50, error.code)
        assertEquals(ApiErrorKind.Forbidden, error.kind)
        assertEquals("User is not authorized.", error.message)
    }

    @Test
    fun `parseSubsonicError returns null for non-error bodies`() {
        // Успешный ответ
        assertNull(parseSubsonicError(json, """{"subsonic-response":{"status":"ok"}}"""))
        // Не JSON / мусор / пусто
        assertNull(parseSubsonicError(json, "<html>502 Bad Gateway</html>"))
        assertNull(parseSubsonicError(json, ""))
        assertNull(parseSubsonicError(json, null))
        // Обёртки нет
        assertNull(parseSubsonicError(json, """{"error":"boom"}"""))
    }
}
