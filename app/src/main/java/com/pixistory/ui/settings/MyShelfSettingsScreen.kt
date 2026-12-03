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
import androidx.compose.ui.res.stringResource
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
    val visible = remember(settings.myMy ShelfVisibleDeviceIds, devices) {
        if (settings.myMy ShelfVisibleDeviceIds == "*") devices.map { it.id }.toSet()
        else settings.myMy ShelfVisibleDeviceIds.split(',').filter { it.isNotBlank() }.toSet()
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            vm.updateSettings { s -> s.copy(myMy ShelfBackground = "image", myMy ShelfBackgroundUri = it.toString()) }
        }
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            vm.updateSettings { s -> s.copy(myMy ShelfMusicUri = it.toString()) }
        }
    }
    Column(Modifier.fillMaxSize()) {
        PixiTopBar(title = { Text("My Shelf Settings") }, navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }, large = false)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(com.pixistory.R.string.set_myMy Shelf_color), style = MaterialTheme.typography.bodyMedium)
                        Text("Tint the myMy Shelf card using each device's own colour.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.myMy ShelfMatchColor, onCheckedChange = { enabled ->
                        vm.updateSettings { it.copy(myMy ShelfMatchColor = enabled) }
                    })
                }

                HorizontalDivider()
                Text("Background", style = MaterialTheme.typography.titleMedium)
                Text("Choose a built-in myMy Shelf atmosphere or use your own image.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("midnight" to "Midnight", "ocean" to "Ocean", "forest" to "Forest", "sunset" to "Sunset", "plain" to "Plain").forEach { (key, label) ->
                        FilterChip(selected = settings.myMy ShelfBackground == key, onClick = { vm.updateSettings { it.copy(myMy ShelfBackground = key, myMy ShelfBackgroundUri = "") } }, label = { Text(label) })
                    }
                }
                OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (settings.myMy ShelfBackgroundUri.isBlank()) "Choose background image" else "Change background image")
                }
                if (settings.myMy ShelfBackgroundUri.isNotBlank()) {
                    Text("Custom image selected", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { vm.updateSettings { it.copy(myMy ShelfBackground = "midnight", myMy ShelfBackgroundUri = "") } }) { Text("Remove custom image") }
                }

                HorizontalDivider()
                Text("My Shelf music", style = MaterialTheme.typography.titleMedium)
                Text("Choose an MP3 stored on your device. It will loop while My Shelf is open.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { musicPicker.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (settings.myMy ShelfMusicUri.isBlank()) "Choose MP3" else "Change MP3")
                }
                if (settings.myMy ShelfMusicUri.isNotBlank()) {
                    Text(settings.myMy ShelfMusicUri.substringAfterLast('/').take(48), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { vm.updateSettings { it.copy(myMy ShelfMusicUri = "") } }) { Text("Remove music") }
                }

                HorizontalDivider()
                Text("Typography", style = MaterialTheme.typography.titleMedium)
                Text("Font type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("sans" to "Sans", "serif" to "Serif", "mono" to "Monospace", "cursive" to "Cursive").forEach { (key, label) ->
                        FilterChip(selected = settings.myMy ShelfFont == key, onClick = { vm.updateSettings { it.copy(myMy ShelfFont = key) } }, label = { Text(label) })
                    }
                }
                Text("Font size: ${settings.myMy ShelfFontSize} sp", style = MaterialTheme.typography.labelLarge)
                Slider(value = settings.myMy ShelfFontSize.toFloat(), onValueChange = { v -> vm.updateSettings { it.copy(myMy ShelfFontSize = v.toInt()) } }, valueRange = 16f..36f, steps = 19)
                Text("Font colour", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("#FFFFFFFF" to "White", "#FFFFD166" to "Gold", "#FFB8D8FF" to "Ice blue", "#FFB7F7C1" to "Mint", "#FFFFB4A2" to "Coral").forEach { (hex, label) ->
                        FilterChip(selected = settings.myMy ShelfFontColor == hex, onClick = { vm.updateSettings { it.copy(myMy ShelfFontColor = hex) } }, label = { Text(label) })
                    }
                }

                HorizontalDivider()
                Text("Devices on the myMy Shelf", style = MaterialTheme.typography.titleMedium)
                Text("Turn individual owned devices on or off.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show all owned devices", Modifier.weight(1f))
                    Switch(checked = visible.size == devices.size, onCheckedChange = { checked ->
                        vm.updateSettings { it.copy(myMy ShelfVisibleDeviceIds = if (checked) "*" else "") }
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
                            vm.updateSettings { it.copy(myMy ShelfVisibleDeviceIds = if (next.size == devices.size) "*" else next.joinToString(",")) }
                        })
                    }
                }

                HorizontalDivider()
                Text("Animation speed", style = MaterialTheme.typography.titleMedium)
                Text("Time each device stays on screen: ${settings.myMy ShelfCycleSeconds} seconds", style = MaterialTheme.typography.bodyMedium)
                Slider(value = settings.myMy ShelfCycleSeconds.toFloat(), onValueChange = { v -> vm.updateSettings { it.copy(myMy ShelfCycleSeconds = v.toInt()) } }, valueRange = 4f..20f, steps = 15)
                HorizontalDivider()
                Text("My My Shelf ending", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show My My Shelf after each animation cycle", Modifier.weight(1f))
                    Switch(
                        checked = settings.myMy ShelfShowMyMy Shelf,
                        onCheckedChange = { enabled -> vm.updateSettings { it.copy(myMy ShelfShowMyMy Shelf = enabled) } },
                    )
                }
                Text("My My Shelf display time: ${settings.myMy ShelfMyMy ShelfSeconds} seconds", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = settings.myMy ShelfMyMy ShelfSeconds.toFloat(),
                    onValueChange = { v -> vm.updateSettings { it.copy(myMy ShelfMyMy ShelfSeconds = v.toInt()) } },
                    valueRange = 1f..30f,
                    steps = 28,
                )

                HorizontalDivider()
                Text("My My Shelf layout", style = MaterialTheme.typography.titleMedium)
                Text("Devices per row: ${settings.myMy ShelfColumns}", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = settings.myMy ShelfColumns.toFloat(),
                    onValueChange = { v -> vm.updateSettings { it.copy(myMy ShelfColumns = v.toInt()) } },
                    valueRange = 1f..5f,
                    steps = 3,
                )
                Text("Organize collection", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("year" to "By Year", "category" to "By Category", "status" to "Active / Archived").forEach { (key, label) ->
                        FilterChip(
                            selected = settings.myMy ShelfSortMode == key,
                            onClick = { vm.updateSettings { it.copy(myMy ShelfSortMode = key) } },
                            label = { Text(label) },
                        )
                    }
                }
                Text("Device image style", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("photo" to "Device photo", "emoji" to "Emoji").forEach { (key, label) ->
                        FilterChip(
                            selected = settings.myMy ShelfDisplayMode == key,
                            onClick = { vm.updateSettings { it.copy(myMy ShelfDisplayMode = key) } },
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
                            checked = key in settings.myMy ShelfSpecsVisible.split(','),
                            onCheckedChange = { checked ->
                                val selected = settings.myMy ShelfSpecsVisible.split(',').filter { it.isNotBlank() }.toMutableSet()
                                if (checked) selected.add(key) else selected.remove(key)
                                vm.updateSettings { it.copy(myMy ShelfSpecsVisible = selected.joinToString(",")) }
                            },
                        )
                    }
                }

                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
        }
    }
}
