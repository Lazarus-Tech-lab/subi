package ru.lazarus.subi.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.R
import ru.lazarus.subi.domain.model.CrossfadeSetting

/** Подпись настройки: «как глобально», «выключен» или «N с». */
@Composable
fun crossfadeSettingText(setting: CrossfadeSetting): String = when {
    setting.isInherit -> stringResource(R.string.crossfade_mode_inherit)
    setting.durationMs == 0 -> stringResource(R.string.crossfade_mode_off)
    else -> stringResource(R.string.crossfade_seconds, setting.seconds)
}

/**
 * Отдельное окно с ползунком длительности плавного перехода (0–10 секунд).
 *
 * Для альбома, плейлиста и избранного доступен переключатель «как глобально»;
 * у глобальной настройки его нет — 0 секунд означает «выключен».
 *
 * [onSelect] только применяет значение и не закрывает окно (в том числе при
 * снятии «как глобально»). [onDone] вызывается после выбора ползунком —
 * вызывающие экраны могут закрыть окно именно в этот момент.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrossfadeSliderSheet(
    title: String,
    current: CrossfadeSetting,
    allowInherit: Boolean = false,
    onSelect: (CrossfadeSetting) -> Unit,
    onDone: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    var seconds by remember { mutableFloatStateOf(current.seconds.toFloat()) }
    var inherit by remember { mutableStateOf(current.isInherit) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Text(
            text = stringResource(R.string.crossfade_hint),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (allowInherit) {
            val toggleInherit: (Boolean) -> Unit = { checked ->
                inherit = checked
                onSelect(
                    if (checked) {
                        CrossfadeSetting.INHERIT
                    } else {
                        CrossfadeSetting.fromSeconds(seconds.toInt())
                    },
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Checkbox(checked = inherit, onCheckedChange = toggleInherit)
                Text(
                    text = stringResource(R.string.crossfade_mode_inherit),
                    modifier = Modifier.clickable { toggleInherit(!inherit) },
                )
            }
        }

        val label =
            if (inherit) {
                stringResource(R.string.crossfade_mode_inherit)
            } else if (seconds.toInt() == 0) {
                stringResource(R.string.crossfade_mode_off)
            } else {
                stringResource(R.string.crossfade_seconds, seconds.toInt())
            }
        Text(
            text = stringResource(R.string.crossfade_value, label),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
        Slider(
            value = seconds,
            onValueChange = {
                seconds = it
                if (inherit) inherit = false
            },
            onValueChangeFinished = {
                // Ползунок доступен и при «как глобально»: тап по дорожке
                // снимает галочку и сразу применяет выбранное значение
                onSelect(CrossfadeSetting.fromSeconds(seconds.toInt()))
                onDone()
            },
            valueRange = 0f..10f,
            steps = 9,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("0", style = MaterialTheme.typography.bodySmall)
            Text("10", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(24.dp))
    }
}
