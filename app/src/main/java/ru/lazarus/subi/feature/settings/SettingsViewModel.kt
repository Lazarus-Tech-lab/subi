package ru.lazarus.subi.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.cache.Cache
import coil3.ImageLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.lazarus.subi.R
import ru.lazarus.subi.core.theme.PaletteMode
import ru.lazarus.subi.core.util.AppLanguage
import ru.lazarus.subi.data.image.CoverCache
import ru.lazarus.subi.data.prefs.AppSettings
import ru.lazarus.subi.data.prefs.CacheLocation
import ru.lazarus.subi.data.prefs.CrossfadeStore
import ru.lazarus.subi.data.prefs.SettingsStore
import ru.lazarus.subi.data.prefs.ThemeMode
import ru.lazarus.subi.domain.model.CrossfadeSetting
import ru.lazarus.subi.domain.model.CrossfadeSource
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.FavoriteCacheService
import javax.inject.Inject

/** Настройки приложения (docs/PLAN.md, фаза 5). */
@HiltViewModel
@Suppress("TooManyFunctions")
class SettingsViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore,
    private val crossfadeStore: CrossfadeStore,
    private val musicCache: MusicCacheRepository,
    private val coverCache: CoverCache,
    private val audioStreamCache: Cache,
    private val imageLoader: ImageLoader,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        settingsStore.settings
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    /** Ошибка выбора папки (например, нельзя закрепить доступ SAF). */
    private val _folderError = MutableStateFlow<String?>(null)
    val folderError: StateFlow<String?> = _folderError.asStateFlow()

    private val _cacheMessage = MutableStateFlow<String?>(null)
    val cacheMessage: StateFlow<String?> = _cacheMessage.asStateFlow()

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsStore.setThemeMode(mode) }

    fun setLanguage(language: AppLanguage) = viewModelScope.launch { settingsStore.setLanguage(language) }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsStore.setDynamicColor(enabled) }

    fun setPalette(mode: PaletteMode) = viewModelScope.launch { settingsStore.setPalette(mode) }

    /** Плавный переход: глобально и отдельно для избранного. */
    fun setCrossfade(
        source: CrossfadeSource,
        setting: CrossfadeSetting,
    ) = viewModelScope.launch { crossfadeStore.setSetting(source, setting) }

    fun setAutoCacheFavorites(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setAutoCacheFavorites(enabled)
        // Включаем сразу, не дожидаясь повторного открытия Избранного
        if (enabled) FavoriteCacheService.start(context)
    }

    fun setAutoCacheFavoriteAlbums(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setAutoCacheFavoriteAlbums(enabled)
        if (enabled) FavoriteCacheService.startFavoriteAlbums(context)
    }

    fun setAutoCacheFavoritePlaylists(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setAutoCacheFavoritePlaylists(enabled)
        if (enabled) FavoriteCacheService.startFavoritePlaylists(context)
    }

    fun useAppCache() = viewModelScope.launch {
        settingsStore.setCacheLocation(CacheLocation.APP)
    }

    /** Выбрана папка через SAF — запоминаем доступ к ней на устройстве. */
    fun useCustomCache(uri: Uri) = viewModelScope.launch {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val persisted =
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
        if (persisted.isFailure) {
            _folderError.value = context.getString(R.string.settings_folder_error)
            settingsStore.setCacheLocation(CacheLocation.APP)
            return@launch
        }
        _folderError.value = null
        settingsStore.setCacheLocation(CacheLocation.CUSTOM, uri.toString())
    }

    fun dismissFolderError() {
        _folderError.value = null
    }

    /** Удалить все кэши: треки, обложки, потоковый кэш и дисковый кэш картинок. */
    fun clearAllCache() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            runCatching { musicCache.clearAll() }
            runCatching { coverCache.clear() }
            runCatching {
                audioStreamCache.getKeys().forEach { audioStreamCache.removeResource(it) }
            }
            runCatching { imageLoader.diskCache?.clear() }
        }
        _cacheMessage.value = context.getString(R.string.settings_cache_cleared)
    }

    fun dismissCacheMessage() {
        _cacheMessage.value = null
    }
}
