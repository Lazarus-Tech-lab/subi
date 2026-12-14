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
    const val PLAYLIST_PICKER = "playlist_picker/{trackId}"
    const val SECTION = "section/{sectionType}"
    const val GENRES = "genres"
    const val GENRE_ALBUMS = "genre_albums/{genre}"
    const val YEAR_REVIEW = "year_review"

    /** Полный список альбомов/плейлистов избранного с поиском (кнопка «Все»). */
    const val FAVORITES_ALL = "favorites_all/{kind}"

    fun artist(artistId: String) = "artist/$artistId"

    fun randomArtist(artistId: String) = "artist-random/$artistId"

    fun album(albumId: String) = "album/$albumId"

    fun playlist(playlistId: String) = "playlist/$playlistId"

    /** Экран выбора плейлиста для трека (иконка «⋯» → «Добавить в плейлист»). */
    fun playlistPicker(trackId: String) = "playlist_picker/${Uri.encode(trackId)}"

    fun section(type: String) = "section/$type"

    fun genreAlbums(genre: String) = "genre_albums/${Uri.encode(genre)}"

    /** @param kind `"albums"` или `"playlists"`. */
    fun favoritesAll(kind: String) = "favorites_all/$kind"
}
