package ru.lazarus.subi.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.domain.model.NavidromeSession
import ru.lazarus.subi.subsonic.NowPlayingEntry

/**
 * Экран профиля: активная сессия, смена пароля, управление пользователями
 * (только для админа) и вход в настройки.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var passwordDialogVisible by remember { mutableStateOf(false) }
    var addUserDialogVisible by remember { mutableStateOf(false) }
    var logoutDialogVisible by remember { mutableStateOf(false) }
    var sessionsExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Профиль") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 720.dp)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // Шапка: аватар с первой буквой, логин, сервер, роль
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = state.username.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.size(16.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = state.username,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.isAdmin) {
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = "Админ",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (state.serverUrl.isNotBlank()) {
                        Text(
                            text = state.serverUrl,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    state.email?.takeIf { it.isNotBlank() }?.let { email ->
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Результат смены пароля / создания пользователя
            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.messageError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            SectionTitle("Сессия")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    InfoRow("Пользователь", state.username)
                    InfoRow("Сервер", state.serverUrl)
                    InfoRow(
                        label = "Пароль",
                        value = if (state.rememberPassword) "Запомнён" else "До перезапуска приложения",
                    )
                    ListItem(
                        headlineContent = {
                            Text("Выйти", color = MaterialTheme.colorScheme.error)
                        },
                        modifier = Modifier.clickable { logoutDialogVisible = true },
                    )
                }
            }

            // Собственный API Navidrome отдаёт список подключённых клиентов.
            // Список сворачиваемый; в заголовке видно, сколько сессий играют.
            if (state.navidrome) {
                val playingCount = state.sessions.count { nowPlayingFor(it, state.nowPlaying) != null }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { sessionsExpanded = !sessionsExpanded }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buildString {
                            append("Активные сессии")
                            if (playingCount > 0) append(" · $playingCount играет")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = if (sessionsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (sessionsExpanded) "Свернуть" else "Развернуть",
                    )
                }
                if (sessionsExpanded) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            if (state.sessions.isEmpty()) {
                                Text(
                                    text = state.sessionsError ?: "Нет активных сессий",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                            state.sessions.forEach { session ->
                                val playing = nowPlayingFor(session, state.nowPlaying)
                                ListItem(
                                    headlineContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = session.client ?: "Клиент",
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (playing != null) {
                                                Spacer(Modifier.size(8.dp))
                                                Text(
                                                    text = if (playing.state.equals("paused", ignoreCase = true)) {
                                                        "пауза"
                                                    } else {
                                                        "играет"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    },
                                    supportingContent = {
                                        Column {
                                            Text(
                                                listOfNotNull(
                                                    session.userName,
                                                    session.ip,
                                                    session.lastSeenText.takeIf { it.isNotBlank() },
                                                ).joinToString(" · "),
                                            )
                                            if (playing != null) {
                                                Text(
                                                    text = listOfNotNull(
                                                        playing.title,
                                                        playing.artist ?: playing.album,
                                                    ).joinToString(" — "),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                            ListItem(
                                headlineContent = { Text("Обновить список") },
                                modifier = Modifier.clickable { viewModel.refresh() },
                            )
                        }
                    }
                }
            }

            SectionTitle("Безопасность")
            Card(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text("Сменить пароль") },
                    supportingContent = { Text("Новый пароль сохранится на сервере") },
                    modifier = Modifier.clickable { passwordDialogVisible = true },
                )
            }

            // Админские разделы: список пользователей и создание аккаунтов
            if (state.isAdmin) {
                SectionTitle("Пользователи")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        state.users.forEach { user ->
                            ListItem(
                                headlineContent = { Text(user.username) },
                                supportingContent = {
                                    Text(
                                        listOfNotNull(
                                            if (user.adminRole == true) "Админ" else "Пользователь",
                                            user.email?.takeIf { it.isNotBlank() },
                                        ).joinToString(" · "),
                                    )
                                },
                            )
                        }
                        ListItem(
                            headlineContent = { Text("Добавить пользователя") },
                            modifier = Modifier.clickable { addUserDialogVisible = true },
                        )
                    }
                }
            }

            SectionTitle("Приложение")
            Card(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text("Настройки") },
                    modifier = Modifier.clickable { onSettingsClick() },
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (passwordDialogVisible) {
        ChangePasswordDialog(
            onDismiss = { passwordDialogVisible = false },
            onConfirm = { viewModel.changePassword(it) },
        )
    }

    if (addUserDialogVisible) {
        AddUserDialog(
            onDismiss = { addUserDialogVisible = false },
            onConfirm = { username, password, email, admin ->
                viewModel.createUser(username, password, email, admin)
            },
        )
    }

    if (logoutDialogVisible) {
        AlertDialog(
            onDismissRequest = { logoutDialogVisible = false },
            title = { Text("Выйти?") },
            text = { Text("Сессия будет завершена, приложение вернётся к экрану входа.") },
            confirmButton = {
                TextButton(onClick = {
                    logoutDialogVisible = false
                    viewModel.logout()
                }) { Text("Выйти") }
            },
            dismissButton = {
                TextButton(onClick = { logoutDialogVisible = false }) { Text("Отмена") }
            },
        )
    }
}

/** Найти, что играет в сессии: сначала по имени клиента, потом по единственной записи пользователя. */
private fun nowPlayingFor(
    session: NavidromeSession,
    entries: List<NowPlayingEntry>,
): NowPlayingEntry? {
    val byUser = entries.filter { it.username.equals(session.userName, ignoreCase = true) }
    return byUser.firstOrNull { entry ->
        entry.playerName?.equals(session.client, ignoreCase = true) == true
    } ?: byUser.singleOrNull()
}

/** Заголовок секции — как на экране настроек. */
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** Строка «label — значение» в карточке сессии. */
@Composable
private fun InfoRow(label: String, value: String) {
    if (value.isBlank()) return
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = {
            Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}

/** Диалог смены пароля текущего пользователя. */
@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val mismatch = repeat.isNotEmpty() && password != repeat

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Сменить пароль") },
        text = {
            Column {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Новый пароль") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = repeat,
                    onValueChange = { repeat = it },
                    label = { Text("Повторите пароль") },
                    singleLine = true,
                    isError = mismatch,
                    supportingText = if (mismatch) {
                        { Text("Пароли не совпадают") }
                    } else {
                        null
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = password.isNotEmpty() && !mismatch,
                onClick = {
                    onConfirm(password)
                    onDismiss()
                },
            ) { Text("Сменить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

/** Диалог создания пользователя (только для админа). */
@Composable
private fun AddUserDialog(
    onDismiss: () -> Unit,
    onConfirm: (username: String, password: String, email: String, admin: Boolean) -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var admin by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый пользователь") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Логин") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Пароль") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email (необязательно)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Админ", Modifier.weight(1f))
                    Switch(checked = admin, onCheckedChange = { admin = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = username.isNotBlank() && password.isNotBlank(),
                onClick = {
                    onConfirm(username, password, email, admin)
                    onDismiss()
                },
            ) { Text("Создать") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}
