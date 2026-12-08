package io.github.first_uninteresting_username.blockgame.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.first_uninteresting_username.blockgame.R
import io.github.first_uninteresting_username.blockgame.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, onBack: () -> Unit, onShowAbout: () -> Unit) {
    val sound by settings.sound.collectAsStateWithLifecycle()
    val haptics by settings.haptics.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            ListItem(
                onClick = { settings.setSound(!sound) },
                leadingContent = { Icon(painterResource(R.drawable.ic_volume_up), contentDescription = null) },
                trailingContent = { Switch(checked = sound, onCheckedChange = settings::setSound) },
            ) { Text("Sound effects") }
            ListItem(
                onClick = { settings.setHaptics(!haptics) },
                leadingContent = { Icon(painterResource(R.drawable.ic_vibration), contentDescription = null) },
                trailingContent = { Switch(checked = haptics, onCheckedChange = settings::setHaptics) },
            ) { Text("Haptics") }
            ListItem(
                onClick = onShowAbout,
                leadingContent = { Icon(painterResource(R.drawable.ic_info), contentDescription = null) },
            ) { Text("About and licenses") }
        }
    }
}
