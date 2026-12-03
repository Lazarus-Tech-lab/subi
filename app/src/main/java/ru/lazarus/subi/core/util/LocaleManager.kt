package ru.lazarus.subi.core.util

import android.content.Context
import android.os.Build
import java.util.Locale

/** Выбор языка: SYSTEM — определить по языку системы, иначе — явный выбор пользователя. */
enum class AppLanguage { SYSTEM, RUSSIAN, ENGLISH }

/**
 * Язык интерфейса. Приложение не использует AppCompat, поэтому локаль
 * применяется через `Configuration` контекста + `Locale.setDefault`.
 *
 * Выбор пользователя дублируется в обычные SharedPreferences: DataStore
 * асинхронный, а локаль нужна уже в `attachBaseContext` до старта UI.
 */
object LocaleManager {
    private const val PREFS_NAME = "language"
    private const val KEY_CHOICE = "choice"

    /** Язык устройства до применения внутренней локали (заполняется в SubiApp). */
    var systemLanguage: String = ""
        private set

    /** Текущая применённая локаль. */
    var current: AppLanguage = AppLanguage.SYSTEM
        private set

    fun read(context: Context): AppLanguage {
        val stored = context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CHOICE, AppLanguage.SYSTEM.name)
        return runCatching { AppLanguage.valueOf(stored ?: AppLanguage.SYSTEM.name) }
            .getOrDefault(AppLanguage.SYSTEM)
    }

    fun write(
        context: Context,
        language: AppLanguage,
    ) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CHOICE, language.name)
            .apply()
    }

    /**
     * Системный язык, если он поддерживается, берём как есть; неизвестный
     * язык системы означает английский. Явный выбор пользователя — приоритетнее.
     */
    fun resolve(
        systemLanguage: String?,
        choice: AppLanguage,
    ): AppLanguage = when (choice) {
        AppLanguage.SYSTEM ->
            if (systemLanguage?.lowercase(Locale.ROOT).orEmpty().startsWith("ru")) {
                AppLanguage.RUSSIAN
            } else {
                AppLanguage.ENGLISH
            }

        else -> choice
    }

    /** Применить локаль и вернуть контекст с новой конфигурацией. */
    fun apply(
        context: Context,
        language: AppLanguage,
    ): Context {
        val locale =
            if (language == AppLanguage.RUSSIAN) Locale.forLanguageTag("ru") else Locale.ENGLISH
        Locale.setDefault(locale)
        val configuration =
            ConfigurationFactory.withLocale(context.resources.configuration, locale)
        current = language
        return context.createConfigurationContext(configuration)
    }

    /** Запомнить язык устройства до того, как мы его подменим. */
    fun rememberSystemLanguage(context: Context) {
        systemLanguage =
            context.resources.configuration.locales[0].language
    }
}

/** Маленькая обёртка, чтобы не тянуть `android.content.res.Configuration` в публичный API. */
private object ConfigurationFactory {
    fun withLocale(
        configuration: android.content.res.Configuration,
        locale: Locale,
    ): android.content.res.Configuration {
        val copy = android.content.res.Configuration(configuration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            copy.setLocale(locale)
        } else {
            @Suppress("DEPRECATION")
            copy.locale = locale
        }
        return copy
    }
}
