package ru.lazarus.subi.feature.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.lazarus.subi.R

/**
 * Полноэкранная настройка главной. Порядок меняется перетаскиванием,
 * закрыть можно потянув за верхний край или свайпнув внизу после конца списка.
 */
@Suppress("CyclomaticComplexMethod")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeCustomizeSheet(
    settings: List<HomeSectionSetting>,
    onMove: (Int, Int) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var allowClose by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        // Пользователь не может закрыть sheet жестом, только наши кнопки/ручки
        confirmValueChange = { value -> value != SheetValue.Hidden || allowClose },
    )
    val listState = rememberLazyListState()
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val dragOffsetDp = with(LocalDensity.current) { dragOffset.toDp() }
    val rowHeightPx = with(LocalDensity.current) { 64.dp.toPx() }

    fun closeSheet() {
        allowClose = true
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }

    // Когда список уже вверху, свайп вниз должен закрывать панель — как обычный
    // жест шторки. Используем nested scroll, чтобы не перехватывать перетаскивание
    // строк за ручку (оно идёт через pointerInput и сюда не попадает).
    val closeSheetState = rememberUpdatedState({ closeSheet() })
    val draggingIndexState = rememberUpdatedState(draggingIndex)
    var overscroll by remember { mutableFloatStateOf(0f) }
    val overscrollConnection =
        remember {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (draggingIndexState.value < 0 && !listState.canScrollBackward) {
                        if (available.y > 0f) {
                            overscroll += available.y
                            if (overscroll > 16f) closeSheetState.value()
                        } else if (available.y < 0f) {
                            overscroll = 0f
                        }
                    } else {
                        overscroll = 0f
                    }
                    return Offset.Zero
                }
            }
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = Dp.Unspecified,
        sheetGesturesEnabled = false,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        // Верхний край: потянуть вниз — закрыть панель.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        if (dragAmount > 6f) closeSheet()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.home_customize_close),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.home_customize),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Text(
            text = stringResource(R.string.home_customize_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .nestedScroll(overscrollConnection),
            state = listState,
        ) {
            itemsIndexed(settings, key = { _, setting -> setting.key }) { index, setting ->
                val currentIndex by rememberUpdatedState(index)
                val currentCount by rememberUpdatedState(settings.size)
                Row(
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .then(homeDragModifier(index == draggingIndex, dragOffsetDp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.DragIndicator,
                        contentDescription = stringResource(R.string.home_customize_drag),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(40.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragStart = { draggingIndex = currentIndex },
                                    onDragEnd = {
                                        draggingIndex = -1
                                        dragOffset = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = -1
                                        dragOffset = 0f
                                    },
                                ) { change, dragAmount ->
                                    change.consume()
                                    dragOffset += dragAmount
                                    val steps = (dragOffset / rowHeightPx).toInt()
                                    if (steps != 0) {
                                        val from = currentIndex
                                        val to = (from + steps).coerceIn(0, currentCount - 1)
                                        if (from != to) {
                                            onMove(from, to)
                                            draggingIndex = to
                                            dragOffset = 0f
                                        }
                                    }
                                }
                            },
                    )
                    ListItem(
                        headlineContent = { Text(setting.title) },
                        trailingContent = {
                            Switch(
                                checked = setting.enabled,
                                onCheckedChange = { onToggle(setting.typeName, it) },
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item(key = "home_customize_bottom") {
                if (!listState.canScrollForward) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures { change, dragAmount ->
                                    change.consume()
                                    if (dragAmount > 6f) closeSheet()
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.home_customize_close_bottom),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Смещение перетаскиваемой строки под пальцем. */
private fun homeDragModifier(
    active: Boolean,
    offsetY: Dp,
): Modifier = if (active) Modifier.offset(y = offsetY) else Modifier
