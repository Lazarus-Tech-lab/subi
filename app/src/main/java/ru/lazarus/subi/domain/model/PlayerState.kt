package ru.lazarus.subi.domain.model

/**
 * Глобальное состояние плеера (docs/ARCHITECTURE.md §4.2, docs/UX.md §1.2–1.4).
 *
 * Источник один — `PlayerController`; мини-плеер, полноэкранный плеер,
 * очередь и нотификация только подписываются на этот поток.
 */
data class PlayerState(
    /** Очередь воспроизведения. */
    val items: List<PlaybackTrack> = emptyList(),
    /** Индекс текущего трека в [items]; `-1` — очередь пуста. */
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    /** Длительность текущего трека, мс; `-1` — неизвестна. */
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    /** MediaController подключён к сервису. */
    val connected: Boolean = false,
    /** URL обложки текущего трека (уже подписанный — из MediaItem). */
    val currentArtwork: String? = null,
    /** Скорость воспроизведения (0.75x–2x). */
    val speed: Float = 1f,
    /** Оставшееся время таймера сна, мс; null — таймер выключен. */
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerTotalMs: Long? = null,
) {
    /** Текущий трек или `null`, если очередь пуста. */
    val current: PlaybackTrack?
        get() = items.getOrNull(currentIndex)

    /** Есть ли что воспроизводить (мини-плеер показывается только тогда). */
    val hasQueue: Boolean
        get() = items.isNotEmpty()

    val sleepTimerActive: Boolean
        get() = sleepTimerRemainingMs != null

    /** Оставшееся время таймера сна в формате «м:сс». */
    val sleepTimerFormatted: String?
        get() = sleepTimerRemainingMs?.let { formatDuration((it / 1000).toInt()) }

    /** Текущий трек «в избранном». */
    val isFavorite: Boolean
        get() = current?.starred == true

    /** Прогресс 0..1 для полосы мини-плеера. */
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    /** Оставшееся время текущего трека («-мм:сс») или «--:--». */
    val remainingFormatted: String
        get() =
            if (durationMs > 0 && positionMs in 0..durationMs) {
                "-${formatDuration(((durationMs - positionMs) / 1000).toInt())}"
            } else {
                "--:--"
            }
}

/** Режим повтора (дублирует `Player.REPEAT_MODE_*`, но не зависит от Media3). */
enum class RepeatMode { OFF, ALL, ONE }
