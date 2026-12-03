package ru.lazarus.subi

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import ru.lazarus.subi.core.navigation.SubiAppNav
import ru.lazarus.subi.core.theme.SubiTheme
import ru.lazarus.subi.core.util.LocaleManager
import ru.lazarus.subi.data.prefs.ThemeMode
import ru.lazarus.subi.feature.settings.SettingsViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        // Application-контекст не задаёт ресурсы Activity — применяем локаль и здесь.
        val language =
            LocaleManager.resolve(
                LocaleManager.systemLanguage,
                LocaleManager.read(newBase),
            )
        super.attachBaseContext(LocaleManager.apply(newBase, language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val resolvedLanguage =
                LocaleManager.resolve(LocaleManager.systemLanguage, settings.language)
            LaunchedEffect(resolvedLanguage) {
                if (LocaleManager.current != resolvedLanguage) {
                    LocaleManager.apply(context.applicationContext, resolvedLanguage)
                    (context as? Activity)?.recreate()
                }
            }
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // Иконки статус-бара должны соответствовать нашей теме, а не системной
            StatusBarIcons(darkTheme = darkTheme)

            SubiTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColor,
                palette = settings.palette,
            ) {
                SubiAppNav()
            }
        }
    }
}

@Composable
private fun StatusBarIcons(darkTheme: Boolean) {
    val view = LocalView.current
    LaunchedEffect(darkTheme) {
        val activity = view.context as ComponentActivity
        val controller = WindowCompat.getInsetsController(activity.window, view)
        // false = светлые иконки на тёмном фоне
        controller?.isAppearanceLightStatusBars = !darkTheme
        controller?.isAppearanceLightNavigationBars = !darkTheme
    }
}
