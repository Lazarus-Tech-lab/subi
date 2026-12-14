package ru.lazarus.subi.subsonic

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ApiCacheInterceptorTest {
    private class MemoryCache : SubsonicResponseCache {
        val entries = mutableMapOf<String, String>()
        val freshKeys = mutableSetOf<String>()
        var hits = 0
        var network = 0
        override var invalidationVersion: Long = 0

        override fun get(key: String): String? = entries[key]

        override fun getFresh(key: String): String? = entries[key]?.takeIf { key in freshKeys }

        override fun put(
            key: String,
            value: String,
        ) {
            entries[key] = value
            freshKeys += key
        }

        override suspend fun invalidate() {
            entries.clear()
            freshKeys.clear()
            invalidationVersion++
        }

        override fun onCacheHit() {
            hits++
        }

        override fun onNetworkSuccess() {
            network++
        }
    }

    private val okBody = """{"subsonic-response":{"status":"ok","version":"1.16.1"}}"""

    private fun client(cache: MemoryCache): OkHttpClient = OkHttpClient.Builder().addInterceptor(ApiCacheInterceptor(cache)).build()

    @Test
    fun returnsCachedBodyWhenServerIsUnavailable() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(okBody))
        server.start()

        val cache = MemoryCache()
        val client = client(cache)
        val base = server.url("/rest/getAlbum?u=user&f=json&id=al-1").toString()
        val firstUrl = "$base&t=aaa&s=111&v=1.16.1&c=subi"
        // Токен и соль меняются на каждый запрос — ключ кэша от них не зависит
        val secondUrl = "$base&t=bbb&s=222&v=1.16.1&c=subi"

        try {
            val first = client.newCall(Request.Builder().url(firstUrl).build()).execute().use { it.body!!.string() }
            assertEquals(okBody, first)
            assertEquals(1, cache.network)
        } finally {
            server.shutdown()
        }

        // Имитируем просроченную запись: свежей нет, сети нет — отдаём stale
        cache.freshKeys.clear()
        val cached =
            client.newCall(Request.Builder().url(secondUrl).build()).execute().use { response ->
                assertEquals("1", response.header(ApiCacheInterceptor.HEADER_CACHE_HIT))
                response.body!!.string()
            }
        assertEquals(okBody, cached)
        assertEquals(1, cache.hits)
    }

    @Test
    fun servesFreshCacheWithoutNetworkRequest() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(okBody))
        server.start()

        val cache = MemoryCache()
        val client = client(cache)
        val url = server.url("/rest/getAlbum?u=user&f=json&id=al-1&t=aaa&s=111&v=1.16.1&c=subi")

        try {
            repeat(2) {
                client.newCall(Request.Builder().url(url).build()).execute().use { assertEquals(okBody, it.body!!.string()) }
            }
        } finally {
            server.shutdown()
        }

        assertEquals(1, server.requestCount)
        assertEquals(1, cache.hits)
        assertEquals(1, cache.network)
    }

    @Test
    fun doesNotCacheMutatingEndpoints() {
        val server = MockWebServer()
        repeat(2) {
            server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(okBody))
        }
        server.start()

        val cache = MemoryCache()
        val client = client(cache)
        val url = server.url("/rest/star?u=user&f=json&id=tr-1")

        try {
            repeat(2) {
                client.newCall(Request.Builder().url(url).build()).execute().use { assertEquals(okBody, it.body!!.string()) }
            }
        } finally {
            server.shutdown()
        }

        assertEquals(2, server.requestCount)
        assertTrue(cache.entries.isEmpty())
    }

    @Test
    fun doesNotCacheRandomSongs() {
        val server = MockWebServer()
        repeat(2) {
            server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(okBody))
        }
        server.start()

        val cache = MemoryCache()
        val client = client(cache)
        // Одинаковые параметры → одинаковый ключ кэша: если бы ответ
        // кэшировался, каждая порция ленты сниппетов получала бы одни и те же
        // «случайные» треки в течение TTL
        val url = server.url("/rest/getRandomSongs?u=user&f=json&size=30&t=aaa&s=111&v=1.16.1&c=subi")

        try {
            repeat(2) {
                client.newCall(Request.Builder().url(url).build()).execute().use { assertEquals(okBody, it.body!!.string()) }
            }
        } finally {
            server.shutdown()
        }

        assertEquals(2, server.requestCount)
        assertTrue(cache.entries.isEmpty())
    }

    @Test(expected = IOException::class)
    fun doesNotCacheBinaryResponses() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("audio"))
        server.start()
        val cache = MemoryCache()
        val client = client(cache)
        try {
            client.newCall(Request.Builder().url(server.url("/rest/stream?id=1")).build()).execute().close()
        } finally {
            server.shutdown()
        }
        // После выключения сервера бинарный ответ не должен вернуться из кэша
        client.newCall(Request.Builder().url(server.url("/rest/stream?id=1")).build()).execute().close()
    }
}
