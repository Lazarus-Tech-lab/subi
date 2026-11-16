package ru.lazarus.subi.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.PlaceholderScreen

@Composable
fun SearchScreen() {
    PlaceholderScreen(
        title = stringResource(R.string.placeholder_search_title),
        subtitle = stringResource(R.string.placeholder_search_subtitle),
    )
}
