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

    fun artist(artistId: String) = "artist/$artistId"
}
