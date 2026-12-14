plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.detekt)
    alias(libs.plugins.spotless)
    // Генерация Baseline Profile (модуль :baseline-profile)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "ru.lazarus.subi"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "ru.lazarus.subi"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // Подпись debug-ключом: нужна, чтобы release-вариант можно было
            // установить на устройство (генерация Baseline Profile, замеры).
            signingConfig = signingConfigs.getByName("debug")

            // Р8-оптимизация классов. `packageScope` ограничивает пакеты, в
            // которые R8 может переносить/объединять классы. `kotlin.**` и
            // `kotlinx.**` сюда класть нельзя: R8 переносит внутренние классы
            // stdlib, и сборка падает на старте с
            // `IllegalAccessError: Class kotlin.text.k ... is inaccessible`.
            optimization {
                enable = true
                packageScope = setOf("androidx.**")
            }
        }
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose (версии управляются BOM)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    // Расширенный набор иконок (видимость пароля, очередь, повтор и т.п.).
    // R8 в release выкидывает неиспользуемые.
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Навигация + lifecycle
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Данные
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.security.crypto)

    // Сеть
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    // Subsonic API (jvm-модуль)
    implementation(project(":subsonic-api"))

    // Картинки
    implementation(libs.coil.compose)

    // Воспроизведение
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    // Дисковый кэш аудиопотока (SimpleCache + CacheDataSource)
    implementation(libs.media3.datasource)
    implementation(libs.media3.database)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    // Baseline Profile: рантайм-установка сгенерированного профиля + сам
    // генератор из модуля :baseline-profile
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baseline-profile"))
}

// Статический анализ: дефолтные правила + config/detekt/detekt.yml
// (адаптация под Jetpack Compose). Задача `detekt` (light-режим)
// подключена к `check`.
detekt {
    buildUponDefaultConfig.set(true)
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    // Существующий долг проекта — в baseline; новые находки падают сборкой
    baseline.set(rootProject.file("config/detekt/baseline-app.xml"))
    parallel.set(true)
}

// Форматирование: ktlint (официальный Kotlin-стиль).
// `spotlessApply` — автоправка, `spotlessCheck` — проверка (в CI).
spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint().editorConfigOverride(
            mapOf(
                // Compose API Guidelines: @Composable-функции — PascalCase
                "ktlint_standard_function-naming" to "disabled",
                // Длину строк контролирует detekt (с baseline), ktlint'у
                // нечего ей делать — правило не чинит длинные строки,
                // но блокирует spotlessApply
                "ktlint_standard_max-line-length" to "disabled",
            ),
        )
    }
}
