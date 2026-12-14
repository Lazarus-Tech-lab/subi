package ru.lazarus.subi.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import java.util.regex.Pattern

private const val PACKAGE = "ru.lazarus.subi"
private const val UI_TIMEOUT_MS = 20_000L

/**
 * Генератор Baseline Profile для критического сценария приложения:
 * холодный старт -> вкладка «Библиотека» (Избранное) -> прокрутка списка.
 *
 * Именно этот путь даёт jank на первой прокрутке в debug-сборке (см.
 * docs/CHANGELOG.md): профиль должен включить классы Compose-списка,
 * пагинации и обложек в AOT-компиляцию release-сборки.
 *
 * Перед запуском приложение должно быть залогинено (иначе вместо вкладок
 * будет экран входа — тест упадёт с перечнем текстов на экране).
 */
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startup() =
        baselineProfileRule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
            // Только холодный старт: startup-профиль влияет на раскладку dex
            // при первом запуске, поэтому не включаем в него прокрутку.
            startActivityAndWait()
            device.wait(Until.hasObject(By.pkg(PACKAGE)), UI_TIMEOUT_MS)
        }

    @Test
    fun favoritesFirstScroll() =
        baselineProfileRule.collect(packageName = PACKAGE) {
            startActivityAndWait()

            // Окно приложения есть — ждём нижнюю навигацию
            if (!device.wait(Until.hasObject(By.pkg(PACKAGE)), UI_TIMEOUT_MS)) {
                failWithScreenContent("окно приложения не появилось")
            }

            val libraryTab =
                // В нижней панели подписи нет (SubiRoot: NavigationBarItem только
                // с icon) — «Библиотека» отдаётся как contentDescription иконки
                device.wait(Until.findObject(By.desc("Библиотека")), UI_TIMEOUT_MS)
                    ?: failWithScreenContent("вкладка «Библиотека» не найдена (экран входа?)")

            libraryTab.click()

            // Секция «Понравившиеся треки» = список избранного отрисован
            if (!device.wait(Until.hasObject(By.text("Понравившиеся треки")), UI_TIMEOUT_MS)) {
                failWithScreenContent("список избранного не отрисовался после тапа")
            }

            repeat(8) {
                device.swipe(540, 1600, 540, 500, 30)
                Thread.sleep(400)
            }
        }
}

/** Падение с перечнем текстов на экране — попадает в отчёте androidTest. */
private fun MacrobenchmarkScope.failWithScreenContent(reason: String): Nothing {
    val texts =
        device.findObjects(By.text(Pattern.compile(".+")))
            .mapNotNull { it.text?.takeIf(String::isNotBlank) }
            .distinct()
    throw AssertionError("$reason. Тексты на экране: $texts")
}
