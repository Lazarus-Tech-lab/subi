package ru.lazarus.subi.core.navigation

import android.net.Uri

/** Маршруты навигации (MVP: вход, три таба; детальные экраны — Фазы 2+). */
object Routes {
    const val LOGIN = "login"
    const val MAIN = "main"
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val ARTIST = "artist/{artistId}"

    /** Экран исполнителя, открытый через «Случайный исполнитель» (кнопка «Далее»). */
    const val ARTIST_RANDOM = "artist-random/{artistId}"
    const val ALBUM = "album/{albumId}"
    const val PLAYLIST = "playlist/{playlistId}"
    const val SECTION = "section/{sectionType}"
    const val GENRES = "genres"
    const val GENRE_ALBUMS = "genre_albums/{genre}"

    fun artist(artistId: String) = "artist/$artistId"

    fun randomArtist(artistId: String) = "artist-random/$artistId"

    fun album(albumId: String) = "album/$albumId"

    fun playlist(playlistId: String) = "playlist/$playlistId"

    fun section(type: String) = "section/$type"

    fun genreAlbums(genre: String) = "genre_albums/${Uri.encode(genre)}"
}
