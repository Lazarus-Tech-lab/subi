package ru.lazarus.subi.core.permission

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

private const val FLAGS_PREFS = "subi_app_flags"
private const val KEY_PERMISSIONS_REQUESTED = "permissions_requested_once"

/**
 * Единый запрос всех runtime-разрешений при первом запуске.
 *
 * - POST_NOTIFICATIONS (Android 13+) — управление плеером из шторки;
 * - BLUETOOTH_CONNECT / BLUETOOTH_SCAN (Android 12+) — гарнитура и аудиофокус;
 * - ACCESS_LOCAL_NETWORK (Android 17 / target 37) — доступ к Subsonic-серверу
 *   в локальной сети, иначе ОС блокирует TCP и ошибка выглядит как таймаут.
 *
 * Обычные разрешения (INTERNET, ACCESS_NETWORK_STATE, BLUETOOTH до API 31)
 * выдаются при установке и здесь не перечисляются.
 */
@Composable
fun RequestAppPermissions() {
    val context = LocalContext.current
    val permissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= 37) {
                add(Manifest.permission.ACCESS_LOCAL_NETWORK)
            }
        }.toTypedArray()
    }

    var showRationale by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* результат не критичен: приложение работает и с частичным доступом */ }

    LaunchedEffect(permissions) {
        if (permissions.isEmpty()) return@LaunchedEffect
        val prefs = context.getSharedPreferences(FLAGS_PREFS, Context.MODE_PRIVATE)
        val allGranted = permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) {
            prefs.edit().putBoolean(KEY_PERMISSIONS_REQUESTED, true).apply()
        } else if (!prefs.getBoolean(KEY_PERMISSIONS_REQUESTED, false)) {
            showRationale = true
        }
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = {
                showRationale = false
                context.markPermissionsRequested()
            },
            title = { Text("Разрешения при первом запуске") },
            text = {
                Text(
                    "Для работы приложения нужны уведомления (управление музыкой), " +
                        "доступ к Bluetooth-наушникам и доступ к локальной сети — " +
                        "без него Subsonic/Navidrome в вашей сети будет недоступен.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    context.markPermissionsRequested()
                    launcher.launch(permissions)
                }) { Text("Разрешить") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRationale = false
                    context.markPermissionsRequested()
                }) { Text("Позже") }
            },
        )
    }
}

private fun Context.markPermissionsRequested() {
    getSharedPreferences(FLAGS_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_PERMISSIONS_REQUESTED, true)
        .apply()
}
