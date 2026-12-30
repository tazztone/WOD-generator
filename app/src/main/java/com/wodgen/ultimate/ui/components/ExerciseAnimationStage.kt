package com.wodgen.ultimate.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.engine.animation.OrbitCameraMath
import com.wodgen.ultimate.engine.animation.PhaseKey
import com.wodgen.ultimate.engine.animation.gltf.GltfClipEntry
import com.wodgen.ultimate.engine.animation.gltf.MuscleHeatmapPalette
import com.wodgen.ultimate.ui.animation3d.FilamentRuntime
import com.wodgen.ultimate.ui.animation3d.FilamentStageHost
import com.wodgen.ultimate.ui.animation3d.LocalStageRendererMode
import com.wodgen.ultimate.ui.animation3d.StageRendererMode
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp

private const val PRESET_NONE = -1
private const val PRESET_SIDE = 0
private const val PRESET_THREE_QUARTER = 1
private const val PRESET_FRONT = 2
private const val AUTO_ROTATE_DEG_PER_SEC = 6f
private val SPEED_STEPS = floatArrayOf(1f, 0.5f, 0.25f)
private val SPEED_LABELS = arrayOf("1×", "0.5×", "0.25×")

private fun isReducedMotionEnabled(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    }.getOrDefault(false)
}

@Composable
fun ExerciseAnimationStage(
    clip: GltfClipEntry,
    exerciseName: String,
    lang: String,
    modifier: Modifier = Modifier,
    targetMuscles: List<String> = emptyList(),
    seekTargetT: Float? = null,
    seekNonce: Int = 0,
    onPhaseChanged: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ui = LocalesUi.get(lang)
    val accent = LocalModeAccent.current
    val rendererMode = LocalStageRendererMode.current
    val useFilament = when (rendererMode) {
        StageRendererMode.FORCE_CANVAS -> false
        StageRendererMode.FORCE_FILAMENT, StageRendererMode.AUTO -> FilamentRuntime.isAvailable
    }
    val locale = remember(lang) { Locale.forLanguageTag(lang) }
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    val initialT = if (reducedMotion) clip.teachingFrameT else 0f
    val progressState = remember(clip.exerciseId, reducedMotion) { mutableFloatStateOf(initialT) }
    val yawState = remember(clip.exerciseId) { mutableFloatStateOf(clip.defaultYawDeg) }
    val pitchState = remember(clip.exerciseId) { mutableFloatStateOf(OrbitCameraMath.DEFAULT_PITCH_DEG) }

    var orbitAnimJob by remember(clip.exerciseId) { mutableStateOf<Job?>(null) }
    var isCameraAnimating by remember(clip.exerciseId) { mutableStateOf(false) }
    var isOrbiting by remember(clip.exerciseId) { mutableStateOf(false) }
    var isAutoRotating by remember(clip.exerciseId, reducedMotion) { mutableStateOf(!reducedMotion) }
    var isPlaying by remember(clip.exerciseId, reducedMotion) { mutableStateOf(!reducedMotion) }
    var speedStepIndex by remember(clip.exerciseId) { mutableIntStateOf(0) }
    var isScrubbing by remember(clip.exerciseId) { mutableStateOf(false) }
    var activePhaseIndex by remember(clip.exerciseId, reducedMotion) { mutableIntStateOf(clip.resolvePhaseIndex(initialT)) }
    var showMuscleHeatmap by remember(clip.exerciseId, targetMuscles) { mutableStateOf(targetMuscles.isNotEmpty()) }
    var discreteRenderNonce by remember(clip.exerciseId) { mutableIntStateOf(0) }
    var filamentReady by remember { mutableStateOf(false) }

    // Pre-rendered WebP thumbnail doubles as instant first-frame placeholder AND non-Filament 2D fallback
    val fallbackThumb by produceState<ImageBitmap?>(
        initialValue = WebpThumbnailCache.get(clip.exerciseId),
        key1 = clip.exerciseId
    ) {
        if (value == null) {
            value = WebpThumbnailCache.load(context, clip.exerciseId)
        }
    }

    val activePreset by remember(clip.exerciseId) {
        derivedStateOf {
            if (isAutoRotating) return@derivedStateOf PRESET_NONE
            val yaw = OrbitCameraMath.normalizeYawDeg(yawState.floatValue)
            when {
                OrbitCameraMath.isNearAngle(yaw, OrbitCameraMath.PRESET_SIDE_YAW) -> PRESET_SIDE
                OrbitCameraMath.isNearAngle(yaw, OrbitCameraMath.PRESET_THREE_QUARTER_YAW) -> PRESET_THREE_QUARTER
                OrbitCameraMath.isNearAngle(yaw, OrbitCameraMath.PRESET_FRONT_YAW) -> PRESET_FRONT
                else -> PRESET_NONE
            }
        }
    }

    val isCameraModified by remember(clip.exerciseId, reducedMotion) {
        derivedStateOf {
            if (reducedMotion) {
                !OrbitCameraMath.isNearAngle(yawState.floatValue, clip.defaultYawDeg, 3f) ||
                    abs(pitchState.floatValue - OrbitCameraMath.DEFAULT_PITCH_DEG) > 2f
            } else {
                !isAutoRotating || abs(pitchState.floatValue - OrbitCameraMath.DEFAULT_PITCH_DEG) > 2f
            }
        }
    }

    LaunchedEffect(clip.exerciseId, activePhaseIndex) {
        onPhaseChanged(activePhaseIndex)
    }

    LaunchedEffect(clip.exerciseId, seekNonce) {
        if (seekNonce > 0 && seekTargetT != null) {
            val wrapped = OrbitCameraMath.wrapUnit(seekTargetT)
            isPlaying = false
            progressState.floatValue = wrapped
            activePhaseIndex = clip.resolvePhaseIndex(wrapped)
            discreteRenderNonce++
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> isLifecycleStarted = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Unified frame clock: supports playback AND paused 360° turntable inspection independently
    LaunchedEffect(clip.exerciseId, isPlaying, isAutoRotating, speedStepIndex, isLifecycleStarted) {
        if ((!isPlaying && !isAutoRotating) || !isLifecycleStarted) return@LaunchedEffect
        var lastFrameNanos: Long? = null
        val speedFactor = SPEED_STEPS[speedStepIndex]
        val durationSec = clip.durationSec.coerceAtLeast(0.5f)
        while (true) {
            withFrameNanos { nowNanos ->
                val prev = lastFrameNanos
                lastFrameNanos = nowNanos
                if (prev != null) {
                    val dtSec = ((nowNanos - prev) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (isPlaying) {
                        val nextT = OrbitCameraMath.wrapUnit(
                            progressState.floatValue + (dtSec * speedFactor) / durationSec
                        )
                        progressState.floatValue = nextT
                        val nextPhaseIdx = clip.resolvePhaseIndex(nextT)
                        if (nextPhaseIdx != activePhaseIndex) {
                            activePhaseIndex = nextPhaseIdx
                        }
                    }
                    if (isAutoRotating && !isOrbiting && !isScrubbing && !isCameraAnimating) {
                        yawState.floatValue = OrbitCameraMath.normalizeYawDeg(
                            yawState.floatValue + AUTO_ROTATE_DEG_PER_SEC * dtSec
                        )
                    }
                }
            }
        }
    }

    val togglePlayback: () -> Unit = { isPlaying = !isPlaying }
    val stepToNextPhase: () -> Unit = {
        val nextT = clip.nextPhaseInspectT(activePhaseIndex)
        progressState.floatValue = nextT
        activePhaseIndex = clip.resolvePhaseIndex(nextT)
        discreteRenderNonce++
    }

    val seekToFraction: (Float) -> Unit = { fraction ->
        val nextT = fraction.coerceIn(0f, 0.9999f)
        progressState.floatValue = nextT
        val nextPhase = clip.resolvePhaseIndex(nextT)
        if (nextPhase != activePhaseIndex) {
            activePhaseIndex = nextPhase
        }
        discreteRenderNonce++
    }

    val animateCameraTo: (Float, Float) -> Unit = { targetYaw, targetPitch ->
        orbitAnimJob?.cancel()
        val startYaw = yawState.floatValue
        val deltaYaw = OrbitCameraMath.shortestAngleDelta(startYaw, targetYaw)
        val startPitch = pitchState.floatValue
        val clampedPitch = OrbitCameraMath.clampPitchDeg(targetPitch)
        orbitAnimJob = scope.launch {
            isCameraAnimating = true
            try {
                animate(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { frac, _ ->
                    yawState.floatValue = OrbitCameraMath.normalizeYawDeg(startYaw + deltaYaw * frac)
                    pitchState.floatValue = startPitch + (clampedPitch - startPitch) * frac
                }
                yawState.floatValue = OrbitCameraMath.normalizeYawDeg(targetYaw)
                pitchState.floatValue = clampedPitch
            } finally {
                isCameraAnimating = false
                discreteRenderNonce++
            }
        }
    }

    val launchOrbitInertia: (Float) -> Unit = { initialYawVelDegPerSec ->
        if (abs(initialYawVelDegPerSec) > 18f) {
            orbitAnimJob?.cancel()
            orbitAnimJob = scope.launch {
                isCameraAnimating = true
                try {
                    var vel = initialYawVelDegPerSec.coerceIn(-260f, 260f)
                    var prevNanos: Long? = null
                    while (abs(vel) > 3.5f) {
                        withFrameNanos { now ->
                            val prev = prevNanos
                            prevNanos = now
                            if (prev != null) {
                                val dt = ((now - prev) / 1_000_000_000f).coerceIn(0f, 0.05f)
                                yawState.floatValue = OrbitCameraMath.normalizeYawDeg(yawState.floatValue + vel * dt)
                                vel *= exp(-7.2f * dt)
                            }
                        }
                    }
                } finally {
                    isCameraAnimating = false
                    discreteRenderNonce++
                }
            }
        }
    }

    val currentPhaseKey = (clip.phases.getOrNull(activePhaseIndex)?.phaseKey ?: PhaseKey.SET).name
    val phaseLabel = (ui.animPhaseLabels[currentPhaseKey] ?: currentPhaseKey).uppercase(locale)
    val stageDesc = String.format(locale, ui.animDemoDescFmt, exerciseName)
    val stageState = if (isPlaying) ui.animPlaying else ui.animPaused
    val speedLabel = SPEED_LABELS[speedStepIndex]
    val isSlowTempo = speedStepIndex > 0

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WodColors.Canvas,
            border = BorderStroke(1.dp, if (isOrbiting) accent.border else WodColors.Line),
            modifier = Modifier
                .fillMaxWidth()
                .height(252.dp)
                .clip(RoundedCornerShape(14.dp))
                .testTag("exercise_animation_stage_${clip.exerciseId}")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(WodColors.PanelHover.copy(alpha = 0.78f), WodColors.Canvas),
                            radius = 560f
                        )
                    )
            ) {
                // Bundled WebP studio preview: acts as instant placeholder until Filament first frame,
                // and full visual fallback when Filament is unavailable or FORCE_CANVAS is active.
                if (!useFilament || !filamentReady) {
                    val bmp = fallbackThumb
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 12.dp)
                        )
                    }
                }

                if (useFilament) {
                    FilamentStageHost(
                        clipEntry = clip,
                        progressState = progressState,
                        yawState = yawState,
                        pitchState = pitchState,
                        phases = clip.phases,
                        activePhaseIndex = activePhaseIndex,
                        isPlaying = isPlaying,
                        isAutoRotating = isAutoRotating,
                        isOrbiting = isOrbiting,
                        isScrubbing = isScrubbing,
                        isCameraAnimating = isCameraAnimating,
                        isLifecycleStarted = isLifecycleStarted,
                        discreteRenderNonce = discreteRenderNonce,
                        accentColor = accent.primary,
                        targetMuscles = targetMuscles,
                        showMuscleHeatmap = showMuscleHeatmap,
                        onFirstFrameReady = { filamentReady = true },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawScrubTrack(
                            progressState.floatValue,
                            clip.phases,
                            isScrubbing,
                            isPlaying,
                            accentColor = accent.primary
                        )
                    }
                }

                // Upper accessible gesture layer: tap / TalkBack double-tap toggles playback; horizontal drag orbits
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 48.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = stageDesc
                            stateDescription = stageState
                            onClick(label = if (isPlaying) ui.animPause else ui.animPlay) {
                                togglePlayback()
                                true
                            }
                        }
                        .pointerInput(clip.exerciseId) {
                            detectTapGestures { togglePlayback() }
                        }
                        .pointerInput(clip.exerciseId) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var overX = 0f
                                val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                    change.consume()
                                    overX = over
                                }
                                if (dragStart != null) {
                                    orbitAnimJob?.cancel()
                                    isAutoRotating = false
                                    isOrbiting = true
                                    yawState.floatValue = OrbitCameraMath.normalizeYawDeg(
                                        yawState.floatValue - overX * 0.45f
                                    )
                                    var smoothedYawVel = 0f
                                    var lastEventUptimeMs = dragStart.uptimeMillis
                                    try {
                                        val pointerId = dragStart.id
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                            if (!change.pressed) break
                                            val delta = change.positionChange()
                                            if (delta.x != 0f || delta.y != 0f) {
                                                change.consume()
                                                val dYaw = -delta.x * 0.45f
                                                yawState.floatValue = OrbitCameraMath.normalizeYawDeg(
                                                    yawState.floatValue + dYaw
                                                )
                                                pitchState.floatValue = OrbitCameraMath.clampPitchDeg(
                                                    pitchState.floatValue + delta.y * 0.18f
                                                )
                                                val dtMs = (change.uptimeMillis - lastEventUptimeMs).coerceIn(4L, 64L)
                                                lastEventUptimeMs = change.uptimeMillis
                                                val instVel = dYaw * (1000f / dtMs.toFloat())
                                                smoothedYawVel = smoothedYawVel * 0.55f + instVel * 0.45f
                                            }
                                        }
                                    } finally {
                                        isOrbiting = false
                                    }
                                    launchOrbitInertia(smoothedYawVel)
                                }
                            }
                        }
                        .testTag("anim_canvas_toggle")
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = !isPlaying && !isScrubbing && !isOrbiting,
                    enter = fadeIn(animationSpec = tween(140)),
                    exit = fadeOut(animationSpec = tween(120)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(WodColors.Canvas.copy(alpha = 0.72f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = accent.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                StagePhaseBadge(
                    phaseLabel = phaseLabel,
                    isPlaying = isPlaying,
                    stepHint = ui.animStepPhaseHint,
                    onStepNextPhase = stepToNextPhase,
                    modifier = Modifier.align(Alignment.TopStart)
                )

                StageTopControlsRow(
                    isCameraModified = isCameraModified,
                    hasMuscles = targetMuscles.isNotEmpty(),
                    showMuscleHeatmap = showMuscleHeatmap,
                    speedLabel = speedLabel,
                    isSlowTempo = isSlowTempo,
                    isPlaying = isPlaying,
                    ui = ui,
                    onResetView = {
                        isAutoRotating = !reducedMotion
                        animateCameraTo(clip.defaultYawDeg, OrbitCameraMath.DEFAULT_PITCH_DEG)
                    },
                    onToggleHeatmap = { showMuscleHeatmap = !showMuscleHeatmap },
                    onCycleSpeed = { speedStepIndex = (speedStepIndex + 1) % SPEED_STEPS.size },
                    onTogglePlayback = togglePlayback,
                    modifier = Modifier.align(Alignment.TopEnd)
                )

                if (!useFilament) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = WodColors.Panel.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, WodColors.Line),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 12.dp, bottom = 14.dp)
                            .testTag("anim_fallback_badge")
                    ) {
                        Text(
                            text = "2D",
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = WodColors.InkMuted,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                OrbitStatusRow(
                    isOrbiting = isOrbiting,
                    isPlaying = isPlaying,
                    speedLabel = speedLabel,
                    isSlowTempo = isSlowTempo,
                    yawState = yawState,
                    ui = ui,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                )

                // 48dp bottom scrub hit-band: supports tap-to-seek + horizontal drag while preserving modal scroll
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(48.dp)
                        .pointerInput(clip.exerciseId) {
                            detectTapGestures { offset ->
                                isPlaying = false
                                val width = size.width.coerceAtLeast(1)
                                seekToFraction(offset.x / width.toFloat())
                            }
                        }
                        .pointerInput(clip.exerciseId) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    isScrubbing = true
                                    isPlaying = false
                                    val width = size.width.coerceAtLeast(1)
                                    seekToFraction(offset.x / width.toFloat())
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val width = size.width.coerceAtLeast(1)
                                    seekToFraction(change.position.x / width.toFloat())
                                },
                                onDragEnd = { isScrubbing = false },
                                onDragCancel = { isScrubbing = false }
                            )
                        }
                        .testTag("anim_scrub_bar")
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnglePresetChip(
                label = ui.animViewSide,
                selected = activePreset == PRESET_SIDE,
                onClick = {
                    isAutoRotating = false
                    animateCameraTo(OrbitCameraMath.PRESET_SIDE_YAW, OrbitCameraMath.DEFAULT_PITCH_DEG)
                },
                tag = "anim_angle_side",
                modifier = Modifier.weight(1f)
            )
            AnglePresetChip(
                label = ui.animViewThreeQuarter,
                selected = activePreset == PRESET_THREE_QUARTER,
                onClick = {
                    isAutoRotating = false
                    animateCameraTo(OrbitCameraMath.PRESET_THREE_QUARTER_YAW, OrbitCameraMath.DEFAULT_PITCH_DEG)
                },
                tag = "anim_angle_3q",
                modifier = Modifier.weight(1f)
            )
            AnglePresetChip(
                label = ui.animViewFront,
                selected = activePreset == PRESET_FRONT,
                onClick = {
                    isAutoRotating = false
                    animateCameraTo(OrbitCameraMath.PRESET_FRONT_YAW, OrbitCameraMath.DEFAULT_PITCH_DEG)
                },
                tag = "anim_angle_front",
                modifier = Modifier.weight(1f)
            )
            AnglePresetChip(
                label = "360°",
                selected = isAutoRotating,
                onClick = {
                    val next = !isAutoRotating
                    isAutoRotating = next
                    if (next) {
                        orbitAnimJob?.cancel()
                    }
                },
                tag = "anim_angle_orbit",
                modifier = Modifier.weight(0.85f)
            )
        }

        if (targetMuscles.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            MuscleHeatmapLegend(
                targetMuscles = targetMuscles,
                heatmapEnabled = showMuscleHeatmap,
                ui = ui,
                onSelectMuscle = { muscleKey ->
                    showMuscleHeatmap = true
                    isAutoRotating = false
                    animateCameraTo(
                        MuscleHeatmapPalette.bestCameraYawDeg(muscleKey),
                        OrbitCameraMath.DEFAULT_PITCH_DEG
                    )
                }
            )
        }
    }
}
