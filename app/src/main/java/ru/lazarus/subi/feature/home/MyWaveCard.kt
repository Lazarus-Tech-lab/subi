package ru.lazarus.subi.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ru.lazarus.subi.R
import kotlin.math.cos
import kotlin.math.sin

/**
 * Карточка «Моя волна» на главной: размытые градиентные «струящиеся» пятна
 * из центра и два списка — вариант волны и жанр из избранного.
 *
 * Цвета берутся только из [MaterialTheme.colorScheme]. Вместо `Modifier.blur`
 * (не работает до Android 12) используется радиальный градиент, который
 * выглядит размытым на любой версии. Анимация обновляется ~10 раз в секунду:
 * покадровая на этом устройстве стоила ~70% одного ядра (см. профилирование).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyWaveCard(viewModel: MyWaveViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isPlaying by viewModel.playing.collectAsStateWithLifecycle()
    val isWaveQueue by viewModel.isWaveQueue.collectAsStateWithLifecycle()
    val settingsChanged = hasPendingChanges(state)
    val scheme = MaterialTheme.colorScheme
    val blobColors = remember(scheme.primary, scheme.secondary, scheme.tertiary) {
        listOf(scheme.primary, scheme.secondary, scheme.tertiary)
    }
    var phase by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            phase += 0.09f
            delay(100)
        }
    }

    val cardLabel = stringResource(R.string.wave_title)
    Card(
        // Тап по любой части карточки (кроме списков) — старт/пауза волны
        onClick = viewModel::toggle,
        modifier =
        Modifier.fillMaxWidth().height(216.dp).semantics {
            contentDescription = cardLabel
        },
        colors =
        CardDefaults.cardColors(
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
        ),
    ) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))) {
            // Фон-«лава»: три мягких градиентных пятна, смещающиеся по синусоиде.
            // Размеры увеличены на 20% — одинаково для всех пресетов и жанров.
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val base = size.minDimension
                blobColors.forEachIndexed { index, color ->
                    val dx = base * 0.192f * sin(phase + index * 2.1f)
                    val dy = base * 0.156f * cos(phase * 0.8f + index * 1.7f)
                    val center = Offset(cx + dx, cy + dy)
                    val radius = base * (0.576f + 0.072f * sin(phase + index))
                    drawCircle(
                        center = center,
                        radius = radius,
                        brush =
                        Brush.radialGradient(
                            colors = listOf(color.copy(alpha = 0.5f), color.copy(alpha = 0f)),
                            center = center,
                            radius = radius,
                        ),
                    )
                }
            }

            Column(
                modifier =
                Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.wave_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = viewModel::toggle) {
                        Icon(
                            imageVector =
                            when {
                                settingsChanged -> Icons.Filled.RestartAlt
                                isPlaying -> Icons.Filled.Pause
                                else -> Icons.Filled.PlayArrow
                            },
                            contentDescription =
                            stringResource(
                                when {
                                    settingsChanged -> R.string.wave_restart
                                    isPlaying -> R.string.player_pause
                                    else -> R.string.player_play
                                },
                            ),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Text(
                    text =
                    if (settingsChanged) {
                        stringResource(R.string.wave_settings_changed)
                    } else {
                        waveSubtitle(state, isPlaying, isWaveQueue) ?: ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                if (state.offline) {
                    Text(
                        text = stringResource(R.string.wave_offline),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.7f),
                    )
                }
            }

            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth(),
            ) {
                WaveDropdown(
                    label = stringResource(state.selectedPreset.labelRes),
                    items = WavePreset.entries.map { stringResource(it.labelRes) to it },
                    selected = state.selectedPreset,
                    onSelect = viewModel::selectPreset,
                    modifier = Modifier.weight(1f),
                )
                if (state.genres.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    WaveDropdown(
                        label = state.selectedGenre ?: stringResource(R.string.wave_all_genres),
                        items = listOf(stringResource(R.string.wave_all_genres) to null) +
                            state.genres.map { it to it },
                        selected = state.selectedGenre,
                        onSelect = viewModel::selectGenre,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Подпись под заголовком: ошибка / загрузка / реально играющая волна. */
@Composable
private fun waveSubtitle(
    state: MyWaveUiState,
    isPlaying: Boolean,
    isWaveQueue: Boolean,
): String? {
    // Показываем пресет реально играющей очереди: пользователь мог выбрать
    // другой, но ещё не нажал ▶
    val presetLabel = stringResource((state.activePreset ?: state.selectedPreset).labelRes)
    return when {
        state.loading -> stringResource(R.string.wave_loading)
        state.error != null -> state.error
        isWaveQueue && !isPlaying -> stringResource(R.string.wave_paused, presetLabel)
        isPlaying -> stringResource(R.string.wave_now_playing, presetLabel)
        else -> stringResource(R.string.wave_choose)
    }
}

/** Кнопка с M3 `DropdownMenu`; выбор только настраивает волну. */
@Composable
private fun <T> WaveDropdown(
    label: String,
    items: List<Pair<String, T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        FilledTonalButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { (text, value) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                    leadingIcon = {
                        if (value == selected) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                )
            }
        }
    }
}
