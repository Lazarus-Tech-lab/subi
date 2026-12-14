package ru.lazarus.subi.feature.album

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.domain.repository.MediaAnnotationRepository
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.FavoriteCacheService
import javax.inject.Inject

/** Что сделать с альбомом из контекстного меню. */
data class AlbumActionTarget(
    val id: String,
    val title: String,
    val starred: Boolean,
)

/** Лайк и скачивание альбома. */
@HiltViewModel
class AlbumActionsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val annotation: MediaAnnotationRepository,
    private val musicCache: MusicCacheRepository,
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun toggleStar(albumId: String, starred: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            runCatching {
                if (starred) {
                    annotation.unstar(albumIds = listOf(albumId))
                } else {
                    annotation.star(albumIds = listOf(albumId))
                }
                musicCache.setAlbumStarred(albumId, !starred)
            }.onFailure { android.util.Log.w("SubiAlbum", "star: ${it.message}") }
            _busy.value = false
        }
    }

    fun download(albumId: String) = FavoriteCacheService.startAlbum(context, albumId)
}

/** Контекстное меню альбома: «в избранное» и «скачать». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumActionsSheet(
    target: AlbumActionTarget,
    onDismiss: () -> Unit,
    viewModel: AlbumActionsViewModel = hiltViewModel(),
) {
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    ModalBottomSheet(sheetMaxWidth = 480.dp, onDismissRequest = onDismiss) {
        Text(
            text = target.title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        ListItem(
            leadingContent = {
                Icon(
                    if (target.starred) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                )
            },
            headlineContent = {
                Text(if (target.starred) stringResource(R.string.favorites_remove) else stringResource(R.string.player_add_favorite))
            },
            modifier = Modifier.clickable(enabled = !busy) {
                viewModel.toggleStar(target.id, target.starred)
                onDismiss()
            },
        )
        ListItem(
            leadingContent = { Icon(Icons.Filled.Download, contentDescription = null) },
            headlineContent = { Text(stringResource(R.string.album_download)) },
            supportingContent = { Text(stringResource(R.string.download_all_tracks)) },
            modifier = Modifier.clickable {
                viewModel.download(target.id)
                onDismiss()
            },
        )
        Spacer(Modifier.height(24.dp))
    }
}
