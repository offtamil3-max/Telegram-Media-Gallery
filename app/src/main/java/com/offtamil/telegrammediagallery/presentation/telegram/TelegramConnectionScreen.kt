package com.offtamil.telegrammediagallery.presentation.telegram

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState

@Composable
fun TelegramConnectionScreen(
    authorizationState: TelegramAuthState,
    onSubmitPhone: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    var phone by rememberSaveable { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val title = when (authorizationState) {
        TelegramAuthState.EngineNotConfigured -> "Telegram setup required"
        TelegramAuthState.WaitingForTdLibParameters -> "Connecting to Telegram"
        TelegramAuthState.WaitingForPhoneNumber -> "Enter your phone number"
        TelegramAuthState.WaitingForEmailAddress -> "Email verification required"
        TelegramAuthState.WaitingForEmailCode -> "Enter your email code"
        TelegramAuthState.WaitingForCode -> "Enter Telegram login code"
        TelegramAuthState.WaitingForRegistration -> "Registration required"
        is TelegramAuthState.WaitingForPassword -> "Two-step verification"
        TelegramAuthState.Ready -> "Telegram connected"
        TelegramAuthState.LoggingOut -> "Signing out"
        TelegramAuthState.Closing -> "Closing Telegram"
        TelegramAuthState.Closed -> "Telegram disconnected"
        is TelegramAuthState.Error -> "Telegram connection error"
    }
    val description = when (authorizationState) {
        TelegramAuthState.EngineNotConfigured ->
            "Add Telegram API credentials to the GitHub Actions repository secrets to enable sign-in. Do not put them in source code."
        TelegramAuthState.WaitingForTdLibParameters -> "TDLib is initializing its local session."
        TelegramAuthState.WaitingForPhoneNumber -> "Enter your phone number in international format, including country code."
        TelegramAuthState.WaitingForEmailAddress -> "Telegram is requesting an email address. Email sign-in needs a later UI update."
        TelegramAuthState.WaitingForEmailCode -> "Telegram is requesting an email verification code. This flow needs a later UI update."
        TelegramAuthState.WaitingForCode -> "Enter the code delivered by Telegram. It may arrive inside Telegram on another logged-in device."
        TelegramAuthState.WaitingForRegistration -> "This account requires registration details. Registration UI is not yet available."
        is TelegramAuthState.WaitingForPassword -> "Enter your Telegram 2-step verification password."
        TelegramAuthState.Ready -> "Your Telegram account is authorized. Chat and media browsing will be connected next."
        TelegramAuthState.LoggingOut -> "Your Telegram session is signing out."
        TelegramAuthState.Closing -> "The Telegram client is closing."
        TelegramAuthState.Closed -> "The Telegram client is closed."
        is TelegramAuthState.Error -> authorizationState.message
    }

    Column(
        modifier = modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Telegram", style = MaterialTheme.typography.headlineMedium)
        Text("Personal account connection", style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(description, style = MaterialTheme.typography.bodyMedium)
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                when (authorizationState) {
                    TelegramAuthState.WaitingForPhoneNumber -> {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Phone number") },
                            placeholder = { Text("+91…") },
                            singleLine = true,
                        )
                        Button(
                            onClick = { onSubmitPhone(phone.trim()) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = phone.isNotBlank(),
                        ) {
                            Text("Send login code")
                        }
                    }
                    TelegramAuthState.WaitingForCode -> {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Telegram login code") },
                            singleLine = true,
                        )
                        Button(
                            onClick = { onSubmitCode(code.trim()) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = code.isNotBlank(),
                        ) {
                            Text("Verify code")
                        }
                    }
                    is TelegramAuthState.WaitingForPassword -> {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("2-step verification password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                        )
                        Button(
                            onClick = { onSubmitPassword(password) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = password.isNotBlank(),
                        ) {
                            Text("Verify password")
                        }
                    }
                    is TelegramAuthState.Error, TelegramAuthState.Closed -> {
                        if (onRetry != null) {
                            Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                                Text("Reconnect")
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
        Text(
            "Never share your Telegram login code or password. Enter them only in this app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
