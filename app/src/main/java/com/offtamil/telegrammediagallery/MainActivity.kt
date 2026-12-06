package com.offtamil.telegrammediagallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.presentation.telegram.TelegramConnectionScreen

private data class AppDestination(
    val label: String,
    val icon: ImageVector,
    val title: String,
    val description: String,
)

private val destinations = listOf(
    AppDestination("Home", Icons.Default.Home, "Your media, in one place", "Browse Telegram media and files stored on this phone."),
    AppDestination("Telegram", Icons.Default.Send, "Telegram library", "Connect your Telegram account to browse your own media."),
    AppDestination("Gallery", Icons.Default.Image, "Gallery", "Photos and videos from connected sources will appear here."),
    AppDestination("Local Files", Icons.Default.Folder, "Local files", "Browse folders and files stored on this device."),
    AppDestination("Settings", Icons.Default.Settings, "Settings", "Account, storage, playback and app preferences."),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    TelegramMediaGalleryApp()
                }
            }
        }
    }
}

@Composable
private fun TelegramMediaGalleryApp() {
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedSection by remember { mutableStateOf<String?>(null) }
    val destination = destinations[selectedIndex]

    Scaffold(
        bottomBar = {
            NavigationBar {
                destinations.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { selectedIndex = index },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        DestinationScreen(
            destination = destination,
            modifier = Modifier.padding(innerPadding),
            onSectionClick = { section ->
                if (section == "Telegram account") {
                    selectedIndex = 1
                } else {
                    selectedSection = section
                }
            },
        )
    }

    selectedSection?.let { section ->
        AlertDialog(
            onDismissRequest = { selectedSection = null },
            title = { Text(section) },
            text = {
                Text(
                    when (section) {
                        "Storage and cache" -> "Storage controls are not connected yet. This screen will show Telegram cache size and clear-cache options after media storage is implemented."
                        "Video player" -> "The advanced video player is planned for a later milestone. No playback settings are active yet."
                        "About" -> "Telegram Media Gallery is an independent app project. Telegram account login and media browsing are still under development."
                        else -> "$section is part of the planned app. Its real data and actions have not been connected yet."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { selectedSection = null }) {
                    Text("OK")
                }
            },
        )
    }
}

@Composable
private fun DestinationScreen(
    destination: AppDestination,
    modifier: Modifier = Modifier,
    onSectionClick: (String) -> Unit,
) {
    val sections = when (destination.label) {
        "Home" -> listOf("Telegram media", "Phone storage", "Recently opened", "Favorites")
        "Telegram" -> listOf("Private chats", "Groups", "Channels", "Saved Messages")
        "Gallery" -> listOf("All photos", "All videos", "Albums")
        "Local Files" -> listOf("Images", "Videos", "Audio", "Documents", "Archives", "Downloads")
        else -> listOf("Telegram account", "Storage and cache", "Video player", "About")
    }

    if (destination.label == "Telegram") {
        TelegramConnectionScreen(
            authorizationState = TelegramAuthState.EngineNotConfigured,
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(destination.title, style = MaterialTheme.typography.headlineMedium)
                Text(
                    destination.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(sections) { section ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSectionClick(section) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Text(
                    text = section,
                    modifier = Modifier.padding(20.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}
