package ru.lazarus.subi.service

/**
 * Имена кастомных команд и ключи extras медиа-уведомления (docs/UX.md §1.3).
 *
 * Используются одновременно сервисом ([PlaybackService]) и клиентом
 * ([PlayerController]), чтобы состояния «нравится» и «остановлено» не
 * расходились между нотификацией и UI.
 */
object PlayerNotificationActions {
    const val LIKE = "ru.lazarus.subi.action.LIKE"
    const val STOP = "ru.lazarus.subi.action.STOP"

    /** Был ли текущий трек помечен «звездой» на момент создания MediaItem. */
    const val EXTRA_STARRED = "ru.lazarus.subi.extra.STARRED"

    // extras сессии, которыми сервис возвращает состояние клиенту
    const val EXTRA_LIKED_TRACK_ID = "ru.lazarus.subi.extra.LIKED_TRACK_ID"
    const val EXTRA_LIKED = "ru.lazarus.subi.extra.LIKED"
    const val EXTRA_STOPPED = "ru.lazarus.subi.extra.STOPPED"
}
