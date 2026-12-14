// Модуль-генератор Baseline Profile: instrumented-тест, который проходит
// ключевой сценарий (старт -> Избранное -> прокрутка) и записывает hot-путёк
// в профиль. Результат копируется в app/src/release/generated/baselineProfiles.
//
// Запуск: ./gradlew :app:generateBaselineProfile (нужно подключённое
// устройство с API 33+ или root — эмулятор/физика).
plugins {
    id("com.android.test")
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "ru.lazarus.subi.baselineprofile"
    compileSdk {
        version = release(37)
    }

    // Цель генерации — приложение :app.
    targetProjectPath = ":app"

    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    // BaselineProfileRule (androidx.benchmark) + JUnit4
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.junit)
    // Управление UI приложения во время сбора профиля (свайпы, тапы)
    implementation(libs.androidx.uiautomator)
}
