package ru.lazarus.subi.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Метрики экрана для адаптации Compose-разметки без resource-квалификаторов.
 * Пороги совпадают с Material3 WindowSizeClass: Compact <600dp,
 * Medium 600–839dp, Expanded ≥840dp; низкий экран (ландшафт телефона) <480dp.
 */
data class AdaptiveMetrics(
    val widthDp: Int,
    val heightDp: Int,
) {
    val isWide: Boolean get() = widthDp >= 600
    val isExpanded: Boolean get() = widthDp >= 840
    val isShortHeight: Boolean get() = heightDp < 480

    /** Широкий или низкий экран — там выгодно двухпанельное размещение. */
    val twoPane: Boolean get() = isWide || isShortHeight

    /** Ограничение ширины контента, чтобы строки не растягивались на планшете. */
    val contentMaxWidth: Dp
        get() = if (isExpanded) {
            1100.dp
        } else if (isWide) {
            840.dp
        } else {
            Dp.Infinity
        }

    /** Ширина карточки карусели/сетки. */
    val cardWidth: Dp
        get() = if (isExpanded) {
            200.dp
        } else if (isWide) {
            168.dp
        } else {
            140.dp
        }
}

@Composable
fun rememberAdaptiveMetrics(): AdaptiveMetrics {
    val config = LocalConfiguration.current
    return AdaptiveMetrics(config.screenWidthDp, config.screenHeightDp)
}
