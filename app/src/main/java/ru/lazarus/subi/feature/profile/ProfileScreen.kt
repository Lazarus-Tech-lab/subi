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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.R

/**
 * Экран профиля: активная сессия, смена пароля, управление пользователями
 * (только для админа) и вход в настройки.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    onYearReviewClick: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var passwordDialogVisible by remember { mutableStateOf(false) }
    var addUserDialogVisible by remember { mutableStateOf(false) }
    var logoutDialogVisible by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
                                text = stringResource(R.string.profile_admin),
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

            SectionTitle(stringResource(R.string.profile_session))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    InfoRow(stringResource(R.string.profile_user), state.username)
                    InfoRow(stringResource(R.string.profile_server), state.serverUrl)
                    ListItem(
                        headlineContent = {
                            Text(stringResource(R.string.profile_logout), color = MaterialTheme.colorScheme.error)
                        },
                        modifier = Modifier.clickable { logoutDialogVisible = true },
                    )
                }
            }

            SectionTitle(stringResource(R.string.profile_security))
            Card(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.profile_change_password)) },
                    supportingContent = { Text(stringResource(R.string.profile_change_password_hint)) },
                    modifier = Modifier.clickable { passwordDialogVisible = true },
                )
            }

            // Админские разделы: список пользователей и создание аккаунтов
            if (state.isAdmin) {
                SectionTitle(stringResource(R.string.profile_users))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        state.users.forEach { user ->
                            ListItem(
                                headlineContent = { Text(user.username) },
                                supportingContent = {
                                    Text(
                                        listOfNotNull(
                                            if (user.adminRole == true) {
                                                stringResource(R.string.profile_admin)
                                            } else {
                                                stringResource(R.string.profile_user)
                                            },
                                            user.email?.takeIf { it.isNotBlank() },
                                        ).joinToString(" · "),
                                    )
                                },
                            )
                        }
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.profile_add_user)) },
                            modifier = Modifier.clickable { addUserDialogVisible = true },
                        )
                    }
                }
            }

            SectionTitle(stringResource(R.string.profile_app))
            Card(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.year_review_open)) },
                    supportingContent = { Text(stringResource(R.string.year_review_estimate_note)) },
                    modifier = Modifier.clickable { onYearReviewClick() },
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_title)) },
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
            title = { Text(stringResource(R.string.profile_logout_title)) },
            text = { Text(stringResource(R.string.profile_logout_text)) },
            confirmButton = {
                TextButton(onClick = {
                    logoutDialogVisible = false
                    viewModel.logout()
                }) { Text(stringResource(R.string.profile_logout)) }
            },
            dismissButton = {
                TextButton(onClick = { logoutDialogVisible = false }) { Text(stringResource(R.string.playlist_cancel)) }
            },
        )
    }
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
        title = { Text(stringResource(R.string.profile_change_password)) },
        text = {
            Column {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.profile_new_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = repeat,
                    onValueChange = { repeat = it },
                    label = { Text(stringResource(R.string.profile_repeat_password)) },
                    singleLine = true,
                    isError = mismatch,
                    supportingText = if (mismatch) {
                        { Text(stringResource(R.string.profile_password_mismatch)) }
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
            ) { Text(stringResource(R.string.profile_change)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.playlist_cancel)) }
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
        title = { Text(stringResource(R.string.profile_new_user)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(R.string.profile_login_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.login_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.profile_email_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.profile_admin), Modifier.weight(1f))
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
            ) { Text(stringResource(R.string.profile_create)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.playlist_cancel)) }
        },
    )
}
