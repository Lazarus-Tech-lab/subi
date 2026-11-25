package ru.lazarus.subi.feature.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.core.theme.PaletteMode
import ru.lazarus.subi.data.prefs.AppSettings
import ru.lazarus.subi.data.prefs.CacheLocation
import ru.lazarus.subi.data.prefs.ThemeMode

/** Экран настроек: тема, хранилище кэша, авто-кэш избранного. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val folderError by viewModel.folderError.collectAsStateWithLifecycle()
    val cacheMessage by viewModel.cacheMessage.collectAsStateWithLifecycle()
    var confirmClearCache by remember { mutableStateOf(false) }
    val treeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? -> if (uri != null) viewModel.useCustomCache(uri) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 720.dp)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            ThemeSection(settings = settings, viewModel = viewModel)

            Spacer(Modifier.height(16.dp))
            SectionTitle("Хранилище кэша")
            RadioRow(
                text = "Папка приложения",
                selected = settings.cacheLocation == CacheLocation.APP,
                onClick = viewModel::useAppCache,
            )
            RadioRow(
                text = "Своя папка",
                selected = settings.cacheLocation == CacheLocation.CUSTOM,
                onClick = { treeLauncher.launch(null) },
            )
            settings.customCacheUri?.let { uri ->
                Text(
                    text = Uri.parse(uri).lastPathSegment ?: uri,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 48.dp, top = 4.dp),
                )
            }
            Button(
                onClick = { treeLauncher.launch(null) },
                modifier = Modifier.padding(start = 48.dp, top = 8.dp),
            ) {
                Text("Выбрать папку")
            }
            if (folderError != null) {
                Text(
                    text = folderError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 48.dp, top = 4.dp),
                )
            }

            Spacer(Modifier.height(16.dp))
            SectionTitle("Офлайн")
            SwitchRow(
                text = "Автоматически кэшировать избранное",
                checked = settings.autoCacheFavorites,
                onCheckedChange = viewModel::setAutoCacheFavorites,
            )
            SwitchRow(
                text = "Кэшировать избранные альбомы",
                checked = settings.autoCacheFavoriteAlbums,
                onCheckedChange = viewModel::setAutoCacheFavoriteAlbums,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { confirmClearCache = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Очистить кэш")
            }
            if (cacheMessage != null) {
                Text(
                    text = cacheMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmClearCache) {
        AlertDialog(
            onDismissRequest = { confirmClearCache = false },
            title = { Text("Очистить кэш?") },
            text = {
                Text(
                    "Будут удалены все скачанные треки, обложки и данные альбомов. " +
                        "Приложение продолжит работать с сервером.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearCache = false
                    viewModel.clearAllCache()
                }) { Text("Очистить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCache = false }) { Text("Отмена") }
            },
        )
    }
}

/** Секция «Тема» настроек: режим темы, палитра, dynamic color. */
@Composable
private fun ThemeSection(
    settings: AppSettings,
    viewModel: SettingsViewModel,
) {
    SectionTitle("Тема")
    ThemeMode.entries.forEach { mode ->
        RadioRow(
            text = when (mode) {
                ThemeMode.SYSTEM -> "Как в системе"
                ThemeMode.LIGHT -> "Светлая"
                ThemeMode.DARK -> "Тёмная"
            },
            selected = settings.themeMode == mode,
            onClick = { viewModel.setTheme(mode) },
        )
    }
    Spacer(Modifier.height(8.dp))
    SectionTitle("Палитра")
    PaletteMode.entries.forEach { palette ->
        RadioRow(
            text = when (palette) {
                PaletteMode.MATERIAL -> "Material"
                PaletteMode.GRUVBOX -> "Gruvbox"
            },
            selected = settings.palette == palette,
            onClick = { viewModel.setPalette(palette) },
        )
    }
    SwitchRow(
        text = "Цвета из обоев (Android 12+)",
        checked = settings.dynamicColor,
        // Dynamic color подменяет палитру Material; для Gruvbox она не применяется
        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            settings.palette == PaletteMode.MATERIAL,
        onCheckedChange = viewModel::setDynamicColor,
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SwitchRow(
    text: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}
