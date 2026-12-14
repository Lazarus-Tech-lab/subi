package ru.lazarus.subi.domain.model

import androidx.media3.common.MediaItem

/** Ключ в `MediaItem.mediaMetadata.extras` с длительностью плавного перехода (мс). */
const val EXTRA_CROSSFADE_MS = "ru.lazarus.subi.crossfade_ms"

/**
 * Настройка плавного перехода.
 *
 * `durationMs == null` — наследовать глобальную настройку (только для
 * альбома, плейлиста и избранного), `0` — выключен, иначе длительность в мс
 * (ползунок задаёт от 1 до 10 секунд).
 */
data class CrossfadeSetting(val durationMs: Int?) {
    val isInherit: Boolean
        get() = durationMs == null

    /** Значение ползунка в секундах (0 — выключен). */
    val seconds: Int
        get() = (durationMs ?: 0) / 1_000

    /** Итоговая длительность: своя или глобальная. */
    fun resolved(globalMs: Int): Int = durationMs ?: globalMs

    /** Представление для DataStore. */
    fun stored(): String = durationMs?.toString() ?: "inherit"

    companion object {
        val INHERIT = CrossfadeSetting(null)
        val OFF = CrossfadeSetting(0)

        fun fromSeconds(seconds: Int): CrossfadeSetting = CrossfadeSetting(seconds.coerceIn(0, 10) * 1_000)

        fun fromStored(value: String?): CrossfadeSetting = value
            ?.takeIf { it != "inherit" }
            ?.let { it.toIntOrNull()?.let { ms -> CrossfadeSetting(ms.coerceIn(0, 10_000)) } }
            ?: INHERIT
    }
}

/** Источник очереди: от него зависит, какую настройку перехода применить. */
sealed interface CrossfadeSource {
    /** Одиночные треки, поиск, «Моя волна» и т.п. */
    data object Global : CrossfadeSource

    /** Избранное — у него может быть отдельное правило (вплоть до «нет перехода»). */
    data object Favorites : CrossfadeSource

    data class Album(val id: String) : CrossfadeSource

    data class Playlist(val id: String) : CrossfadeSource
}

/** Длительность перехода из `extras` текущего MediaItem (0 — выключен). */
fun MediaItem.crossfadeMs(): Int = mediaMetadata.extras?.getInt(EXTRA_CROSSFADE_MS, 0) ?: 0

/**
 * Позиция, с которой должен продолжить основной плеер после перехода.
 *
 * Следующий трек продолжается минимум с [fadeMs] от своего начала — иначе
 * слушатель слышит уже звучавший фрагмент заново. Позиция второго плеера
 * учитывается, если он ушёл дальше (переход начался позже). Пропуск никогда
 * не выходит за половину трека.
 */
internal fun crossfadeContinuationMs(
    fadeMs: Int,
    secondaryPositionMs: Long,
    nextDurationMs: Long,
): Long {
    val limit = if (nextDurationMs > 0) nextDurationMs / 2 else Long.MAX_VALUE
    return maxOf(fadeMs.toLong(), secondaryPositionMs.coerceAtLeast(0L)).coerceAtMost(limit)
}
