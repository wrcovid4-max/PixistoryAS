package com.pixistory.ui.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixistory.data.model.DeviceEntity
import com.pixistory.data.model.DeviceStatus
import com.pixistory.data.model.statusEnum
import com.pixistory.data.model.typeEnum
import com.pixistory.ui.AppViewModel
import com.pixistory.ui.common.DeviceAvatar
import java.time.Instant
import java.time.ZoneId

@Composable
fun MyShelfScreen(
    vm: AppViewModel,
    onOpenDevice: (String, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val all by vm.devices.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val owned = remember(all) { all.filter { it.statusEnum == DeviceStatus.OWNED } }
    val shelfDevices = remember(all, settings.shelfSortMode) {
        if (settings.shelfSortMode == "status") all.filter { it.statusEnum != DeviceStatus.WISHLIST } else owned
    }
    val visible = remember(shelfDevices, settings.shelfVisibleDeviceIds) {
        if (settings.shelfVisibleDeviceIds == "*") shelfDevices
        else shelfDevices.filter { it.id in settings.shelfVisibleDeviceIds.split(',') }
    }
    var showCollection by remember { mutableStateOf(false) }
    val specs = remember(settings.shelfSpecsVisible) { settings.shelfSpecsVisible.split(',').toSet() }
    val sortedGroups = remember(visible, settings.shelfSortMode) {
        when (settings.shelfSortMode) {
            "category" -> visible.groupBy { it.typeEnum.label }.toSortedMap()
            "status" -> visible.groupBy { if (it.statusEnum == DeviceStatus.OWNED) "Active" else "Archived" }.toSortedMap()
            else -> visible.groupBy { device ->
                (device.purchaseDate ?: device.createdAt).let {
                    Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).year.toString()
                }
            }.toSortedMap(compareByDescending { it })
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("My Shelf", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { showCollection = true }) {
                Text("#${owned.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Shelf Settings")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close My Shelf")
            }
        }
        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No visible owned devices. Adjust Shelf Settings to show devices.")
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                sortedGroups.forEach { (heading, devices) ->
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(heading, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(12.dp))
                        HorizontalDivider(Modifier.weight(1f), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(settings.shelfColumns.coerceIn(1, 5)),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 1200.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(devices, key = { it.id }) { device ->
                            ShelfDeviceTile(
                                device = device,
                                vm = vm,
                                specs = specs,
                                displayMode = settings.shelfDisplayMode,
                                onClick = { onOpenDevice(device.id, false) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCollection) {
        AlertDialog(
            onDismissRequest = { showCollection = false },
            title = { Text("Your collection · #${owned.size}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    owned.groupBy { it.typeEnum.label }.toSortedMap().forEach { (category, items) ->
                        Text(category, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        items.sortedBy { it.name }.forEach { device ->
                            Text("• ${device.name.ifBlank { device.model }}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (owned.isEmpty()) Text("No owned devices yet.")
                }
            },
            confirmButton = { TextButton(onClick = { showCollection = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun ShelfDeviceTile(
    device: DeviceEntity,
    vm: AppViewModel,
    specs: Set<String>,
    displayMode: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (displayMode == "emoji") {
                    Text(
                        when (device.typeEnum.name) {
                            "PHONE" -> "📱"
                            "FOLDABLE" -> "📖"
                            "TABLET" -> "▣"
                            "WATCH" -> "⌚"
                            "EARBUDS" -> "🎧"
                            "LAPTOP" -> "💻"
                            "CAMERA" -> "📷"
                            "TV" -> "📺"
                            else -> "📦"
                        },
                        style = MaterialTheme.typography.displayMedium,
                    )
                } else {
                    DeviceAvatar(device, vm.container.files, 92.dp)
                }
            }
            Text(device.name.ifBlank { device.model }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2)
            val lines = buildList {
                if ("model" in specs && device.model.isNotBlank() && device.model != device.name) add(device.model)
                if ("storage" in specs && device.storageGb != null) add("${device.storageGb} GB storage")
                if ("ram" in specs && device.ramGb != null) add("${device.ramGb} GB RAM")
                if ("year" in specs) {
                    val year = (device.purchaseDate ?: device.createdAt).let {
                        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).year
                    }
                    add("Added $year")
                }
            }.take(3)
            lines.forEach { line ->
                Text("• $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
