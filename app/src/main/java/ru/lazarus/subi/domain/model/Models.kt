package ru.lazarus.subi.domain.model

/**
 * Доменные модели (MVP: базовые поля для UI; детальные — Фаза 2).
 * Маппинг из SubsonicDto — в data-слое (CatalogRepository).
 */

// ─── Альбом ─────────────────────────────────────────────────────────────────

data class Album(
    val id: String,
    val name: String,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int = 0,
    val duration: Int = 0,
    val playCount: Long = 0,
    val year: Int? = null,
    val genre: String? = null,
    val starred: String? = null,
) {
    /** Форматированная длительность (мм:сс или ч:мм:сс). */
    val durationFormatted: String
        get() = formatDuration(duration)

    /** Форматированное количество прослушиваний. */
    val playCountFormatted: String
        get() = if (playCount > 0) playCount.toString() else ""
}

// ─── Трек ───────────────────────────────────────────────────────────────────

data class Track(
    val id: String,
    val title: String,
    val album: String? = null,
    val albumId: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val trackNumber: Int? = null,
    val duration: Int? = null,
    val playCount: Long = 0,
    val starred: String? = null,
) {
    val durationFormatted: String?
        get() = duration?.let { formatDuration(it) }
}

// ─── Артист ─────────────────────────────────────────────────────────────────

data class Artist(
    val id: String,
    val name: String,
    val coverArt: String? = null,
    val albumCount: Int = 0,
    val starred: String? = null,
)

// ─── Плейлист ───────────────────────────────────────────────────────────────

data class Playlist(
    val id: String,
    val name: String,
    val coverArt: String? = null,
    val songCount: Int = 0,
    val duration: Int = 0,
    val owner: String? = null,
) {
    val durationFormatted: String
        get() = formatDuration(duration)
}

// ─── Секция главной ─────────────────────────────────────────────────────────

/** Тип секции главной страницы. */
sealed interface HomeSectionType {
    data object RecentlyPlayed : HomeSectionType
    data object RecentlyAdded : HomeSectionType
    data object MostPlayed : HomeSectionType
    data object TopSongs : HomeSectionType
    data object Playlists : HomeSectionType
    data object RandomSongs : HomeSectionType
    data object Starred : HomeSectionType
}

/** Контент секции главной (альбомы или треки). */
sealed interface HomeSectionContent {
    data class Albums(val items: List<Album>) : HomeSectionContent
    data class Tracks(val items: List<Track>) : HomeSectionContent
    data class Playlists(val items: List<Playlist>) : HomeSectionContent
}

/** Одна секция на экране «Главная». */
data class HomeSection(
    val type: HomeSectionType,
    val title: String,
    val content: HomeSectionContent,
    /** Если true — секция динамическая (перемешивается при refresh). */
    val dynamic: Boolean = false,
)

// ─── Утилиты ────────────────────────────────────────────────────────────────

/** Форматирование длительности в секундах → «мм:сс» или «ч:мм:сс». */
fun formatDuration(seconds: Int): String {
    if (seconds <= 0) return "0:00"
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return when {
        hours > 0 -> "${hours}:" + "%02d".format(minutes) + ":" + "%02d".format(secs)
        else -> "$minutes:" + "%02d".format(secs)
    }
}
