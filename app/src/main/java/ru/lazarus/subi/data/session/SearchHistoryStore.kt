package ru.lazarus.subi.data.session

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Хранилище истории поиска: последние запросы, сохранённые в SharedPreferences.
 * Хранит до [MAX_HISTORY_SIZE] записей в порядке убывания (новые — в начале).
 */
@Singleton
class SearchHistoryStore
@Inject
constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        private const val PREFS_FILE = "subi_search_history"
        private const val KEY_HISTORY = "history"
        private const val MAX_HISTORY_SIZE = 20
    }

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
    }

    /** Получить список истории поиска (новые — в начале). */
    fun getHistory(): List<String> {
        val json = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        if (json.isBlank()) return emptyList()
        return json.split("|").filter { it.isNotBlank() }
    }

    /** Добавить запрос в историю (если его ещё нет — переместит в начало). */
    fun add(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return

        val existing = getHistory().filter { it != trimmed }
        val updated = listOf(trimmed) + existing.take(MAX_HISTORY_SIZE - 1)
        prefs.edit { putString(KEY_HISTORY, updated.joinToString("|")) }
    }

    /** Удалить один запрос из истории. */
    fun remove(query: String) {
        val updated = getHistory().filter { it != query }
        prefs.edit { putString(KEY_HISTORY, updated.joinToString("|")) }
    }

    /** Очистить всю историю. */
    fun clear() {
        prefs.edit { remove(KEY_HISTORY) }
    }
}
