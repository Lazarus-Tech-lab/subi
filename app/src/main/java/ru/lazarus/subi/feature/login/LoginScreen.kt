package ru.lazarus.subi.feature.login

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.lazarus.subi.R
import ru.lazarus.subi.core.permission.RequestAppPermissions
import ru.lazarus.subi.domain.repository.ApiErrorKind
import ru.lazarus.subi.domain.repository.LoginError

/**
 * Экран входа (docs/UX.md §6.1): URL сервера, логин, пароль,
 * «Запомнить пароль», кнопка «Подключиться» с проверкой `ping`.
 * Успех обновляет сессию — навигацию см. [ru.lazarus.subi.core.navigation.SubiAppNav].
 */
@Composable
fun LoginScreen(
    viewModel: LoginViewModel = hiltViewModel(),
) {
    // Разрешения запрашиваем здесь, а не после входа: ACCESS_LOCAL_NETWORK
    // нужна уже для `ping` к локальному серверу на этом экране, а
    // POST_NOTIFICATIONS/BLUETOOTH — до первого воспроизведения.
    RequestAppPermissions()

    val state by viewModel.state.collectAsStateWithLifecycle()
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val fieldsFilled =
        state.serverUrl.isNotBlank() && state.username.isNotBlank() && state.password.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(72.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(R.string.login_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 32.dp),
        )

        OutlinedTextField(
            value = state.serverUrl,
            onValueChange = viewModel::onServerUrlChange,
            label = { Text(stringResource(R.string.login_url)) },
            placeholder = { Text(stringResource(R.string.login_url_placeholder)) },
            singleLine = true,
            isError = state.urlError,
            supportingText = if (state.urlError) {
                { Text(stringResource(R.string.error_invalid_url)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = state.username,
            onValueChange = viewModel::onUsernameChange,
            label = { Text(stringResource(R.string.login_username)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = { Text(stringResource(R.string.login_password)) },
            singleLine = true,
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) {
                            Icons.Filled.Visibility
                        } else {
                            Icons.Filled.VisibilityOff
                        },
                        contentDescription = stringResource(
                            if (passwordVisible) {
                                R.string.login_hide_password
                            } else {
                                R.string.login_show_password
                            },
                        ),
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Checkbox(
                checked = state.rememberPassword,
                onCheckedChange = viewModel::onRememberChange,
            )
            Text(
                text = stringResource(R.string.login_remember),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.clickable { viewModel.onRememberChange(!state.rememberPassword) },
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = viewModel::login,
            enabled = fieldsFilled,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            if (state.loading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .width(20.dp)
                        .height(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(stringResource(R.string.login_connect))
            }
        }

        state.error?.let { error ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = loginErrorMessage(error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

/** Человекочитаемое сообщение по классу ошибки (таблица — docs/API.md §4). */
@Composable
private fun loginErrorMessage(error: LoginError): String = when (error.kind) {
    ApiErrorKind.InvalidUrl -> stringResource(R.string.error_invalid_url)

    ApiErrorKind.Network -> stringResource(R.string.error_network)

    ApiErrorKind.WrongCredentials -> stringResource(R.string.error_wrong_credentials)

    ApiErrorKind.TokenUnsupported -> stringResource(R.string.error_token_unsupported)

    ApiErrorKind.IncompatibleVersion -> stringResource(R.string.error_incompatible_version)

    ApiErrorKind.MissingParameter -> stringResource(R.string.error_missing_parameter)

    ApiErrorKind.Forbidden -> stringResource(R.string.error_forbidden)

    ApiErrorKind.TrialExpired -> stringResource(R.string.error_trial_expired)

    ApiErrorKind.NotFound -> stringResource(R.string.error_not_found)

    ApiErrorKind.Generic -> error.serverMessage?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.error_generic)
}
