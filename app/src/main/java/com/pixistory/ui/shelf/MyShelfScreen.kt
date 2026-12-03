package com.pixistory.ui.shelf

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixistory.data.model.DeviceEntity
import com.pixistory.data.model.DeviceStatus
import com.pixistory.data.model.statusEnum
import com.pixistory.data.model.typeEnum
import com.pixistory.ui.AppViewModel
import com.pixistory.ui.settings.MyShelfSettingsScreen
import com.pixistory.ui.common.DeviceAvatar
import java.time.Instant
import java.time.ZoneId

@Composable
fun MyShelfScreen(
    vm: AppViewModel,
    onOpenDevice: (String, Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val all by vm.devices.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val owned = remember(all) { all.filter { it.statusEnum == DeviceStatus.OWNED } }
    val shelfFont = when (settings.myShelfFont) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        "cursive" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }
    val shelfTextColor = remember(settings.myShelfFontColor) {
        runCatching { Color(android.graphics.Color.parseColor(settings.myShelfFontColor)) }.getOrDefault(Color.White)
    }
    val customBackground = remember(settings.myShelfBackgroundUri) {
        runCatching { settings.myShelfBackgroundUri.takeIf { it.isNotBlank() }?.let { uri -> context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) } } }.getOrNull()
    }
    val backgroundColor = when (settings.myShelfBackground) {
        "ocean" -> Color(0xFF075985)
        "forest" -> Color(0xFF14532D)
        "sunset" -> Color(0xFF9A3412)
        "plain" -> Color(0xFF262626)
        else -> Color(0xFF111F45)
    }
    DisposableEffect(settings.myShelfMusicUri) {
        var player: MediaPlayer? = null
        if (settings.myShelfMusicUri.isNotBlank()) runCatching {
            player = MediaPlayer().apply {
                setDataSource(context, Uri.parse(settings.myShelfMusicUri))
                isLooping = true
                setOnPreparedListener { it.start() }
                prepareAsync()
            }
        }
        onDispose { runCatching { player?.stop() }; player?.release() }
    }
    val shelfDevices = remember(all, settings.myShelfSortMode) {
        if (settings.myShelfSortMode == "status") all.filter { it.statusEnum != DeviceStatus.WISHLIST } else owned
    }
    val visible = remember(shelfDevices, settings.myShelfVisibleDeviceIds) {
        if (settings.myShelfVisibleDeviceIds == "*") shelfDevices
        else shelfDevices.filter { it.id in settings.myShelfVisibleDeviceIds.split(',') }
    }
    var showCollection by remember { mutableStateOf(false) }
    var showMyShelfSettings by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = showMyShelfSettings) { showMyShelfSettings = false }
    val specs = remember(settings.myShelfSpecsVisible) { settings.myShelfSpecsVisible.split(',').toSet() }
    val sortedGroups = remember(visible, settings.myShelfSortMode) {
        when (settings.myShelfSortMode) {
            "category" -> visible.groupBy { it.typeEnum.label }.toSortedMap()
            "status" -> visible.groupBy { if (it.statusEnum == DeviceStatus.OWNED) "Active" else "Archived" }.toSortedMap()
            else -> visible.groupBy { device ->
                (device.purchaseDate ?: device.createdAt).let {
                    Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).year.toString()
                }
            }.toSortedMap(compareByDescending { it })
        }
    }

    if (showMyShelfSettings) {
        MyShelfSettingsScreen(vm = vm, onClose = { showMyShelfSettings = false })
    } else Box(Modifier.fillMaxSize().background(backgroundColor)) {
        if (customBackground != null) Image(customBackground.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("My Shelf", style = MaterialTheme.typography.headlineMedium.copy(fontFamily = shelfFont, fontSize = settings.myShelfFontSize.sp, color = shelfTextColor), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { showCollection = true }) {
                Text("#${owned.size}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = shelfFont, fontSize = (settings.myShelfFontSize * 0.7f).sp, color = shelfTextColor), fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { showMyShelfSettings = true }) {
                Icon(Icons.Filled.Settings, contentDescription = "My Shelf Settings")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close My Shelf")
            }
        }
        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No visible owned devices. Adjust My Shelf Settings to show devices.")
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                sortedGroups.forEach { (heading, devices) ->
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(heading, style = MaterialTheme.typography.titleLarge.copy(fontFamily = shelfFont, fontSize = (settings.myShelfFontSize * 0.9f).sp, color = shelfTextColor), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(12.dp))
                        HorizontalDivider(Modifier.weight(1f), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(settings.myShelfColumns.coerceIn(1, 5)),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 1200.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(devices, key = { it.id }) { device ->
                            ShelfDeviceTile(
                                device = device,
                                vm = vm,
                                specs = specs,
                                displayMode = settings.myShelfDisplayMode,
                                fontFamily = shelfFont,
                                fontSize = settings.myShelfFontSize,
                                fontColor = shelfTextColor,
                                tint = settings.myShelfMatchColor,
                                onClick = { onOpenDevice(device.id, false) },
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showCollection && !showMyShelfSettings) {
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
    fontFamily: FontFamily,
    fontSize: Int,
    fontColor: Color,
    tint: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (tint) {
                runCatching { Color(android.graphics.Color.parseColor(device.colorHex)).copy(alpha = 0.18f) }
                    .getOrDefault(Color.Transparent)
            } else Color.Transparent,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                    .background(Color.Transparent),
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
            Text(device.name.ifBlank { device.model }, style = MaterialTheme.typography.titleSmall.copy(fontFamily = fontFamily, fontSize = (fontSize * 0.62f).sp, color = fontColor), fontWeight = FontWeight.SemiBold, maxLines = 2)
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
                Text("• $line", style = MaterialTheme.typography.bodySmall.copy(fontFamily = fontFamily, fontSize = (fontSize * 0.48f).sp, color = fontColor.copy(alpha = 0.82f)), maxLines = 1)
            }
        }
    }
}
