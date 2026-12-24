package com.wodgen.ultimate.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.wodgen.ultimate.engine.animation.Contact
import com.wodgen.ultimate.engine.animation.EquipmentProp
import com.wodgen.ultimate.engine.animation.FormGuide
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.MotionPathData
import com.wodgen.ultimate.engine.animation.MotionPathTarget
import com.wodgen.ultimate.engine.animation.MutableEvaluatedPose
import com.wodgen.ultimate.engine.animation.MutableVec2
import com.wodgen.ultimate.engine.animation.PhaseKey
import com.wodgen.ultimate.engine.animation.PhaseWindow
import com.wodgen.ultimate.engine.animation.Vec2
import com.wodgen.ultimate.engine.animation.WorldRect
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

internal class StageTransform {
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

internal fun DrawScope.drawStageEnvironment(
    prop: EquipmentProp,
    viewport: WorldRect,
    t: StageTransform,
    scratchPath: Path
) {
    val floorY = t.py(0f)
    drawLine(
        color = WodColors.StageFloor,
        start = Offset(0f, floorY),
        end = Offset(size.width, floorY),
        strokeWidth = 1.5.dp.toPx()
    )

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

    when (prop) {
        is EquipmentProp.Rings -> {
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

        is EquipmentProp.PullupBar -> {
            val beamY = t.py(prop.rigBeamY)
            val barPt = t.pt(prop.anchor)
            val leftX = t.px(prop.anchor.x - 0.50f)
            val rightX = t.px(prop.anchor.x + 0.50f)
            // Overhead rig crossbeam + vertical bar bracket.
            drawLine(
                color = WodColors.StageRig.copy(alpha = 0.7f),
                start = Offset(leftX, beamY),
                end = Offset(rightX, beamY),
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = WodColors.StageRig,
                start = Offset(barPt.x, beamY),
                end = barPt,
                strokeWidth = 2.5.dp.toPx()
            )
            drawCircle(
                color = WodColors.StageRig,
                radius = 4.5.dp.toPx(),
                center = barPt
            )
        }

        is EquipmentProp.AbMat -> {
            val leftX = t.px(prop.x - prop.width * 0.5f)
            val rightX = t.px(prop.x + prop.width * 0.5f)
            val peakX = t.px(prop.x + prop.width * 0.08f)
            val peakY = t.py(prop.height)
            scratchPath.reset()
            scratchPath.moveTo(leftX, floorY)
            scratchPath.quadraticTo(peakX, peakY - t.len(prop.height * 0.45f), rightX, floorY)
            scratchPath.close()
            drawPath(path = scratchPath, color = WodColors.PanelHover)
            drawPath(
                path = scratchPath,
                color = WodColors.StageRig,
                style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)
            )
        }

        else -> Unit
    }
}

internal fun DrawScope.drawMotionPathArc(
    motionPath: MotionPathData,
    target: MotionPathTarget,
    pose: MutableEvaluatedPose,
    t: StageTransform,
    scratchJoint: MutableVec2
) {
    val points = motionPath.points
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

    // Directional chevron at peak transition so paused / reduced-motion frames show travel direction.
    val peakIdx = motionPath.peakIndex
    val dir = motionPath.approachDir
    if (peakIdx in points.indices && hypot(dir.x, dir.y) > 0.5f) {
        val peakPt = t.pt(points[peakIdx])
        // World Y-UP -> screen Y-DOWN.
        val sx = dir.x
        val sy = -dir.y
        val wingLen = 5.dp.toPx()
        val backX = -sx * wingLen * 0.82f
        val backY = -sy * wingLen * 0.82f
        val perpX = -sy * wingLen * 0.58f
        val perpY = sx * wingLen * 0.58f
        val chevronColor = WodColors.Volt.copy(alpha = 0.65f)
        val chevronStroke = 1.5.dp.toPx()
        drawLine(
            color = chevronColor,
            start = Offset(peakPt.x + backX + perpX, peakPt.y + backY + perpY),
            end = peakPt,
            strokeWidth = chevronStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = chevronColor,
            start = Offset(peakPt.x + backX - perpX, peakPt.y + backY - perpY),
            end = peakPt,
            strokeWidth = chevronStroke,
            cap = StrokeCap.Round
        )
    }

    // Active driver-joint position bead highlighted directly on the arc.
    if (KinematicsEvaluator.readDriverJointInto(target, pose, scratchJoint)) {
        val activePt = t.pt(scratchJoint)
        drawCircle(
            color = WodColors.Volt.copy(alpha = 0.26f),
            radius = 5.5.dp.toPx(),
            center = activePt
        )
        drawCircle(
            color = WodColors.Volt,
            radius = 2.7.dp.toPx(),
            center = activePt
        )
    }
}

internal fun DrawScope.drawFormGuide(
    guide: FormGuide,
    prop: EquipmentProp,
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
                pose.phaseKey == PhaseKey.LOWER ||
                pose.phaseKey == PhaseKey.DESCEND ||
                pose.phaseKey == PhaseKey.BOTTOM ||
                pose.phaseKey == PhaseKey.PUSH
            if (!active) return
            val anklePt = t.pt(pose.ankle)
            val shoulderPt = t.pt(pose.shoulder)
            val dx = shoulderPt.x - anklePt.x
            val dy = shoulderPt.y - anklePt.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val lift = t.len(0.145f)
            // Always offset above the torso in screen space (ny <= 0) for both ring row and prone push-up.
            var nx = (-dy / len) * lift
            var ny = (dx / len) * lift
            if (ny > 0f) {
                nx = -nx
                ny = -ny
            }
            drawLine(
                color = guideColor,
                start = Offset(anklePt.x + nx, anklePt.y + ny),
                end = Offset(shoulderPt.x + nx, shoulderPt.y + ny),
                strokeWidth = guideStroke,
                pathEffect = dashEffect
            )
        }

        FormGuide.BAR_PATH_LINE -> {
            // Vertical midfoot bar-path plumb line from floor to lockout height.
            val midfootX = t.px(pose.ankle.x + 0.065f)
            drawLine(
                color = guideColor.copy(alpha = 0.55f),
                start = Offset(midfootX, t.py(0.02f)),
                end = Offset(midfootX, t.py(1.06f)),
                strokeWidth = guideStroke,
                pathEffect = dashEffect
            )
        }

        FormGuide.CHIN_OVER_BAR -> {
            if (pose.phaseKey != PhaseKey.SQUEEZE || prop !is EquipmentProp.PullupBar) return
            val barY = t.py(prop.anchor.y)
            drawLine(
                color = guideColor,
                start = Offset(t.px(prop.anchor.x - 0.36f), barY),
                end = Offset(t.px(prop.anchor.x + 0.24f), barY),
                strokeWidth = guideStroke,
                pathEffect = dashEffect
            )
        }
    }
}

internal fun DrawScope.drawPoseAndProps(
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

    // Layer 1: Far props (back ring strap, far barbell ghost rim, far dumbbell).
    when {
        prop is EquipmentProp.Rings && pose.hasRing -> {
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
            drawLine(WodColors.FigureFar, farAnchor, farStrapEnd, strokeWidth = 2.dp.toPx())
            drawCircle(WodColors.FigureFar, radius = t.len(prop.ringRadius), center = farRing, style = Stroke(width = 2.5.dp.toPx()))
        }

        prop is EquipmentProp.Barbell && pose.hasBarbell -> {
            val farBar = Offset(
                t.px(pose.barbellCenter.x + KinematicsEvaluator.FAR_OFFSET_X),
                t.py(pose.barbellCenter.y + KinematicsEvaluator.FAR_OFFSET_Y)
            )
            drawCircle(
                color = WodColors.FigureFar.copy(alpha = 0.42f),
                radius = t.len(prop.plateRadius),
                center = farBar,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        prop is EquipmentProp.Dumbbell -> {
            drawDumbbell(t.pt(pose.farHand), prop, t, WodColors.FigureFar.copy(alpha = 0.55f), WodColors.Canvas.copy(alpha = 0.4f))
        }
    }

    // Layer 2: Far limbs.
    drawFootSegment(t.pt(pose.farHeel), t.pt(pose.farToe), footHeelR, footToeR, farColor, scratchPath)
    drawTaperedLimb(t.pt(pose.farKnee), t.pt(pose.farAnkle), shinStartR, shinEndR, farColor, scratchPath)
    drawTaperedLimb(t.pt(pose.farHip), t.pt(pose.farKnee), thighStartR, thighEndR, farColor, scratchPath)
    drawTaperedLimb(t.pt(pose.farShoulder), t.pt(pose.farElbow), upperArmStartR, upperArmEndR, farColor, scratchPath)
    drawTaperedLimb(t.pt(pose.farElbow), t.pt(pose.farHand), forearmStartR, forearmEndR, farColor, scratchPath)

    // Layer 3: Sculpted torso, neck & head.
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

    // Layer 4: Near leg + foot.
    drawTaperedLimb(t.pt(pose.hip), t.pt(pose.knee), thighStartR, thighEndR, nearColor, scratchPath)
    drawTaperedLimb(t.pt(pose.knee), t.pt(pose.ankle), shinStartR, shinEndR, nearColor, scratchPath)
    drawFootSegment(t.pt(pose.heel), t.pt(pose.toe), footHeelR, footToeR, nearColor, scratchPath)

    // Layer 5: Near rings (behind near hand) + near arm + foreground barbell/dumbbell.
    if (prop is EquipmentProp.Rings && pose.hasRing) {
        drawLine(WodColors.StageRig, t.pt(pose.ringAnchor), t.pt(pose.ringStrapEnd), strokeWidth = 2.5.dp.toPx())
        drawCircle(
            color = WodColors.Volt,
            radius = t.len(prop.ringRadius),
            center = t.pt(pose.ringCenter),
            style = Stroke(width = 3.dp.toPx())
        )
    }

    drawTaperedLimb(shoulderPt, t.pt(pose.nearElbow), upperArmStartR, upperArmEndR, nearColor, scratchPath)
    drawTaperedLimb(t.pt(pose.nearElbow), t.pt(pose.nearHand), forearmStartR, forearmEndR, nearColor, scratchPath)

    when {
        prop is EquipmentProp.Barbell && pose.hasBarbell -> {
            drawBarbellPlate(t.pt(pose.barbellCenter), prop, t)
        }
        prop is EquipmentProp.Dumbbell -> {
            drawDumbbell(t.pt(pose.nearHand), prop, t, WodColors.StageRig, WodColors.PanelHover)
        }
        prop is EquipmentProp.PullupBar -> {
            val barPt = t.pt(prop.anchor)
            drawCircle(WodColors.InkMuted, radius = 3.2.dp.toPx(), center = barPt)
        }
    }

    // Articulation markers.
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
    if (Contact.BAR_GRIP in contacts) {
        drawCircle(WodColors.Volt, radius = contactDot, center = t.pt(pose.nearHand))
    }
    if (Contact.HANDS_PINNED in contacts) {
        drawCircle(WodColors.Volt, radius = contactDot * 0.9f, center = t.pt(pose.nearHand))
    }
    if (Contact.HEELS_PINNED in contacts) {
        drawCircle(WodColors.Volt.copy(alpha = 0.78f), radius = contactDot * 0.85f, center = t.pt(pose.heel))
    }
    if (Contact.TOES_PINNED in contacts) {
        drawCircle(WodColors.Volt.copy(alpha = 0.82f), radius = contactDot * 0.85f, center = t.pt(pose.toe))
    }
    if (Contact.FEET_FLAT in contacts) {
        drawCircle(WodColors.Volt.copy(alpha = 0.8f), radius = contactDot * 0.8f, center = t.pt(pose.heel))
        drawCircle(WodColors.Volt.copy(alpha = 0.8f), radius = contactDot * 0.8f, center = t.pt(pose.toe))
    }
    if (Contact.BAR_ON_FLOOR in contacts && prop is EquipmentProp.Barbell && pose.hasBarbell) {
        val barFloorPt = Offset(t.px(pose.barbellCenter.x), t.py(0f))
        drawCircle(WodColors.Volt.copy(alpha = 0.85f), radius = contactDot * 0.85f, center = barFloorPt)
    }
}

internal fun DrawScope.drawScrubTrack(
    t: Float,
    phases: List<PhaseWindow>,
    isScrubbing: Boolean,
    isPlaying: Boolean
) {
    val barY = size.height - 4.dp.toPx()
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

    // Hairline vertical phase boundary ticks along scrub track.
    val tickHalfH = 3.5.dp.toPx()
    val tickStroke = 1.2.dp.toPx()
    for (i in phases.indices) {
        val startT = phases[i].startT
        if (startT > 0.01f && startT < 0.99f) {
            val tx = size.width * startT
            val passed = startT <= clampedT
            drawLine(
                color = if (passed) WodColors.Ink.copy(alpha = 0.55f) else WodColors.LineStrong.copy(alpha = 0.9f),
                start = Offset(tx, barY - tickHalfH),
                end = Offset(tx, barY + tickHalfH),
                strokeWidth = tickStroke,
                cap = StrokeCap.Round
            )
        }
    }

    if (isScrubbing || !isPlaying) {
        drawCircle(
            color = WodColors.Volt,
            radius = if (isScrubbing) 5.5.dp.toPx() else 3.5.dp.toPx(),
            center = Offset(fillX.coerceIn(4.dp.toPx(), size.width - 4.dp.toPx()), barY)
        )
    }
}

private fun DrawScope.drawBarbellPlate(
    center: Offset,
    prop: EquipmentProp.Barbell,
    t: StageTransform
) {
    val plateR = t.len(prop.plateRadius)
    val hubR = (plateR * 0.28f).coerceAtLeast(3.dp.toPx())
    // Translucent dark bumper disc keeps joints behind the plate legible in side profile.
    drawCircle(color = WodColors.Canvas.copy(alpha = 0.52f), radius = plateR, center = center)
    drawCircle(
        color = WodColors.StageRig,
        radius = plateR,
        center = center,
        style = Stroke(width = 2.6.dp.toPx())
    )
    drawCircle(
        color = WodColors.InkMuted.copy(alpha = 0.75f),
        radius = hubR,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )
    drawCircle(color = WodColors.Volt, radius = 2.4.dp.toPx(), center = center)
}

private fun DrawScope.drawDumbbell(
    center: Offset,
    prop: EquipmentProp.Dumbbell,
    t: StageTransform,
    strokeColor: Color,
    fillColor: Color
) {
    val headR = t.len(prop.headRadius).coerceIn(3.5.dp.toPx(), 10.dp.toPx())
    val halfHandle = t.len(prop.handleHalfLen).coerceIn(2.5.dp.toPx(), 7.dp.toPx())
    val leftHead = Offset(center.x - halfHandle, center.y)
    val rightHead = Offset(center.x + halfHandle, center.y)

    drawLine(
        color = strokeColor,
        start = leftHead,
        end = rightHead,
        strokeWidth = 2.5.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(color = fillColor, radius = headR, center = leftHead)
    drawCircle(color = strokeColor, radius = headR, center = leftHead, style = Stroke(width = 1.8.dp.toPx()))
    drawCircle(color = fillColor, radius = headR, center = rightHead)
    drawCircle(color = strokeColor, radius = headR, center = rightHead, style = Stroke(width = 1.8.dp.toPx()))
}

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
    val upX = dy / len
    val upY = -dx / len
    val liftedHeel = Offset(heel.x + upX * heelRadius, heel.y + upY * heelRadius)
    val liftedToe = Offset(toe.x + upX * toeRadius, toe.y + upY * toeRadius)
    drawTaperedLimb(liftedHeel, liftedToe, heelRadius, toeRadius, color, path)
}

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
    val fwdX = -upY
    val fwdY = upX

    drawCircle(color = fillColor, radius = radius, center = headCenter)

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
