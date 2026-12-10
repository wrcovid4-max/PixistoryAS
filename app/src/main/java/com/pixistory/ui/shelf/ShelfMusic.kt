package com.pixistory.ui.shelf

import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Background music for one shelf. It plays only while [enabled] and the app is on screen, and it is fully released
 * when either stops being true, so two shelves can never play at the same time.
 *
 * The Animated Shelf passes `enabled = !showMyShelf`, because My Shelf is drawn on top of it while the Animated Shelf
 * stays composed underneath. Without that, both songs played together.
 */
@Composable
fun ShelfMusic(uri: String, enabled: Boolean) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(uri, enabled, lifecycleOwner) {
        var player: MediaPlayer? = null

        fun stopAndRelease() {
            val current = player
            player = null
            if (current != null) {
                runCatching { current.setOnPreparedListener(null) }
                runCatching { current.setOnErrorListener(null) }
                runCatching { current.release() }
            }
        }

        fun startIfNeeded() {
            if (!enabled || uri.isBlank() || player != null) return
            runCatching {
                val p = MediaPlayer()
                player = p
                p.setDataSource(context, Uri.parse(uri))
                p.isLooping = true
                p.setOnPreparedListener { prepared ->
                    if (player === prepared && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        runCatching { prepared.start() }
                    } else {
                        stopAndRelease()
                    }
                }
                p.setOnErrorListener { failed, _, _ ->
                    if (player === failed) stopAndRelease()
                    true
                }
                p.prepareAsync()
            }.onFailure { stopAndRelease() }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> startIfNeeded()
                Lifecycle.Event.ON_STOP -> stopAndRelease()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) startIfNeeded()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopAndRelease()
        }
    }
}
