package ru.lazarus.subi.core.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigationevent.NavigationEvent

/**
 * Стандартная системная анимация переходов (как у Activity Android):
 * новый экран заезжает справа, предыдущий уезжает влево; при нажатии «назад»
 * направление меняется на противоположное.
 */
private fun <T> spec() = tween<T>(durationMillis = 300, easing = FastOutSlowInEasing)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.systemEnter(): EnterTransition =
    slideInHorizontally(animationSpec = spec<IntOffset>(), initialOffsetX = { it }) +
        fadeIn(animationSpec = spec<Float>())

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.systemExit(): ExitTransition =
    slideOutHorizontally(animationSpec = spec<IntOffset>(), targetOffsetX = { -it }) +
        fadeOut(animationSpec = spec<Float>())

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.systemPopEnter(): EnterTransition =
    slideInHorizontally(animationSpec = spec<IntOffset>(), initialOffsetX = { -it }) +
        fadeIn(animationSpec = spec<Float>())

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.systemPopExit(): ExitTransition =
    slideOutHorizontally(animationSpec = spec<IntOffset>(), targetOffsetX = { it }) +
        fadeOut(animationSpec = spec<Float>())

/**
 * Жест «назад» (predictive back): экран следует за пальцем по горизонтали,
 * предыдущий проявляется из-за края. Направление зависит от края свайпа.
 */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.systemPredictivePopEnter(
    swipeEdge: Int,
): EnterTransition {
    val fromRight = swipeEdge == NavigationEvent.EDGE_RIGHT
    return slideInHorizontally(
        animationSpec = spec<IntOffset>(),
        initialOffsetX = { if (fromRight) it / 4 else -it / 4 },
    ) + fadeIn(animationSpec = spec<Float>())
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.systemPredictivePopExit(
    swipeEdge: Int,
): ExitTransition {
    val fromRight = swipeEdge == NavigationEvent.EDGE_RIGHT
    return slideOutHorizontally(
        animationSpec = spec<IntOffset>(),
        targetOffsetX = { if (fromRight) -it else it },
    ) + fadeOut(animationSpec = spec<Float>())
}
