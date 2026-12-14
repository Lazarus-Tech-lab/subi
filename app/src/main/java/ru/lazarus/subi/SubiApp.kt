package ru.lazarus.subi

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import ru.lazarus.subi.core.util.LocaleManager
import javax.inject.Inject

@HiltAndroidApp
class SubiApp : Application() {
    @Inject
    lateinit var subsonicImageLoader: ImageLoader

    override fun attachBaseContext(base: Context) {
        LocaleManager.rememberSystemLanguage(base)
        val language =
            LocaleManager.resolve(
                systemLanguage = LocaleManager.systemLanguage,
                choice = LocaleManager.read(base),
            )
        super.attachBaseContext(LocaleManager.apply(base, language))
    }

    override fun onCreate() {
        super.onCreate()
        // Единый ImageLoader для всего приложения (Coil Compose читает его через SingletonImageLoader).
        SingletonImageLoader.setUnsafe(subsonicImageLoader)
    }
}
