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
 * Выбирает фразу на одно обновление главной. Время суток учитывается сразу,
 * чтобы «Доброе утро» не превращалось в «Добрый день» при скролле.
 */
@StringRes
internal fun randomGreetingRes(): Int = when (GREETING_POOL.random()) {
    GreetingKind.BY_TIME -> timeGreetingRes()
    GreetingKind.HELLO -> R.string.greeting_hello
    GreetingKind.WELCOME_BACK -> R.string.greeting_welcome
    GreetingKind.WHAT_TO_LISTEN -> R.string.greeting_what_listen
    GreetingKind.MUSIC_WAITING -> R.string.greeting_music_waiting
    GreetingKind.GOOD_MOOD -> R.string.greeting_good_mood
}

/**
 * Приветствие в самом верху главной (docs/UX.md §2.1): случайная фраза из
 * набора (время суток / нейтральная / музыкальная) + сегодняшняя дата.
 *
 * Фраза выбирается один раз при обновлении экрана (живёт в [HomeUiState]).
 * Композовский `remember` здесь не годится: при скролле item выбрасывается
 * из LazyColumn и при возврате фраза выбирается заново.
 */
@Composable
fun HomeGreeting(
    username: String?,
    @StringRes greetingRes: Int,
    modifier: Modifier = Modifier,
) {
    val name = username?.takeIf { it.isNotBlank() } ?: stringResource(R.string.greeting_friend)
    val date = remember { formatToday() }
    val title = stringResource(greetingRes, name)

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
