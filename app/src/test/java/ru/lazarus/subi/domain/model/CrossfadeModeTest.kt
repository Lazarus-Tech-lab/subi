package ru.lazarus.subi.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Проверка разрешения настройки плавного перехода без Android-зависимостей. */
class CrossfadeModeTest {
    @Test
    fun `наследование выключенной глобальной настройки отключает переход`() {
        assertEquals(0, CrossfadeSetting.INHERIT.resolved(0))
    }

    @Test
    fun `наследование глобальной настройки даёт её длительность`() {
        assertEquals(3_000, CrossfadeSetting.INHERIT.resolved(3_000))
        assertEquals(10_000, CrossfadeSetting.INHERIT.resolved(10_000))
    }

    @Test
    fun `индивидуальная настройка важнее глобальной`() {
        // У избранного перехода нет, а у отдельного альбома он есть
        assertEquals(0, CrossfadeSetting.INHERIT.resolved(0))
        assertEquals(10_000, CrossfadeSetting.fromSeconds(10).resolved(0))
        assertEquals(3_000, CrossfadeSetting.fromSeconds(3).resolved(10_000))
    }

    @Test
    fun `явное выключение перебивает глобальную настройку`() {
        assertEquals(0, CrossfadeSetting.OFF.resolved(10_000))
    }

    @Test
    fun `ползунок задаёт целые секунды от нуля до десяти`() {
        assertEquals(0, CrossfadeSetting.fromSeconds(0).durationMs)
        assertEquals(3_000, CrossfadeSetting.fromSeconds(3).durationMs)
        assertEquals(10_000, CrossfadeSetting.fromSeconds(10).durationMs)
        assertEquals(10_000, CrossfadeSetting.fromSeconds(42).durationMs)
        assertEquals(3, CrossfadeSetting.fromSeconds(3).seconds)
    }

    @Test
    fun `сохранённое значение восстанавливается, неизвестное — наследуется`() {
        assertEquals(CrossfadeSetting.INHERIT, CrossfadeSetting.fromStored(null))
        assertEquals(CrossfadeSetting.INHERIT, CrossfadeSetting.fromStored("inherit"))
        assertEquals(CrossfadeSetting.INHERIT, CrossfadeSetting.fromStored("UNKNOWN"))
        assertEquals(CrossfadeSetting.fromSeconds(7), CrossfadeSetting.fromStored("7000"))
        assertTrue(CrossfadeSetting.INHERIT.isInherit)
        assertEquals("inherit", CrossfadeSetting.INHERIT.stored())
        assertEquals("7000", CrossfadeSetting.fromSeconds(7).stored())
    }
}
