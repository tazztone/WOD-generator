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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.wodgen.ultimate.engine.animation.EquipmentProp
import com.wodgen.ultimate.engine.animation.ExerciseAnimationSpec
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.MutableEvaluatedPose
import com.wodgen.ultimate.engine.animation.MutableVec2
import com.wodgen.ultimate.engine.animation.WorldRect
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ui = LocalesUi.get(lang)
    val locale = remember(lang) { Locale.forLanguageTag(lang) }
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    // Progress stored in mutableFloatStateOf and read ONLY inside Canvas draw scope
    // to prevent full-stage recompositions at 60-120 Hz.
    val progressState = remember(spec.exerciseId, reducedMotion) {
        mutableFloatStateOf(if (reducedMotion) spec.teachingFrameT else 0f)
    }
    var isPlaying by remember(spec.exerciseId, reducedMotion) {
        mutableStateOf(!reducedMotion)
    }
    var activePhaseIndex by remember(spec.exerciseId, reducedMotion) {
        mutableIntStateOf(
            KinematicsEvaluator.resolvePhaseIndex(
                spec.phases,
                if (reducedMotion) spec.teachingFrameT else 0f
            )
        )
    }
    val poseBuffer = remember(spec.exerciseId) { MutableEvaluatedPose() }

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

    LaunchedEffect(spec.exerciseId, isPlaying, isLifecycleStarted) {
        if (!isPlaying || !isLifecycleStarted) return@LaunchedEffect
        var lastFrameNanos: Long? = null
        val durationSec = (spec.cycleDurationMs / 1000f).coerceAtLeast(0.5f)
        while (true) {
            withFrameNanos { nowNanos ->
                val prev = lastFrameNanos
                lastFrameNanos = nowNanos
                if (prev != null) {
                    val dtSec = ((nowNanos - prev) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val nextT = KinematicsEvaluator.wrapUnit(progressState.floatValue + dtSec / durationSec)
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

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WodColors.Canvas,
        border = BorderStroke(1.dp, WodColors.Line),
        modifier = modifier
            .fillMaxWidth()
            .height(196.dp)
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

                val transform = StageTransform.fit(
                    viewport = spec.viewport,
                    canvasWidth = size.width,
                    canvasHeight = size.height
                )

                drawStageEnvironment(spec.prop, spec.viewport, transform)
                drawPoseAndProps(spec.prop, poseBuffer, transform)

                // Slim bottom cycle progress hairline (drawn in Canvas -> zero recomposition).
                val barY = size.height - 2.dp.toPx()
                val barStroke = 2.5.dp.toPx()
                drawLine(
                    color = WodColors.LineStrong.copy(alpha = 0.4f),
                    start = Offset(0f, barY),
                    end = Offset(size.width, barY),
                    strokeWidth = barStroke
                )
                drawLine(
                    color = WodColors.Volt,
                    start = Offset(0f, barY),
                    end = Offset(size.width * t.coerceIn(0f, 1f), barY),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round
                )
            }

            // Subtle translucent pause pill indicator in bottom center when paused.
            AnimatedVisibility(
                visible = !isPlaying,
                enter = fadeIn(animationSpec = tween(140)),
                exit = fadeOut(animationSpec = tween(120)),
                modifier = Modifier
                    .align(Alignment.Center)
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
            // When paused, tapping steps directly to the next phase's inspect frame.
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

            // Top-right explicit Play/Pause affordance (full 48dp touch target).
            IconButton(
                onClick = togglePlayback,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .testTag("anim_play_pause_button")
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

            // Subtle tempo / inspect hint at bottom left.
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, end = 12.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isPlaying) ui.animTeachingTempo else "${ui.animPaused} · ${ui.animStepPhaseHint}",
                    fontFamily = MonoFont,
                    fontSize = 10.sp,
                    color = WodColors.InkDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private class StageTransform(
    private val scale: Float,
    private val offsetX: Float,
    private val offsetY: Float
) {
    fun px(worldX: Float): Float = offsetX + worldX * scale
    fun py(worldY: Float): Float = offsetY - worldY * scale
    fun len(worldLen: Float): Float = worldLen * scale
    fun pt(v: MutableVec2): Offset = Offset(px(v.x), py(v.y))

    companion object {
        fun fit(viewport: WorldRect, canvasWidth: Float, canvasHeight: Float): StageTransform {
            val padX = canvasWidth * 0.06f
            val padTop = canvasHeight * 0.14f
            val padBottom = canvasHeight * 0.12f
            val availW = (canvasWidth - padX * 2f).coerceAtLeast(1f)
            val availH = (canvasHeight - padTop - padBottom).coerceAtLeast(1f)
            val uniformScale = min(availW / viewport.width, availH / viewport.height)
            val ox = padX + (availW - viewport.width * uniformScale) / 2f - viewport.minX * uniformScale
            val oy = padTop + (availH - viewport.height * uniformScale) / 2f + viewport.maxY * uniformScale
            return StageTransform(uniformScale, ox, oy)
        }
    }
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
        // Anchor bracket collar.
        drawCircle(
            color = WodColors.InkMuted,
            radius = 3.5.dp.toPx(),
            center = Offset(t.px(prop.anchor.x), t.py(prop.anchor.y))
        )
    }
}

private fun DrawScope.drawPoseAndProps(
    prop: EquipmentProp,
    pose: MutableEvaluatedPose,
    t: StageTransform
) {
    val legThickness = t.len(0.115f).coerceIn(5.dp.toPx(), 16.dp.toPx())
    val shinThickness = t.len(0.085f).coerceIn(4.dp.toPx(), 12.dp.toPx())
    val armThickness = t.len(0.072f).coerceIn(3.5.dp.toPx(), 10.dp.toPx())
    val forearmThickness = t.len(0.058f).coerceIn(3.dp.toPx(), 8.5.dp.toPx())
    val footThickness = t.len(0.050f).coerceIn(3.dp.toPx(), 7.dp.toPx())
    val neckThickness = t.len(0.068f).coerceIn(3.dp.toPx(), 9.dp.toPx())

    val nearColor = WodColors.Ink
    val farColor = WodColors.FigureFar
    val jointColor = WodColors.FigureJoint

    // Layer 1: Back ring strap & ring (if Rings).
    if (prop is EquipmentProp.Rings && pose.hasRing) {
        val farAnchor = Offset(t.px(pose.ringAnchor.x - 0.045f), t.py(pose.ringAnchor.y + 0.018f))
        val farRing = Offset(t.px(pose.ringCenter.x - 0.045f), t.py(pose.ringCenter.y + 0.018f))
        drawLine(
            color = WodColors.FigureFar,
            start = farAnchor,
            end = farRing,
            strokeWidth = 2.dp.toPx()
        )
        drawCircle(
            color = WodColors.FigureFar,
            radius = t.len(prop.ringRadius),
            center = farRing,
            style = Stroke(width = 2.5.dp.toPx())
        )
    }

    // Layer 2: Far limbs (muted slate for depth separation).
    val footLift = Offset(0f, -footThickness * 0.5f)
    drawCapsule(t.pt(pose.farHeel) + footLift, t.pt(pose.farToe) + footLift, footThickness, farColor)
    drawCapsule(t.pt(pose.farAnkle), t.pt(pose.farKnee), shinThickness, farColor)
    drawCapsule(t.pt(pose.farKnee), t.pt(pose.hip), legThickness, farColor)
    drawCapsule(t.pt(pose.shoulder), t.pt(pose.farElbow), armThickness, farColor)
    drawCapsule(t.pt(pose.farElbow), t.pt(pose.farHand), forearmThickness, farColor)

    // Layer 3: Sculpted multi-segment torso (pelvis -> midSpine -> shoulder).
    drawTorso(
        hip = t.pt(pose.hip),
        midSpine = t.pt(pose.midSpine),
        shoulder = t.pt(pose.shoulder),
        hipHalfWidth = t.len(0.088f),
        waistHalfWidth = t.len(0.072f),
        chestHalfWidth = t.len(0.098f),
        color = nearColor
    )

    // Neck & head.
    drawCapsule(t.pt(pose.shoulder), t.pt(pose.neckTop), neckThickness, nearColor)
    drawCircle(
        color = nearColor,
        radius = t.len(0.105f),
        center = t.pt(pose.head)
    )

    // Layer 4: Near leg + split heel/toe foot.
    drawCapsule(t.pt(pose.hip), t.pt(pose.knee), legThickness, nearColor)
    drawCapsule(t.pt(pose.knee), t.pt(pose.ankle), shinThickness, nearColor)
    drawCapsule(t.pt(pose.heel) + footLift, t.pt(pose.toe) + footLift, footThickness, nearColor)

    // Layer 5: Near ring strap & ring behind near hand grip, then near arm on top.
    if (prop is EquipmentProp.Rings && pose.hasRing) {
        val nearAnchor = t.pt(pose.ringAnchor)
        val nearRing = t.pt(pose.ringCenter)
        drawLine(
            color = WodColors.StageRig,
            start = nearAnchor,
            end = nearRing,
            strokeWidth = 2.5.dp.toPx()
        )
        drawCircle(
            color = WodColors.Volt,
            radius = t.len(prop.ringRadius),
            center = nearRing,
            style = Stroke(width = 3.dp.toPx())
        )
    }

    drawCapsule(t.pt(pose.shoulder), t.pt(pose.nearElbow), armThickness, nearColor)
    drawCapsule(t.pt(pose.nearElbow), t.pt(pose.nearHand), forearmThickness, nearColor)

    // Subtle articulation markers for hip, mid-spine, knee, shoulder, elbow.
    val jointDot = t.len(0.018f).coerceIn(1.8.dp.toPx(), 3.dp.toPx())
    drawCircle(jointColor, radius = jointDot, center = t.pt(pose.hip))
    drawCircle(jointColor, radius = jointDot * 0.85f, center = t.pt(pose.midSpine))
    drawCircle(jointColor, radius = jointDot, center = t.pt(pose.knee))
    drawCircle(jointColor, radius = jointDot, center = t.pt(pose.shoulder))
    drawCircle(jointColor, radius = jointDot * 0.85f, center = t.pt(pose.nearElbow))

    // Highlight active contact points in Volt (planted heel/toe or gripped ring hand).
    val contactDot = 3.2.dp.toPx()
    if (prop is EquipmentProp.Rings && pose.hasRing) {
        drawCircle(WodColors.Volt, radius = contactDot, center = t.pt(pose.nearHand))
        drawCircle(WodColors.Volt.copy(alpha = 0.7f), radius = contactDot * 0.85f, center = t.pt(pose.heel))
    } else {
        // Highlight grounded heel and toe contacts for flat-foot verification.
        drawCircle(WodColors.Volt.copy(alpha = 0.8f), radius = contactDot * 0.8f, center = t.pt(pose.heel))
        drawCircle(WodColors.Volt.copy(alpha = 0.8f), radius = contactDot * 0.8f, center = t.pt(pose.toe))
    }
}

private fun DrawScope.drawCapsule(
    start: Offset,
    end: Offset,
    width: Float,
    color: Color
) {
    drawLine(
        color = color,
        start = start,
        end = end,
        strokeWidth = width,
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
    color: Color
) {
    fun normal(a: Offset, b: Offset): Offset {
        val ang = atan2(b.y - a.y, b.x - a.x)
        return Offset(-sin(ang), cos(ang))
    }

    val nLower = normal(hip, midSpine)
    val nUpper = normal(midSpine, shoulder)
    val nMid = Offset((nLower.x + nUpper.x) / 2f, (nLower.y + nUpper.y) / 2f)

    val path = Path().apply {
        moveTo(hip.x + nLower.x * hipHalfWidth, hip.y + nLower.y * hipHalfWidth)
        lineTo(midSpine.x + nMid.x * waistHalfWidth, midSpine.y + nMid.y * waistHalfWidth)
        lineTo(shoulder.x + nUpper.x * chestHalfWidth, shoulder.y + nUpper.y * chestHalfWidth)
        lineTo(shoulder.x - nUpper.x * chestHalfWidth, shoulder.y - nUpper.y * chestHalfWidth)
        lineTo(midSpine.x - nMid.x * waistHalfWidth, midSpine.y - nMid.y * waistHalfWidth)
        lineTo(hip.x - nLower.x * hipHalfWidth, hip.y - nLower.y * hipHalfWidth)
        close()
    }
    drawPath(path = path, color = color)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
    )
}
