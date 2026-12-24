package com.wodgen.ultimate.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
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
import com.wodgen.ultimate.engine.animation.MutableVec2
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import java.util.Locale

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
    val ui = LocalesUi.get(lang)
    val locale = remember(lang) { Locale.forLanguageTag(lang) }
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    val initialT = if (reducedMotion) spec.teachingFrameT else 0f
    // Progress stored in mutableFloatStateOf and read ONLY inside Canvas draw scope
    // to prevent full-stage recompositions at 60-120 Hz.
    val progressState = remember(spec.exerciseId, reducedMotion) {
        mutableFloatStateOf(initialT)
    }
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

    // Reused buffers keep the 60-120 Hz Canvas draw loop allocation-free.
    val poseBuffer = remember(spec.exerciseId) { MutableEvaluatedPose() }
    val scratchJoint = remember { MutableVec2() }
    val scratchPath = remember { Path() }
    val stageTransform = remember { StageTransform() }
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

    val currentPhaseKey = spec.phases[activePhaseIndex].phaseKey.name
    val phaseLabel = (ui.animPhaseLabels[currentPhaseKey] ?: currentPhaseKey).uppercase(locale)
    val stageDesc = String.format(locale, ui.animDemoDescFmt, exerciseName)
    val stageState = if (isPlaying) ui.animPlaying else ui.animPaused
    val speedLabel = if (slowMotion) "0.5×" else "1×"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WodColors.Canvas,
        border = BorderStroke(1.dp, WodColors.Line),
        modifier = modifier
            .fillMaxWidth()
            .height(204.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag("exercise_animation_stage_${spec.exerciseId}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(WodColors.PanelHover.copy(alpha = 0.72f), WodColors.Canvas),
                        radius = 520f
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
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = togglePlayback
                    )
                    .testTag("anim_canvas_toggle")
            ) {
                val t = progressState.floatValue
                KinematicsEvaluator.evaluateInto(spec, t, poseBuffer)
                stageTransform.fit(
                    viewport = spec.viewport,
                    canvasWidth = size.width,
                    canvasHeight = size.height
                )

                drawStageEnvironment(spec.prop, spec.viewport, stageTransform, scratchPath)
                drawMotionPathArc(motionPath, spec.motionPathTarget, poseBuffer, stageTransform, scratchJoint)
                drawFormGuide(spec.formGuide, spec.prop, poseBuffer, stageTransform, guideDashEffect)
                drawPoseAndProps(spec.prop, poseBuffer, stageTransform, scratchPath)
                drawScrubTrack(t, spec.phases, isScrubbing, isPlaying)
            }

            AnimatedVisibility(
                visible = !isPlaying && !isScrubbing,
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isPlaying) {
                        if (slowMotion) "${ui.animTeachingTempo} · 0.5×" else ui.animTeachingTempo
                    } else {
                        "${ui.animPaused} · ${ui.animStepPhaseHint}"
                    },
                    fontFamily = MonoFont,
                    fontSize = 10.sp,
                    color = WodColors.InkDim,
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
}
