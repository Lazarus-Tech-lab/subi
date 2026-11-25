package ru.lazarus.subi.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.data.prefs.SettingsStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.domain.model.HomeSection
import ru.lazarus.subi.domain.model.HomeSectionContent
import ru.lazarus.subi.domain.model.HomeSectionType
import ru.lazarus.subi.domain.model.Playlist
import ru.lazarus.subi.domain.model.Track
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.AuthRepository
import ru.lazarus.subi.service.PlayerController
import javax.inject.Inject

/** Состояние главной страницы (docs/UX.md §2.1). */
data class HomeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val sections: List<HomeSection> = emptyList(),
    val error: String? = null,
)

/** Карточка «Случайный исполнитель» на главной (меняется каждые несколько секунд). */
data class RandomArtistCard(
    val id: String,
    val name: String,
    val coverArt: String?,
)

/** Один пункт настроек главного экрана. */
data class HomeSectionSetting(
    val typeName: String,
    val title: String,
    val enabled: Boolean,
    val key: String = typeName,
)

/** Разделы, которые можно выключить (docs/UX.md §2.1, MVP). */
private val sectionCatalog =
    listOf(
        "RecentlyPlayed" to "Недавно прослушанные",
        "RecentlyAdded" to "Недавно добавленные",
        "MostPlayed" to "Популярные альбомы",
        "RandomSongs" to "Случайные треки",
        "Playlists" to "Плейлисты",
        "Starred" to "Избранное",
    )

/** Все элементы главной в порядке по умолчанию (для настроек и сортировки). */
val HOME_ELEMENTS =
    listOf(
        "greeting" to "Приветствие",
        "my_wave" to "Моя волна",
        "snippets" to "Сниппеты",
        "random_artist" to "Случайный исполнитель",
    ) + sectionCatalog

/** Порядок элементов по умолчанию. */
val HOME_ORDER_DEFAULT = HOME_ELEMENTS.map { it.first }

/**
 * Главная страница — секции-карусели по образцу Wavio.
 *
 * Данные берутся из Subsonic API: recent/newest/frequent альбомы,
 * случайные треки, плейлисты и избранное. При отсутствии сети показывается
 * то, что удалось загрузить (offline-first по docs/ARCHITECTURE.md §4.1).
 */
@HiltViewModel
class HomeViewModel
@Inject
constructor(
    private val clientFactory: SubsonicClientFactory,
    private val playerController: PlayerController,
    private val settingsStore: SettingsStore,
    private val coverArtResolver: CoverArtResolver,
    authRepository: AuthRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    /** Имя пользователя для приветствия на главной (docs/UX.md §2.1). */
    val username: StateFlow<String?> =
        authRepository.session
            .map { it?.username }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Карточка «Случайный исполнитель» — по образцу Aonsoku. */
    private val _randomArtistCard = MutableStateFlow<RandomArtistCard?>(null)
    val randomArtistCard: StateFlow<RandomArtistCard?> = _randomArtistCard.asStateFlow()

    /**
     * Весь каталог исполнителей — карточка перекатывается без сетевых запросов.
     * `null` — ещё не грузили, пусто — загрузка не удалась (повтор по refresh).
     */
    private var artistPool: List<ru.lazarus.subi.subsonic.Artist>? = null

    /** Порядок элементов главной (после перестановок в настройках). */
    val homeOrder: StateFlow<List<String>> =
        settingsStore.settings
            .map { prefs ->
                val saved = prefs.homeOrder
                if (saved.isEmpty()) {
                    HOME_ORDER_DEFAULT
                } else {
                    saved + HOME_ORDER_DEFAULT.filter { it !in saved }
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HOME_ORDER_DEFAULT)

    /** Настройки элементов — в том же порядке, в каком они идут на главной. */
    val sectionSettings: StateFlow<List<HomeSectionSetting>> =
        settingsStore.settings
            .map { prefs ->
                val order =
                    if (prefs.homeOrder.isEmpty()) {
                        HOME_ORDER_DEFAULT
                    } else {
                        prefs.homeOrder + HOME_ORDER_DEFAULT.filter { it !in prefs.homeOrder }
                    }
                order.mapNotNull { key ->
                    HOME_ELEMENTS.firstOrNull { it.first == key }?.let { (_, title) ->
                        HomeSectionSetting(
                            typeName = key,
                            key = key,
                            title = title,
                            enabled = key !in prefs.disabledHomeSections,
                        )
                    }
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    init {
        refresh()
    }

    /** Загрузить/обновить секции. Динамические секции при обновлении перемешиваются. */
    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true, error = null) }
            // Pull-to-refresh обновляет и каталог для карточки случайного исполнителя
            artistPool = null
            val client = clientFactory.get()
            if (client == null) {
                _state.update { it.copy(loading = false, refreshing = false, error = "Сессия не найдена") }
                return@launch
            }

            val sections = mutableListOf<HomeSection>()
            val disabled = settingsStore.settings.first().disabledHomeSections

            suspend fun add(
                type: HomeSectionType,
                title: String,
                block: suspend () -> List<Any>,
            ) {
                // Пользователь мог выключить секцию на экране «Настроить главную»
                if (type::class.simpleName in disabled) return
                val items =
                    try {
                        block()
                    } catch (e: Exception) {
                        android.util.Log.e("SubiHome", "Секция «$title» не загружена: ${e.message}")
                        return
                    }
                if (items.isEmpty()) return
                val content =
                    when (items.first()) {
                        is Album -> HomeSectionContent.Albums(items.filterIsInstance<Album>())
                        is Track -> HomeSectionContent.Tracks(items.filterIsInstance<Track>())
                        is Playlist -> HomeSectionContent.Playlists(items.filterIsInstance<Playlist>())
                        else -> return
                    }
                sections +=
                    HomeSection(
                        type = type,
                        title = title,
                        content = content,
                        dynamic =
                        type == HomeSectionType.MostPlayed ||
                            type == HomeSectionType.RandomSongs,
                    )
            }

            add(HomeSectionType.RecentlyPlayed, "Недавно прослушанные") {
                client.getAlbumList2("recent", 12).album.map { it.toDomain() }
            }
            add(HomeSectionType.RecentlyAdded, "Недавно добавленные") {
                client.getAlbumList2("newest", 12).album.map { it.toDomain() }
            }
            add(HomeSectionType.MostPlayed, "Популярные альбомы") {
                client
                    .getAlbumList2("frequent", 12)
                    .album
                    .map { it.toDomain() }
                    .shuffled()
            }
            add(HomeSectionType.RandomSongs, "Случайные треки") {
                client
                    .getRandomSongs(20)
                    .song
                    .map { it.toDomain() }
                    .shuffled()
            }
            add(HomeSectionType.Playlists, "Плейлисты") {
                client.getPlaylists().playlist.map { it.toDomain() }
            }
            add(HomeSectionType.Starred, "Избранное") {
                client.getStarred2().album.map { it.toDomain() }
            }

            _state.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    sections = sections,
                    error = if (sections.isEmpty()) "Не удалось загрузить каталог" else null,
                )
            }

            // Первый показ карточки «Случайный исполнитель»
            rollRandomArtist()

            // Кладём обложки ленты в постоянный кэш — офлайн каталог без картинок
            val coverIds =
                sections
                    .flatMap { section ->
                        when (val content = section.content) {
                            is HomeSectionContent.Albums -> content.items.map { it.coverArt }
                            is HomeSectionContent.Tracks -> content.items.map { it.coverArt }
                            is HomeSectionContent.Playlists -> content.items.map { it.coverArt }
                        }
                    }.distinct()
            viewModelScope.launch(Dispatchers.IO) {
                coverIds.forEach { coverArtResolver.ensure(it) }
            }
        }
    }

    /**
     * Перекатить карточку «Случайный исполнитель»: случайный из каталога,
     * повтор подряд исключён. Сетевой запрос — только при первой загрузке
     * списка исполнителей (дальше карточка меняется из памяти).
     */
    fun rollRandomArtist() {
        viewModelScope.launch {
            runCatching {
                val artists = artistPool ?: loadArtists() ?: return@runCatching
                if (artists.isEmpty()) return@runCatching
                val withCover = artists.filter { !it.coverArt.isNullOrBlank() }
                val pool = withCover.ifEmpty { artists }
                val previousId = _randomArtistCard.value?.id
                val candidates = if (previousId != null) pool.filter { it.id != previousId } else pool
                val picked = candidates.ifEmpty { pool }.random()
                _randomArtistCard.value = RandomArtistCard(picked.id, picked.name, picked.coverArt)
                // Обложку кладём в постоянный кэш — карточка не моргает при смене
                coverArtResolver.ensure(picked.coverArt)
            }.onFailure {
                android.util.Log.w("SubiHome", "Карточка случайного исполнителя: ${it.message}")
            }
        }
    }

    /** Каталог исполнителей для карточки; при ошибке — пусто (без запросов каждые 5 с). */
    private suspend fun loadArtists(): List<ru.lazarus.subi.subsonic.Artist>? {
        val client = clientFactory.get() ?: return null
        return runCatching { client.getArtists().index.flatMap { it.artist } }
            .onSuccess { artistPool = it }
            .onFailure { artistPool = emptyList() }
            .getOrNull()
    }

    /** Сохранить порядок элементов главной (после перетаскивания). */
    fun setHomeOrder(order: List<String>) {
        viewModelScope.launch { settingsStore.setHomeOrder(order) }
    }

    /** Включить/выключить секцию главной и сразу обновить ленту. */
    fun setSectionEnabled(
        typeName: String,
        enabled: Boolean,
    ) {
        viewModelScope.launch {
            settingsStore.setHomeSectionEnabled(typeName, enabled)
            refresh()
        }
    }

    /** URL обложки для Coil — без подписи, ключ кэша стабилен. */
    fun coverArtUrl(
        id: String?,
        size: Int? = 300,
    ): String? = coverArtResolver.model(id, size ?: 300)

    /** Воспроизвести альбом целиком. */
    fun playAlbum(album: Album) {
        viewModelScope.launch {
            runCatching {
                clientFactory
                    .get()
                    ?.getAlbum(album.id)
                    ?.song
                    ?.map { it.toPlaybackTrack() }
                    ?.let { playerController.play(it) }
            }
        }
    }

    /** Воспроизвести трек. */
    fun playTrack(track: Track) = playerController.play(listOf(track.toPlaybackTrack()))

    /** Воспроизвести плейлист целиком. */
    fun playPlaylist(playlist: Playlist) {
        viewModelScope.launch {
            runCatching {
                clientFactory
                    .get()
                    ?.getPlaylist(playlist.id)
                    ?.entry
                    ?.map { it.toPlaybackTrack() }
                    ?.let { playerController.play(it) }
            }
        }
    }

    private fun ru.lazarus.subi.subsonic.Album.toDomain() = Album(
        id = id,
        name = name,
        artist = artist,
        artistId = artistId,
        coverArt = coverArt,
        songCount = songCount,
        duration = duration,
        playCount = playCount ?: 0,
        year = year,
        genre = genre,
        starred = starred,
    )

    private fun ru.lazarus.subi.subsonic.Child.toDomain() = Track(
        id = id,
        title = title,
        album = album,
        albumId = albumId,
        artist = artist,
        artistId = artistId,
        coverArt = coverArt,
        trackNumber = track,
        duration = duration,
        playCount = playCount ?: 0,
        starred = starred,
    )

    private fun ru.lazarus.subi.subsonic.Playlist.toDomain() = Playlist(
        id = id,
        name = name,
        coverArt = coverArt,
        songCount = songCount,
        duration = duration,
        owner = owner,
    )
}
