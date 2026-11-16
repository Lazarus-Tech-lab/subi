package ru.lazarus.subi.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ru.lazarus.subi.R
import ru.lazarus.subi.core.ui.PlaceholderScreen

@Composable
fun LibraryScreen() {
    PlaceholderScreen(
        title = stringResource(R.string.placeholder_library_title),
        subtitle = stringResource(R.string.placeholder_library_subtitle),
    )
}
