package com.wodgen.ultimate.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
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
import com.wodgen.ultimate.engine.animation.ExerciseAnimationSpec
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.MutableEvaluatedPose
import com.wodgen.ultimate.engine.animation.StageCamera3D
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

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
    val locale = remember(lang) { Locale.forLanguageTag(lang) }
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    val initialT = if (reducedMotion) spec.teachingFrameT else 0f
    // Progress and yaw read inside Canvas draw scope avoid full-stage recompositions at 60-120 Hz.
    val progressState = remember(spec.exerciseId, reducedMotion) {
        mutableFloatStateOf(initialT)
    }
    val yawAnim = remember(spec.exerciseId) {
        Animatable(spec.lateral.defaultYawDeg)
    }
    var isOrbiting by remember(spec.exerciseId) { mutableStateOf(false) }
    var isPlaying by remember(spec.exerciseId, reducedMotion) {
        mutableStateOf(!reducedMotion)
    }
    var slowMotion by remember(spec.exerciseId) {
        mutableStateOf(false)
    }
    var isScrubbing by remember(spec.exerciseId) {
        mutableStateOf(false)
    }
    var activePhaseIndex by remember(spec.exerciseId, reducedMotion) {
        mutableIntStateOf(KinematicsEvaluator.resolvePhaseIndex(spec.phases, initialT))
    }

    // Reused 3D draw buffers keep the 60-120 Hz Canvas draw loop allocation-free.
    val poseBuffer = remember(spec.exerciseId) { MutableEvaluatedPose() }
    val renderPool = remember(spec.exerciseId) { RenderPool3D() }
    val guideDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f) }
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

    LaunchedEffect(spec.exerciseId, isPlaying, slowMotion, isLifecycleStarted) {
        if (!isPlaying || !isLifecycleStarted) return@LaunchedEffect
        var lastFrameNanos: Long? = null
        val speedFactor = if (slowMotion) 0.5f else 1f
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

    val animateToYaw: (Float) -> Unit = { targetDeg ->
        scope.launch {
            val current = yawAnim.value
            val delta = StageCamera3D.shortestAngleDelta(current, targetDeg)
            yawAnim.animateTo(
                targetValue = current + delta,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            yawAnim.snapTo(StageCamera3D.normalizeYawDeg(targetDeg))
        }
    }

    val currentPhaseKey = spec.phases[activePhaseIndex].phaseKey.name
    val phaseLabel = (ui.animPhaseLabels[currentPhaseKey] ?: currentPhaseKey).uppercase(locale)
    val stageDesc = String.format(locale, ui.animDemoDescFmt, exerciseName)
    val stageState = if (isPlaying) ui.animPlaying else ui.animPaused
    val speedLabel = if (slowMotion) "0.5×" else "1×"
    val normalizedYaw = StageCamera3D.normalizeYawDeg(yawAnim.value)
    val yawDisplayDeg = normalizedYaw.roundToInt()

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WodColors.Canvas,
            border = BorderStroke(1.dp, if (isOrbiting) WodColors.VoltBorder else WodColors.Line),
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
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
                    val activeYaw = yawAnim.value
                    KinematicsEvaluator.evaluateInto(spec, t, poseBuffer)
                    renderPool.camera.configure(
                        viewport = spec.viewport,
                        canvasWidth = size.width,
                        canvasHeight = size.height,
                        yawDeg = activeYaw
                    )

                    drawStageEnvironment3D(spec.prop, spec.viewport, spec.lateral, renderPool)
                    drawMotionPathArc3D(motionPath, spec.motionPathTarget, poseBuffer, renderPool)
                    drawFormGuide3D(spec.formGuide, spec.prop, poseBuffer, spec.lateral, renderPool, guideDashEffect)
                    drawPoseAndProps3D(spec.prop, poseBuffer, spec.lateral, renderPool)
                    drawScrubTrack(t, spec.phases, isScrubbing, isPlaying)
                }

                // Upper gesture layer: tap toggles playback, horizontal drag orbits 3D camera without blocking vertical modal scroll.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 48.dp)
                        .pointerInput(spec.exerciseId) {
                            detectTapGestures { togglePlayback() }
                        }
                        .pointerInput(spec.exerciseId) {
                            detectHorizontalDragGestures(
                                onDragStart = { isOrbiting = true },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        yawAnim.snapTo(StageCamera3D.normalizeYawDeg(yawAnim.value - dragAmount * 0.45f))
                                    }
                                },
                                onDragEnd = { isOrbiting = false },
                                onDragCancel = { isOrbiting = false }
                            )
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
                            tint = WodColors.Volt,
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
                        color = WodColors.VoltSoft,
                        border = BorderStroke(1.dp, WodColors.VoltBorder)
                    ) {
                        Text(
                            text = phaseLabel,
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = WodColors.Volt,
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
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .semantics {
                                role = Role.Button
                                contentDescription = "${ui.animTeachingTempo} $speedLabel"
                            }
                            .clickable { slowMotion = !slowMotion }
                            .testTag("anim_speed_toggle")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (slowMotion) WodColors.VoltSoft else WodColors.Panel.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                if (slowMotion) WodColors.VoltBorder else WodColors.LineStrong
                            )
                        ) {
                            Text(
                                text = speedLabel,
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (slowMotion) WodColors.Volt else WodColors.InkMuted,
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

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = if (isOrbiting) WodColors.Volt else WodColors.InkDim,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = when {
                            isOrbiting -> "3D · ${yawDisplayDeg}°"
                            isPlaying -> "${ui.animOrbitHint}${if (slowMotion) " · 0.5×" else ""}"
                            else -> "${ui.animPaused} · ${ui.animStepPhaseHint}"
                        },
                        fontFamily = MonoFont,
                        fontSize = 10.sp,
                        color = if (isOrbiting) WodColors.Volt else WodColors.InkDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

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

        // Camera angle preset chips (Side / 3/4 / Front) with 48dp touch targets.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnglePresetChip(
                label = ui.animViewSide,
                selected = StageCamera3D.isNearAngle(normalizedYaw, StageCamera3D.PRESET_SIDE_YAW),
                onClick = { animateToYaw(StageCamera3D.PRESET_SIDE_YAW) },
                tag = "anim_angle_side",
                modifier = Modifier.weight(1f)
            )
            AnglePresetChip(
                label = ui.animViewThreeQuarter,
                selected = StageCamera3D.isNearAngle(normalizedYaw, StageCamera3D.PRESET_THREE_QUARTER_YAW),
                onClick = { animateToYaw(StageCamera3D.PRESET_THREE_QUARTER_YAW) },
                tag = "anim_angle_3q",
                modifier = Modifier.weight(1f)
            )
            AnglePresetChip(
                label = ui.animViewFront,
                selected = StageCamera3D.isNearAngle(normalizedYaw, StageCamera3D.PRESET_FRONT_YAW),
                onClick = { animateToYaw(StageCamera3D.PRESET_FRONT_YAW) },
                tag = "anim_angle_front",
                modifier = Modifier.weight(1f)
            )
        }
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
            color = if (selected) WodColors.VoltSoft else WodColors.Canvas,
            border = BorderStroke(1.dp, if (selected) WodColors.VoltBorder else WodColors.Line),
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
                    color = if (selected) WodColors.Volt else WodColors.InkMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
