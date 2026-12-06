package com.offtamil.telegrammediagallery.presentation.telegram

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState

@Composable
fun TelegramConnectionScreen(
    authorizationState: TelegramAuthState = TelegramAuthState.EngineNotConfigured,
    modifier: Modifier = Modifier,
) {
    val (title, description) = when (authorizationState) {
        TelegramAuthState.EngineNotConfigured ->
            "Telegram connection is being prepared" to
                "The app architecture for official TDLib sign-in is now in place. The native TDLib engine still needs to be added before phone-number login can begin."
        TelegramAuthState.WaitingForTdLibParameters ->
            "Preparing secure Telegram storage" to "Initializing the Telegram client."
        TelegramAuthState.WaitingForPhoneNumber ->
            "Phone number required" to "The TDLib engine is ready for the account phone number."
        TelegramAuthState.WaitingForEmailAddress ->
            "Email address required" to "Telegram is requesting an email address for this sign-in."
        TelegramAuthState.WaitingForEmailCode ->
            "Email verification" to "Enter the verification code sent by Telegram."
        TelegramAuthState.WaitingForCode ->
            "Login code required" to "Telegram has requested the sign-in code."
        TelegramAuthState.WaitingForRegistration ->
            "Account registration" to "Telegram requires account registration details."
        is TelegramAuthState.WaitingForPassword ->
            "Two-step verification" to "Telegram requires the account's 2-step verification password."
        TelegramAuthState.Ready ->
            "Telegram connected" to "Your Telegram account is authorized."
        TelegramAuthState.LoggingOut ->
            "Signing out" to "Closing the current Telegram session."
        TelegramAuthState.Closing ->
            "Closing Telegram" to "The Telegram client is shutting down."
        TelegramAuthState.Closed ->
            "Telegram disconnected" to "The Telegram client is closed."
        is TelegramAuthState.Error ->
            "Telegram connection error" to authorizationState.message
    }

    Column(
        modifier = modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Telegram", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Personal account connection",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            "Sign-in will use Telegram's official TDLib authorization states. Login codes and passwords will be entered only in the app and must never be shared in chat or committed to GitHub.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
