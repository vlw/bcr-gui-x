package com.github.vlw.bcrgui.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.vlw.bcrgui.R
import com.github.vlw.bcrgui.data.model.AudioOutputMode
import com.github.vlw.bcrgui.data.model.Recording
import com.github.vlw.bcrgui.player.PlaybackState
import com.github.vlw.bcrgui.ui.util.Formatters
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin

object PlaybackSpeedScale {
    const val MIN_SPEED = 0.5f
    const val MAX_SPEED = 2.5f

    /**
     * All 0.1 steps in [0.5, 2.5] combined with 0.25 intermediates (0.75, 1.25, 1.75, 2.25).
     */
    val STOPS: List<Float> = listOf(
        0.5f, 0.6f, 0.7f, 0.75f, 0.8f, 0.9f,
        1.0f, 1.1f, 1.2f, 1.25f, 1.3f, 1.4f,
        1.5f, 1.6f, 1.7f, 1.75f, 1.8f, 1.9f,
        2.0f, 2.1f, 2.2f, 2.25f, 2.3f, 2.4f, 2.5f,
    )

    val QUARTER_INTERMEDIATES: Set<Int> = setOf(75, 125, 175, 225)
    val MAJOR_MARKS: List<Float> = listOf(0.5f, 1.0f, 1.5f, 2.0f, 2.5f)
    val QUICK_PRESETS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.25f, 2.5f)

    fun speedToFraction(speed: Float): Float =
        ((speed - MIN_SPEED) / (MAX_SPEED - MIN_SPEED)).coerceIn(0f, 1f)

    fun snapFromFraction(fraction: Float): Float {
        val raw = MIN_SPEED + fraction.coerceIn(0f, 1f) * (MAX_SPEED - MIN_SPEED)
        return snapToNearestStop(raw)
    }

    fun snapToNearestStop(rawSpeed: Float): Float {
        val clamped = rawSpeed.coerceIn(MIN_SPEED, MAX_SPEED)
        return STOPS.minBy { abs(it - clamped) }
    }

    fun stepByTenth(current: Float, direction: Int): Float {
        val scaled = current * 10f
        val nextTenths = if (direction > 0) {
            val f = floor(scaled + 0.001f)
            (f + 1f).toInt()
        } else {
            val c = ceil(scaled - 0.001f)
            (c - 1f).toInt()
        }
        return (nextTenths / 10f).coerceIn(MIN_SPEED, MAX_SPEED)
    }

    fun isSameSpeed(a: Float, b: Float): Boolean =
        round(a * 100f).toInt() == round(b * 100f).toInt()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressivePlayerSheet(
    recording: Recording,
    playbackState: PlaybackState,
    audioOutputMode: AudioOutputMode,
    seekStepSeconds: Int,
    canSkipPrev: Boolean,
    canSkipNext: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onAudioOutputModeChange: (AudioOutputMode) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionScheme = MaterialTheme.motionScheme

    var isSpeedPickerOpen by remember { mutableStateOf(false) }
    var isOutputPickerOpen by remember { mutableStateOf(false) }
    var isScrubbing by remember(recording.audioUri) { mutableStateOf(false) }
    var scrubFraction by remember(recording.audioUri) { mutableFloatStateOf(0f) }
    var pendingSeekTargetMs by remember(recording.audioUri) { mutableStateOf<Long?>(null) }
    var pendingSeekFraction by remember(recording.audioUri) { mutableFloatStateOf(0f) }

    val effectiveDurationMs = playbackState.durationMs.takeIf { it > 0L }
        ?: (recording.duration * 1000L)

    // Clear optimistic seek hold once ExoPlayer catches up (or after short safety timeout)
    LaunchedEffect(playbackState.positionMs, pendingSeekTargetMs) {
        val target = pendingSeekTargetMs ?: return@LaunchedEffect
        if (abs(playbackState.positionMs - target) <= 450L) {
            pendingSeekTargetMs = null
        }
    }
    LaunchedEffect(pendingSeekTargetMs) {
        if (pendingSeekTargetMs != null) {
            delay(450L)
            pendingSeekTargetMs = null
        }
    }

    val displayedFraction = when {
        isScrubbing -> scrubFraction
        pendingSeekTargetMs != null -> pendingSeekFraction
        else -> playbackState.progressFraction
    }
    val displayedPositionMs = when {
        isScrubbing -> (scrubFraction * effectiveDurationMs).toLong()
        pendingSeekTargetMs != null -> pendingSeekTargetMs!!
        else -> playbackState.positionMs
    }

    val playButtonCorner by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 18.dp else 30.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "playCorner",
    )

    val speedPillContainer by animateColorAsState(
        targetValue = if (isSpeedPickerOpen || !PlaybackSpeedScale.isSameSpeed(playbackState.playbackSpeed, 1.0f)) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "speedPillBg",
    )
    val speedPillContent by animateColorAsState(
        targetValue = if (isSpeedPickerOpen || !PlaybackSpeedScale.isSameSpeed(playbackState.playbackSpeed, 1.0f)) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "speedPillFg",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            // Header: caller title + utility chips + close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = recording.effectiveDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (playbackState.error != null) {
                        Text(
                            text = playbackState.error,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Speed pill (toggles custom expressive speed drawer)
                FilledTonalButton(
                    onClick = {
                        isSpeedPickerOpen = !isSpeedPickerOpen
                        if (isSpeedPickerOpen) isOutputPickerOpen = false
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = speedPillContainer,
                        contentColor = speedPillContent,
                    ),
                ) {
                    Text(
                        text = Formatters.formatSpeed(playbackState.playbackSpeed),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // 3-mode audio output selector trigger (Auto / Speaker / Earpiece)
                val outputIcon = when (audioOutputMode) {
                    AudioOutputMode.AUTO -> if (playbackState.isEarpieceActive) {
                        Icons.Rounded.Hearing
                    } else {
                        Icons.Rounded.Sensors
                    }
                    AudioOutputMode.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
                    AudioOutputMode.EARPIECE -> Icons.Rounded.Hearing
                }
                val outputHighlighted = isOutputPickerOpen || audioOutputMode != AudioOutputMode.AUTO
                FilledTonalIconButton(
                    onClick = {
                        isOutputPickerOpen = !isOutputPickerOpen
                        if (isOutputPickerOpen) isSpeedPickerOpen = false
                    },
                    modifier = Modifier.size(32.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (outputHighlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (outputHighlighted) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ),
                ) {
                    Icon(
                        imageVector = outputIcon,
                        contentDescription = stringResource(R.string.cd_earpiece),
                        modifier = Modifier.size(18.dp),
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Expandable Expressive Custom Speed Picker (0.5x..2.5x, 0.1 steps + 0.25 intermediates)
            AnimatedVisibility(
                visible = isSpeedPickerOpen,
                enter = expandVertically(animationSpec = motionScheme.defaultSpatialSpec()) + fadeIn(),
                exit = shrinkVertically(animationSpec = motionScheme.fastSpatialSpec()) + fadeOut(),
            ) {
                SpeedPickerPanel(
                    currentSpeed = playbackState.playbackSpeed,
                    onSpeedChange = onSpeedChange,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
            }

            // Expandable 3-way Audio Output Selector (Auto / Speaker / Earpiece)
            AnimatedVisibility(
                visible = isOutputPickerOpen,
                enter = expandVertically(animationSpec = motionScheme.defaultSpatialSpec()) + fadeIn(),
                exit = shrinkVertically(animationSpec = motionScheme.fastSpatialSpec()) + fadeOut(),
            ) {
                AudioOutputSelectorPanel(
                    selectedMode = audioOutputMode,
                    onSelectMode = { mode ->
                        onAudioOutputModeChange(mode)
                    },
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive Material 3 Expressive Wavy Media Seekbar (zero-lag AOSP Squiggly style)
            ExpressiveWavySeekBar(
                progress = displayedFraction,
                isPlaying = playbackState.isPlaying,
                isScrubbing = isScrubbing,
                onScrubStart = { fraction ->
                    pendingSeekTargetMs = null
                    isScrubbing = true
                    scrubFraction = fraction
                },
                onScrubMove = { fraction ->
                    scrubFraction = fraction
                },
                onScrubEnd = { fraction ->
                    if (effectiveDurationMs > 0L) {
                        val targetMs = (fraction * effectiveDurationMs).toLong()
                        pendingSeekFraction = fraction
                        pendingSeekTargetMs = targetMs
                        onSeekTo(targetMs)
                    }
                    isScrubbing = false
                },
                onScrubCancel = {
                    pendingSeekTargetMs = null
                    isScrubbing = false
                },
                modifier = Modifier.fillMaxWidth(),
            )

            // Tabular elapsed / total time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = Formatters.formatDurationMs(displayedPositionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = Formatters.formatDurationMs(effectiveDurationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Transport controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onSkipPrev,
                    enabled = canSkipPrev,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous),
                        modifier = Modifier.size(26.dp),
                    )
                }

                FilledTonalIconButton(
                    onClick = onRewind,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = "${stringResource(R.string.cd_rewind)} ${seekStepSeconds}s",
                        modifier = Modifier.size(22.dp),
                    )
                }

                // Morphing Expressive Play/Pause Button
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(width = 76.dp, height = 56.dp),
                    shape = RoundedCornerShape(playButtonCorner),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (playbackState.isPlaying) R.string.cd_pause else R.string.cd_play
                        ),
                        modifier = Modifier.size(30.dp),
                    )
                }

                FilledTonalIconButton(
                    onClick = onForward,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = "${stringResource(R.string.cd_forward)} ${seekStepSeconds}s",
                        modifier = Modifier.size(22.dp),
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    enabled = canSkipNext,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.cd_next),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AudioOutputSelectorPanel(
    selectedMode: AudioOutputMode,
    onSelectMode: (AudioOutputMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val motionScheme = MaterialTheme.motionScheme
    val options = listOf(
        Triple(AudioOutputMode.AUTO, Icons.Rounded.Sensors, R.string.output_auto),
        Triple(AudioOutputMode.SPEAKER, Icons.AutoMirrored.Rounded.VolumeUp, R.string.output_speaker),
        Triple(AudioOutputMode.EARPIECE, Icons.Rounded.Hearing, R.string.output_earpiece),
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (mode, icon, labelRes) ->
                val isSelected = mode == selectedMode
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "outputSegBg_${mode.key}",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "outputSegFg_${mode.key}",
                )

                Surface(
                    onClick = {
                        if (!isSelected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectMode(mode)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    color = bgColor,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveWavySeekBar(
    progress: Float,
    isPlaying: Boolean,
    isScrubbing: Boolean,
    onScrubStart: (Float) -> Unit,
    onScrubMove: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    onScrubCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionScheme = MaterialTheme.motionScheme

    val shouldWave = isPlaying && !isScrubbing
    val amplitudeFraction by animateFloatAsState(
        targetValue = if (shouldWave) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isScrubbing) 120 else 220,
            easing = FastOutSlowInEasing,
        ),
        label = "seekWaveAmplitude",
    )

    val thumbHeight by animateDpAsState(
        targetValue = if (isScrubbing) 26.dp else 20.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "seekThumbHeight",
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (isScrubbing) 5.dp else 4.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "seekThumbWidth",
    )

    var phaseRad by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shouldWave, amplitudeFraction > 0.005f) {
        if (!shouldWave && amplitudeFraction <= 0.005f) return@LaunchedEffect
        var lastNanos = 0L
        while (shouldWave || amplitudeFraction > 0.005f) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    // Smooth ~1.5 wave cycles/sec
                    phaseRad = (phaseRad + dtSec * (2f * PI.toFloat() * 1.5f)) % (2f * PI.toFloat())
                }
                lastNanos = now
            }
        }
    }

    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val wavePath = remember { Path() }
    var widthPx by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = modifier
            .height(36.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val padPx = 6.dp.toPx()
                    fun xToFraction(x: Float): Float {
                        val usable = (widthPx - padPx * 2f).coerceAtLeast(1f)
                        return ((x - padPx) / usable).coerceIn(0f, 1f)
                    }

                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var latestFraction = xToFraction(down.position.x)
                    onScrubStart(latestFraction)

                    var canceled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        if (change.isConsumed) {
                            canceled = true
                            break
                        }
                        change.consume()
                        latestFraction = xToFraction(change.position.x)
                        onScrubMove(latestFraction)
                    }

                    if (canceled) {
                        onScrubCancel()
                    } else {
                        onScrubEnd(latestFraction)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(36.dp)) {
            val pad = 6.dp.toPx()
            val usableWidth = (size.width - pad * 2f).coerceAtLeast(1f)
            val centerY = size.height / 2f
            val clampedProgress = progress.coerceIn(0f, 1f)
            val thumbX = pad + usableWidth * clampedProgress
            val strokeWidth = 4.dp.toPx()
            val thumbGap = 7.dp.toPx()

            // Inactive unplayed track (always a clean straight line right of thumb)
            val inactiveStart = (thumbX + thumbGap).coerceAtMost(size.width - pad)
            val inactiveEnd = size.width - pad
            if (inactiveEnd > inactiveStart) {
                drawLine(
                    color = inactiveColor,
                    start = Offset(inactiveStart, centerY),
                    end = Offset(inactiveEnd, centerY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }

            // Active played track (sine wave while playing, crisp straight line on pause/scrub)
            val activeEnd = (thumbX - thumbGap).coerceAtLeast(pad)
            val activeLength = activeEnd - pad
            if (activeLength > 1f) {
                val maxAmp = 3.5.dp.toPx() * amplitudeFraction
                if (maxAmp <= 0.15f) {
                    drawLine(
                        color = activeColor,
                        start = Offset(pad, centerY),
                        end = Offset(activeEnd, centerY),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                } else {
                    val wavelength = 28.dp.toPx()
                    val twoPiOverLambda = (2f * PI.toFloat()) / wavelength
                    val taperDist = 12.dp.toPx()
                    val stepPx = 3f

                    wavePath.reset()
                    var x = pad
                    var first = true
                    while (x <= activeEnd) {
                        val distFromEnd = (activeEnd - x).coerceAtLeast(0f)
                        val taper = (distFromEnd / taperDist).coerceIn(0f, 1f)
                        val y = centerY + sin((x - pad) * twoPiOverLambda - phaseRad) * maxAmp * taper
                        if (first) {
                            wavePath.moveTo(x, y)
                            first = false
                        } else {
                            wavePath.lineTo(x, y)
                        }
                        if (x == activeEnd) break
                        x = (x + stepPx).coerceAtMost(activeEnd)
                    }

                    drawPath(
                        path = wavePath,
                        color = activeColor,
                        style = Stroke(
                            width = strokeWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }

            // Signature Material 3 Expressive vertical pill thumb
            val tW = thumbWidth.toPx()
            val tH = thumbHeight.toPx()
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(thumbX - tW / 2f, centerY - tH / 2f),
                size = Size(tW, tH),
                cornerRadius = CornerRadius(tW / 2f, tW / 2f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpeedPickerPanel(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val motionScheme = MaterialTheme.motionScheme
    val animatedFraction by animateFloatAsState(
        targetValue = PlaybackSpeedScale.speedToFraction(currentSpeed),
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "speedThumbFraction",
    )

    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var lastSnappedSpeed by remember(currentSpeed) { mutableFloatStateOf(currentSpeed) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val trackInactiveColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val tickMutedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val thumbGapColor = MaterialTheme.colorScheme.surfaceContainerHighest

    fun applySpeedWithHaptic(newSpeed: Float) {
        if (!PlaybackSpeedScale.isSameSpeed(newSpeed, lastSnappedSpeed)) {
            lastSnappedSpeed = newSpeed
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSpeedChange(newSpeed)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Readout + -0.1 / +0.1 stepper + 1x reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            applySpeedWithHaptic(PlaybackSpeedScale.stepByTenth(currentSpeed, -1))
                        },
                        enabled = currentSpeed > PlaybackSpeedScale.MIN_SPEED + 0.001f,
                        modifier = Modifier.size(34.dp),
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "-0.1×", modifier = Modifier.size(18.dp))
                    }

                    Text(
                        text = Formatters.formatSpeed(currentSpeed),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    FilledTonalIconButton(
                        onClick = {
                            applySpeedWithHaptic(PlaybackSpeedScale.stepByTenth(currentSpeed, +1))
                        },
                        enabled = currentSpeed < PlaybackSpeedScale.MAX_SPEED - 0.001f,
                        modifier = Modifier.size(34.dp),
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "+0.1×", modifier = Modifier.size(18.dp))
                    }
                }

                AnimatedVisibility(
                    visible = !PlaybackSpeedScale.isSameSpeed(currentSpeed, 1.0f),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    FilledTonalButton(
                        onClick = { applySpeedWithHaptic(1.0f) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp),
                    ) {
                        Text(
                            text = "1×",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Custom Expressive Tactile Ruler Slider (0.5x .. 2.5x, 0.1 steps + 0.25 intermediates)
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1).toFloat() }
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val pad = 12.dp.toPx()
                                val usable = (trackWidthPx - pad * 2f).coerceAtLeast(1f)
                                val frac = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                                applySpeedWithHaptic(PlaybackSpeedScale.snapFromFraction(frac))
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    val pad = 12.dp.toPx()
                                    val usable = (trackWidthPx - pad * 2f).coerceAtLeast(1f)
                                    val frac = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                                    applySpeedWithHaptic(PlaybackSpeedScale.snapFromFraction(frac))
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val pad = 12.dp.toPx()
                                    val usable = (trackWidthPx - pad * 2f).coerceAtLeast(1f)
                                    val frac = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
                                    applySpeedWithHaptic(PlaybackSpeedScale.snapFromFraction(frac))
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(40.dp)) {
                        val pad = 12.dp.toPx()
                        val usableWidth = (size.width - pad * 2f).coerceAtLeast(1f)
                        val centerY = size.height / 2f
                        val trackHeight = 8.dp.toPx()
                        val thumbX = pad + usableWidth * animatedFraction

                        // Inactive track
                        drawRoundRect(
                            color = trackInactiveColor,
                            topLeft = Offset(pad, centerY - trackHeight / 2f),
                            size = Size(usableWidth, trackHeight),
                            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                        )

                        // Active filled track
                        val activeWidth = (thumbX - pad).coerceAtLeast(0f)
                        if (activeWidth > 0f) {
                            drawRoundRect(
                                color = primaryColor,
                                topLeft = Offset(pad, centerY - trackHeight / 2f),
                                size = Size(activeWidth, trackHeight),
                                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                            )
                        }

                        // Ticks for every 0.1 + intermediate 0.25 stop
                        for (stop in PlaybackSpeedScale.STOPS) {
                            val frac = PlaybackSpeedScale.speedToFraction(stop)
                            val x = pad + usableWidth * frac
                            val hundredths = round(stop * 100f).toInt()
                            val isMajor = hundredths % 50 == 0
                            val isQuarter = hundredths in PlaybackSpeedScale.QUARTER_INTERMEDIATES
                            val halfTick = when {
                                isMajor -> 11.dp.toPx()
                                isQuarter -> 8.dp.toPx()
                                else -> 4.5.dp.toPx()
                            }
                            val strokeW = when {
                                isMajor -> 2.4.dp.toPx()
                                isQuarter -> 2.0.dp.toPx()
                                else -> 1.2.dp.toPx()
                            }
                            val tickColor = when {
                                isQuarter -> tertiaryColor.copy(alpha = 0.85f)
                                isMajor -> if (x <= thumbX) primaryColor else tickMutedColor.copy(alpha = 0.85f)
                                else -> tickMutedColor
                            }
                            // Skip ticks directly underneath the thumb for a clean M3 Expressive look
                            if (abs(x - thumbX) > 7.dp.toPx()) {
                                drawLine(
                                    color = tickColor,
                                    start = Offset(x, centerY - halfTick),
                                    end = Offset(x, centerY + halfTick),
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }

                        // M3 Expressive vertical pill handle with subtle cutout gap
                        val gapWidth = 12.dp.toPx()
                        val gapHeight = 32.dp.toPx()
                        drawRoundRect(
                            color = thumbGapColor,
                            topLeft = Offset(thumbX - gapWidth / 2f, centerY - gapHeight / 2f),
                            size = Size(gapWidth, gapHeight),
                            cornerRadius = CornerRadius(gapWidth / 2f, gapWidth / 2f),
                        )

                        val thumbWidth = 6.dp.toPx()
                        val thumbHeight = 28.dp.toPx()
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(thumbX - thumbWidth / 2f, centerY - thumbHeight / 2f),
                            size = Size(thumbWidth, thumbHeight),
                            cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f),
                        )
                    }
                }

                // Scale labels (0.5x, 1x, 1.5x, 2x, 2.5x)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    PlaybackSpeedScale.MAJOR_MARKS.forEach { mark ->
                        Text(
                            text = Formatters.formatSpeed(mark),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (PlaybackSpeedScale.isSameSpeed(currentSpeed, mark)) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (PlaybackSpeedScale.isSameSpeed(currentSpeed, mark)) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Medium
                            },
                        )
                    }
                }
            }

            // Quick 0.25-step preset chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(PlaybackSpeedScale.QUICK_PRESETS) { preset ->
                    val selected = PlaybackSpeedScale.isSameSpeed(currentSpeed, preset)
                    Surface(
                        onClick = { applySpeedWithHaptic(preset) },
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            text = Formatters.formatSpeed(preset),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
