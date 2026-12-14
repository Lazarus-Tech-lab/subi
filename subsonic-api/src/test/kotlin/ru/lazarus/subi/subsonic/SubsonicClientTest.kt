package ru.lazarus.subi.subsonic

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Интеграционные тесты SubsonicClient с MockWebServer.
 * Проверяют генерацию URL, парсинг ответов, обработку ошибок.
 */
class SubsonicClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: SubsonicClient

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
        client = SubsonicClient(
            baseUrl = server.url("/").toString(),
            user = "joe",
            password = "sesame",
            clientName = "subi",
            apiVersion = "1.16.1",
            json = json,
            httpClient = okHttpClient,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueueJson(body: String, code: Int = 200) {
        server.enqueue(
            MockResponse()
                .setResponseCode(code)
                .setHeader("Content-Type", "application/json")
                .setBody(body),
        )
    }

    // ─── URL generation ──────────────────────────────────────────────

    @Test
    fun `url generates correct URL with auth params`() {
        val url = client.url("ping", emptyList(), true)
        assertTrue(url.contains("/rest/ping?"))
        assertTrue(url.contains("u=joe"))
        assertTrue(url.contains("v=1.16.1"))
        assertTrue(url.contains("c=subi"))
        assertTrue(url.contains("f=json"))
        val salt = Regex("[?&]s=([0-9a-f]{32})").find(url)
        assertNotNull(salt)
        val token = Regex("[?&]t=([0-9a-f]{32})").find(url)
        assertNotNull(token)
        // токен = md5(пароль + соль)
        assertEquals(AuthSigner.token("sesame", salt!!.groupValues[1]), token!!.groupValues[1])
    }

    @Test
    fun `url without json returns no f=json`() {
        val url = client.url("stream", listOf("id" to "123"), false)
        assertFalse(url.contains("f=json"))
        assertTrue(url.contains("id=123"))
    }

    @Test
    fun `url encodes parameter values`() {
        val url = client.url("search3", listOf("query" to "AC/DC & co"), true)
        assertTrue(url.contains("query=AC%2FDC+%26+co"))
    }

    // ─── parseEnvelope ───────────────────────────────────────────────

    @Test
    fun `parseEnvelope parses ok envelope`() {
        val body = """{"subsonic-response":{"status":"ok","version":"1.16.1","serverVersion":"0.53.3"}}"""
        val result = parseEnvelope<PingPayload>(json, body, PingPayload::class.java)
        assertEquals("0.53.3", result.serverVersion)
    }

    @Test
    fun `parseEnvelope unwraps lyrics and lyricsList`() {
        val plain = """{"subsonic-response":{"status":"ok","version":"1.16.1","lyrics":{"value":"la la"}}}"""
        assertEquals(
            "la la",
            parseEnvelope<LyricsPayload>(json, plain, LyricsPayload::class.java).value,
        )

        val structured = """{"subsonic-response":{"status":"ok","version":"1.16.1","lyricsList":{"structuredLyrics":[{"lang":"eng","synced":true,"line":[{"start":1200,"value":"Hello"}]}]}}}"""
        val parsed = parseEnvelope<LyricsListPayload>(json, structured, LyricsListPayload::class.java)
        assertEquals(1, parsed.structuredLyrics.size)
        assertEquals(1200L, parsed.structuredLyrics.first().line.first().start)
        assertEquals("Hello", parsed.structuredLyrics.first().line.first().value)
    }

    @Test
    fun `parseEnvelope unwraps artistInfo2 biography`() {
        val body = """{"subsonic-response":{"status":"ok","version":"1.16.1","artistInfo2":{"biography":"The Suicideboys are a rap duo","musicBrainzId":"x","similarArtist":[]}}}"""
        val result = parseEnvelope<ArtistInfo2Payload>(json, body, ArtistInfo2Payload::class.java)
        assertEquals("The Suicideboys are a rap duo", result.biography)
    }

    @Test
    fun `parseEnvelope throws SubsonicException on failed status`() {
        val body = """{"subsonic-response":{"status":"failed","error":{"code":40,"message":"Wrong credentials"},"version":"1.16.1"}}"""
        try {
            parseEnvelope<PingPayload>(json, body, PingPayload::class.java)
            fail("Expected SubsonicException")
        } catch (e: SubsonicException) {
            assertEquals(40, e.code)
            assertEquals("Wrong credentials", e.message)
        }
    }

    @Test
    fun `parseEnvelope throws SubsonicParseException without envelope`() {
        try {
            parseEnvelope<PingPayload>(json, """{"foo":"bar"}""", PingPayload::class.java)
            fail("Expected SubsonicParseException")
        } catch (e: SubsonicParseException) {
            assertNotNull(e.message)
        }
    }

    // ─── MockWebServer: реальные запросы ─────────────────────────────

    @Test
    fun `ping sends auth params and parses response`() = runBlocking {
        enqueueJson("""{"subsonic-response":{"status":"ok","version":"1.16.1","serverVersion":"0.53.3","openSubsonic":true}}""")

        val result = client.ping()

        assertEquals("0.53.3", result.serverVersion)
        assertEquals(true, result.openSubsonic)

        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        assertEquals("GET", request!!.method)
        assertEquals("/rest/ping", request.requestUrl!!.encodedPath)
        assertEquals("joe", request.requestUrl!!.queryParameter("u"))
        assertEquals("1.16.1", request.requestUrl!!.queryParameter("v"))
        assertEquals("subi", request.requestUrl!!.queryParameter("c"))
        assertEquals("json", request.requestUrl!!.queryParameter("f"))
        val salt = request.requestUrl!!.queryParameter("s")
        assertNotNull(salt)
        assertEquals(AuthSigner.token("sesame", salt!!), request.requestUrl!!.queryParameter("t"))
    }

    @Test
    fun `ping throws SubsonicException on failed response`() {
        enqueueJson("""{"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":40,"message":"Wrong username or password"}}}""")

        try {
            runBlocking { client.ping() }
            fail("Expected SubsonicException")
        } catch (e: SubsonicException) {
            assertEquals(40, e.code)
            assertEquals(ApiErrorKind.WrongCredentials, kindForCode(e.code))
            assertTrue(e.isAuthenticated)
        }
    }

    @Test
    fun `getArtist passes id parameter`() = runBlocking {
        enqueueJson("""{"subsonic-response":{"status":"ok","version":"1.16.1","id":"5432","name":"AC/DC","albumCount":0}}""")

        val result = client.getArtist("5432")

        assertEquals("AC/DC", result.name)
        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        assertEquals("/rest/getArtist", request!!.requestUrl!!.encodedPath)
        assertEquals("5432", request.requestUrl!!.queryParameter("id"))
    }

    private class RecordingCache : SubsonicResponseCache {
        val entries = mutableMapOf<String, String>()
        override var invalidationVersion: Long = 0

        override fun get(key: String): String? = entries[key]

        override fun getFresh(key: String): String? = entries[key]

        override fun put(
            key: String,
            value: String,
        ) {
            entries[key] = value
        }

        override suspend fun invalidate() {
            entries.clear()
            invalidationVersion++
        }
    }

    @Test
    fun `unstar invalidates cached catalogue responses`() = runBlocking {
        val cache = RecordingCache()
        val cachingClient =
            SubsonicClient(
                baseUrl = server.url("/").toString(),
                user = "joe",
                password = "sesame",
                clientName = "subi",
                apiVersion = "1.16.1",
                json = json,
                httpClient = OkHttpClient.Builder().build(),
                responseCache = cache,
            )

        enqueueJson("""{"subsonic-response":{"status":"ok","version":"1.16.1","album":{"id":"al-1","name":"Album"}}}""")
        cachingClient.getAlbum("al-1")
        assertEquals(1, cache.entries.size)

        enqueueJson("""{"subsonic-response":{"status":"ok","version":"1.16.1"}}""")
        cachingClient.unstar(albumIds = listOf("al-1"))

        assertTrue("кэш должен сброситься после unstar", cache.entries.isEmpty())
    }

    @Test
    fun `getSimilarSongs2 passes id and count and unwraps songs`() = runBlocking {
        val body = """{"subsonic-response":{"status":"ok","version":"1.16.1","similarSongs2":{"song":[{"id":"s1","title":"Song 1","isDir":false,"duration":200,"suffix":"mp3"},{"id":"s2","title":"Song 2","isDir":false,"duration":180,"suffix":"mp3"}]}}}"""
        enqueueJson(body)

        val result = client.getSimilarSongs2("42", 20)

        assertEquals(2, result.song.size)
        assertEquals("Song 1", result.song.first().title)
        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        assertEquals("/rest/getSimilarSongs2", request!!.requestUrl!!.encodedPath)
        assertEquals("42", request.requestUrl!!.queryParameter("id"))
        assertEquals("20", request.requestUrl!!.queryParameter("count"))
    }
}
