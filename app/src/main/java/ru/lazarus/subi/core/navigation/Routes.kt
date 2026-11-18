package ru.lazarus.subi.core.navigation

/** Маршруты навигации (MVP: вход, три таба; детальные экраны — Фазы 2+). */
object Routes {
    const val LOGIN = "login"
    const val MAIN = "main"
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val ARTIST = "artist/{artistId}"
    const val ALBUM = "album/{albumId}"
    const val PLAYLIST = "playlist/{playlistId}"
    const val SECTION = "section/{sectionType}"

    fun artist(artistId: String) = "artist/$artistId"
    fun album(albumId: String) = "album/$albumId"
    fun playlist(playlistId: String) = "playlist/$playlistId"
    fun section(type: String) = "section/$type"
}
