package ru.lazarus.subi.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import ru.lazarus.subi.feature.login.LoginScreen

/**
 * Верхний NavHost: вход ↔ основное приложение (docs/ARCHITECTURE.md §5).
 *
 * Стартовый маршрут зависит от наличия сессии — авто-вход при старте.
 * Смена сессии (вход/выход) переключает граф, очищая back stack.
 */
@Composable
fun SubiAppNav() {
    val rootViewModel: RootViewModel = hiltViewModel()
    val session by rootViewModel.session.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val startDestination = if (session == null) Routes.LOGIN else Routes.MAIN

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable(Routes.LOGIN) { LoginScreen() }
        composable(Routes.MAIN) { SubiRoot() }
    }

    LaunchedEffect(session) {
        val current = navController.currentBackStackEntry?.destination?.route
        if (session != null && current == Routes.LOGIN) {
            navController.navigate(Routes.MAIN) {
                popUpTo(Routes.LOGIN) { inclusive = true }
                launchSingleTop = true
            }
        } else if (session == null && current == Routes.MAIN) {
            // Выход: очищаем стек основного приложения
            navController.navigate(Routes.LOGIN) {
                popUpTo(Routes.MAIN) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
}
