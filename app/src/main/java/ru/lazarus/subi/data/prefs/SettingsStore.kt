package ru.lazarus.subi.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.lazarus.subi.core.theme.PaletteMode
import ru.lazarus.subi.core.util.AppLanguage
import ru.lazarus.subi.core.util.LocaleManager
import ru.lazarus.subi.domain.model.CrossfadeSetting
import javax.inject.Inject
import javax.inject.Singleton

/** Режим темы (docs/UI.md §1.1). */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Где хранить скачанные треки. */
enum class CacheLocation { APP, CUSTOM }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    /** Язык интерфейса: SYSTEM — определить по языку устройства. */
    val language: AppLanguage = AppLanguage.SYSTEM,
    val dynamicColor: Boolean = true,
    /** Цветовая палитра: Material (по умолчанию) или Gruvbox. */
    val palette: PaletteMode = PaletteMode.MATERIAL,
    val cacheLocation: CacheLocation = CacheLocation.APP,
    val customCacheUri: String? = null,
    val autoCacheFavorites: Boolean = false,
    /** Кэшировать целиком избранные альбомы (не только отдельные треки). */
    val autoCacheFavoriteAlbums: Boolean = false,
    /** Кэшировать целиком избранные плейлисты (не только отдельные треки). */
    val autoCacheFavoritePlaylists: Boolean = false,
    /** Имена типов секций главной, которые пользователь выключил;
     *  здесь же хранятся служебные элементы («snippets», «greeting»…). */
    val disabledHomeSections: Set<String> = emptySet(),
    /** Порядок элементов главной; пусто — порядок по умолчанию. */
    val homeOrder: List<String> = emptyList(),
    /** Глобальный плавный переход: выключен по умолчанию (локальная функция). */
    val crossfade: CrossfadeSetting = CrossfadeSetting.OFF,
    /** Отдельное правило для избранного (INHERIT — как глобальное). */
    val favoritesCrossfade: CrossfadeSetting = CrossfadeSetting.INHERIT,
)

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore("settings")

/** Настройки приложения: тема, кэш, поведение плеера (docs/PLAN.md, фаза 5). */
@Singleton
@Suppress("TooManyFunctions")
class SettingsStore
@Inject
constructor(
    @ApplicationContext private val context: Context,
) {
    val settings: Flow<AppSettings> =
        context.settingsDataStore.data.map { prefs ->
            AppSettings(
                themeMode =
                prefs[KEY_THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.DARK,
                language =
                prefs[KEY_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                    ?: AppLanguage.SYSTEM,
                dynamicColor = prefs[KEY_DYNAMIC] ?: true,
                palette =
                prefs[KEY_PALETTE]?.let { runCatching { PaletteMode.valueOf(it) }.getOrNull() }
                    ?: PaletteMode.MATERIAL,
                cacheLocation =
                prefs[KEY_CACHE_LOCATION]
                    ?.let { runCatching { CacheLocation.valueOf(it) }.getOrNull() }
                    ?: CacheLocation.APP,
                customCacheUri = prefs[KEY_CACHE_URI],
                autoCacheFavorites = prefs[KEY_AUTO_CACHE] ?: false,
                autoCacheFavoriteAlbums = prefs[KEY_AUTO_CACHE_ALBUMS] ?: false,
                autoCacheFavoritePlaylists = prefs[KEY_AUTO_CACHE_PLAYLISTS] ?: false,
                disabledHomeSections = prefs[KEY_DISABLED_SECTIONS] ?: emptySet(),
                homeOrder =
                prefs[KEY_HOME_ORDER]
                    ?.split(',')
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?: emptyList(),
                crossfade = CrossfadeSetting.fromStored(prefs[KEY_CROSSFADE]),
                favoritesCrossfade = CrossfadeSetting.fromStored(prefs[KEY_FAVORITES_CROSSFADE]),
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[KEY_THEME] = mode.name }

    suspend fun setLanguage(language: AppLanguage) = edit {
        it[KEY_LANGUAGE] = language.name
        LocaleManager.write(context, language)
    }

    suspend fun setDynamicColor(enabled: Boolean) = edit { it[KEY_DYNAMIC] = enabled }

    suspend fun setPalette(mode: PaletteMode) = edit { it[KEY_PALETTE] = mode.name }

    suspend fun setCacheLocation(
        location: CacheLocation,
        treeUri: String? = null,
    ) = edit { prefs ->
        prefs[KEY_CACHE_LOCATION] = location.name
        if (treeUri != null) prefs[KEY_CACHE_URI] = treeUri
        if (location == CacheLocation.APP) prefs.remove(KEY_CACHE_URI)
    }

    suspend fun setAutoCacheFavorites(enabled: Boolean) = edit { it[KEY_AUTO_CACHE] = enabled }

    suspend fun setAutoCacheFavoriteAlbums(enabled: Boolean) = edit {
        it[KEY_AUTO_CACHE_ALBUMS] = enabled
    }

    suspend fun setAutoCacheFavoritePlaylists(enabled: Boolean) = edit {
        it[KEY_AUTO_CACHE_PLAYLISTS] = enabled
    }

    /** Глобальный плавный переход (для всех очередей без своего правила). */
    suspend fun setCrossfade(setting: CrossfadeSetting) = edit {
        it[KEY_CROSSFADE] = setting.stored()
    }

    /** Плавный переход для избранного. */
    suspend fun setFavoritesCrossfade(setting: CrossfadeSetting) = edit {
        it[KEY_FAVORITES_CROSSFADE] = setting.stored()
    }

    /** Включить/выключить секцию главного экрана (docs/UX.md §2.1). */
    suspend fun setHomeSectionEnabled(
        typeName: String,
        enabled: Boolean,
    ) = edit { prefs ->
        val current = prefs[KEY_DISABLED_SECTIONS] ?: emptySet()
        prefs[KEY_DISABLED_SECTIONS] = if (enabled) current - typeName else current + typeName
    }

    /** Сохранить порядок элементов главной (docs/UX.md §2.1). */
    suspend fun setHomeOrder(order: List<String>) = edit {
        it[KEY_HOME_ORDER] = order.joinToString(",")
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(block)
    }

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_LANGUAGE = stringPreferencesKey("language")
        val KEY_DYNAMIC = booleanPreferencesKey("dynamic_color")
        val KEY_PALETTE = stringPreferencesKey("palette_mode")
        val KEY_CACHE_LOCATION = stringPreferencesKey("cache_location")
        val KEY_CACHE_URI = stringPreferencesKey("cache_tree_uri")
        val KEY_AUTO_CACHE = booleanPreferencesKey("auto_cache_favorites")
        val KEY_AUTO_CACHE_ALBUMS = booleanPreferencesKey("auto_cache_favorite_albums")
        val KEY_AUTO_CACHE_PLAYLISTS = booleanPreferencesKey("auto_cache_favorite_playlists")
        val KEY_DISABLED_SECTIONS = stringSetPreferencesKey("disabled_home_sections")
        val KEY_HOME_ORDER = stringPreferencesKey("home_order")
        val KEY_CROSSFADE = stringPreferencesKey("crossfade_mode")
        val KEY_FAVORITES_CROSSFADE = stringPreferencesKey("favorites_crossfade")
    }
}
