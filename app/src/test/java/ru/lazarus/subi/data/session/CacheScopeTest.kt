package ru.lazarus.subi.data.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Ключ области кэша должен быть стабильным и различать серверы/аккаунты. */
class CacheScopeTest {
    @Test
    fun `стабилен для одной пары сервер логин`() {
        assertEquals(scopeId("http://server:4533/", "joe"), scopeId("http://server:4533", "joe"))
    }

    @Test
    fun `различает пользователей и серверы`() {
        assertNotEquals(scopeId("http://server:4533", "joe"), scopeId("http://server:4533", "ann"))
        assertNotEquals(scopeId("http://server:4533", "joe"), scopeId("http://other:4533", "joe"))
    }

    @Test
    fun `без сессии область пустая`() {
        assertEquals(LEGACY_SCOPE, cacheScope(null))
    }

    @Test
    fun `ключ безопасен для имени файла`() {
        assertEquals(scopeId("http://server:4533", "joe"), scopeId("http://server:4533", "joe").replace(Regex("[^A-Fa-f0-9]"), ""))
    }
}
