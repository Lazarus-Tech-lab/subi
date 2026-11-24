package ru.lazarus.subi.data.session

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Сохранённый профиль сервера (учётные данные активной сессии).
 * [rememberPassword] = false — сессия живёт только в памяти процесса.
 */
data class StoredSession(
    val serverUrl: String,
    val username: String,
    val password: String,
    val rememberPassword: Boolean,
)

/**
 * Хранилище профиля сервера: EncryptedSharedPreferences (Keystore)
 * + кэш в памяти, чтобы не читать диск на каждом обращении.
 *
 * - «Запомнить пароль» включён → учётные данные персистятся;
 * - выключен → сессия действует до убийства процесса, при старте снова
 *   экран входа; при сохранении ранее записанные данные стираются.
 *
 * Если Keystore/ширование недоступны (сбой шифрования), хранилище
 * деградирует в сессию «только в памяти», а не падает.
 */
@Singleton
class SessionStore
@Inject
constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences? by lazy { createPrefs(context) }

    @Volatile
    private var cached: StoredSession? = null

    @Volatile
    private var loaded = false

    fun get(): StoredSession? {
        if (loaded) return cached
        synchronized(this) {
            if (loaded) return cached
            cached = readFromPrefs()
            loaded = true
            return cached
        }
    }

    fun save(session: StoredSession) {
        cached = session
        loaded = true
        val p = prefs ?: return
        val editor = p.edit()
        if (session.rememberPassword) {
            editor
                .putString(KEY_SERVER_URL, session.serverUrl)
                .putString(KEY_USERNAME, session.username)
                .putString(KEY_PASSWORD, session.password)
                .putBoolean(KEY_REMEMBER, true)
        } else {
            // «Не запоминать»: прошлые сохранённые данные убираем
            editor.clear()
        }
        editor.apply()
    }

    fun clear() {
        cached = null
        loaded = true
        prefs?.edit()?.clear()?.apply()
    }

    private fun readFromPrefs(): StoredSession? {
        val p = prefs ?: return null
        val serverUrl = p.getString(KEY_SERVER_URL, null) ?: return null
        val username = p.getString(KEY_USERNAME, null) ?: return null
        val password = p.getString(KEY_PASSWORD, null) ?: return null
        return StoredSession(
            serverUrl = serverUrl,
            username = username,
            password = password,
            rememberPassword = true,
        )
    }

    private fun createPrefs(context: Context): SharedPreferences? = try {
        val masterKey =
            MasterKey
                .Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
        @Suppress("DEPRECATION") // лучший доступный API в security-crypto 1.1.0
        EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (e: Exception) {
        // Шифрование недоступно — работаем без персистентности сессии
        null
    }

    private companion object {
        const val PREFS_FILE = "subi_session"
        const val KEY_SERVER_URL = "server_url"
        const val KEY_USERNAME = "username"
        const val KEY_PASSWORD = "password"
        const val KEY_REMEMBER = "remember"
    }
}
