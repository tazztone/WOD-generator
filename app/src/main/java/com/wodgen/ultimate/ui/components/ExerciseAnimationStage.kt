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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.wodgen.ultimate.engine.animation.Contact
import com.wodgen.ultimate.engine.animation.EquipmentProp
import com.wodgen.ultimate.engine.animation.ExerciseAnimationSpec
import com.wodgen.ultimate.engine.animation.FormGuide
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.MutableEvaluatedPose
import com.wodgen.ultimate.engine.animation.MutableVec2
import com.wodgen.ultimate.engine.animation.PhaseKey
import com.wodgen.ultimate.engine.animation.Vec2
import com.wodgen.ultimate.engine.animation.WorldRect
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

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
    val scratchPath = remember { Path() }
    val stageTransform = remember { StageTransform() }
    val guideDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f) }
    val motionPathPoints = remember(spec.exerciseId) {
        KinematicsEvaluator.sampleMotionPath(spec, sampleCount = 28)
    }

    // Sync discrete phase index changes up to parent (only ~4x per cycle).
    LaunchedEffect(spec.exerciseId, activePhaseIndex) {
        onPhaseChanged(activePhaseIndex)
    }

    // Respond to external cue-tap seek requests: pause and jump directly to inspectT.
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
            // Tappable canvas area with subtle paused scrim (no heavy full-canvas ripple).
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

                drawStageEnvironment(spec.prop, spec.viewport, stageTransform)
                drawMotionPathArc(motionPathPoints, stageTransform)
                drawFormGuide(spec.formGuide, poseBuffer, stageTransform, guideDashEffect)
                drawPoseAndProps(spec.prop, poseBuffer, stageTransform, scratchPath)

                // Bottom scrubbable progress track (drawn in Canvas -> zero recomposition).
                val barY = size.height - 3.dp.toPx()
                val barStroke = if (isScrubbing) 4.dp.toPx() else 2.5.dp.toPx()
                val clampedT = t.coerceIn(0f, 1f)
                val fillX = size.width * clampedT
                drawLine(
                    color = WodColors.LineStrong.copy(alpha = if (isScrubbing) 0.65f else 0.4f),
                    start = Offset(0f, barY),
                    end = Offset(size.width, barY),
                    strokeWidth = barStroke
                )
                drawLine(
                    color = WodColors.Volt,
                    start = Offset(0f, barY),
                    end = Offset(fillX, barY),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round
                )
                if (isScrubbing || !isPlaying) {
                    drawCircle(
                        color = WodColors.Volt,
                        radius = if (isScrubbing) 5.5.dp.toPx() else 3.5.dp.toPx(),
                        center = Offset(fillX.coerceIn(4.dp.toPx(), size.width - 4.dp.toPx()), barY)
                    )
                }
            }

            // Subtle translucent play indicator when paused (hidden while scrubbing).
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

            // Top-left Phase Pill (NOT a live region to avoid TalkBack chatter).
            // When paused, tapping steps directly to the next distinct phase's inspect frame.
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

            // Top-right playback controls: 1x / 0.5x speed toggle + Play/Pause (both 48dp targets).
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

            // Subtle tempo / inspect hint above the scrub track.
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, end = 12.dp, bottom = 11.dp),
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

            // 48dp bottom horizontal scrub hit-band; horizontal-only so vertical modal scroll stays smooth.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(48.dp)
                    .pointerInput(spec.exerciseId) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isScrubbing = true
                                isPlaying = false
                                val width = size.width.coerceAtLeast(1)
                                val nextT = (offset.x / width.toFloat()).coerceIn(0f, 0.9999f)
                                progressState.floatValue = nextT
                                activePhaseIndex = KinematicsEvaluator.resolvePhaseIndex(spec.phases, nextT)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val width = size.width.coerceAtLeast(1)
                                val nextT = (change.position.x / width.toFloat()).coerceIn(0f, 0.9999f)
                                progressState.floatValue = nextT
                                val nextPhase = KinematicsEvaluator.resolvePhaseIndex(spec.phases, nextT)
                                if (nextPhase != activePhaseIndex) {
                                    activePhaseIndex = nextPhase
                                }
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

private class StageTransform {
    private var scale: Float = 1f
    private var offsetX: Float = 0f
    private var offsetY: Float = 0f

    fun fit(viewport: WorldRect, canvasWidth: Float, canvasHeight: Float) {
        val padX = canvasWidth * 0.06f
        val padTop = canvasHeight * 0.14f
        val padBottom = canvasHeight * 0.14f
        val availW = (canvasWidth - padX * 2f).coerceAtLeast(1f)
        val availH = (canvasHeight - padTop - padBottom).coerceAtLeast(1f)
        val uniformScale = min(availW / viewport.width, availH / viewport.height)
        scale = uniformScale
        offsetX = padX + (availW - viewport.width * uniformScale) / 2f - viewport.minX * uniformScale
        offsetY = padTop + (availH - viewport.height * uniformScale) / 2f + viewport.maxY * uniformScale
    }

    fun px(worldX: Float): Float = offsetX + worldX * scale
    fun py(worldY: Float): Float = offsetY - worldY * scale
    fun len(worldLen: Float): Float = worldLen * scale
    fun pt(v: MutableVec2): Offset = Offset(px(v.x), py(v.y))
    fun pt(v: Vec2): Offset = Offset(px(v.x), py(v.y))
}

private fun DrawScope.drawStageEnvironment(
    prop: EquipmentProp,
    viewport: WorldRect,
    t: StageTransform
) {
    // Floor line extending across canvas width.
    val floorY = t.py(0f)
    drawLine(
        color = WodColors.StageFloor,
        start = Offset(0f, floorY),
        end = Offset(size.width, floorY),
        strokeWidth = 1.5.dp.toPx()
    )

    // Subtle vertical plumb guide marks along floor for spatial grounding.
    val tickStep = 0.5f
    var x = kotlin.math.ceil(viewport.minX / tickStep) * tickStep
    while (x <= viewport.maxX) {
        val sx = t.px(x)
        drawLine(
            color = WodColors.LineStrong.copy(alpha = 0.3f),
            start = Offset(sx, floorY),
            end = Offset(sx, floorY + 4.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        x += tickStep
    }

    // Overhead rig beam for Rings prop.
    if (prop is EquipmentProp.Rings) {
        val beamY = t.py(prop.rigBeamY)
        drawLine(
            color = WodColors.StageRig,
            start = Offset(t.px(prop.anchor.x - 0.55f), beamY),
            end = Offset(t.px(prop.anchor.x + 0.55f), beamY),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = WodColors.InkMuted,
            radius = 3.5.dp.toPx(),
            center = Offset(t.px(prop.anchor.x), t.py(prop.anchor.y))
        )
    }
}

private fun DrawScope.drawMotionPathArc(
    points: List<Vec2>,
    t: StageTransform
) {
    if (points.isEmpty()) return
    val dotRadius = 1.6.dp.toPx()
    val dotColor = WodColors.Volt.copy(alpha = 0.22f)
    for (i in points.indices) {
        drawCircle(
            color = dotColor,
            radius = dotRadius,
            center = t.pt(points[i])
        )
    }
}

private fun DrawScope.drawFormGuide(
    guide: FormGuide,
    pose: MutableEvaluatedPose,
    t: StageTransform,
    dashEffect: PathEffect
) {
    val guideColor = WodColors.Volt.copy(alpha = 0.68f)
    val guideStroke = 1.5.dp.toPx()
    when (guide) {
        FormGuide.NONE -> Unit
        FormGuide.SQUAT_DEPTH_LINE -> {
            if (pose.phaseKey != PhaseKey.BOTTOM) return
            val kneeY = t.py(pose.knee.y)
            val startX = t.px(pose.hip.x - 0.22f)
            val endX = t.px(pose.knee.x + 0.16f)
            drawLine(
                color = guideColor,
                start = Offset(startX, kneeY),
                end = Offset(endX, kneeY),
                strokeWidth = guideStroke,
                pathEffect = dashEffect
            )
            // Vertical depth tick from knee-level parallel line down to hip crease.
            val hipX = t.px(pose.hip.x)
            val hipY = t.py(pose.hip.y)
            if (hipY > kneeY) {
                drawLine(
                    color = WodColors.Volt.copy(alpha = 0.85f),
                    start = Offset(hipX, kneeY),
                    end = Offset(hipX, hipY),
                    strokeWidth = 1.5.dp.toPx()
                )
            }
        }
        FormGuide.PLANK_ALIGNMENT -> {
            val active = pose.phaseKey == PhaseKey.PULL ||
                pose.phaseKey == PhaseKey.SQUEEZE ||
                pose.phaseKey == PhaseKey.LOWER
            if (!active) return
            val anklePt = t.pt(pose.ankle)
            val shoulderPt = t.pt(pose.shoulder)
            // Offset slightly above the silhouette spine line so alignment reads cleanly.
            val dx = shoulderPt.x - anklePt.x
            val dy = shoulderPt.y - anklePt.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val lift = t.len(0.145f)
            // Screen-space upward normal for plank leaning left-up (dx < 0, dy < 0): (-dy, dx) points right-up.
            val nx = (-dy / len) * lift
            val ny = (dx / len) * lift
            drawLine(
                color = guideColor,
                start = Offset(anklePt.x + nx, anklePt.y + ny),
                end = Offset(shoulderPt.x + nx, shoulderPt.y + ny),
                strokeWidth = guideStroke,
                pathEffect = dashEffect
            )
        }
    }
}

private fun DrawScope.drawPoseAndProps(
    prop: EquipmentProp,
    pose: MutableEvaluatedPose,
    t: StageTransform,
    scratchPath: Path
) {
    val thighStartR = t.len(0.068f).coerceIn(3.5.dp.toPx(), 9.5.dp.toPx())
    val thighEndR = t.len(0.044f).coerceIn(2.5.dp.toPx(), 6.5.dp.toPx())
    val shinStartR = t.len(0.046f).coerceIn(2.5.dp.toPx(), 6.5.dp.toPx())
    val shinEndR = t.len(0.028f).coerceIn(2.dp.toPx(), 4.5.dp.toPx())
    val upperArmStartR = t.len(0.042f).coerceIn(2.2.dp.toPx(), 6.dp.toPx())
    val upperArmEndR = t.len(0.030f).coerceIn(1.8.dp.toPx(), 4.5.dp.toPx())
    val forearmStartR = t.len(0.030f).coerceIn(1.8.dp.toPx(), 4.5.dp.toPx())
    val forearmEndR = t.len(0.021f).coerceIn(1.5.dp.toPx(), 3.4.dp.toPx())
    val footHeelR = t.len(0.029f).coerceIn(1.8.dp.toPx(), 4.2.dp.toPx())
    val footToeR = t.len(0.020f).coerceIn(1.4.dp.toPx(), 3.2.dp.toPx())
    val neckStartR = t.len(0.036f).coerceIn(2.dp.toPx(), 5.dp.toPx())
    val neckEndR = t.len(0.031f).coerceIn(1.8.dp.toPx(), 4.4.dp.toPx())

    val nearColor = WodColors.Ink
    val farColor = WodColors.FigureFar
    val jointColor = WodColors.FigureJoint

    // Layer 1: Back ring strap & ring (if Rings).
    if (prop is EquipmentProp.Rings && pose.hasRing) {
        val farAnchor = Offset(
            t.px(pose.ringAnchor.x + KinematicsEvaluator.FAR_OFFSET_X),
            t.py(pose.ringAnchor.y + KinematicsEvaluator.FAR_OFFSET_Y)
        )
        val farStrapEnd = Offset(
            t.px(pose.ringStrapEnd.x + KinematicsEvaluator.FAR_OFFSET_X),
            t.py(pose.ringStrapEnd.y + KinematicsEvaluator.FAR_OFFSET_Y)
        )
        val farRing = Offset(
            t.px(pose.ringCenter.x + KinematicsEvaluator.FAR_OFFSET_X),
            t.py(pose.ringCenter.y + KinematicsEvaluator.FAR_OFFSET_Y)
        )
        drawLine(
            color = WodColors.FigureFar,
            start = farAnchor,
            end = farStrapEnd,
            strokeWidth = 2.dp.toPx()
        )
        drawCircle(
            color = WodColors.FigureFar,
            radius = t.len(prop.ringRadius),
            center = farRing,
            style = Stroke(width = 2.5.dp.toPx())
        )
    }

    // Layer 2: Far limbs solved from true farHip / farShoulder origins (zero origin skew).
    drawFootSegment(t.pt(pose.farHeel), t.pt(pose.farToe), footHeelR, footToeR, farColor, scratchPath)
    drawTaperedLimb(t.pt(pose.farKnee), t.pt(pose.farAnkle), shinStartR, shinEndR, farColor, scratchPath)
    drawTaperedLimb(t.pt(pose.farHip), t.pt(pose.farKnee), thighStartR, thighEndR, farColor, scratchPath)
    drawTaperedLimb(t.pt(pose.farShoulder), t.pt(pose.farElbow), upperArmStartR, upperArmEndR, farColor, scratchPath)
    drawTaperedLimb(t.pt(pose.farElbow), t.pt(pose.farHand), forearmStartR, forearmEndR, farColor, scratchPath)

    // Layer 3: Sculpted multi-segment torso (pelvis -> midSpine -> shoulder).
    drawTorso(
        hip = t.pt(pose.hip),
        midSpine = t.pt(pose.midSpine),
        shoulder = t.pt(pose.shoulder),
        hipHalfWidth = t.len(0.086f),
        waistHalfWidth = t.len(0.070f),
        chestHalfWidth = t.len(0.098f),
        color = nearColor,
        path = scratchPath
    )

    // Neck & sculpted head with directional facing cue.
    val shoulderPt = t.pt(pose.shoulder)
    val neckTopPt = t.pt(pose.neckTop)
    val headPt = t.pt(pose.head)
    drawTaperedLimb(shoulderPt, neckTopPt, neckStartR, neckEndR, nearColor, scratchPath)
    drawHeadWithFacingCue(
        neckTop = neckTopPt,
        headCenter = headPt,
        radius = t.len(0.105f),
        fillColor = nearColor,
        visorColor = WodColors.Canvas,
        path = scratchPath
    )

    // Layer 4: Near leg + tilted-normal foot.
    drawTaperedLimb(t.pt(pose.hip), t.pt(pose.knee), thighStartR, thighEndR, nearColor, scratchPath)
    drawTaperedLimb(t.pt(pose.knee), t.pt(pose.ankle), shinStartR, shinEndR, nearColor, scratchPath)
    drawFootSegment(t.pt(pose.heel), t.pt(pose.toe), footHeelR, footToeR, nearColor, scratchPath)

    // Layer 5: Near ring strap (ending cleanly at top rim) & hoop, then near arm gripping bottom rim.
    if (prop is EquipmentProp.Rings && pose.hasRing) {
        val nearAnchor = t.pt(pose.ringAnchor)
        val nearStrapEnd = t.pt(pose.ringStrapEnd)
        val nearRing = t.pt(pose.ringCenter)
        drawLine(
            color = WodColors.StageRig,
            start = nearAnchor,
            end = nearStrapEnd,
            strokeWidth = 2.5.dp.toPx()
        )
        drawCircle(
            color = WodColors.Volt,
            radius = t.len(prop.ringRadius),
            center = nearRing,
            style = Stroke(width = 3.dp.toPx())
        )
    }

    drawTaperedLimb(shoulderPt, t.pt(pose.nearElbow), upperArmStartR, upperArmEndR, nearColor, scratchPath)
    drawTaperedLimb(t.pt(pose.nearElbow), t.pt(pose.nearHand), forearmStartR, forearmEndR, nearColor, scratchPath)

    // Subtle articulation markers for hip, mid-spine, knee, shoulder, elbow.
    val jointDot = t.len(0.017f).coerceIn(1.6.dp.toPx(), 2.8.dp.toPx())
    drawCircle(jointColor, radius = jointDot, center = t.pt(pose.hip))
    drawCircle(jointColor, radius = jointDot * 0.85f, center = t.pt(pose.midSpine))
    drawCircle(jointColor, radius = jointDot, center = t.pt(pose.knee))
    drawCircle(jointColor, radius = jointDot, center = shoulderPt)
    drawCircle(jointColor, radius = jointDot * 0.85f, center = t.pt(pose.nearElbow))

    // Contact point highlights driven directly by Keyframe.contacts.
    val contactDot = 3.2.dp.toPx()
    val contacts = pose.activeContacts
    if (Contact.RINGS_GRIP in contacts && pose.hasRing) {
        drawCircle(WodColors.Volt, radius = contactDot, center = t.pt(pose.nearHand))
    }
    if (Contact.HEELS_PINNED in contacts) {
        drawCircle(WodColors.Volt.copy(alpha = 0.78f), radius = contactDot * 0.85f, center = t.pt(pose.heel))
    }
    if (Contact.FEET_FLAT in contacts) {
        drawCircle(WodColors.Volt.copy(alpha = 0.8f), radius = contactDot * 0.8f, center = t.pt(pose.heel))
        drawCircle(WodColors.Volt.copy(alpha = 0.8f), radius = contactDot * 0.8f, center = t.pt(pose.toe))
    }
}

/**
 * Draws a tapered anatomical limb segment (quad + rounded joint end-caps) using the reused [path].
 */
private fun DrawScope.drawTaperedLimb(
    start: Offset,
    end: Offset,
    startRadius: Float,
    endRadius: Float,
    color: Color,
    path: Path
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy)
    if (len < 1e-3f) {
        drawCircle(color = color, radius = startRadius, center = start)
        return
    }
    val nx = -dy / len
    val ny = dx / len

    path.reset()
    path.moveTo(start.x + nx * startRadius, start.y + ny * startRadius)
    path.lineTo(end.x + nx * endRadius, end.y + ny * endRadius)
    path.lineTo(end.x - nx * endRadius, end.y - ny * endRadius)
    path.lineTo(start.x - nx * startRadius, start.y - ny * startRadius)
    path.close()

    drawPath(path = path, color = color)
    drawCircle(color = color, radius = startRadius, center = start)
    drawCircle(color = color, radius = endRadius, center = end)
}

/**
 * Lifts the tapered foot capsule along the sole's upward normal so flat and tilted feet
 * (e.g. Ring Row 42°-69° heel pivot) rest cleanly on their floor contact edge.
 */
private fun DrawScope.drawFootSegment(
    heel: Offset,
    toe: Offset,
    heelRadius: Float,
    toeRadius: Float,
    color: Color,
    path: Path
) {
    val dx = toe.x - heel.x
    val dy = toe.y - heel.y
    val len = hypot(dx, dy).coerceAtLeast(1e-3f)
    // Screen-space upward normal from heel -> toe vector (points toward shin/ankle).
    val upX = dy / len
    val upY = -dx / len
    val liftedHeel = Offset(heel.x + upX * heelRadius, heel.y + upY * heelRadius)
    val liftedToe = Offset(toe.x + upX * toeRadius, toe.y + upY * toeRadius)
    drawTaperedLimb(liftedHeel, liftedToe, heelRadius, toeRadius, color, path)
}

/**
 * Draws the athlete's head with a subtle forward chin/nose contour and brow visor notch
 * oriented perpendicular to the neck axis (works upright in Squat and reclined in Ring Row).
 */
private fun DrawScope.drawHeadWithFacingCue(
    neckTop: Offset,
    headCenter: Offset,
    radius: Float,
    fillColor: Color,
    visorColor: Color,
    path: Path
) {
    val dx = headCenter.x - neckTop.x
    val dy = headCenter.y - neckTop.y
    val len = hypot(dx, dy).coerceAtLeast(1e-3f)
    val upX = dx / len
    val upY = dy / len
    // Forward face normal in screen coordinates (Y-DOWN): (-upY, upX).
    val fwdX = -upY
    val fwdY = upX

    drawCircle(color = fillColor, radius = radius, center = headCenter)

    // Subtle forward chin/face profile wedge extending 20% past the cranium radius.
    path.reset()
    path.moveTo(
        headCenter.x + fwdX * radius * 0.72f + upX * radius * 0.42f,
        headCenter.y + fwdY * radius * 0.72f + upY * radius * 0.42f
    )
    path.lineTo(
        headCenter.x + fwdX * radius * 1.18f - upX * radius * 0.08f,
        headCenter.y + fwdY * radius * 1.18f - upY * radius * 0.08f
    )
    path.lineTo(
        headCenter.x + fwdX * radius * 0.92f - upX * radius * 0.56f,
        headCenter.y + fwdY * radius * 0.92f - upY * radius * 0.56f
    )
    path.lineTo(
        headCenter.x + fwdX * radius * 0.28f - upX * radius * 0.78f,
        headCenter.y + fwdY * radius * 0.28f - upY * radius * 0.78f
    )
    path.close()
    drawPath(path = path, color = fillColor)

    // Crisp minimalist studio visor notch marking gaze direction.
    val visorStart = Offset(
        headCenter.x + fwdX * radius * 0.52f + upX * radius * 0.14f,
        headCenter.y + fwdY * radius * 0.52f + upY * radius * 0.14f
    )
    val visorEnd = Offset(
        headCenter.x + fwdX * radius * 1.06f + upX * radius * 0.06f,
        headCenter.y + fwdY * radius * 1.06f + upY * radius * 0.06f
    )
    drawLine(
        color = visorColor,
        start = visorStart,
        end = visorEnd,
        strokeWidth = (radius * 0.20f).coerceIn(1.5.dp.toPx(), 2.8.dp.toPx()),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawTorso(
    hip: Offset,
    midSpine: Offset,
    shoulder: Offset,
    hipHalfWidth: Float,
    waistHalfWidth: Float,
    chestHalfWidth: Float,
    color: Color,
    path: Path
) {
    fun normal(a: Offset, b: Offset): Offset {
        val ang = atan2(b.y - a.y, b.x - a.x)
        return Offset(-sin(ang), cos(ang))
    }

    val nLower = normal(hip, midSpine)
    val nUpper = normal(midSpine, shoulder)
    val nMid = Offset((nLower.x + nUpper.x) / 2f, (nLower.y + nUpper.y) / 2f)

    path.reset()
    path.moveTo(hip.x + nLower.x * hipHalfWidth, hip.y + nLower.y * hipHalfWidth)
    path.lineTo(midSpine.x + nMid.x * waistHalfWidth, midSpine.y + nMid.y * waistHalfWidth)
    path.lineTo(shoulder.x + nUpper.x * chestHalfWidth, shoulder.y + nUpper.y * chestHalfWidth)
    path.lineTo(shoulder.x - nUpper.x * chestHalfWidth, shoulder.y - nUpper.y * chestHalfWidth)
    path.lineTo(midSpine.x - nMid.x * waistHalfWidth, midSpine.y - nMid.y * waistHalfWidth)
    path.lineTo(hip.x - nLower.x * hipHalfWidth, hip.y - nLower.y * hipHalfWidth)
    path.close()

    drawPath(path = path, color = color)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
    )
}
