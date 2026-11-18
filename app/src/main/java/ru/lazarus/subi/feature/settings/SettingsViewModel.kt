package ru.lazarus.subi.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.prefs.AppSettings
import ru.lazarus.subi.data.prefs.CacheLocation
import ru.lazarus.subi.data.prefs.SettingsStore
import ru.lazarus.subi.data.prefs.ThemeMode
import javax.inject.Inject

/** Настройки приложения (docs/PLAN.md, фаза 5). */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsStore.setThemeMode(mode) }

    fun setDynamicColor(enabled: Boolean) =
        viewModelScope.launch { settingsStore.setDynamicColor(enabled) }

    fun setAutoCacheFavorites(enabled: Boolean) =
        viewModelScope.launch { settingsStore.setAutoCacheFavorites(enabled) }

    fun useAppCache() = viewModelScope.launch {
        settingsStore.setCacheLocation(CacheLocation.APP)
    }

    /** Выбрана папка через SAF — запоминаем доступ к ней на устройстве. */
    fun useCustomCache(uri: Uri) = viewModelScope.launch {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        settingsStore.setCacheLocation(CacheLocation.CUSTOM, uri.toString())
    }
}
