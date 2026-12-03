package ru.lazarus.subi.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ru.lazarus.subi.domain.model.CrossfadeSetting
import ru.lazarus.subi.domain.model.CrossfadeSource
import javax.inject.Inject
import javax.inject.Singleton

private val Context.crossfadeDataStore: DataStore<Preferences> by preferencesDataStore("crossfade")

/**
 * Индивидуальные настройки плавного перехода для альбомов и плейлистов.
 *
 * Глобальная настройка и правило для избранного живут в [SettingsStore],
 * переопределения для конкретных коллекций — в отдельном DataStore: ключ
 * включает server id, поэтому настройки разных альбомов не конфликтуют.
 */
@Singleton
class CrossfadeStore
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore,
) {
    /** Текущая настройка источника — для UI альбома/плейлиста. */
    fun settingFlow(source: CrossfadeSource): Flow<CrossfadeSetting> = when (source) {
        CrossfadeSource.Global -> settingsStore.settings.map { it.crossfade }

        CrossfadeSource.Favorites -> settingsStore.settings.map { it.favoritesCrossfade }

        is CrossfadeSource.Album,
        is CrossfadeSource.Playlist,
        ->
            context.crossfadeDataStore.data.map { prefs ->
                CrossfadeSetting.fromStored(prefs[keyFor(source)])
            }
    }

    suspend fun setting(source: CrossfadeSource): CrossfadeSetting = settingFlow(source).first()

    /**
     * Итоговая длительность в мс (0 — выключен). Индивидуальная настройка
     * важнее глобальной; наследование берёт глобальное значение.
     */
    suspend fun durationMs(source: CrossfadeSource): Int {
        val global = settingsStore.settings.first().crossfade.durationMs ?: 0
        return setting(source).resolved(global)
    }

    suspend fun setSetting(
        source: CrossfadeSource,
        setting: CrossfadeSetting,
    ) {
        when (source) {
            CrossfadeSource.Global ->
                settingsStore.setCrossfade(
                    if (setting.isInherit) CrossfadeSetting.OFF else setting,
                )

            CrossfadeSource.Favorites -> settingsStore.setFavoritesCrossfade(setting)

            is CrossfadeSource.Album,
            is CrossfadeSource.Playlist,
            -> context.crossfadeDataStore.edit { it[keyFor(source)] = setting.stored() }
        }
    }

    private fun keyFor(source: CrossfadeSource) = when (source) {
        is CrossfadeSource.Album -> stringPreferencesKey("album:${source.id}")
        is CrossfadeSource.Playlist -> stringPreferencesKey("playlist:${source.id}")
        else -> error("У ${source::class.simpleName} нет ключа в CrossfadeStore")
    }
}
