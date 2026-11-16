package ru.lazarus.subi.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.PlaceholderScreen

@Composable
fun HomeScreen() {
    PlaceholderScreen(
        title = stringResource(R.string.placeholder_home_title),
        subtitle = stringResource(R.string.placeholder_home_subtitle),
    )
}
