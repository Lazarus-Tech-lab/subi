// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // Kotlin встроен в AGP 9 (built-in Kotlin) — плагин org.jetbrains.kotlin.android НЕ применяется.
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    // Статанализ (detekt) и форматирование (spotless/ktlint) применяются
    // в модулях: app и subsonic-api.
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.spotless) apply false
}
