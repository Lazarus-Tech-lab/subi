package ru.lazarus.subi.feature.home

import androidx.lifecycle.ViewModel
import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.domain.model.HomeSection
import ru.lazarus.subi.domain.model.HomeSectionContent
import ru.lazarus.subi.domain.model.HomeSectionType
import ru.lazarus.subi.domain.model.Playlist
import ru.lazarus.subi.domain.model.Track
import ru.lazarus.subi.domain.model.formatDuration
import java.util.UUID

/**
 * ViewModel экрана «Главная» (Фаза 4).
 *
 * MVP: использует sample-данные для демонстрации UI.
 * В будущей фазе подключит CatalogRepository.
 */
class HomeViewModel : ViewModel() {

    /** Состояние экрана. */
    private val _sections = mutableListOf<HomeSection>()
    val sections: List<HomeSection>
        get() = _sections.toList()

    /** Флаг загрузки. */
    var isLoading: Boolean = true
        private set

    /** Флаг pull-to-refresh. */
    var isRefreshing: Boolean = false
        private set

    init {
        loadSections()
    }

    /** Загрузка секций (MVP: sample-данные). */
    private fun loadSections() {
        _sections.clear()
        _sections.addAll(sampleSections())
        isLoading = false
    }

    /** Pull-to-refresh: обновить данные. */
    fun onRefresh() {
        isRefreshing = true
        // В MVP: просто перемешиваем динамические секции
        _sections.replaceAll { section ->
            if (section.dynamic) {
                section.copy(content = shuffleContent(section.content))
            } else {
                section
            }
        }
        isRefreshing = false
    }

    private fun shuffleContent(content: HomeSectionContent): HomeSectionContent =
        when (content) {
            is HomeSectionContent.Albums -> {
                val shuffled = content.items.shuffled()
                HomeSectionContent.Albums(shuffled)
            }
            is HomeSectionContent.Tracks -> {
                val shuffled = content.items.shuffled()
                HomeSectionContent.Tracks(shuffled)
            }
            is HomeSectionContent.Playlists -> {
                val shuffled = content.items.shuffled()
                HomeSectionContent.Playlists(shuffled)
            }
        }

    // ─── Sample-данные ───────────────────────────────────────────────────────

    private fun sampleSections(): List<HomeSection> {
        val albums = sampleAlbums()
        val tracks = sampleTracks()
        val playlists = samplePlaylists()

        return listOf(
            HomeSection(
                type = HomeSectionType.RecentlyPlayed,
                title = "Недавно прослушанные",
                content = HomeSectionContent.Albums(albums.take(6)),
            ),
            HomeSection(
                type = HomeSectionType.RecentlyAdded,
                title = "Недавно добавленные",
                content = HomeSectionContent.Albums(albums.takeLast(6).reversed()),
            ),
            HomeSection(
                type = HomeSectionType.MostPlayed,
                title = "Самые прослушиваемые",
                content = HomeSectionContent.Albums(albums.shuffled().take(6)),
                dynamic = true,
            ),
            HomeSection(
                type = HomeSectionType.TopSongs,
                title = "Популярные треки",
                content = HomeSectionContent.Tracks(tracks.take(8)),
                dynamic = true,
            ),
            HomeSection(
                type = HomeSectionType.Playlists,
                title = "Плейлисты",
                content = HomeSectionContent.Playlists(playlists),
            ),
            HomeSection(
                type = HomeSectionType.RandomSongs,
                title = "Случайные треки",
                content = HomeSectionContent.Tracks(tracks.shuffled()),
                dynamic = true,
            ),
            HomeSection(
                type = HomeSectionType.Starred,
                title = "Избранное",
                content = HomeSectionContent.Albums(albums.filter { it.starred != null }.take(6)),
            ),
        )
    }

    private fun sampleAlbums(): List<Album> {
        return listOf(
            Album("1", "Abbey Road", "The Beatles", "artist-1", "cover-1", 17, 2552, 1500000, 1969, "Rock", "2024-01-01"),
            Album("2", "Dark Side of the Moon", "Pink Floyd", "artist-2", "cover-2", 10, 2588, 2000000, 1973, "Progressive Rock", "2024-01-02"),
            Album("3", "Thriller", "Michael Jackson", "artist-3", "cover-3", 9, 2542, 5000000, 1982, "Pop", "2024-01-03"),
            Album("4", "Back in Black", "AC/DC", "artist-4", "cover-4", 10, 2557, 1200000, 1980, "Rock"),
            Album("5", "Rumours", "Fleetwood Mac", "artist-5", "cover-5", 11, 2157, 1800000, 1977, "Rock", "2024-01-05"),
            Album("6", "The Wall", "Pink Floyd", "artist-2", "cover-6", 26, 2460, 900000, 1979, "Progressive Rock", "2024-01-06"),
            Album("7", "Led Zeppelin IV", "Led Zeppelin", "artist-6", "cover-7", 8, 3583, 1100000, 1971, "Rock"),
            Album("8", "Born to Run", "Bruce Springsteen", "artist-7", "cover-8", 8, 2219, 800000, 1975, "Rock", "2024-01-08"),
            Album("9", "Hotel California", "Eagles", "artist-8", "cover-9", 9, 2639, 2500000, 1976, "Rock", "2024-01-09"),
            Album("10", "A Night at the Opera", "Queen", "artist-9", "cover-10", 12, 2561, 3000000, 1975, "Rock", "2024-01-10"),
            Album("11", "Wish You Were Here", "Pink Floyd", "artist-2", "cover-11", 5, 2534, 700000, 1975, "Progressive Rock", "2024-01-11"),
            Album("12", "Physical Graffiti", "Led Zeppelin", "artist-6", "cover-12", 15, 3780, 600000, 1975, "Rock"),
        )
    }

    private fun sampleTracks(): List<Track> {
        return listOf(
            Track("t1", "Bohemian Rhapsody", "A Night at the Opera", "10", "Queen", "artist-9", "cover-10", 11, 354, 5000000, "2024-01-01"),
            Track("t2", "Stairway to Heaven", "Led Zeppelin IV", "7", "Led Zeppelin", "artist-6", "cover-7", 4, 482, 4000000),
            Track("t3", "Hotel California", "Hotel California", "9", "Eagles", "artist-8", "cover-9", 1, 391, 3500000, "2024-01-09"),
            Track("t4", "Sweet Child O' Mine", "Appetite for Destruction", null, "Guns N' Roses", null, null, 9, 356, 3000000),
            Track("t5", "Imagine", "Imagine", null, "John Lennon", null, null, 1, 183, 2800000),
            Track("t6", "Smells Like Teen Spirit", "Nevermind", null, "Nirvana", null, null, 1, 301, 2500000, "2024-02-01"),
            Track("t7", "Billie Jean", "Thriller", "3", "Michael Jackson", "artist-3", "cover-3", 6, 294, 4500000, "2024-01-03"),
            Track("t8", "Yesterday", "Abbey Road", "1", "The Beatles", "artist-1", "cover-1", 7, 125, 2000000, "2024-01-01"),
            Track("t9", "Comfortably Numb", "The Wall", "6", "Pink Floyd", "artist-2", "cover-6", 6, 382, 1800000, "2024-01-06"),
            Track("t10", "Wish You Were Here", "Wish You Were Here", "11", "Pink Floyd", "artist-2", "cover-11", 1, 334, 1500000, "2024-01-11"),
        )
    }

    private fun samplePlaylists(): List<Playlist> {
        return listOf(
            Playlist("p1", "Любимые треки", "cover-p1", 50, 10800, "user"),
            Playlist("p2", "Road Trip", "cover-p2", 35, 7200, "user"),
            Playlist("p3", "Рабочий плейлист", "cover-p3", 80, 14400, "user"),
            Playlist("p4", "Вечерний чилл", "cover-p4", 25, 5400, "user"),
            Playlist("p5", "Rock Classics", "cover-p5", 60, 12600, "user"),
        )
    }
}
