package ru.lazarus.subi.core.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.LocalNowPlaying
import ru.lazarus.subi.core.ui.MiniPlayerRestoreBadge
import ru.lazarus.subi.core.ui.NowPlaying
import ru.lazarus.subi.core.ui.rememberAdaptiveMetrics
import ru.lazarus.subi.domain.model.PlayerState
import ru.lazarus.subi.domain.model.RepeatMode
import ru.lazarus.subi.feature.album.AlbumScreen
import ru.lazarus.subi.feature.artist.ArtistScreen
import ru.lazarus.subi.feature.favorites.FavoritesAllKind
import ru.lazarus.subi.feature.favorites.FavoritesAllScreen
import ru.lazarus.subi.feature.favorites.FavoritesViewModel
import ru.lazarus.subi.feature.genre.GenreArtistsScreen
import ru.lazarus.subi.feature.genre.GenresScreen
import ru.lazarus.subi.feature.home.HomeScreen
import ru.lazarus.subi.feature.home.HomeViewModel
import ru.lazarus.subi.feature.home.SectionListScreen
import ru.lazarus.subi.feature.library.LibraryScreen
import ru.lazarus.subi.feature.player.LyricsUiState
import ru.lazarus.subi.feature.player.PlayerViewModel
import ru.lazarus.subi.feature.player.QueueScreen
import ru.lazarus.subi.feature.player.SimilarUiState
import ru.lazarus.subi.feature.playlist.PlaylistPickerScreen
import ru.lazarus.subi.feature.playlist.PlaylistScreen
import ru.lazarus.subi.feature.profile.ProfileScreen
import ru.lazarus.subi.feature.search.SearchScreen
import ru.lazarus.subi.feature.settings.SettingsScreen
import ru.lazarus.subi.feature.snippets.SnippetsScreen
import ru.lazarus.subi.feature.year.YearReviewScreen
import ru.lazarus.subi.ui.player.CoverImage
import ru.lazarus.subi.ui.player.MiniPlayer
import ru.lazarus.subi.ui.player.PlayerScreen
import ru.lazarus.subi.ui.player.PlayerUiState

/** Длительность въезда/выезда полноэкранного плеера (мс). */
private const val PLAYER_TRANSITION_MS = 300

/** Спецификация нижнего таба (см. docs/UX.md §1.1). */
private data class TabSpec(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
)

private val tabs = listOf(
    TabSpec(Routes.HOME, R.string.tab_home, Icons.Filled.Home),
    TabSpec(Routes.SEARCH, R.string.tab_search, Icons.Filled.Search),
    // MVP: таб «Библиотека» открывает Избранное (docs/UX.md §5)
    TabSpec(Routes.LIBRARY, R.string.tab_library, Icons.Filled.FavoriteBorder),
)

/** Состояние экрана плеера (domain -> UI) — общий маппинг для мини- и полноэкранного плеера. */
private fun PlayerState.toUiState(emptyTitle: String): PlayerUiState = PlayerUiState(
    title = current?.title ?: emptyTitle,
    artist = current?.artist ?: current?.album ?: "",
    artistId = current?.artistId,
    positionMs = positionMs,
    durationMs = durationMs.coerceAtLeast(0L),
    isPlaying = isPlaying,
    isLiked = isFavorite,
    shuffleEnabled = shuffle,
    repeatEnabled = repeatMode != RepeatMode.OFF,
    format = current?.format,
    speed = speed,
    sleepTimer = sleepTimerFormatted,
)

/**
 * Корневой каркас приложения: нижняя навигация, мини-плеер над ней,
 * оверлеи полноэкранного плеера и очереди поверх Scaffold
 * (docs/UX.md §1.1–1.4).
 *
 * Здесь — только состояние (флаги оверлеев, StateFlow из ViewModel)
 * и его раскладка по подкомпонентам ниже.
 */
@Suppress("CyclomaticComplexMethod")
@Composable
fun SubiRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // Меню «Ещё» плеера: скачать/удалить загрузку, открыть очередь
    var playerMenuVisible by remember { mutableStateOf(false) }

    val playerViewModel: PlayerViewModel = hiltViewModel()
    val playerState by playerViewModel.state.collectAsStateWithLifecycle()
    val cachedIds by playerViewModel.cachedIds.collectAsStateWithLifecycle()
    val lyricsState by playerViewModel.lyrics.collectAsStateWithLifecycle()
    val similarState by playerViewModel.similar.collectAsStateWithLifecycle()
    val homeViewModel: HomeViewModel = hiltViewModel()
    // Общий для таба «Библиотека» и экрана полного списка избранного:
    // данные грузятся один раз, «Все» открывает тот же список
    val favoritesViewModel: FavoritesViewModel = hiltViewModel()
    val serverStatusViewModel: ServerStatusViewModel = hiltViewModel()
    val serverStatus by serverStatusViewModel.state.collectAsStateWithLifecycle()

    val playerUiState = playerState.toUiState(stringResource(R.string.player_empty_queue))
    val currentCover: @Composable () -> Unit = { CoverImage(url = playerState.currentArtwork) }

    // Полноэкранный плеер / очередь — оверлеи поверх всего (docs/UX.md §1.3)
    var playerOpen by remember { mutableStateOf(false) }
    var queueOpen by remember { mutableStateOf(false) }
    // Лента сниппетов (docs/UX.md §1.5) — отдельный полноэкранный оверлей
    var snippetsOpen by remember { mutableStateOf(false) }
    // Мини-плеер скрыт свайпом вниз — остаётся бейдж восстановления
    var miniHidden by remember { mutableStateOf(false) }

    val playerVisible = playerOpen && playerState.hasQueue

    // Пока открыт плеер, «назад» должен свернуть его, а не откатить экран
    // под ним. NavController регистрирует собственный OnBackPressedCallback —
    // отключаем его на время плеера и включаем обратно при закрытии.
    LaunchedEffect(playerVisible) {
        navController.enableOnBackPressed(!playerVisible)
    }

    // Смена трека возвращает скрытый мини-плеер (docs/UX.md §1.2)
    val currentTrackId = playerState.current?.id
    LaunchedEffect(currentTrackId) {
        if (currentTrackId != null) miniHidden = false
    }

    // Списки читают id текущего трека через LocalNowPlaying, чтобы
    // подсвечивать играющий трек обложкой с эквалайзером (docs/UI.md §3.1)
    CompositionLocalProvider(
        LocalNowPlaying provides NowPlaying(currentTrackId, playerState.isPlaying),
    ) {
        Box(Modifier.fillMaxSize()) {
            // Проверка сервера при входе (docs/UX.md §6.2)
            if (serverStatus.available == false) {
                ServerStatusBanner(
                    checking = serverStatus.checking,
                    onRetry = serverStatusViewModel::check,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

            val metrics = rememberAdaptiveMetrics()
            val onNavigate: (String) -> Unit = { route ->
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id)
                    launchSingleTop = true
                }
            }
            Row(Modifier.fillMaxSize()) {
                // На планшете нижняя панель заменяется узкой боковой (docs/UI.md)
                if (metrics.isWide) {
                    AppNavigationRail(
                        currentRoute = currentRoute,
                        onNavigate = onNavigate,
                    )
                }
                Scaffold(
                    bottomBar = {
                        AppBottomBar(
                            currentRoute = currentRoute,
                            showMiniPlayer = playerState.hasQueue && !miniHidden && !playerOpen,
                            showNavigation = !metrics.isWide,
                            state = playerUiState,
                            cover = currentCover,
                            onMiniPlayerClick = { playerOpen = true },
                            onPlayPause = playerViewModel::togglePlayPause,
                            onNext = playerViewModel::next,
                            onHide = { miniHidden = true },
                            onNavigate = onNavigate,
                        )
                    },
                ) { innerPadding ->
                    SubiNavGraph(
                        navController = navController,
                        homeViewModel = homeViewModel,
                        favoritesViewModel = favoritesViewModel,
                        onSnippetsOpen = {
                            // Лента сниппетов использует отдельный ExoPlayer:
                            // основную музыку ставим на паузу сразу, до создания VM
                            playerViewModel.pause()
                            snippetsOpen = true
                        },
                        modifier = Modifier
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding),
                    )
                }
            }

            // Бейдж-восстановление: правый верхний угол, если мини-плеер скрыт
            if (playerState.hasQueue && miniHidden && !playerOpen) {
                MiniPlayerRestoreBadge(
                    onClick = { miniHidden = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 16.dp),
                )
            }

            PlayerOverlay(
                visible = playerVisible,
                queueOpen = queueOpen,
                playerState = playerState,
                lyrics = lyricsState,
                similar = similarState,
                player = playerViewModel,
                onPlayerOpenChange = { playerOpen = it },
                onQueueOpenChange = { queueOpen = it },
                onMoreClick = { playerMenuVisible = true },
                // Тап по исполнителю в плеере → его экран (docs/UX.md §1.3)
                onArtistClick = playerState.current?.artistId?.let { id ->
                    {
                        playerOpen = false
                        navController.navigate(Routes.artist(id))
                    }
                },
            )

            SnippetsOverlay(
                visible = snippetsOpen,
                onClose = { snippetsOpen = false },
            )
        }
    }

    // Меню плеера: офлайн-кэш и переход в очередь (docs/UX.md §3.4, §1.4)
    if (playerMenuVisible) {
        val currentId = playerState.current?.id
        val isCached = currentId != null && currentId in cachedIds
        PlayerMenuSheet(
            title = playerState.current?.title ?: stringResource(R.string.player_empty_queue),
            isCached = isCached,
            onDismiss = { playerMenuVisible = false },
            onToggleDownload = {
                if (isCached) {
                    playerViewModel.removeDownloadCurrent()
                } else {
                    playerViewModel.downloadCurrent()
                }
                playerMenuVisible = false
            },
            onOpenQueue = {
                playerMenuVisible = false
                queueOpen = true
            },
            onOpenSettings = {
                playerMenuVisible = false
                playerOpen = false
                navController.navigate(Routes.SETTINGS)
            },
        )
    }
}

/** Баннер «Сервер недоступен» под статус-баром (docs/UX.md §6.2). */
@Composable
private fun ServerStatusBanner(
    checking: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.padding(
            top = WindowInsets.systemBars.asPaddingValues().calculateTopPadding(),
            start = 16.dp,
            end = 16.dp,
        ),
        color = MaterialTheme.colorScheme.errorContainer,
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(if (checking) R.string.server_checking else R.string.server_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onRetry,
                enabled = !checking,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.retry), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

/**
 * Нижняя панель Scaffold: мини-плеер прямо над нижней навигацией
 * (docs/UX.md §1.2).
 */
@Composable
private fun AppBottomBar(
    currentRoute: String?,
    showMiniPlayer: Boolean,
    showNavigation: Boolean = true,
    state: PlayerUiState,
    cover: @Composable () -> Unit,
    onMiniPlayerClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onHide: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    Column {
        if (showMiniPlayer) {
            MiniPlayer(
                state = state,
                onClick = onMiniPlayerClick,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onHide = onHide,
                cover = cover,
            )
        }
        if (showNavigation) {
            NavigationBar {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            // Без saveState/restoreState: иначе popUpTo(startDest)
                            // сохраняет стек детального экрана, а restoreState тут же
                            // возвращает его поверх таба — переход «не работает».
                            onNavigate(tab.route)
                        },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = stringResource(tab.labelRes),
                            )
                        },
                    )
                }
                // 4-й пункт — профиль: сессия, пароль, пользователи, настройки
                NavigationBarItem(
                    selected = currentRoute == Routes.PROFILE,
                    onClick = { onNavigate(Routes.PROFILE) },
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = stringResource(R.string.tab_profile),
                        )
                    },
                )
            }
        }
    }
}

/** Боковая навигация для планшета: те же 4 раздела, что и в нижней панели. */
@Composable
private fun AppNavigationRail(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    NavigationRail {
        tabs.forEach { tab ->
            NavigationRailItem(
                selected = currentRoute == tab.route,
                onClick = { onNavigate(tab.route) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = stringResource(tab.labelRes),
                    )
                },
                label = { Text(stringResource(tab.labelRes)) },
            )
        }
        NavigationRailItem(
            selected = currentRoute == Routes.PROFILE,
            onClick = { onNavigate(Routes.PROFILE) },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = stringResource(R.string.tab_profile),
                )
            },
            label = { Text(stringResource(R.string.tab_profile)) },
        )
    }
}

/** Граф навигации: табы и детальные экраны (docs/UX.md §1.1, §3). */
@Composable
private fun SubiNavGraph(
    navController: NavHostController,
    homeViewModel: HomeViewModel,
    favoritesViewModel: FavoritesViewModel,
    onSnippetsOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        // consumeWindowInsets обязателен по доке Material3: вложенные
        // Scaffold/TopAppBar иначе добавляют статус-бар второй раз —
        // шапка детальных экранов выходила вдвое выше (docs/UX.md §3.1)
        modifier = modifier,
        // Fade вместо системного сжатия экрана при жесте «назад»
        enterTransition = { fadeIn(animationSpec = tween(220)) },
        exitTransition = { fadeOut(animationSpec = tween(220)) },
        popEnterTransition = { fadeIn(animationSpec = tween(220)) },
        popExitTransition = { fadeOut(animationSpec = tween(220)) },
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = homeViewModel,
                onAlbumClick = { navController.navigate(Routes.album(it.id)) },
                onPlaylistClick = { navController.navigate(Routes.playlist(it.id)) },
                onAllClick = { navController.navigate(Routes.section(it.javaClass.simpleName)) },
                // Карточка «Случайный исполнитель» открывает экран
                // исполнителя в режиме random (кнопка «Далее»)
                onRandomArtistClick = { navController.navigate(Routes.randomArtist(it)) },
                onSnippetsClick = onSnippetsOpen,
                onGenresAll = { navController.navigate(Routes.GENRES) },
                onGenreClick = { genre -> navController.navigate(Routes.genreAlbums(genre)) },
                onYearReviewClick = { navController.navigate(Routes.YEAR_REVIEW) },
                onAddToPlaylist = { id, _ -> navController.navigate(Routes.playlistPicker(id)) },
            )
        }
        composable(Routes.SEARCH) {
            SearchScreen(
                onAlbumClick = { navController.navigate(Routes.album(it.id)) },
                onArtistClick = { navController.navigate(Routes.artist(it.id)) },
                onAddToPlaylist = { id, _ -> navController.navigate(Routes.playlistPicker(id)) },
            )
        }
        composable(Routes.LIBRARY) {
            LibraryScreen(
                onArtistClick = { navController.navigate(Routes.artist(it)) },
                onAlbumClick = { navController.navigate(Routes.album(it)) },
                onPlaylistClick = { navController.navigate(Routes.playlist(it)) },
                onAddToPlaylist = { id, _ -> navController.navigate(Routes.playlistPicker(id)) },
                onAlbumsAllClick = { navController.navigate(Routes.favoritesAll("albums")) },
                onPlaylistsAllClick = { navController.navigate(Routes.favoritesAll("playlists")) },
                viewModel = favoritesViewModel,
            )
        }
        composable(
            Routes.FAVORITES_ALL,
            arguments = listOf(navArgument("kind") { nullable = true }),
        ) { entry ->
            FavoritesAllScreen(
                kind = if (entry.arguments?.getString("kind") == "playlists") {
                    FavoritesAllKind.PLAYLISTS
                } else {
                    FavoritesAllKind.ALBUMS
                },
                onBack = { navController.popBackStack() },
                onAlbumClick = { navController.navigate(Routes.album(it)) },
                onPlaylistClick = { navController.navigate(Routes.playlist(it)) },
                viewModel = favoritesViewModel,
            )
        }
        // Обычный и «случайный» маршруты ведут на один экран —
        // во втором случае в шапке есть кнопка «Далее»
        listOf(Routes.ARTIST to false, Routes.ARTIST_RANDOM to true)
            .forEach { (route, randomMode) ->
                composable(
                    route,
                    arguments = listOf(navArgument("artistId") { nullable = true }),
                ) { entry ->
                    ArtistScreen(
                        artistId = entry.arguments?.getString("artistId").orEmpty(),
                        onBack = { navController.popBackStack() },
                        onAlbumClick = { navController.navigate(Routes.album(it)) },
                        onAddToPlaylist = { id, _ -> navController.navigate(Routes.playlistPicker(id)) },
                        randomMode = randomMode,
                        onNextArtist = { id ->
                            navController.navigate(Routes.randomArtist(id)) {
                                // «Далее» заменяет текущего исполнителя,
                                // чтобы back stack не рос при перелистывании
                                popUpTo(route) { inclusive = true }
                            }
                        },
                    )
                }
            }
        composable(
            Routes.ALBUM,
            arguments = listOf(navArgument("albumId") { nullable = true }),
        ) { entry ->
            AlbumScreen(
                onBack = { navController.popBackStack() },
                onArtistClick = { navController.navigate(Routes.artist(it)) },
                onAddToPlaylist = { id, _ -> navController.navigate(Routes.playlistPicker(id)) },
            )
        }
        composable(
            Routes.PLAYLIST,
            arguments = listOf(navArgument("playlistId") { nullable = true }),
        ) {
            PlaylistScreen(
                onBack = { navController.popBackStack() },
                onAddToPlaylist = { id, _ -> navController.navigate(Routes.playlistPicker(id)) },
            )
        }
        composable(
            Routes.PLAYLIST_PICKER,
            arguments = listOf(navArgument("trackId") { nullable = true }),
        ) {
            PlaylistPickerScreen(
                onBack = { navController.popBackStack() },
                onDone = { navController.popBackStack() },
            )
        }
        composable(
            Routes.SECTION,
            arguments = listOf(navArgument("sectionType") { nullable = true }),
        ) { entry ->
            SectionListScreen(
                homeViewModel = homeViewModel,
                sectionType = entry.arguments?.getString("sectionType").orEmpty(),
                onBack = { navController.popBackStack() },
                onAlbumClick = { navController.navigate(Routes.album(it)) },
                onPlaylistClick = { navController.navigate(Routes.playlist(it)) },
            )
        }
        composable(Routes.GENRES) {
            GenresScreen(
                onBack = { navController.popBackStack() },
                onGenreClick = { genre -> navController.navigate(Routes.genreAlbums(genre)) },
            )
        }
        composable(
            Routes.GENRE_ALBUMS,
            arguments = listOf(navArgument("genre") { nullable = true }),
        ) { entry ->
            GenreArtistsScreen(
                onBack = { navController.popBackStack() },
                onArtistClick = { artistId -> navController.navigate(Routes.artist(artistId)) },
            )
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                onBack = { navController.popBackStack() },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                onYearReviewClick = { navController.navigate(Routes.YEAR_REVIEW) },
            )
        }

        composable(Routes.YEAR_REVIEW) {
            YearReviewScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}

/**
 * Полноэкранный плеер и очередь поверх всех экранов (docs/UX.md §1.3–1.4).
 * Пока открыт плеер, «назад» сворачивает его (или очередь), а не откатывает
 * экран под ним: навигационный колбэк на это время отключён в [SubiRoot],
 * поэтому здесь регистрируются собственные обработчики.
 */
@Composable
private fun PlayerOverlay(
    visible: Boolean,
    queueOpen: Boolean,
    playerState: PlayerState,
    lyrics: LyricsUiState,
    similar: SimilarUiState,
    player: PlayerViewModel,
    onPlayerOpenChange: (Boolean) -> Unit,
    onQueueOpenChange: (Boolean) -> Unit,
    onMoreClick: () -> Unit,
    onArtistClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (visible) {
        BackHandler(enabled = queueOpen) { onQueueOpenChange(false) }
        BackHandler(enabled = !queueOpen) { onPlayerOpenChange(false) }
    }

    // Оверлей въезжает снизу и уезжает вниз — при закрытии (свайп, «назад»,
    // кнопка) он не исчезает мгновенно, а скользит, открывая экран под собой.
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(PLAYER_TRANSITION_MS, easing = FastOutSlowInEasing),
            initialOffsetY = { it },
        ) + fadeIn(tween(PLAYER_TRANSITION_MS)),
        exit = slideOutVertically(
            animationSpec = tween(PLAYER_TRANSITION_MS, easing = FastOutSlowInEasing),
            targetOffsetY = { it },
        ) + fadeOut(tween(PLAYER_TRANSITION_MS)),
        modifier = modifier.fillMaxSize(),
    ) {
        val uiState = playerState.toUiState(stringResource(R.string.player_empty_queue))
        val cover: @Composable () -> Unit = { CoverImage(url = playerState.currentArtwork) }
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (queueOpen) {
                QueueScreen(
                    state = playerState,
                    artworkUrl = { track -> player.artworkUrl(track.coverArt) },
                    onClose = { onQueueOpenChange(false) },
                    onJumpTo = player::jumpTo,
                    onRemoveAt = player::removeAt,
                    onInsertAt = player::insertAt,
                    onClear = player::clear,
                )
            } else {
                PlayerScreen(
                    state = uiState,
                    lyrics = lyrics,
                    onLyricsClick = player::loadLyrics,
                    onCollapse = { onPlayerOpenChange(false) },
                    onMoreClick = onMoreClick,
                    onPlayPause = player::togglePlayPause,
                    onNext = player::next,
                    onPrevious = player::previous,
                    onSeek = player::seekTo,
                    onToggleShuffle = { player.setShuffle(!playerState.shuffle) },
                    onToggleRepeat = player::cycleRepeat,
                    onSpeedSelect = player::setSpeed,
                    onSleepTimerSelect = { minutes -> player.setSleepTimer(minutes * 60_000L) },
                    onSleepTimerCancel = player::cancelSleepTimer,
                    onToggleLike = player::toggleFavorite,
                    onQueueClick = { onQueueOpenChange(true) },
                    // Похожие треки: встают после текущего, не прерывая его
                    onSimilarClick = player::playSimilar,
                    similarLoading = similar.loading,
                    similarErrorRes = similar.errorRes,
                    artworkUrl = playerState.currentArtwork,
                    onArtistClick = onArtistClick,
                    cover = cover,
                )
            }
        }
    }
}

/**
 * Лента сниппетов поверх всех экранов (docs/UX.md §1.5).
 * BackHandler живёт внутри [SnippetsScreen], чтобы жест назад гарантированно
 * остановил звук, а не только закрыл оверлей.
 */
@Composable
private fun SnippetsOverlay(
    visible: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(PLAYER_TRANSITION_MS, easing = FastOutSlowInEasing),
            initialOffsetY = { it },
        ) + fadeIn(tween(PLAYER_TRANSITION_MS)),
        exit = slideOutVertically(
            animationSpec = tween(PLAYER_TRANSITION_MS, easing = FastOutSlowInEasing),
            targetOffsetY = { it },
        ) + fadeOut(tween(PLAYER_TRANSITION_MS)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize()) {
            SnippetsScreen(onClose = onClose)
        }
    }
}

/** Меню плеера «Ещё»: офлайн-кэш и переход в очередь (docs/UX.md §3.4, §1.4). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerMenuSheet(
    title: String,
    isCached: Boolean,
    onDismiss: () -> Unit,
    onToggleDownload: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    ModalBottomSheet(
        sheetMaxWidth = 480.dp,
        onDismissRequest = onDismiss,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        ListItem(
            headlineContent = {
                Text(
                    stringResource(
                        if (isCached) {
                            R.string.player_remove_download
                        } else {
                            R.string.player_download
                        },
                    ),
                )
            },
            supportingContent = {
                Text(
                    stringResource(
                        if (isCached) {
                            R.string.player_download_remove_hint
                        } else {
                            R.string.player_download_hint
                        },
                    ),
                )
            },
            modifier = Modifier.clickable(onClick = onToggleDownload),
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.player_queue)) },
            modifier = Modifier.clickable(onClick = onOpenQueue),
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_title)) },
            modifier = Modifier.clickable(onClick = onOpenSettings),
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}
