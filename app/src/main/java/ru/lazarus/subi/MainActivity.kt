package ru.lazarus.subi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import ru.lazarus.subi.core.navigation.SubiAppNav
import ru.lazarus.subi.core.theme.SubiTheme
import ru.lazarus.subi.data.prefs.ThemeMode
import ru.lazarus.subi.feature.settings.SettingsViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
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
