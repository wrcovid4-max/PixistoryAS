@file:OptIn(ExperimentalLayoutApi::class)

package com.pixistory.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixistory.data.model.DeviceStatus
import com.pixistory.data.model.statusEnum
import com.pixistory.ui.AppViewModel
import com.pixistory.ui.common.PixiTopBar

@Composable
fun MyShelfSettingsScreen(vm: AppViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val allDevices by vm.devices.collectAsStateWithLifecycle()
    val devices = remember(allDevices) { allDevices.filter { it.statusEnum == DeviceStatus.OWNED } }
    val visible = remember(settings.myShelfVisibleDeviceIds, devices) {
        if (settings.myShelfVisibleDeviceIds == "*") devices.map { it.id }.toSet()
        else settings.myShelfVisibleDeviceIds.split(',').filter { it.isNotBlank() }.toSet()
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            vm.updateSettings { s -> s.copy(myShelfBackground = "image", myShelfBackgroundUri = it.toString()) }
        }
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            vm.updateSettings { s -> s.copy(myShelfMusicUri = it.toString()) }
        }
    }
    Column(Modifier.fillMaxSize()) {
        PixiTopBar(title = { Text("My Shelf Settings") }, navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }, large = false)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Customization", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Sync Customization", style = MaterialTheme.typography.bodyLarge)
                        Text("Keep My Shelf and Animated Shelf appearance settings identical.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.syncShelfCustomization,
                        onCheckedChange = { enabled ->
                            vm.updateSettings { s ->
                                if (enabled) s.copy(
                                    syncShelfCustomization = true,
                                    shelfMatchColor = s.myShelfMatchColor,
                                    shelfBackground = s.myShelfBackground,
                                    shelfBackgroundUri = s.myShelfBackgroundUri,
                                    shelfMusicUri = s.myShelfMusicUri,
                                    shelfFont = s.myShelfFont,
                                    shelfFontSize = s.myShelfFontSize,
                                    shelfFontColor = s.myShelfFontColor,
                                    shelfVisibleDeviceIds = s.myShelfVisibleDeviceIds,
                                ) else s.copy(syncShelfCustomization = false)
                            }
                        },
                    )
                }
                HorizontalDivider()
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tint My Shelf cards using each device colour.", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(checked = settings.myShelfMatchColor, onCheckedChange = { enabled ->
                        vm.updateSettings { it.copy(myShelfMatchColor = enabled) }
                    })
                }

                HorizontalDivider()
                Text("Background", style = MaterialTheme.typography.titleMedium)
                Text("Choose a built-in My Shelf appearance or use your own image.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("midnight" to "Midnight", "ocean" to "Ocean", "forest" to "Forest", "sunset" to "Sunset", "plain" to "Plain").forEach { (key, label) ->
                        FilterChip(selected = settings.myShelfBackground == key, onClick = { vm.updateSettings { it.copy(myShelfBackground = key, myShelfBackgroundUri = "") } }, label = { Text(label) })
                    }
                }
                OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (settings.myShelfBackgroundUri.isBlank()) "Choose background image" else "Change background image")
                }
                if (settings.myShelfBackgroundUri.isNotBlank()) {
                    Text("Custom image selected", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { vm.updateSettings { it.copy(myShelfBackground = "midnight", myShelfBackgroundUri = "") } }) { Text("Remove custom image") }
                }

                HorizontalDivider()
                Text("My Shelf music", style = MaterialTheme.typography.titleMedium)
                Text("Choose an MP3 stored on your device. It will loop while My Shelf is open.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { musicPicker.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (settings.myShelfMusicUri.isBlank()) "Choose MP3" else "Change MP3")
                }
                if (settings.myShelfMusicUri.isNotBlank()) {
                    Text(settings.myShelfMusicUri.substringAfterLast('/').take(48), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { vm.updateSettings { it.copy(myShelfMusicUri = "") } }) { Text("Remove music") }
                }

                HorizontalDivider()
                Text("Typography", style = MaterialTheme.typography.titleMedium)
                Text("Font type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("sans" to "Sans", "serif" to "Serif", "mono" to "Monospace", "cursive" to "Cursive").forEach { (key, label) ->
                        FilterChip(selected = settings.myShelfFont == key, onClick = { vm.updateSettings { it.copy(myShelfFont = key) } }, label = { Text(label) })
                    }
                }
                Text("Font size: ${settings.myShelfFontSize} sp", style = MaterialTheme.typography.labelLarge)
                Slider(value = settings.myShelfFontSize.toFloat(), onValueChange = { v -> vm.updateSettings { it.copy(myShelfFontSize = v.toInt()) } }, valueRange = 16f..36f, steps = 19)
                Text("Font colour", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("#FFFFFFFF" to "White", "#FFFFD166" to "Gold", "#FFB8D8FF" to "Ice blue", "#FFB7F7C1" to "Mint", "#FFFFB4A2" to "Coral").forEach { (hex, label) ->
                        FilterChip(selected = settings.myShelfFontColor == hex, onClick = { vm.updateSettings { it.copy(myShelfFontColor = hex) } }, label = { Text(label) })
                    }
                }

                HorizontalDivider()
                Text("Devices on My Shelf", style = MaterialTheme.typography.titleMedium)
                Text("Turn individual owned devices on or off.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show all owned devices", Modifier.weight(1f))
                    Switch(checked = visible.size == devices.size, onCheckedChange = { checked ->
                        vm.updateSettings { it.copy(myShelfVisibleDeviceIds = if (checked) "*" else "") }
                    })
                }
                devices.forEach { device ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(device.name.ifBlank { device.model }, style = MaterialTheme.typography.bodyLarge)
                            if (device.model.isNotBlank() && device.model != device.name) Text(device.model, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = device.id in visible, onCheckedChange = { checked ->
                            val next = if (checked) visible + device.id else visible - device.id
                            vm.updateSettings { it.copy(myShelfVisibleDeviceIds = if (next.size == devices.size) "*" else next.joinToString(",")) }
                        })
                    }
                }

                Text("My Shelf layout", style = MaterialTheme.typography.titleMedium)
                Text("Devices per row: ${settings.myShelfColumns}", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = settings.myShelfColumns.toFloat(),
                    onValueChange = { v -> vm.updateSettings { it.copy(myShelfColumns = v.toInt()) } },
                    valueRange = 1f..5f,
                    steps = 3,
                )
                Text("Organize collection", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("year" to "By Year", "category" to "By Category", "status" to "Active / Archived").forEach { (key, label) ->
                        FilterChip(
                            selected = settings.myShelfSortMode == key,
                            onClick = { vm.updateSettings { it.copy(myShelfSortMode = key) } },
                            label = { Text(label) },
                        )
                    }
                }
                Text("Device image style", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("photo" to "Device photo", "emoji" to "Emoji").forEach { (key, label) ->
                        FilterChip(
                            selected = settings.myShelfDisplayMode == key,
                            onClick = { vm.updateSettings { it.copy(myShelfDisplayMode = key) } },
                            label = { Text(label) },
                        )
                    }
                }
                Text("Specifications shown on cards", style = MaterialTheme.typography.labelLarge)
                val specOptions = listOf("model" to "Model", "storage" to "Storage", "ram" to "RAM", "year" to "Acquisition year")
                specOptions.forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f))
                        Checkbox(
                            checked = key in settings.myShelfSpecsVisible.split(','),
                            onCheckedChange = { checked ->
                                val selected = settings.myShelfSpecsVisible.split(',').filter { it.isNotBlank() }.toMutableSet()
                                if (checked) selected.add(key) else selected.remove(key)
                                vm.updateSettings { it.copy(myShelfSpecsVisible = selected.joinToString(",")) }
                            },
                        )
                    }
                }

                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
        }
    }
}
