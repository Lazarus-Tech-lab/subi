package ru.lazarus.subi.feature.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Виды приветствия: время суток, нейтральные и музыкальные фразы. */
private enum class GreetingKind {
    BY_TIME,
    HELLO,
    WELCOME_BACK,
    WHAT_TO_LISTEN,
    MUSIC_WAITING,
    GOOD_MOOD,
}

/** Время суток встречается чаще — приветствие по времени основное. */
private val GREETING_POOL = listOf(
    GreetingKind.BY_TIME,
    GreetingKind.BY_TIME,
    GreetingKind.HELLO,
    GreetingKind.WELCOME_BACK,
    GreetingKind.WHAT_TO_LISTEN,
    GreetingKind.MUSIC_WAITING,
    GreetingKind.GOOD_MOOD,
)

/**
 * Приветствие в самом верху главной (docs/UX.md §2.1): случайная фраза из
 * набора (время суток / нейтральная / музыкальная) + сегодняшняя дата.
 * Фраза выбирается один раз при открытии экрана и не дёргается при скролле.
 */
@Composable
fun HomeGreeting(username: String?, modifier: Modifier = Modifier) {
    val kind = remember { GREETING_POOL.random() }
    val name = username?.takeIf { it.isNotBlank() } ?: stringResource(R.string.greeting_friend)
    val date = remember { formatToday() }
    val title = when (kind) {
        GreetingKind.BY_TIME -> stringResource(timeGreetingRes(), name)
        GreetingKind.HELLO -> stringResource(R.string.greeting_hello, name)
        GreetingKind.WELCOME_BACK -> stringResource(R.string.greeting_welcome, name)
        GreetingKind.WHAT_TO_LISTEN -> stringResource(R.string.greeting_what_listen, name)
        GreetingKind.MUSIC_WAITING -> stringResource(R.string.greeting_music_waiting, name)
        GreetingKind.GOOD_MOOD -> stringResource(R.string.greeting_good_mood, name)
    }

    Column(modifier = modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 2,
        )
        Text(
            text = date,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Ресурс приветствия по текущему времени суток. */
@StringRes
private fun timeGreetingRes(): Int {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> R.string.greeting_morning
        in 12..17 -> R.string.greeting_day
        in 18..22 -> R.string.greeting_evening
        else -> R.string.greeting_night
    }
}

/** «Понедельник, 23 ноября» — без java.time (minSdk 24). */
private fun formatToday(): String {
    val formatted = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
    return formatted.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
    }
}
