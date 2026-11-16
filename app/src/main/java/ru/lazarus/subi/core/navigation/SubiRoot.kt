package ru.lazarus.subi.core.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ru.lazarus.subi.R
import ru.lazarus.subi.feature.home.HomeScreen
import ru.lazarus.subi.feature.library.LibraryScreen
import ru.lazarus.subi.feature.search.SearchScreen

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
 * Корневой каркас приложения: нижняя навигация (4 пункта), стек каждого таба
 * и лист «Создать». Плеер/мини-плеер подключаются в Фазе 3.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubiRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var createSheetVisible by remember { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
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
                // 4-й пункт — не таб, а лист «Создать» (как у Wavio)
                NavigationBarItem(
                    selected = false,
                    onClick = { createSheetVisible = true },
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.tab_create),
                        )
                    },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Routes.HOME) { HomeScreen() }
            composable(Routes.SEARCH) { SearchScreen() }
            composable(Routes.LIBRARY) { LibraryScreen() }
        }
    }

    if (createSheetVisible) {
        ModalBottomSheet(
            onDismissRequest = { createSheetVisible = false },
        ) {
            Text(
                text = stringResource(R.string.create_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.create_playlist)) },
                supportingContent = { Text(stringResource(R.string.coming_soon)) },
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
