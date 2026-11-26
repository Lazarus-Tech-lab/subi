package ru.lazarus.subi.feature.home

import org.junit.Assert.assertEquals
import org.junit.Test

/** Новые элементы главной вставляются на позиции по умолчанию. */
class HomeOrderTest {
    @Test
    fun `пустой порядок заменяется порядком по умолчанию`() {
        assertEquals(HOME_ORDER_DEFAULT, homeOrderWithDefaults(emptyList()))
    }

    @Test
    fun `новый жанр вставляется сразу после случайного исполнителя`() {
        val saved = listOf("greeting", "my_wave", "random_artist", "RecentlyAdded")
        val result = homeOrderWithDefaults(saved)
        val index = result.indexOf("genres")
        assertEquals("random_artist", result[index - 1])
        assertEquals("RecentlyPlayed", result[index + 1])
    }

    @Test
    fun `пользовательский порядок сохраняется`() {
        val saved = listOf("greeting", "RecentlyAdded", "snippets")
        val result = homeOrderWithDefaults(saved)
        assertEquals(saved, result.filter { it in saved })
    }
}
