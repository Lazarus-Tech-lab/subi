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
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.R
import ru.lazarus.subi.core.theme.PaletteMode
import ru.lazarus.subi.core.ui.CrossfadeSliderSheet
import ru.lazarus.subi.core.ui.crossfadeSettingText
import ru.lazarus.subi.core.util.AppLanguage
import ru.lazarus.subi.data.prefs.AppSettings
import ru.lazarus.subi.data.prefs.CacheLocation
import ru.lazarus.subi.data.prefs.ThemeMode
import ru.lazarus.subi.domain.model.CrossfadeSource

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
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
            CrossfadeSection(settings = settings, viewModel = viewModel)

            Spacer(Modifier.height(16.dp))
            SectionTitle(stringResource(R.string.settings_storage))
            RadioRow(
                text = stringResource(R.string.settings_cache_app),
                selected = settings.cacheLocation == CacheLocation.APP,
                onClick = viewModel::useAppCache,
            )
            RadioRow(
                text = stringResource(R.string.settings_cache_custom),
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
                Text(stringResource(R.string.settings_cache_choose))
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
            SectionTitle(stringResource(R.string.settings_offline))
            SwitchRow(
                text = stringResource(R.string.settings_auto_cache),
                checked = settings.autoCacheFavorites,
                onCheckedChange = viewModel::setAutoCacheFavorites,
            )
            SwitchRow(
                text = stringResource(R.string.settings_auto_cache_albums),
                checked = settings.autoCacheFavoriteAlbums,
                onCheckedChange = viewModel::setAutoCacheFavoriteAlbums,
            )
            SwitchRow(
                text = stringResource(R.string.settings_auto_cache_playlists),
                checked = settings.autoCacheFavoritePlaylists,
                onCheckedChange = viewModel::setAutoCacheFavoritePlaylists,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { confirmClearCache = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_clear_cache))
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
            title = { Text(stringResource(R.string.settings_clear_cache_title)) },
            text = {
                Text(
                    stringResource(R.string.settings_clear_cache_text),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearCache = false
                    viewModel.clearAllCache()
                }) { Text(stringResource(R.string.settings_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCache = false }) { Text(stringResource(R.string.playlist_cancel)) }
            },
        )
    }
}

/** Секция «Плавные переходы»: глобальное правило и правило для избранного. */
@Composable
private fun CrossfadeSection(
    settings: AppSettings,
    viewModel: SettingsViewModel,
) {
    var picker: CrossfadeSource? by remember { mutableStateOf(null) }

    SectionTitle(stringResource(R.string.crossfade_settings))
    SettingValueRow(
        title = stringResource(R.string.crossfade_global),
        value = crossfadeSettingText(settings.crossfade),
        onClick = { picker = CrossfadeSource.Global },
    )
    SettingValueRow(
        title = stringResource(R.string.crossfade_favorites),
        value = crossfadeSettingText(settings.favoritesCrossfade),
        onClick = { picker = CrossfadeSource.Favorites },
    )
    Text(
        text = stringResource(R.string.crossfade_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
    )

    picker?.let { source ->
        val isGlobal = source == CrossfadeSource.Global
        CrossfadeSliderSheet(
            title = stringResource(if (isGlobal) R.string.crossfade_global else R.string.crossfade_favorites),
            current = if (isGlobal) settings.crossfade else settings.favoritesCrossfade,
            allowInherit = !isGlobal,
            onSelect = { viewModel.setCrossfade(source, it) },
            onDismiss = { picker = null },
        )
    }
}

@Composable
private fun SettingValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(value) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Секции «Язык» и «Тема»: язык интерфейса, режим, палитра, dynamic color. */
@Composable
private fun ThemeSection(
    settings: AppSettings,
    viewModel: SettingsViewModel,
) {
    SectionTitle(stringResource(R.string.settings_language))
    AppLanguage.entries.forEach { language ->
        RadioRow(
            text = stringResource(languageLabel(language)),
            selected = settings.language == language,
            onClick = { viewModel.setLanguage(language) },
        )
    }
    Spacer(Modifier.height(8.dp))
    SectionTitle(stringResource(R.string.settings_theme))
    ThemeMode.entries.forEach { mode ->
        RadioRow(
            text = stringResource(themeLabel(mode)),
            selected = settings.themeMode == mode,
            onClick = { viewModel.setTheme(mode) },
        )
    }
    Spacer(Modifier.height(8.dp))
    SectionTitle(stringResource(R.string.settings_palette))
    PaletteMode.entries.forEach { palette ->
        RadioRow(
            text = stringResource(paletteLabel(palette)),
            selected = settings.palette == palette,
            onClick = { viewModel.setPalette(palette) },
        )
    }
    SwitchRow(
        text = stringResource(R.string.settings_dynamic_color),
        checked = settings.dynamicColor,
        // Dynamic color подменяет только палитру Material
        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            settings.palette == PaletteMode.MATERIAL,
        onCheckedChange = viewModel::setDynamicColor,
    )
}

private fun languageLabel(language: AppLanguage) = when (language) {
    AppLanguage.SYSTEM -> R.string.settings_language_system
    AppLanguage.RUSSIAN -> R.string.settings_language_russian
    AppLanguage.ENGLISH -> R.string.settings_language_english
}

private fun themeLabel(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

private fun paletteLabel(palette: PaletteMode) = when (palette) {
    PaletteMode.MATERIAL -> R.string.settings_palette_material
    PaletteMode.GRUVBOX -> R.string.settings_palette_gruvbox
    PaletteMode.NORD -> R.string.settings_palette_nord
    PaletteMode.SOLARIZED -> R.string.settings_palette_solarized
    PaletteMode.DRACULA -> R.string.settings_palette_dracula
    PaletteMode.TOKYO_NIGHT -> R.string.settings_palette_tokyo_night
    PaletteMode.CATPPUCCIN -> R.string.settings_palette_catppuccin
    PaletteMode.EVERFOREST -> R.string.settings_palette_everforest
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
