package ru.lazarus.subi.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** Позиция продолжения после плавного перехода (см. CrossfadeEngine). */
class CrossfadeContinuationTest {
    @Test
    fun `второй плеер отстаёт — продолжаем с начала плюс переход`() {
        assertEquals(7_000L, crossfadeContinuationMs(7_000, 1_200L, 180_000L))
    }

    @Test
    fun `второй плеер ушёл дальше — сохраняем непрерывность`() {
        assertEquals(9_300L, crossfadeContinuationMs(7_000, 9_300L, 180_000L))
    }

    @Test
    fun `короткий трек — пропуск не больше половины`() {
        assertEquals(5_000L, crossfadeContinuationMs(7_000, 7_000L, 10_000L))
    }

    @Test
    fun `неизвестная длительность — пропуск равен переходу`() {
        assertEquals(4_000L, crossfadeContinuationMs(4_000, 0L, -1L))
    }
}
