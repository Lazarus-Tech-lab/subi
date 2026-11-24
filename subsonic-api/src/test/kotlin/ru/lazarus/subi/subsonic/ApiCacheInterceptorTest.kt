package ru.lazarus.subi.subsonic

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class ApiCacheInterceptorTest {
    private class MemoryCache : SubsonicResponseCache {
        val entries = mutableMapOf<String, String>()
        var hits = 0
        var network = 0

        override fun get(key: String): String? = entries[key]

        override fun put(
            key: String,
            value: String,
        ) {
            entries[key] = value
        }

        override fun onCacheHit() {
            hits++
        }

        override fun onNetworkSuccess() {
            network++
        }
    }

    @Test
    fun returnsCachedBodyWhenServerIsUnavailable() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"subsonic-response":{"status":"ok","version":"1.16.1"}}"""),
        )
        server.start()

        val cache = MemoryCache()
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor(ApiCacheInterceptor(cache))
                .build()
        val base = server.url("/rest/getAlbum?u=user&f=json&id=al-1").toString()
        val firstUrl = "$base&t=aaa&s=111&v=1.16.1&c=subi"
        // Токен и соль меняются на каждый запрос — ключ кэша от них не зависит
        val secondUrl = "$base&t=bbb&s=222&v=1.16.1&c=subi"

        try {
            val first = client.newCall(Request.Builder().url(firstUrl).build()).execute().use { it.body!!.string() }
            assertEquals("""{"subsonic-response":{"status":"ok","version":"1.16.1"}}""", first)
            assertEquals(1, cache.network)
        } finally {
            server.shutdown()
        }

        val cached =
            client.newCall(Request.Builder().url(secondUrl).build()).execute().use { response ->
                assertEquals("1", response.header(ApiCacheInterceptor.HEADER_CACHE_HIT))
                response.body!!.string()
            }
        assertEquals("""{"subsonic-response":{"status":"ok","version":"1.16.1"}}""", cached)
        assertEquals(1, cache.hits)
    }

    @Test(expected = IOException::class)
    fun doesNotCacheBinaryResponses() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("audio"))
        server.start()
        val cache = MemoryCache()
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor(ApiCacheInterceptor(cache))
                .build()
        try {
            client.newCall(Request.Builder().url(server.url("/rest/stream?id=1")).build()).execute().close()
        } finally {
            server.shutdown()
        }
        // После выключения сервера бинарный ответ не должен вернуться из кэша
        client.newCall(Request.Builder().url(server.url("/rest/stream?id=1")).build()).execute().close()
    }
}
