package ru.lazarus.subi

import android.app.Application
import coil3.ImageLoader
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SubiApp : Application() {

    @Inject
    lateinit var subsonicImageLoader: ImageLoader

    override fun onCreate() {
        super.onCreate()
        // Единый ImageLoader для всего приложения (Coil Compose читает его через SingletonImageLoader).
        SingletonImageLoader.setUnsafe(subsonicImageLoader)
    }
}
