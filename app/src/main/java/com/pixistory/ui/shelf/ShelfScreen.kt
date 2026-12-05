@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.pixistory.ui.shelf

import android.content.Context
import android.media.MediaPlayer
import android.graphics.BitmapFactory
import android.net.Uri
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixistory.R
import com.pixistory.data.model.DeviceEntity
import com.pixistory.data.model.DeviceStatus
import com.pixistory.data.model.statusEnum
import com.pixistory.data.model.typeEnum
import com.pixistory.ui.AppViewModel
import com.pixistory.ui.common.*
import com.pixistory.util.AndroidVersions
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs

private const val FACE_SUMMARY = 0
private const val FACE_DETAILS = 1
private const val FACE_SPECS = 2
private const val FACE_STORY = 3
private const val FACE_OWNERSHIP = 4

/**
 * Shelf mode: a glowing night-stand display. A big clock and a swipeable stack of glass cards, one per
 * device you own. Each card shows its device, then animates into its details, tech specs or backstory (picked
 * at random) for a few seconds, and then the shelf moves on to the next device with a tiny wobble. Tap the
 * card or its icon to open the device. The card can take the device's colour (a setting). The screen stays on.
 * On a half-folded Pixel Fold (tabletop posture) the clock and card sit above the hinge and the controls below.
 */
@Composable
fun ShelfScreen(vm: AppViewModel, fold: FoldState, onOpenDevice: (String, Boolean) -> Unit, onClose: () -> Unit, onOpenSettings: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val all by vm.devices.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val devices = remember(all, settings.shelfVisibleDeviceIds) {
        val visibleIds = if (settings.shelfVisibleDeviceIds == "*") null
            else settings.shelfVisibleDeviceIds.split(',').filter { it.isNotBlank() }.toSet()
        all.filter { it.statusEnum == DeviceStatus.OWNED && (visibleIds == null || it.id in visibleIds) }
    }
    val cycleMs = (settings.shelfCycleSeconds.coerceIn(4, 20) * 1000)
    val shelfFont = when (settings.shelfFont) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        "cursive" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }
    val shelfTextColor = remember(settings.shelfFontColor) {
        runCatching { Color(android.graphics.Color.parseColor(settings.shelfFontColor)) }.getOrDefault(Color.White)
    }
    val customBackground = remember(settings.shelfBackgroundUri) {
        runCatching {
            settings.shelfBackgroundUri.takeIf { it.isNotBlank() }?.let { uri ->
                context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
            }
        }.getOrNull()
    }
    // Shelf music is foreground-only. The composable can remain in composition while
    // the Activity is backgrounded, so tie the player to the Activity lifecycle.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(settings.shelfMusicUri, lifecycleOwner) {
        var player: MediaPlayer? = null

        fun stopAndReleasePlayer() {
            val current = player
            player = null
            if (current != null) {
                runCatching { current.setOnPreparedListener(null) }
                runCatching { current.setOnErrorListener(null) }
                runCatching { current.release() }
            }
        }

        fun startPlayerIfNeeded() {
            if (settings.shelfMusicUri.isBlank() || player != null) return
            runCatching {
                val newPlayer = MediaPlayer()
                player = newPlayer
                newPlayer.setDataSource(context, Uri.parse(settings.shelfMusicUri))
                newPlayer.isLooping = true
                newPlayer.setOnPreparedListener { prepared ->
                    if (player === prepared && lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
                        runCatching { prepared.start() }
                    } else {
                        stopAndReleasePlayer()
                    }
                }
                newPlayer.setOnErrorListener { failed, _, _ ->
                    if (player === failed) stopAndReleasePlayer()
                    true
                }
                newPlayer.prepareAsync()
            }.onFailure {
                stopAndReleasePlayer()
            }
        }

        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> startPlayerIfNeeded()
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> stopAndReleasePlayer()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
            startPlayerIfNeeded()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopAndReleasePlayer()
        }
    }
    val pager = rememberPagerState(pageCount = { devices.size })
    var playing by remember { mutableStateOf(true) }
    var showMyShelf by remember { mutableStateOf(false) }
    BackHandler(enabled = showMyShelf) {
        showMyShelf = false
        scope.launch { pager.scrollToPage(0) }
    }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    var face by remember { mutableIntStateOf(FACE_SUMMARY) }
    val wobble = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    val animationsOff = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val knowledge = vm.container.knowledge

    LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); delay(15_000) } }

    // Tapping a card: it grows towards you while the shelf dissolves into the app, then the device page opens
    // (straight to its Backstory if the Backstory face was showing).
    var openingId by remember { mutableStateOf<String?>(null) }
    var openingStory by remember { mutableStateOf(false) }
    val openAnim = remember { Animatable(0f) }
    LaunchedEffect(openingId) {
        val id = openingId ?: return@LaunchedEffect
        openAnim.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
        onOpenDevice(id, openingStory)
    }

    // Each device: show it, animate into one random face for a few seconds, then move on to the next device.
    // The thin bar under the clock counts the cycle down. Keyed on the *settled* page, so a scroll that is
    // still moving is never cancelled half way.
    LaunchedEffect(pager.settledPage, playing, devices.size, settings.shelfShowMyShelf, settings.shelfMyShelfSeconds) {
        face = FACE_SUMMARY
        progress.snapTo(0f)
        if (devices.isEmpty()) return@LaunchedEffect
        coroutineScope {
            if (!animationsOff) launch { for (t in listOf(2.4f, -2.0f, 1.3f, -0.7f, 0f)) wobble.animateTo(t, tween(110)) }
            if (!playing) return@coroutineScope
            launch { progress.animateTo(1f, tween(cycleMs, easing = LinearEasing)) }
            delay(1600)
            val d = devices.getOrNull(pager.settledPage)
            if (d != null) {
                val known = knowledge.match(d.name, d.model)
                val options = buildList {
                    add(FACE_DETAILS)
                    add(FACE_OWNERSHIP)
                    if (known != null) { add(FACE_SPECS); add(FACE_STORY) }
                }
                face = options.random()
            }
            delay((cycleMs - 1600).toLong())
        }
        if (playing && settings.shelfShowMyShelf && pager.settledPage == devices.lastIndex) {
            showMyShelf = true
            delay(settings.shelfMyShelfSeconds.coerceIn(1, 30) * 1000L)
            showMyShelf = false
            pager.scrollToPage(0)
        } else if (playing && devices.size > 1) {
            pager.animateScrollToPage((pager.settledPage + 1) % devices.size)
        }
    }
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                tiltX = tiltX * 0.92f + (-e.values[0]) * 0.08f
                tiltY = tiltY * 0.92f + e.values[1] * 0.08f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (!animationsOff && sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    val current = devices.getOrNull(pager.currentPage)
    val deviceColor = parseColorOrNull(current?.colorHex.orEmpty())
    val glow by animateColorAsState(deviceColor ?: Color(0xFF4F8DF7), label = "glow")

    Box(
        Modifier
            .fillMaxSize()
            .background(when (settings.shelfBackground) {
                "ocean" -> Brush.verticalGradient(listOf(Color(0xFF031B2D), Color(0xFF075985), Color(0xFF082F49)))
                "forest" -> Brush.verticalGradient(listOf(Color(0xFF071B12), Color(0xFF14532D), Color(0xFF052E16)))
                "sunset" -> Brush.verticalGradient(listOf(Color(0xFF3B1028), Color(0xFF9A3412), Color(0xFF431407)))
                "plain" -> Brush.verticalGradient(listOf(Color(0xFF171717), Color(0xFF262626)))
                else -> Brush.verticalGradient(listOf(Color(0xFF060B16), Color(0xFF111F45), Color(0xFF291A50)))
            })
            .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.40f), Color.Transparent), radius = 1100f))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        if (customBackground != null) {
            Image(customBackground.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
        }
        if (devices.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(stringResource(R.string.shelf_empty), color = Color.White, textAlign = TextAlign.Center, fontSize = 18.sp)
                Spacer(Modifier.height(20.dp))
                FilledTonalButton(onClick = onClose) { Text(stringResource(R.string.cancel)) }
            }
            return@Box
        }

        val clock: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ClockBlock(now, devices.size, compact = fold.isTabletop, fontFamily = shelfFont, fontSize = settings.shelfFontSize.sp, fontColor = shelfTextColor)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress.value },
                    modifier = Modifier.fillMaxWidth(0.4f).height(3.dp),
                    color = glow,
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
                if (devices.size < 2) {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.shelf_need_more), color = Color(0xFF8FA2BF), fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        }
        val pagerBlock: @Composable (Modifier) -> Unit = { mod ->
            HorizontalPager(
                state = pager,
                modifier = mod,
                contentPadding = PaddingValues(horizontal = if (fold.isWide) 120.dp else 32.dp),
                pageSpacing = 16.dp,
            ) { page ->
                val offset = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                val isCurrent = page == pager.currentPage
                GlassCard(
                    device = devices[page],
                    vm = vm,
                    face = if (isCurrent) face else FACE_SUMMARY,
                    tint = if (settings.shelfMatchColor) parseColorOrNull(devices[page].colorHex) else null,
                    fontFamily = shelfFont,
                    fontSize = settings.shelfFontSize.sp,
                    fontColor = shelfTextColor,
                    onOpen = {
                        if (openingId == null) {
                            openingStory = isCurrent && face == FACE_STORY
                            openingId = devices[page].id
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val open = if (isCurrent) openAnim.value else 0f
                            val scale = (1f - 0.12f * offset) * (1f + 0.16f * open)
                            scaleX = scale; scaleY = scale; alpha = 1f - 0.45f * offset
                            translationX = tiltX * 5f; translationY = tiltY * 5f
                            rotationZ = if (isCurrent) wobble.value else 0f
                        },
                )
            }
        }
        val shelf: @Composable () -> Unit = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    ShelfRow(devices, pager.currentPage, glow, vm) { i -> scope.launch { pager.animateScrollToPage(i) } }
                }
                IconButton(
                    onClick = { showMyShelf = true },
                    modifier = Modifier.size(52.dp),
                ) {
                    GoogleGLogo(Modifier.size(32.dp))
                }
            }
        }
        val controls: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundButton(Icons.AutoMirrored.Filled.NavigateBefore, stringResource(R.string.shelf_prev)) {
                    scope.launch { pager.animateScrollToPage((pager.currentPage - 1 + devices.size) % devices.size) }
                }
                RoundButton(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, stringResource(if (playing) R.string.shelf_pause else R.string.shelf_play), big = true) { playing = !playing }
                RoundButton(Icons.AutoMirrored.Filled.NavigateNext, stringResource(R.string.shelf_next)) {
                    scope.launch { pager.animateScrollToPage((pager.currentPage + 1) % devices.size) }
                }
            }
        }

        if (fold.isTabletop && fold.hinge != null) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    clock()
                    pagerBlock(Modifier.weight(1f).fillMaxWidth())
                }
                Column(Modifier.weight(1f).fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                    shelf()
                    controls()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, stringResource(R.string.cancel), tint = Color.White.copy(alpha = 0.8f)) }
                }
                clock()
                pagerBlock(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp))
                shelf()
                Spacer(Modifier.height(12.dp))
                controls()
            }
        }
        if (showMyShelf) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                MyShelfScreen(
                    vm = vm,
                    onOpenDevice = { id, story -> showMyShelf = false; onOpenDevice(id, story) },
                    onClose = { showMyShelf = false; scope.launch { pager.scrollToPage(0) } },
                )
            }
        }
        if (openAnim.value > 0f) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = openAnim.value)))
        }
        if (fold.isTabletop) {
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(Icons.Filled.Close, stringResource(R.string.cancel), tint = Color.White.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun ClockBlock(now: LocalDateTime, count: Int, compact: Boolean, fontFamily: FontFamily, fontSize: androidx.compose.ui.unit.TextUnit, fontColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            now.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
            color = fontColor, fontFamily = fontFamily,
            fontSize = fontSize * (if (compact) 52f / 24f else 72f / 24f),
            fontWeight = FontWeight.Light,
        )
        Text(
            now.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
            color = fontColor.copy(alpha = 0.82f),
            fontFamily = fontFamily,
            fontSize = fontSize * (15f / 24f),
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.shelf_count, count), color = Color(0xFF8FA2BF), fontSize = 12.sp)
    }
}

/** The whole card is tappable (opens the device). Its content animates between the summary and one other face. */
@Composable
private fun GlassCard(device: DeviceEntity, vm: AppViewModel, face: Int, tint: Color?, fontFamily: FontFamily, fontSize: androidx.compose.ui.unit.TextUnit, fontColor: Color, onOpen: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(36.dp)
    val lang = currentLang()
    val fill = if (tint != null) Brush.linearGradient(listOf(tint.copy(alpha = 0.50f), tint.copy(alpha = 0.16f)))
    else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f)))
    val edge = tint?.copy(alpha = 0.65f) ?: Color.White.copy(alpha = 0.20f)
    val known = remember(device.name, device.model) { vm.container.knowledge.match(device.name, device.model) }
    // The card has a fixed size (it fills its pager page), but some faces — Ownership with a price,
    // group and notes especially — are taller than it. The content therefore scrolls instead of being
    // clipped, stays centred when it is shorter than the card, and the avatar shrinks on the detail
    // faces so the common case fits without scrolling.
    BoxWithConstraints(
        modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, edge, shape)
            .clickable(onClick = onOpen),
    ) {
    val cardHeight = maxHeight
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .heightIn(min = cardHeight)
            .padding(22.dp)
            .animateContentSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        DeviceAvatar(device, vm.container.files, if (face == FACE_SUMMARY) 150.dp else 64.dp, Modifier.clickable(onClick = onOpen))
        Spacer(Modifier.height(14.dp))
        Text(device.name.ifBlank { device.model }, color = fontColor, fontSize = fontSize, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        AnimatedContent(
            targetState = face,
            transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(250)) },
            label = "shelf-face",
        ) { f ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (f) {
                    FACE_DETAILS -> {
                        FaceTitle(stringResource(R.string.section_details), fontFamily, fontColor)
                        val rows = listOfNotNull(
                            device.model.takeIf { it.isNotBlank() && it != device.name },
                            device.typeEnum.text(),
                            if (device.apiLevel != null || device.androidVersion.isNotBlank()) AndroidVersions.label(device.apiLevel, device.androidVersion) else null,
                            device.releaseYear?.let { stringResource(R.string.f_released) + ": " + it },
                            device.securityPatch.takeIf { it.isNotBlank() }?.let { stringResource(R.string.f_patch) + ": " + it },
                            listOfNotNull(device.storageGb?.let { "$it GB" }, device.ramGb?.let { "$it GB RAM" }).joinToString(" • ").takeIf { it.isNotBlank() },
                            device.colorName.takeIf { it.isNotBlank() },
                        )
                        rows.take(6).forEach { FaceLine(it, fontFamily, fontColor, fontSize) }
                    }
                    FACE_OWNERSHIP -> {
                        FaceTitle(stringResource(R.string.shelf_ownership), fontFamily, fontColor)
                        val days = ((System.currentTimeMillis() - device.createdAt) / 86_400_000L).toInt().coerceAtLeast(0)
                        FaceLine(stringResource(R.string.shelf_added, com.pixistory.util.formatDate(device.createdAt)), fontFamily, fontColor, fontSize)
                        FaceLine(stringResource(R.string.shelf_owned_days, days), fontFamily, fontColor, fontSize)
                        device.price?.let { FaceLine(stringResource(R.string.f_price) + ": " + com.pixistory.util.formatMoney(it, device.currency), fontFamily, fontColor, fontSize) }
                        device.groupName.takeIf { it.isNotBlank() }?.let { FaceLine(it, fontFamily, fontColor, fontSize) }
                        device.notes.takeIf { it.isNotBlank() }?.let { FaceLine(it.take(90), fontFamily, fontColor, fontSize) }
                    }
                    FACE_SPECS -> {
                        FaceTitle(stringResource(R.string.pixel_specs), fontFamily, fontColor)
                        known?.specs?.entries?.take(5)?.forEach { (k, v) -> FaceLine("${specLabel(k)}: $v", fontFamily, fontColor, fontSize) }
                    }
                    FACE_STORY -> {
                        FaceTitle(stringResource(R.string.shelf_story), fontFamily, fontColor)
                        val story = known?.let { vm.container.knowledge.gen(it.gen)?.history?.get(lang) }.orEmpty()
                        Text(firstSentences(story, 330), color = fontColor.copy(alpha = 0.92f), fontSize = fontSize, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 9, overflow = TextOverflow.Ellipsis)
                    }
                    else -> {
                        val sub = listOfNotNull(
                            device.typeEnum.text(),
                            if (device.apiLevel != null || device.androidVersion.isNotBlank()) AndroidVersions.label(device.apiLevel, device.androidVersion) else null,
                            device.releaseYear?.toString(),
                        ).joinToString("  •  ")
                        Text(sub, color = Color(0xFFC9D5EA), fontSize = 15.sp, textAlign = TextAlign.Center)
                        if (device.securityPatch.isNotBlank()) PatchChip(device.securityPatch)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun FaceTitle(text: String, fontFamily: FontFamily, fontColor: Color) {
    Text(
        text.uppercase(),
        color = fontColor.copy(alpha = 0.75f),
        fontSize = 12.sp,
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
    )
}

@Composable
private fun FaceLine(text: String, fontFamily: FontFamily, fontColor: Color, fontSize: androidx.compose.ui.unit.TextUnit) {
    Text(
        text,
        color = fontColor.copy(alpha = 0.95f),
        fontSize = fontSize,
        fontFamily = fontFamily,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun specLabel(key: String): String = stringResource(
    when (key) {
        "chip" -> R.string.spec_chip
        "ram" -> R.string.f_ram
        "storage" -> R.string.f_storage
        "display" -> R.string.spec_display
        "battery" -> R.string.spec_battery
        "camera" -> R.string.spec_camera
        "protection" -> R.string.spec_protection
        "os" -> R.string.spec_os
        "ports" -> R.string.spec_ports
        else -> R.string.spec_price
    },
)

private fun firstSentences(text: String, max: Int): String {
    if (text.length <= max) return text
    val cut = text.take(max)
    val end = cut.lastIndexOfAny(charArrayOf('.', '۔'))
    return if (end > 60) cut.substring(0, end + 1) else cut.trimEnd() + "…"
}

@Composable
private fun ShelfRow(devices: List<DeviceEntity>, selected: Int, glow: Color, vm: AppViewModel, onPick: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            itemsIndexed(devices) { i, d ->
                val on = i == selected
                Box(
                    Modifier
                        .size(if (on) 64.dp else 52.dp)
                        .then(if (on) Modifier.border(2.dp, glow, RoundedCornerShape(18.dp)) else Modifier)
                        .clickable { onPick(i) },
                    contentAlignment = Alignment.Center,
                ) { DeviceAvatar(d, vm.container.files, if (on) 60.dp else 48.dp) }
            }
        }
        Box(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth(0.9f)
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Brush.horizontalGradient(listOf(Color.Transparent, glow.copy(alpha = 0.9f), Color.Transparent))),
        )
    }
}

@Composable
private fun GoogleGLogo(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(width = size.minDimension * 0.19f, cap = StrokeCap.Round)
        val inset = stroke.width / 2f
        val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width)
        val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
        drawArc(Color(0xFFEA4335), -45f, 90f, false, topLeft, arcSize, style = stroke)
        drawArc(Color(0xFFFBBC05), 45f, 90f, false, topLeft, arcSize, style = stroke)
        drawArc(Color(0xFF34A853), 135f, 90f, false, topLeft, arcSize, style = stroke)
        drawArc(Color(0xFF4285F4), 225f, 90f, false, topLeft, arcSize, style = stroke)
        drawLine(
            color = Color(0xFF4285F4),
            start = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.50f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.96f, size.height * 0.50f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Butt,
        )
    }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, big: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .size(if (big) 64.dp else 52.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (big) 0.22f else 0.12f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = Color.White, modifier = Modifier.size(if (big) 32.dp else 26.dp)) }
}
