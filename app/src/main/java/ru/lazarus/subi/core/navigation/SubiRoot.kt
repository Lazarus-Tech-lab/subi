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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ru.lazarus.subi.R
import ru.lazarus.subi.core.permission.RequestAppPermissions
import ru.lazarus.subi.core.ui.MiniPlayerRestoreBadge
import ru.lazarus.subi.domain.model.RepeatMode
import ru.lazarus.subi.feature.album.AlbumScreen
import ru.lazarus.subi.feature.artist.ArtistScreen
import ru.lazarus.subi.feature.home.HomeScreen
import ru.lazarus.subi.feature.home.HomeViewModel
import ru.lazarus.subi.feature.home.SectionListScreen
import ru.lazarus.subi.feature.library.LibraryScreen
import ru.lazarus.subi.feature.player.PlayerViewModel
import ru.lazarus.subi.feature.player.QueueScreen
import ru.lazarus.subi.feature.playlist.PlaylistScreen
import ru.lazarus.subi.feature.profile.ProfileScreen
import ru.lazarus.subi.feature.search.SearchScreen
import ru.lazarus.subi.feature.settings.SettingsScreen
import ru.lazarus.subi.feature.snippets.SnippetsScreen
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

/**
 * Корневой каркас приложения: нижняя навигация, мини-плеер над ней,
 * оверлеи полноэкранного плеера и очереди поверх Scaffold
 * (docs/UX.md §1.1–1.4).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubiRoot() {
    RequestAppPermissions()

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
    val serverStatusViewModel: ServerStatusViewModel = hiltViewModel()
    val serverStatus by serverStatusViewModel.state.collectAsStateWithLifecycle()

    // Состояние экрана плеера (domain -> UI) и обложка из MediaSession
    val playerUiState = PlayerUiState(
        title = playerState.current?.title
            ?: stringResource(R.string.player_empty_queue),
        artist = playerState.current?.artist ?: playerState.current?.album ?: "",
        artistId = playerState.current?.artistId,
        positionMs = playerState.positionMs,
        durationMs = playerState.durationMs.coerceAtLeast(0L),
        isPlaying = playerState.isPlaying,
        isLiked = playerState.isFavorite,
        shuffleEnabled = playerState.shuffle,
        repeatEnabled = playerState.repeatMode != RepeatMode.OFF,
        format = playerState.current?.format,
    )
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
    // под ним. NavController registers собственный OnBackPressedCallback —
    // отключаем его на время плеера и включаем обратно при закрытии.
    LaunchedEffect(playerVisible) {
        navController.enableOnBackPressed(!playerVisible)
    }

    // Смена трека возвращает скрытый мини-плеер (docs/UX.md §1.2)
    val currentTrackId = playerState.current?.id
    LaunchedEffect(currentTrackId) {
        if (currentTrackId != null) miniHidden = false
    }

    Box(Modifier.fillMaxSize()) {
        // Проверка сервера при входе (docs/UX.md §6.2)
        if (serverStatus.available == false) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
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
                        text = "Сервер недоступен",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = serverStatusViewModel::check) {
                        Text("Повторить", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        Scaffold(
            bottomBar = {
                Column {
                    // Мини-плеер внизу экрана — прямо над нижней навигацией (docs/UX.md §1.2)
                    if (playerState.hasQueue && !miniHidden && !playerOpen) {
                        MiniPlayer(
                            state = playerUiState,
                            onClick = { playerOpen = true },
                            onPlayPause = playerViewModel::togglePlayPause,
                            onNext = playerViewModel::next,
                            onHide = { miniHidden = true },
                            cover = currentCover,
                        )
                    }
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    // Без saveState/restoreState: иначе popUpTo(startDest)
                                    // сохраняет стек детального экрана, а restoreState тут же
                                    // возвращает его поверх таба — переход «не работает».
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id)
                                        launchSingleTop = true
                                    }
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
                            onClick = {
                                navController.navigate(Routes.PROFILE) {
                                    popUpTo(navController.graph.findStartDestination().id)
                                    launchSingleTop = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = stringResource(R.string.tab_profile),
                                )
                            },
                        )
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                // consumeWindowInsets обязателен по доке Material3: вложенные
                // Scaffold/TopAppBar иначе добавляют статус-бар второй раз —
                // шапка детальных экранов выходила вдвое выше (docs/UX.md §3.1)
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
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
                        onSnippetsClick = { snippetsOpen = true },
                    )
                }
                composable(Routes.SEARCH) {
                    SearchScreen(
                        onAlbumClick = { navController.navigate(Routes.album(it.id)) },
                        onArtistClick = { navController.navigate(Routes.artist(it.id)) },
                    )
                }
                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        onArtistClick = { navController.navigate(Routes.artist(it)) },
                        onAlbumClick = { navController.navigate(Routes.album(it)) },
                        onPlaylistClick = { navController.navigate(Routes.playlist(it)) },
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
                    )
                }
                composable(
                    Routes.PLAYLIST,
                    arguments = listOf(navArgument("playlistId") { nullable = true }),
                ) {
                    PlaylistScreen(onBack = { navController.popBackStack() })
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
                composable(Routes.PROFILE) {
                    ProfileScreen(
                        onBack = { navController.popBackStack() },
                        onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(onBack = { navController.popBackStack() })
                }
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

        // Полноэкранный плеер (docs/UX.md §1.3)
        if (playerVisible) {
            // Регистрируем обработчики в момент появления плеера: колбэк
            // навигации на это время отключён, поэтому наш обработчик срабатывает
            BackHandler(enabled = queueOpen) { queueOpen = false }
            BackHandler(enabled = !queueOpen) { playerOpen = false }
        }
        // Оверлей въезжает снизу и уезжает вниз — при закрытии (свайп, «назад»,
        // кнопка) он не исчезает мгновенно, а скользит, открывая экран под собой.
        AnimatedVisibility(
            visible = playerVisible,
            enter = slideInVertically(
                animationSpec = tween(PLAYER_TRANSITION_MS, easing = FastOutSlowInEasing),
                initialOffsetY = { it },
            ) + fadeIn(tween(PLAYER_TRANSITION_MS)),
            exit = slideOutVertically(
                animationSpec = tween(PLAYER_TRANSITION_MS, easing = FastOutSlowInEasing),
                targetOffsetY = { it },
            ) + fadeOut(tween(PLAYER_TRANSITION_MS)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                if (queueOpen) {
                    QueueScreen(
                        state = playerState,
                        artworkUrl = { track -> playerViewModel.artworkUrl(track.coverArt) },
                        onClose = { queueOpen = false },
                        onJumpTo = playerViewModel::jumpTo,
                        onRemoveAt = playerViewModel::removeAt,
                        onInsertAt = playerViewModel::insertAt,
                        onClear = playerViewModel::clear,
                    )
                } else {
                    PlayerScreen(
                        state = playerUiState,
                        lyrics = lyricsState,
                        onLyricsClick = playerViewModel::loadLyrics,
                        onCollapse = { playerOpen = false },
                        onMoreClick = { playerMenuVisible = true },
                        onPlayPause = playerViewModel::togglePlayPause,
                        onNext = playerViewModel::next,
                        onPrevious = playerViewModel::previous,
                        onSeek = playerViewModel::seekTo,
                        onToggleShuffle = { playerViewModel.setShuffle(!playerState.shuffle) },
                        onToggleRepeat = playerViewModel::cycleRepeat,
                        onToggleLike = playerViewModel::toggleFavorite,
                        onQueueClick = { queueOpen = true },
                        // Похожие треки: встают после текущего, не прерывая его
                        onSimilarClick = playerViewModel::playSimilar,
                        similarLoading = similarState.loading,
                        similarErrorRes = similarState.errorRes,
                        artworkUrl = playerState.currentArtwork,
                        // Тап по исполнителю в плеере → его экран (docs/UX.md §1.3)
                        onArtistClick = playerState.current?.artistId?.let { id ->
                            {
                                playerOpen = false
                                navController.navigate(Routes.artist(id))
                            }
                        },
                        cover = currentCover,
                    )
                }
            }
        }

        // Лента сниппетов поверх всех экранов: BackHandler живёт внутри экрана,
        // чтобы жест назад гарантированно остановил звук, а не только закрыл оверлей
        AnimatedVisibility(
            visible = snippetsOpen,
            enter = slideInVertically(
                animationSpec = tween(PLAYER_TRANSITION_MS, easing = FastOutSlowInEasing),
                initialOffsetY = { it },
            ) + fadeIn(tween(PLAYER_TRANSITION_MS)),
            exit = slideOutVertically(
                animationSpec = tween(PLAYER_TRANSITION_MS, easing = FastOutSlowInEasing),
                targetOffsetY = { it },
            ) + fadeOut(tween(PLAYER_TRANSITION_MS)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize()) {
                SnippetsScreen(onClose = { snippetsOpen = false })
            }
        }
    }

    // Меню плеера: офлайн-кэш и переход в очередь (docs/UX.md §3.4, §1.4)
    if (playerMenuVisible) {
        val currentId = playerState.current?.id
        val isCached = currentId != null && currentId in cachedIds
        ModalBottomSheet(
            onDismissRequest = { playerMenuVisible = false },
        ) {
            Text(
                text = playerState.current?.title ?: stringResource(R.string.player_empty_queue),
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
                modifier = Modifier.clickable {
                    if (isCached) {
                        playerViewModel.removeDownloadCurrent()
                    } else {
                        playerViewModel.downloadCurrent()
                    }
                    playerMenuVisible = false
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.player_queue)) },
                modifier = Modifier.clickable {
                    playerMenuVisible = false
                    queueOpen = true
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_title)) },
                modifier = Modifier.clickable {
                    playerMenuVisible = false
                    playerOpen = false
                    navController.navigate(Routes.SETTINGS)
                },
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
