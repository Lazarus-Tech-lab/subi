package ru.lazarus.subi.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.R

/**
 * Контекстное меню трека снизу (как «Настроить главную», docs/UX.md §3.4).
 * Вызывается иконкой «⋯» в строке трека: добавить в плейлист или поставить
 * следующим в очереди.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsSheet(
    title: String,
    onAddToPlaylist: () -> Unit,
    onPlayNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(sheetMaxWidth = 480.dp, onDismissRequest = onDismiss) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        ListItem(
            leadingContent = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
            headlineContent = { Text(stringResource(R.string.track_add_to_playlist)) },
            supportingContent = { Text(stringResource(R.string.track_add_to_playlist_hint)) },
            modifier = Modifier.clickable {
                onAddToPlaylist()
                onDismiss()
            },
        )
        ListItem(
            leadingContent = { Icon(Icons.Filled.QueuePlayNext, contentDescription = null) },
            headlineContent = { Text(stringResource(R.string.track_play_next)) },
            supportingContent = { Text(stringResource(R.string.track_play_next_hint)) },
            modifier = Modifier.clickable {
                onPlayNext()
                onDismiss()
            },
        )
        Spacer(Modifier.height(24.dp))
    }
}
