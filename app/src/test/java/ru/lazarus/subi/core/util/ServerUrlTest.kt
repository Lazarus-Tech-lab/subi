package ru.lazarus.subi.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerUrlTest {

    @Test
    fun `adds https scheme when missing`() {
        assertEquals("https://music.example.com", ServerUrl.normalize("music.example.com"))
    }

    @Test
    fun `keeps explicit http scheme`() {
        assertEquals(
            "http://192.168.1.10:4533",
            ServerUrl.normalize("http://192.168.1.10:4533"),
        )
    }

    @Test
    fun `trims trailing slash`() {
        assertEquals("https://music.example.com", ServerUrl.normalize("https://music.example.com/"))
    }

    @Test
    fun `keeps path prefix for subpath deployments`() {
        assertEquals(
            "https://example.com/music",
            ServerUrl.normalize("https://example.com/music/"),
        )
    }

    @Test
    fun `strips query and fragment from browser links`() {
        assertEquals(
            "https://music.example.com",
            ServerUrl.normalize("https://music.example.com/#/home?utm=1"),
        )
        assertEquals(
            "https://music.example.com",
            ServerUrl.normalize("https://music.example.com/?foo=bar"),
        )
    }

    @Test
    fun `trims surrounding whitespace`() {
        assertEquals("https://music.example.com", ServerUrl.normalize("  https://music.example.com  "))
    }

    @Test
    fun `rejects blank input`() {
        assertNull(ServerUrl.normalize(""))
        assertNull(ServerUrl.normalize("    "))
    }

    @Test
    fun `rejects host with whitespace`() {
        assertNull(ServerUrl.normalize("not a url"))
    }

    @Test
    fun `rejects non-http schemes`() {
        assertNull(ServerUrl.normalize("ftp://files.example.com"))
        assertNull(ServerUrl.normalize("file:///etc/passwd"))
    }

    @Test
    fun `rejects scheme without host and userinfo urls`() {
        assertNull(ServerUrl.normalize("https://"))
        assertNull(ServerUrl.normalize("https://user:pass@music.example.com"))
    }

    @Test
    fun `accepts unicode hosts - idn resolved by okhttp`() {
        assertEquals("https://музыка.рф", ServerUrl.normalize("музыка.рф"))
    }

    @Test
    fun `restUrl appends rest segment with trailing slash`() {
        assertEquals(
            "https://music.example.com/rest/",
            ServerUrl.restUrl("https://music.example.com"),
        )
        assertEquals(
            "https://example.com/music/rest/",
            ServerUrl.restUrl("https://example.com/music/"),
        )
    }
}
