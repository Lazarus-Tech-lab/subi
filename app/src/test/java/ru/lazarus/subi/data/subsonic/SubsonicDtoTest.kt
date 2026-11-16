package ru.lazarus.subi.data.subsonic

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ru.lazarus.subi.domain.repository.ApiErrorKind

/**
 * Разбор обёртки ответа Subsonic: `{"subsonic-response": {...}}`
 * (см. [SubsonicConverterFactory]).
 */
class SubsonicDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Test
    fun `ping ok - string version parses`() {
        val body = """
            {"subsonic-response":{"status":"ok","version":"1.16.1","serverVersion":"0.53.3","openSubsonic":true,"futureField":42}}
        """.trimIndent()
        val ping: PingPayload = parseEnvelope(json, body, PingPayload::class.java)
        assertEquals("0.53.3", ping.serverVersion)
        assertEquals("1.16.1", ping.apiVersion)
        assertEquals(true, ping.openSubsonic)
    }

    @Test
    fun `ping ok - openSubsonic object version parses apiVersion`() {
        val body = """
            {"subsonic-response":{"status":"ok","version":{"server":"0.54.0","apiVersion":"1.17.0","openSubsonic":true},"serverVersion":"0.54.0","openSubsonic":true}}
        """.trimIndent()
        val ping: PingPayload = parseEnvelope(json, body, PingPayload::class.java)
        assertEquals("1.17.0", ping.apiVersion)
        assertEquals("0.54.0", ping.serverVersion)
    }

    @Test
    fun `failed response throws api exception with code and kind`() {
        val body = """
            {"subsonic-response":{"error":{"code":40,"message":"Wrong username or password."},"status":"failed"}}
        """.trimIndent()
        try {
            parseEnvelope<PingPayload>(json, body, PingPayload::class.java)
            fail("Ожидался SubsonicApiException")
        } catch (e: SubsonicApiException) {
            assertEquals(40, e.code)
            assertEquals(ApiErrorKind.WrongCredentials, e.kind)
            assertEquals("Wrong username or password.", e.message)
        }
    }

    @Test
    fun `missing wrapper throws parse exception`() {
        val body = """{"status":"ok"}"""
        try {
            parseEnvelope<PingPayload>(json, body, PingPayload::class.java)
            fail("Ожидался SubsonicParseException")
        } catch (e: SubsonicParseException) {
            assertTrue(e.message!!.contains("subsonic-response"))
        }
    }

    @Test
    fun `music folders parse`() {
        val body = """
            {"subsonic-response":{"status":"ok","musicFolders":[{"id":"1","name":"Music"},{"id":"2"}]}}
        """.trimIndent()
        val payload: MusicFoldersPayload =
            parseEnvelope(json, body, MusicFoldersPayload::class.java)
        assertEquals(2, payload.musicFolders.size)
        assertEquals("1", payload.musicFolders[0].id)
        assertEquals("Music", payload.musicFolders[0].name)
        assertEquals(null, payload.musicFolders[1].name)
    }
}
