package com.music.spotui.ui.components

/*
 * ECLIPSE X ULTRA seek bar: a waveform whose played part glows in a purple-to-cyan gradient, with a
 * glowing thumb that springs bigger while dragged and light haptic ticks while scrubbing.
 *
 * Same contract as the Spotify-style bar it replaces ([com.music.spotui.ui.screens.SpotifySeekBar]):
 * progress is read in the draw phase only, so playback ticks never recompose the player. Every
 * animation is skipped in Astral's battery saver. Added for the ECLIPSE X ULTRA build (GPL-3.0).
 */

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.myspoti.engine.R
import app.myspoti.power.EnergySettings
import com.music.spotui.audio.TrackAudioSync
import com.music.spotui.ui.theme.AppAccent
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val EclipseCyan = Color(0xFF22D3EE)
private const val BAR_COUNT = 56

/**
 * @param fraction playback progress 0..1, read while drawing.
 * @param onDrag called with the new fraction while the finger is down (and for a tap).
 * @param onRelease called when the finger lifts or the gesture is cancelled.
 * @param energy 0..1 loudness of the playing track, read while drawing (0 = calm).
 */
@Composable
fun EclipseSeekBar(
    fraction: () -> Float,
    onDrag: (Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
    energy: () -> Float = { 0f },
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var pressed by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val accent = AppAccent
    val seekDescription = stringResource(R.string.playback_seek_description)
    val saver = EnergySettings.state.collectAsStateWithLifecycle().value.policy.saverEnabled
    // Drives the shimmer; nothing ticks (and nothing is redrawn for it) in battery saver.
    val clock = rememberFrameClock(running = !saver, fps = 24)
    val thumbScale by animateFloatAsState(
        targetValue = if (pressed) 1.7f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "eclipseThumb",
    )
    val semanticProgress = remember(fraction) {
        derivedStateOf {
            val value = fraction()
            if (value.isFinite()) (value.coerceIn(0f, 1f) * 100f).roundToInt() / 100f else 0f
        }
    }
    var lastTick by remember { mutableFloatStateOf(-1f) }

    Canvas(
        modifier = modifier
            .height(28.dp)
            .graphicsLayer()
            .semantics {
                contentDescription = seekDescription
                progressBarRangeInfo = ProgressBarRangeInfo(semanticProgress.value, 0f..1f)
                setProgress { requested ->
                    if (!requested.isFinite()) return@setProgress false
                    onDrag(requested.coerceIn(0f, 1f))
                    onRelease()
                    true
                }
            }
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { o -> onDrag((o.x / widthPx).coerceIn(0f, 1f)); onRelease() }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o ->
                        pressed = true
                        onDrag((o.x / widthPx).coerceIn(0f, 1f))
                    },
                    onDragEnd = { pressed = false; lastTick = -1f; onRelease() },
                    onDragCancel = { pressed = false; lastTick = -1f; onRelease() },
                ) { change, _ ->
                    change.consume()
                    val f = (change.position.x / widthPx).coerceIn(0f, 1f)
                    onDrag(f)
                    // A light tick every 2.5% of the track.
                    val tick = (f * 40f).toInt().toFloat()
                    if (tick != lastTick) {
                        lastTick = tick
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            },
    ) {
        val t = clock.value / 1_000_000_000f // seconds; reading it here redraws only this canvas
        val e = if (saver) 0f else energy().coerceIn(0f, 1f)
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val f = fraction().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
        val x = w * f
        val step = w / BAR_COUNT
        val stroke = (step * 0.52f).coerceAtLeast(2.dp.toPx())
        val gradient = Brush.horizontalGradient(listOf(accent, EclipseCyan), startX = 0f, endX = w.coerceAtLeast(1f))
        val idle = Color.White.copy(alpha = 0.22f)
        for (i in 0 until BAR_COUNT) {
            val bx = i * step + step / 2f
            // A fixed, song-independent silhouette (no per-song waveform data exists) that breathes
            // with the track's loudness.
            val shape = 0.38f + 0.5f * abs(sin(i * 0.37f) * sin(i * 0.11f + 1f))
            val breathe = 1f + e * 0.35f * sin(t * 6f + i * 0.45f)
            val bh = (shape * breathe).coerceIn(0.12f, 1f) * h * 0.78f
            val played = bx <= x
            if (played) {
                drawLine(accent.copy(alpha = 0.28f), Offset(bx, cy - bh / 2f), Offset(bx, cy + bh / 2f), stroke * 2.2f, StrokeCap.Round)
                drawLine(gradient, Offset(bx, cy - bh / 2f), Offset(bx, cy + bh / 2f), stroke, StrokeCap.Round)
            } else {
                drawLine(idle, Offset(bx, cy - bh / 2f), Offset(bx, cy + bh / 2f), stroke, StrokeCap.Round)
            }
        }
        val r = 5.dp.toPx() * thumbScale
        drawCircle(
            Brush.radialGradient(listOf(accent.copy(alpha = 0.6f), Color.Transparent), center = Offset(x, cy), radius = r * 3.2f),
            radius = r * 3.2f,
            center = Offset(x, cy),
        )
        drawCircle(Color.White, radius = r, center = Offset(x, cy))
        drawCircle(accent, radius = r * 0.5f, center = Offset(x, cy))
    }
}

/** Loudness of the playing track at the music-video/engine position, 0 when Astral holds no analysis for it. */
internal fun currentTrackEnergy(): Float =
    TrackAudioSync.peekMotion(com.music.spotui.video.MusicVideoController.position())?.energy ?: 0f
