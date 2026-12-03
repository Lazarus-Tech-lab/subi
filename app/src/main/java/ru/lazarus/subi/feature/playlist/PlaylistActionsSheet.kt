package ru.lazarus.subi.feature.playlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.lazarus.subi.R
/** Id плейлиста для контекстного меню. */
data class PlaylistActionTarget(val id: String, val title: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistActionsSheet(
    target: PlaylistActionTarget,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(sheetMaxWidth = 480.dp, onDismissRequest = onDismiss) {
        Text(
            text = target.title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        ListItem(
            leadingContent = { Icon(Icons.Filled.Download, contentDescription = null) },
            headlineContent = { Text(stringResource(R.string.playlist_download)) },
            supportingContent = { Text(stringResource(R.string.download_all_tracks)) },
            modifier = Modifier.clickable {
                onDownload()
                onDismiss()
            },
        )
        Spacer(Modifier.height(24.dp))
    }
}
