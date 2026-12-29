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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.engine.animation.ExerciseAnimationSpec
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.MutableEvaluatedPose
import com.wodgen.ultimate.engine.animation.RenderPool3D
import com.wodgen.ultimate.engine.animation.StageCamera3D
import com.wodgen.ultimate.engine.animation.StageSceneRenderer3D
import com.wodgen.ultimate.ui.animation3d.FilamentRuntime
import com.wodgen.ultimate.ui.animation3d.FilamentStageHost
import com.wodgen.ultimate.ui.animation3d.GltfManifestRepository
import com.wodgen.ultimate.ui.animation3d.LocalStageRendererMode
import com.wodgen.ultimate.ui.animation3d.StageRendererMode
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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
    spec: ExerciseAnimationSpec,
    exerciseName: String,
    lang: String,
    modifier: Modifier = Modifier,
    seekTargetT: Float? = null,
    seekNonce: Int = 0,
    onPhaseChanged: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ui = LocalesUi.get(lang)
    val accent = LocalModeAccent.current
    val rendererMode = LocalStageRendererMode.current
    val gltfClip = remember(spec.exerciseId) { GltfManifestRepository.getClip(context, spec.exerciseId) }
    val useFilament = when (rendererMode) {
        StageRendererMode.FORCE_CANVAS -> false
        StageRendererMode.FORCE_FILAMENT, StageRendererMode.AUTO ->
            gltfClip != null && FilamentRuntime.isAvailable
    }
    val locale = remember(lang) { Locale.forLanguageTag(lang) }
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    val initialT = if (reducedMotion) spec.teachingFrameT else 0f
    // Progress, yaw, and pitch are read strictly in Canvas draw scope + leaf observers to avoid 60–120 Hz stage recompositions.
    val progressState = remember(spec.exerciseId, reducedMotion) {
        mutableFloatStateOf(initialT)
    }
    val yawState = remember(spec.exerciseId) {
        mutableFloatStateOf(spec.lateral.defaultYawDeg)
    }
    val pitchState = remember(spec.exerciseId) {
        mutableFloatStateOf(StageCamera3D.DEFAULT_PITCH_DEG)
    }
    var orbitAnimJob by remember(spec.exerciseId) { mutableStateOf<Job?>(null) }
    var isOrbiting by remember(spec.exerciseId) { mutableStateOf(false) }
    var isAutoRotating by remember(spec.exerciseId, reducedMotion) {
        mutableStateOf(!reducedMotion)
    }
    var isPlaying by remember(spec.exerciseId, reducedMotion) {
        mutableStateOf(!reducedMotion)
    }
    var speedStepIndex by remember(spec.exerciseId) {
        mutableIntStateOf(0)
    }
    var isScrubbing by remember(spec.exerciseId) {
        mutableStateOf(false)
    }
    var activePhaseIndex by remember(spec.exerciseId, reducedMotion) {
        mutableIntStateOf(KinematicsEvaluator.resolvePhaseIndex(spec.phases, initialT))
    }

    // Recomputes preset chip selection only when crossing a preset threshold, not during passive auto-rotation.
    val activePreset by remember(spec.exerciseId) {
        derivedStateOf {
            if (isAutoRotating) return@derivedStateOf PRESET_NONE
            val yaw = StageCamera3D.normalizeYawDeg(yawState.floatValue)
            when {
                StageCamera3D.isNearAngle(yaw, StageCamera3D.PRESET_SIDE_YAW) -> PRESET_SIDE
                StageCamera3D.isNearAngle(yaw, StageCamera3D.PRESET_THREE_QUARTER_YAW) -> PRESET_THREE_QUARTER
                StageCamera3D.isNearAngle(yaw, StageCamera3D.PRESET_FRONT_YAW) -> PRESET_FRONT
                else -> PRESET_NONE
            }
        }
    }

    val isCameraModified by remember(spec.exerciseId, reducedMotion) {
        derivedStateOf {
            if (reducedMotion) {
                !StageCamera3D.isNearAngle(yawState.floatValue, spec.lateral.defaultYawDeg, 3f) ||
                    abs(pitchState.floatValue - StageCamera3D.DEFAULT_PITCH_DEG) > 2f
            } else {
                !isAutoRotating || abs(pitchState.floatValue - StageCamera3D.DEFAULT_PITCH_DEG) > 2f
            }
        }
    }

    // Reused 3D draw buffers keep the 60-120 Hz Canvas draw loop allocation-free.
    val poseBuffer = remember(spec.exerciseId) { MutableEvaluatedPose() }
    val renderPool = remember(spec.exerciseId) { RenderPool3D() }
    val stageCanvas = remember { ComposeStageCanvas() }
    val motionPath = remember(spec.exerciseId) {
        KinematicsEvaluator.sampleMotionPathData(spec, sampleCount = 28)
    }

    LaunchedEffect(spec.exerciseId, activePhaseIndex) {
        onPhaseChanged(activePhaseIndex)
    }

    LaunchedEffect(spec.exerciseId, seekNonce) {
        if (seekNonce > 0 && seekTargetT != null) {
            val wrapped = KinematicsEvaluator.wrapUnit(seekTargetT)
            isPlaying = false
            progressState.floatValue = wrapped
            activePhaseIndex = KinematicsEvaluator.resolvePhaseIndex(spec.phases, wrapped)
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
                Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(spec.exerciseId, isPlaying, speedStepIndex, isLifecycleStarted) {
        if (!isPlaying || !isLifecycleStarted) return@LaunchedEffect
        var lastFrameNanos: Long? = null
        val speedFactor = SPEED_STEPS[speedStepIndex]
        val durationSec = (spec.cycleDurationMs / 1000f).coerceAtLeast(0.5f)
        while (true) {
            withFrameNanos { nowNanos ->
                val prev = lastFrameNanos
                lastFrameNanos = nowNanos
                if (prev != null) {
                    val dtSec = ((nowNanos - prev) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val nextT = KinematicsEvaluator.wrapUnit(
                        progressState.floatValue + (dtSec * speedFactor) / durationSec
                    )
                    progressState.floatValue = nextT
                    val nextPhaseIdx = KinematicsEvaluator.resolvePhaseIndex(spec.phases, nextT)
                    if (nextPhaseIdx != activePhaseIndex) {
                        activePhaseIndex = nextPhaseIdx
                    }
                    if (isAutoRotating && !isOrbiting && !isScrubbing && orbitAnimJob?.isActive != true) {
                        yawState.floatValue = StageCamera3D.normalizeYawDeg(
                            yawState.floatValue + AUTO_ROTATE_DEG_PER_SEC * dtSec
                        )
                    }
                }
            }
        }
    }

    val togglePlayback: () -> Unit = { isPlaying = !isPlaying }
    val stepToNextPhase: () -> Unit = {
        val nextT = KinematicsEvaluator.nextPhaseInspectT(spec, activePhaseIndex)
        progressState.floatValue = nextT
        activePhaseIndex = KinematicsEvaluator.resolvePhaseIndex(spec.phases, nextT)
    }

    val seekToFraction: (Float) -> Unit = { fraction ->
        val nextT = fraction.coerceIn(0f, 0.9999f)
        progressState.floatValue = nextT
        val nextPhase = KinematicsEvaluator.resolvePhaseIndex(spec.phases, nextT)
        if (nextPhase != activePhaseIndex) {
            activePhaseIndex = nextPhase
        }
    }

    val animateCameraTo: (Float, Float) -> Unit = { targetYaw, targetPitch ->
        orbitAnimJob?.cancel()
        val startYaw = yawState.floatValue
        val deltaYaw = StageCamera3D.shortestAngleDelta(startYaw, targetYaw)
        val startPitch = pitchState.floatValue
        val clampedPitch = StageCamera3D.clampPitchDeg(targetPitch)
        orbitAnimJob = scope.launch {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { frac, _ ->
                yawState.floatValue = StageCamera3D.normalizeYawDeg(startYaw + deltaYaw * frac)
                pitchState.floatValue = startPitch + (clampedPitch - startPitch) * frac
            }
            yawState.floatValue = StageCamera3D.normalizeYawDeg(targetYaw)
            pitchState.floatValue = clampedPitch
        }
    }

    val launchOrbitInertia: (Float) -> Unit = { initialYawVelDegPerSec ->
        if (abs(initialYawVelDegPerSec) > 18f) {
            orbitAnimJob?.cancel()
            orbitAnimJob = scope.launch {
                var vel = initialYawVelDegPerSec.coerceIn(-260f, 260f)
                var prevNanos: Long? = null
                while (abs(vel) > 3.5f) {
                    withFrameNanos { now ->
                        val prev = prevNanos
                        prevNanos = now
                        if (prev != null) {
                            val dt = ((now - prev) / 1_000_000_000f).coerceIn(0f, 0.05f)
                            yawState.floatValue = StageCamera3D.normalizeYawDeg(yawState.floatValue + vel * dt)
                            vel *= kotlin.math.exp(-7.2f * dt)
                        }
                    }
                }
            }
        }
    }

    val currentPhaseKey = spec.phases[activePhaseIndex].phaseKey.name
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
                .height(220.dp)
                .clip(RoundedCornerShape(14.dp))
                .testTag("exercise_animation_stage_${spec.exerciseId}")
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
                if (useFilament && gltfClip != null) {
                    FilamentStageHost(
                        clipEntry = gltfClip,
                        progressState = progressState,
                        yawState = yawState,
                        pitchState = pitchState,
                        phases = spec.phases,
                        activePhaseIndex = activePhaseIndex,
                        isPlaying = isPlaying,
                        isOrbiting = isOrbiting,
                        isScrubbing = isScrubbing,
                        accentColor = accent.primary,
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics {
                                role = Role.Button
                                contentDescription = stageDesc
                                stateDescription = stageState
                            }
                            .testTag("anim_canvas_toggle")
                    )
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics {
                                role = Role.Button
                                contentDescription = stageDesc
                                stateDescription = stageState
                            }
                            .testTag("anim_canvas_toggle")
                    ) {
                        val t = progressState.floatValue
                        val activeYaw = yawState.floatValue
                        val activePitch = pitchState.floatValue
                        stageCanvas.withDrawScope(this) { canvas ->
                            StageSceneRenderer3D.renderFrame(
                                canvas = canvas,
                                spec = spec,
                                t = t,
                                yawDeg = activeYaw,
                                pitchDeg = activePitch,
                                poseBuffer = poseBuffer,
                                pool = renderPool,
                                motionPath = motionPath,
                                accentArgb = accent.primary.toArgb()
                            )
                        }
                        drawScrubTrack(t, spec.phases, isScrubbing, isPlaying, accentColor = accent.primary)
                    }
                }

                // Upper gesture layer: instant tap toggles playback; horizontal-gated drag orbits yaw + pitch
                // with smooth release inertia without blocking vertical modal scroll.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 48.dp)
                        .pointerInput(spec.exerciseId) {
                            detectTapGestures { togglePlayback() }
                        }
                        .pointerInput(spec.exerciseId) {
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
                                    yawState.floatValue = StageCamera3D.normalizeYawDeg(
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
                                                yawState.floatValue = StageCamera3D.normalizeYawDeg(
                                                    yawState.floatValue + dYaw
                                                )
                                                pitchState.floatValue = StageCamera3D.clampPitchDeg(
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
                        .testTag("anim_orbit_surface")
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

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 6.dp, top = 4.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (!isPlaying) {
                                Modifier.clickable(onClick = stepToNextPhase)
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("anim_phase_badge"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.soft,
                        border = BorderStroke(1.dp, accent.border)
                    ) {
                        Text(
                            text = phaseLabel,
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = accent.primary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(
                        visible = isCameraModified,
                        enter = fadeIn(animationSpec = tween(140)),
                        exit = fadeOut(animationSpec = tween(120))
                    ) {
                        IconButton(
                            onClick = {
                                isAutoRotating = !reducedMotion
                                animateCameraTo(spec.lateral.defaultYawDeg, StageCamera3D.DEFAULT_PITCH_DEG)
                            },
                            modifier = Modifier.testTag("anim_reset_view_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(WodColors.Panel.copy(alpha = 0.85f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = ui.animResetView,
                                    tint = accent.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .semantics {
                                role = Role.Button
                                contentDescription = "${ui.animTeachingTempo} $speedLabel"
                            }
                            .clickable { speedStepIndex = (speedStepIndex + 1) % SPEED_STEPS.size }
                            .testTag("anim_speed_toggle")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSlowTempo) accent.soft else WodColors.Panel.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                if (isSlowTempo) accent.border else WodColors.LineStrong
                            )
                        ) {
                            Text(
                                text = speedLabel,
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (isSlowTempo) accent.primary else WodColors.InkMuted,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = togglePlayback,
                        modifier = Modifier.testTag("anim_play_pause_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(WodColors.Panel.copy(alpha = 0.85f))
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) ui.animPause else ui.animPlay,
                                tint = WodColors.Ink,
                                modifier = Modifier.size(18.dp)
                            )
                        }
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

                // 48dp bottom scrub hit-band: supports tap-to-seek + horizontal drag while preserving vertical modal scroll.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(48.dp)
                        .pointerInput(spec.exerciseId) {
                            detectTapGestures { offset ->
                                isPlaying = false
                                val width = size.width.coerceAtLeast(1)
                                seekToFraction(offset.x / width.toFloat())
                            }
                        }
                        .pointerInput(spec.exerciseId) {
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

        // Camera angle preset chips (Side / 3/4 / Front / 360°) with 48dp touch targets; tapping springs yaw + resets pitch.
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
                    animateCameraTo(StageCamera3D.PRESET_SIDE_YAW, StageCamera3D.DEFAULT_PITCH_DEG)
                },
                tag = "anim_angle_side",
                modifier = Modifier.weight(1f)
            )
            AnglePresetChip(
                label = ui.animViewThreeQuarter,
                selected = activePreset == PRESET_THREE_QUARTER,
                onClick = {
                    isAutoRotating = false
                    animateCameraTo(StageCamera3D.PRESET_THREE_QUARTER_YAW, StageCamera3D.DEFAULT_PITCH_DEG)
                },
                tag = "anim_angle_3q",
                modifier = Modifier.weight(1f)
            )
            AnglePresetChip(
                label = ui.animViewFront,
                selected = activePreset == PRESET_FRONT,
                onClick = {
                    isAutoRotating = false
                    animateCameraTo(StageCamera3D.PRESET_FRONT_YAW, StageCamera3D.DEFAULT_PITCH_DEG)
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
                        isPlaying = true
                    }
                },
                tag = "anim_angle_orbit",
                modifier = Modifier.weight(0.85f)
            )
        }
    }
}

@Composable
private fun OrbitStatusRow(
    isOrbiting: Boolean,
    isPlaying: Boolean,
    speedLabel: String,
    isSlowTempo: Boolean,
    yawState: FloatState,
    ui: UiStrings,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            tint = if (isOrbiting) accent.primary else WodColors.InkDim,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = when {
                isOrbiting -> "3D · ${StageCamera3D.normalizeYawDeg(yawState.floatValue).roundToInt()}°"
                isPlaying -> "${ui.animOrbitHint}${if (isSlowTempo) " · $speedLabel" else ""}"
                else -> "${ui.animPaused} · ${ui.animStepPhaseHint}"
            },
            fontFamily = MonoFont,
            fontSize = 10.sp,
            color = if (isOrbiting) accent.primary else WodColors.InkDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AnglePresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = if (selected) accent.soft else WodColors.Canvas,
            border = BorderStroke(1.dp, if (selected) accent.border else WodColors.Line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
            ) {
                Text(
                    text = label,
                    fontFamily = MonoFont,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp,
                    color = if (selected) accent.primary else WodColors.InkMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
