package com.wodgen.ultimate.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.wodgen.ultimate.engine.animation.DumbbellOrientation
import com.wodgen.ultimate.engine.animation.EquipmentProp
import com.wodgen.ultimate.engine.animation.HandAttachment
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.LateralProfile
import com.wodgen.ultimate.engine.animation.MachineType
import com.wodgen.ultimate.engine.animation.MutablePose3D
import com.wodgen.ultimate.engine.animation.ProjectedPoint3D
import com.wodgen.ultimate.engine.animation.StageCamera3D
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val BARBELL_SLEEVE_HALF_Z = 0.56f
internal const val BARBELL_PLATE_Z = 0.46f
private const val DISC_SEGMENTS = 18
private const val JUMP_ROPE_SEGMENTS = 14

internal fun submitEnvironmentProps(
    prop: EquipmentProp,
    p3: MutablePose3D,
    lateral: LateralProfile,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    when (prop) {
        is EquipmentProp.PlyoBox -> submitBox3D(
            x0 = prop.x - prop.width * 0.5f,
            x1 = prop.x + prop.width * 0.5f,
            y0 = 0f,
            y1 = prop.height,
            z0 = -prop.depth * 0.5f,
            z1 = prop.depth * 0.5f,
            topAccent = true,
            topBias = -0.025f,
            cam = cam,
            pool = pool
        )

        is EquipmentProp.PullupBar -> {
            val barHalfZ = 0.56f
            val gripZ = lateral.gripHalfWidth.coerceAtMost(barHalfZ - 0.06f)
            pool.addRigStrut(prop.anchor.x, prop.rigBeamY, -barHalfZ, prop.anchor.x, prop.rigBeamY, barHalfZ, 3f, 0.65f, cam)
            pool.addRigStrut(prop.anchor.x, prop.rigBeamY, -barHalfZ, prop.anchor.x, prop.anchor.y, -barHalfZ, 2.5f, 0.8f, cam)
            pool.addRigStrut(prop.anchor.x, prop.rigBeamY, barHalfZ, prop.anchor.x, prop.anchor.y, barHalfZ, 2.5f, 0.8f, cam)
            pool.addRigStrut(prop.anchor.x, prop.anchor.y, -barHalfZ, prop.anchor.x, prop.anchor.y, -gripZ, 4f, 1f, cam)
            pool.addRigStrut(prop.anchor.x, prop.anchor.y, -gripZ, prop.anchor.x, prop.anchor.y, gripZ, 4f, 1f, cam)
            pool.addRigStrut(prop.anchor.x, prop.anchor.y, gripZ, prop.anchor.x, prop.anchor.y, barHalfZ, 4f, 1f, cam)
        }

        is EquipmentProp.Rings -> {
            val halfSpan = maxOf(lateral.gripHalfWidth + 0.22f, 0.46f)
            pool.addRigStrut(prop.anchor.x, prop.rigBeamY, -halfSpan, prop.anchor.x, prop.rigBeamY, halfSpan, 4f, 0.9f, cam)
            pool.addRigMount(prop.anchor.x, prop.anchor.y, -lateral.gripHalfWidth, cam)
            pool.addRigMount(prop.anchor.x, prop.anchor.y, lateral.gripHalfWidth, cam)
        }

        is EquipmentProp.AbMat -> {
            val halfW = prop.width * 0.5f
            val halfZ = 0.16f
            val x0 = prop.x - halfW
            val xMid = prop.x + halfW * 0.12f
            val x1 = prop.x + halfW
            val h = prop.height
            val backLen = hypot(xMid - x0, h).coerceAtLeast(1e-3f)
            val bnx = -h / backLen
            val bny = (xMid - x0) / backLen
            if (cam.isFaceVisible((x0 + xMid) * 0.5f, h * 0.5f, 0f, bnx, bny, 0f)) {
                pool.addQuad3D(
                    x0, 0f, -halfZ, xMid, h, -halfZ, xMid, h, halfZ, x0, 0f, halfZ,
                    light = cam.faceLight(bnx, bny, 0f), isTopAccent = false, depthBias = -0.02f, cam = cam
                )
            }
            val fwdLen = hypot(x1 - xMid, h).coerceAtLeast(1e-3f)
            val fnx = h / fwdLen
            val fny = (x1 - xMid) / fwdLen
            if (cam.isFaceVisible((xMid + x1) * 0.5f, h * 0.5f, 0f, fnx, fny, 0f)) {
                pool.addQuad3D(
                    xMid, h, -halfZ, x1, 0f, -halfZ, x1, 0f, halfZ, xMid, h, halfZ,
                    light = cam.faceLight(fnx, fny, 0f), isTopAccent = false, depthBias = -0.02f, cam = cam
                )
            }
            if (cam.isFaceVisible(prop.x, h * 0.4f, halfZ, 0f, 0f, 1f)) {
                pool.addQuad3D(
                    x0, 0f, halfZ, x1, 0f, halfZ, xMid, h, halfZ, xMid, h, halfZ,
                    light = cam.faceLight(0f, 0f, 1f), isTopAccent = false, depthBias = -0.015f, cam = cam
                )
            }
            if (cam.isFaceVisible(prop.x, h * 0.4f, -halfZ, 0f, 0f, -1f)) {
                pool.addQuad3D(
                    x0, 0f, -halfZ, x1, 0f, -halfZ, xMid, h, -halfZ, xMid, h, -halfZ,
                    light = cam.faceLight(0f, 0f, -1f), isTopAccent = false, depthBias = -0.015f, cam = cam
                )
            }
        }

        is EquipmentProp.DipBars -> {
            val x0 = prop.x - 0.36f
            val x1 = prop.x + 0.36f
            val h = prop.height
            val zL = -prop.halfWidth
            val zR = prop.halfWidth
            // Twin parallel top rails
            pool.addRigStrut(x0, h, zL, x1, h, zL, 4.2f, 1.0f, cam)
            pool.addRigStrut(x0, h, zR, x1, h, zR, 4.2f, 1.0f, cam)
            // Twin upright stanchions per side
            pool.addRigStrut(x0 + 0.06f, 0.02f, zL, x0 + 0.06f, h, zL, 3.4f, 0.85f, cam)
            pool.addRigStrut(x1 - 0.06f, 0.02f, zL, x1 - 0.06f, h, zL, 3.4f, 0.85f, cam)
            pool.addRigStrut(x0 + 0.06f, 0.02f, zR, x0 + 0.06f, h, zR, 3.4f, 0.85f, cam)
            pool.addRigStrut(x1 - 0.06f, 0.02f, zR, x1 - 0.06f, h, zR, 3.4f, 0.85f, cam)
            // Floor base rails & cross-tie
            pool.addRigStrut(x0, 0.02f, zL, x1, 0.02f, zL, 3.2f, 0.78f, cam)
            pool.addRigStrut(x0, 0.02f, zR, x1, 0.02f, zR, 3.2f, 0.78f, cam)
            pool.addRigStrut(x0 + 0.06f, 0.02f, zL, x0 + 0.06f, 0.02f, zR, 3.0f, 0.72f, cam)
        }

        is EquipmentProp.Bench -> submitBench3D(prop, lateral, cam, pool)

        is EquipmentProp.Barbell -> {
            prop.bench?.let { submitBench3D(it, lateral, cam, pool) }
        }

        is EquipmentProp.Wall -> submitWall3D(prop, cam, pool)

        is EquipmentProp.MedBall -> {
            prop.wall?.let { submitWall3D(it, cam, pool) }
        }

        is EquipmentProp.ClimbingRope -> {
            val beamHalfZ = 0.48f
            pool.addRigStrut(prop.x, prop.topY, -beamHalfZ, prop.x, prop.topY, beamHalfZ, 3.5f, 0.85f, cam)
            pool.addRigMount(prop.x, prop.topY, 0f, cam)
            val segs = 6
            val stepY = (prop.topY - 0.02f) / segs
            for (i in 0 until segs) {
                val y0 = 0.02f + i * stepY
                val y1 = y0 + stepY
                pool.addRopeSegment(prop.x, y0, 0f, prop.x, y1, 0f, 3.8f, isAccent = false, cam = cam)
            }
        }

        is EquipmentProp.MachineRig -> submitMachineRig(prop, p3, cam, pool)

        else -> Unit
    }
}

private fun submitBench3D(
    prop: EquipmentProp.Bench,
    lateral: LateralProfile,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val x0 = prop.x - prop.length * 0.5f
    val x1 = prop.x + prop.length * 0.5f
    val padBottom = (prop.height - 0.065f).coerceAtLeast(0.05f)
    val z0 = -prop.width * 0.5f
    val z1 = prop.width * 0.5f
    submitBox3D(
        x0 = x0, x1 = x1, y0 = padBottom, y1 = prop.height, z0 = z0, z1 = z1,
        topAccent = false, topBias = -0.022f, cam = cam, pool = pool
    )
    val legOffset = prop.length * 0.36f
    val legZ = prop.width * 0.38f
    pool.addRigStrut(prop.x - legOffset, 0f, 0f, prop.x - legOffset, padBottom, 0f, 4.5f, 0.9f, cam)
    pool.addRigStrut(prop.x + legOffset, 0f, 0f, prop.x + legOffset, padBottom, 0f, 4.5f, 0.9f, cam)
    pool.addRigStrut(prop.x - legOffset, 0.01f, -legZ, prop.x - legOffset, 0.01f, legZ, 3.5f, 0.85f, cam)
    pool.addRigStrut(prop.x + legOffset, 0.01f, -legZ, prop.x + legOffset, 0.01f, legZ, 3.5f, 0.85f, cam)
    pool.addRigStrut(prop.x - legOffset, padBottom * 0.55f, 0f, prop.x + legOffset, padBottom * 0.55f, 0f, 3f, 0.75f, cam)

    if (prop.hasRack) {
        val rackX = x0 + 0.14f
        val rackHalfZ = maxOf(lateral.gripHalfWidth + 0.12f, 0.42f)
        val rackTopY = prop.height + 0.62f
        pool.addRigStrut(rackX, 0f, -rackHalfZ, rackX, rackTopY, -rackHalfZ, 3.5f, 0.8f, cam)
        pool.addRigStrut(rackX, 0f, rackHalfZ, rackX, rackTopY, rackHalfZ, 3.5f, 0.8f, cam)
        pool.addRigStrut(rackX, 0.02f, -rackHalfZ, rackX, 0.02f, rackHalfZ, 3f, 0.7f, cam)
    }
}

private fun submitWall3D(
    prop: EquipmentProp.Wall,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val halfZ = prop.width * 0.5f
    pool.addWallQuad(
        prop.x, 0f, -halfZ,
        prop.x, 0f, halfZ,
        prop.x, prop.height, halfZ,
        prop.x, prop.height, -halfZ,
        cam = cam
    )
    prop.targetY?.let { targetY ->
        val insetZ = halfZ * 0.55f
        pool.addVoltLine(prop.x, targetY, -insetZ, prop.x, targetY, insetZ, 2.5f, 0.9f, cam)
    }
}

internal fun submitHandheldProps(
    prop: EquipmentProp,
    p3: MutablePose3D,
    lateral: LateralProfile,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    when {
        prop is EquipmentProp.Rings && p3.hasRing -> {
            pool.addRingStrap(p3.leftRingAnchor, p3.leftRingStrapEnd, isVolt = false, cam)
            pool.addRingLoop(p3.leftRingCenter, prop.ringRadius, isVolt = false, cam)
            pool.addRingStrap(p3.rightRingAnchor, p3.rightRingStrapEnd, isVolt = true, cam)
            pool.addRingLoop(p3.rightRingCenter, prop.ringRadius, isVolt = true, cam)
        }

        prop is EquipmentProp.Barbell && p3.hasBarbell -> {
            val gripZ = lateral.gripHalfWidth
            val sleeveHalf = maxOf(BARBELL_SLEEVE_HALF_Z, gripZ + 0.16f)
            val plateZ = maxOf(BARBELL_PLATE_Z, gripZ + 0.08f)
            val innerSplit = minOf(0.11f, gripZ * 0.65f)
            // 5-way Z split lets sleeves, hand-grips, and chest/neck midline sort accurately from any 360° orbit angle.
            pool.addBarShaftSegment(p3.barbellCenter, -sleeveHalf, -gripZ, cam)
            pool.addBarShaftSegment(p3.barbellCenter, -gripZ, -innerSplit, cam)
            pool.addBarShaftSegment(p3.barbellCenter, -innerSplit, innerSplit, cam)
            pool.addBarShaftSegment(p3.barbellCenter, innerSplit, gripZ, cam)
            pool.addBarShaftSegment(p3.barbellCenter, gripZ, sleeveHalf, cam)
            pool.addBarPlate(p3.barbellCenter, -plateZ, prop.plateRadius, cam)
            pool.addBarPlate(p3.barbellCenter, plateZ, prop.plateRadius, cam)
        }

        prop is EquipmentProp.Dumbbell -> {
            when (prop.attachment) {
                HandAttachment.CENTERED_BOTH -> {
                    pool.addDumbbell(
                        (p3.rightHand.x + p3.leftHand.x) * 0.5f,
                        (p3.rightHand.y + p3.leftHand.y) * 0.5f,
                        (p3.rightHand.z + p3.leftHand.z) * 0.5f,
                        prop.headRadius, prop.handleHalfLen, prop.orientation, cam
                    )
                }
                HandAttachment.RIGHT_ONLY -> {
                    pool.addDumbbell(
                        p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                        prop.headRadius, prop.handleHalfLen, prop.orientation, cam
                    )
                }
                HandAttachment.LEFT_ONLY -> {
                    pool.addDumbbell(
                        p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                        prop.headRadius, prop.handleHalfLen, prop.orientation, cam
                    )
                }
                HandAttachment.BOTH_HANDS -> {
                    if (lateral.gripHalfWidth <= 0.10f) {
                        pool.addDumbbell(
                            (p3.rightHand.x + p3.leftHand.x) * 0.5f,
                            (p3.rightHand.y + p3.leftHand.y) * 0.5f,
                            0f,
                            prop.headRadius, prop.handleHalfLen, prop.orientation, cam
                        )
                    } else {
                        pool.addDumbbell(
                            p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                            prop.headRadius, prop.handleHalfLen, prop.orientation, cam
                        )
                        pool.addDumbbell(
                            p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                            prop.headRadius, prop.handleHalfLen, prop.orientation, cam
                        )
                    }
                }
            }
        }

        prop is EquipmentProp.Kettlebell -> {
            when (prop.attachment) {
                HandAttachment.CENTERED_BOTH -> {
                    val hx = (p3.rightHand.x + p3.leftHand.x) * 0.5f
                    val hy = (p3.rightHand.y + p3.leftHand.y) * 0.5f
                    val hz = (p3.rightHand.z + p3.leftHand.z) * 0.5f
                    KinematicsEvaluator.computeKettlebellDirInto(
                        p3.shoulderCenter.x, p3.shoulderCenter.y, hx, hy, pool.scratchKbDir
                    )
                    pool.addKettlebell(
                        hx, hy, hz,
                        pool.scratchKbDir.x, pool.scratchKbDir.y,
                        prop.bodyRadius, prop.handleHeight, cam
                    )
                }
                HandAttachment.RIGHT_ONLY -> {
                    KinematicsEvaluator.computeKettlebellDirInto(
                        p3.rightShoulder.x, p3.rightShoulder.y, p3.rightHand.x, p3.rightHand.y, pool.scratchKbDir
                    )
                    pool.addKettlebell(
                        p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                        pool.scratchKbDir.x, pool.scratchKbDir.y,
                        prop.bodyRadius, prop.handleHeight, cam
                    )
                }
                HandAttachment.LEFT_ONLY -> {
                    KinematicsEvaluator.computeKettlebellDirInto(
                        p3.leftShoulder.x, p3.leftShoulder.y, p3.leftHand.x, p3.leftHand.y, pool.scratchKbDir
                    )
                    pool.addKettlebell(
                        p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                        pool.scratchKbDir.x, pool.scratchKbDir.y,
                        prop.bodyRadius, prop.handleHeight, cam
                    )
                }
                HandAttachment.BOTH_HANDS -> {
                    KinematicsEvaluator.computeKettlebellDirInto(
                        p3.leftShoulder.x, p3.leftShoulder.y, p3.leftHand.x, p3.leftHand.y, pool.scratchKbDir
                    )
                    pool.addKettlebell(
                        p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                        pool.scratchKbDir.x, pool.scratchKbDir.y,
                        prop.bodyRadius, prop.handleHeight, cam
                    )
                    KinematicsEvaluator.computeKettlebellDirInto(
                        p3.rightShoulder.x, p3.rightShoulder.y, p3.rightHand.x, p3.rightHand.y, pool.scratchKbDir
                    )
                    pool.addKettlebell(
                        p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                        pool.scratchKbDir.x, pool.scratchKbDir.y,
                        prop.bodyRadius, prop.handleHeight, cam
                    )
                }
            }
        }

        prop is EquipmentProp.MedBall -> {
            val bx = if (p3.hasPropTarget) p3.propTarget.x else (p3.rightHand.x + p3.leftHand.x) * 0.5f
            val by = if (p3.hasPropTarget) p3.propTarget.y else (p3.rightHand.y + p3.leftHand.y) * 0.5f
            val bz = if (p3.hasPropTarget) p3.propTarget.z else (p3.rightHand.z + p3.leftHand.z) * 0.5f
            pool.addMedBall(bx, by, bz, prop.radius, cam)
        }

        prop is EquipmentProp.JumpRope -> {
            val phaseRad = p3.ropePhaseDeg * (PI / 180.0).toFloat()
            val dirX = sin(phaseRad)
            val dirY = cos(phaseRad)
            val lx = p3.leftHand.x; val ly = p3.leftHand.y; val lz = p3.leftHand.z
            val rx = p3.rightHand.x; val ry = p3.rightHand.y; val rz = p3.rightHand.z
            var prevX = lx; var prevY = ly; var prevZ = lz
            for (i in 1..JUMP_ROPE_SEGMENTS) {
                val u = i / JUMP_ROPE_SEGMENTS.toFloat()
                val arc = sin(u * PI.toFloat())
                val baseX = lx + (rx - lx) * u
                val baseY = ly + (ry - ly) * u
                val baseZ = if (prop.crossover) {
                    lz + (rz - lz) * u + sin(u * 2f * PI.toFloat()) * 0.14f
                } else {
                    lz + (rz - lz) * u
                }
                val wx = baseX + dirX * prop.arcRadius * arc
                val wy = (baseY + dirY * prop.arcRadius * arc).coerceAtLeast(0.015f)
                pool.addRopeSegment(prevX, prevY, prevZ, wx, wy, baseZ, 2.0f, isAccent = true, cam = cam)
                prevX = wx; prevY = wy; prevZ = baseZ
            }
        }
    }
}

private fun submitBox3D(
    x0: Float,
    x1: Float,
    y0: Float,
    y1: Float,
    z0: Float,
    z1: Float,
    topAccent: Boolean,
    topBias: Float,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val cx = (x0 + x1) * 0.5f
    val cy = (y0 + y1) * 0.5f
    val cz = (z0 + z1) * 0.5f

    if (cam.isFaceVisible(cx, cy, z0, 0f, 0f, -1f)) {
        pool.addQuad3D(
            x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0,
            light = cam.faceLight(0f, 0f, -1f), isTopAccent = false, depthBias = 0f, cam = cam
        )
    }
    if (cam.isFaceVisible(cx, cy, z1, 0f, 0f, 1f)) {
        pool.addQuad3D(
            x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1,
            light = cam.faceLight(0f, 0f, 1f), isTopAccent = false, depthBias = 0f, cam = cam
        )
    }
    if (cam.isFaceVisible(x0, cy, cz, -1f, 0f, 0f)) {
        pool.addQuad3D(
            x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0,
            light = cam.faceLight(-1f, 0f, 0f), isTopAccent = false, depthBias = 0f, cam = cam
        )
    }
    if (cam.isFaceVisible(x1, cy, cz, 1f, 0f, 0f)) {
        pool.addQuad3D(
            x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0,
            light = cam.faceLight(1f, 0f, 0f), isTopAccent = false, depthBias = 0f, cam = cam
        )
    }
    if (cam.isFaceVisible(cx, y1, cz, 0f, 1f, 0f)) {
        pool.addQuad3D(
            x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1,
            light = cam.faceLight(0f, 1f, 0f), isTopAccent = topAccent, depthBias = topBias, cam = cam
        )
    }
}

private fun submitMachineRig(
    prop: EquipmentProp.MachineRig,
    p3: MutablePose3D,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val ax = prop.anchorX
    when (prop.type) {
        MachineType.ROWER -> {
            // Monorail, front/rear legs, flywheel housing, sliding seat under hip, and live drive chain to hands.
            pool.addRigStrut(ax - 0.72f, 0.28f, 0f, ax + 0.58f, 0.28f, 0f, 4.5f, 0.9f, cam)
            pool.addRigStrut(ax - 0.68f, 0f, -0.18f, ax - 0.68f, 0.28f, 0f, 3f, 0.8f, cam)
            pool.addRigStrut(ax - 0.68f, 0f, 0.18f, ax - 0.68f, 0.28f, 0f, 3f, 0.8f, cam)
            pool.addRigStrut(ax + 0.55f, 0f, -0.22f, ax + 0.55f, 0.56f, 0f, 3.5f, 0.85f, cam)
            pool.addRigStrut(ax + 0.55f, 0f, 0.22f, ax + 0.55f, 0.56f, 0f, 3.5f, 0.85f, cam)
            pool.addRigStrut(ax + 0.55f, 0.56f, 0f, ax + 0.72f, 0.64f, 0f, 4f, 0.9f, cam)
            // Foot stretcher plate
            pool.addRigStrut(ax + 0.42f, 0.14f, -0.16f, ax + 0.48f, 0.36f, -0.16f, 3f, 0.85f, cam)
            pool.addRigStrut(ax + 0.42f, 0.14f, 0.16f, ax + 0.48f, 0.36f, 0.16f, 3f, 0.85f, cam)
            // Sliding seat tracking pelvis X along monorail
            val seatX = p3.hipCenter.x.coerceIn(ax - 0.62f, ax + 0.34f)
            submitBox3D(
                x0 = seatX - 0.12f, x1 = seatX + 0.12f, y0 = 0.28f, y1 = 0.34f, z0 = -0.14f, z1 = 0.14f,
                topAccent = false, topBias = -0.01f, cam = cam, pool = pool
            )
            // Animated chain + crossbar handle connecting flywheel neck to athlete hands
            val hx = (p3.leftHand.x + p3.rightHand.x) * 0.5f
            val hy = (p3.leftHand.y + p3.rightHand.y) * 0.5f
            pool.addVoltLine(ax + 0.68f, 0.58f, 0f, hx, hy, 0f, 1.8f, 0.75f, cam)
            pool.addRigStrut(p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 3.2f, 0.95f, cam)
            pool.scratchDir3D.set(ax + 0.78f, 0.52f, 0f)
            pool.addBarPlate(pool.scratchDir3D, 0f, 0.22f, cam)
        }
        MachineType.BIKE -> {
            // Air bike frame, front fan wheel, saddle, plus animated twin handles & pedal cranks tracking limbs.
            pool.addRigStrut(ax - 0.45f, 0.02f, -0.22f, ax - 0.45f, 0.02f, 0.22f, 3.5f, 0.85f, cam)
            pool.addRigStrut(ax + 0.48f, 0.02f, -0.22f, ax + 0.48f, 0.02f, 0.22f, 3.5f, 0.85f, cam)
            pool.addRigStrut(ax - 0.42f, 0.05f, 0f, ax + 0.44f, 0.52f, 0f, 4f, 0.9f, cam)
            pool.addRigStrut(ax - 0.20f, 0.28f, 0f, ax - 0.28f, 0.84f, 0f, 4f, 0.9f, cam)
            // Saddle pad
            submitBox3D(
                x0 = ax - 0.39f, x1 = ax - 0.17f, y0 = 0.83f, y1 = 0.89f, z0 = -0.10f, z1 = 0.10f,
                topAccent = false, topBias = -0.01f, cam = cam, pool = pool
            )
            // Animated twin air-bike push/pull arms pivoting from hub to hands
            pool.addRigStrut(ax + 0.44f, 0.52f, -0.22f, p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, 3.2f, 0.92f, cam)
            pool.addRigStrut(ax + 0.44f, 0.52f, 0.22f, p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 3.2f, 0.92f, cam)
            // Animated pedal cranks from bottom bracket to feet
            val bbX = ax - 0.04f; val bbY = 0.34f
            pool.addRigStrut(bbX, bbY, -0.15f, p3.leftToe.x, p3.leftToe.y, p3.leftToe.z, 2.4f, 0.8f, cam)
            pool.addRigStrut(bbX, bbY, 0.15f, p3.rightToe.x, p3.rightToe.y, p3.rightToe.z, 2.4f, 0.8f, cam)
            pool.scratchDir3D.set(ax + 0.44f, 0.52f, 0f)
            pool.addBarPlate(pool.scratchDir3D, 0f, 0.27f, cam)
        }
        MachineType.SKIERG -> {
            // Upright twin-column frame + base flywheel + top pulley bar + live animated drive cables to hands.
            val colX = ax + 0.52f
            pool.addRigStrut(colX - 0.42f, 0.02f, -0.28f, colX + 0.08f, 0.02f, -0.28f, 3.5f, 0.8f, cam)
            pool.addRigStrut(colX - 0.42f, 0.02f, 0.28f, colX + 0.08f, 0.02f, 0.28f, 3.5f, 0.8f, cam)
            pool.addRigStrut(colX, 0.02f, -0.20f, colX, 2.08f, -0.20f, 3.8f, 0.9f, cam)
            pool.addRigStrut(colX, 0.02f, 0.20f, colX, 2.08f, 0.20f, 3.8f, 0.9f, cam)
            pool.addRigStrut(colX, 2.08f, -0.24f, colX, 2.08f, 0.24f, 4f, 0.95f, cam)
            // Live SkiErg pull cords from overhead pulleys to left/right hands
            pool.addVoltLine(colX, 2.06f, -0.18f, p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, 1.8f, 0.72f, cam)
            pool.addVoltLine(colX, 2.06f, 0.18f, p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 1.8f, 0.78f, cam)
            pool.scratchDir3D.set(colX + 0.04f, 0.48f, 0f)
            pool.addBarPlate(pool.scratchDir3D, 0f, 0.21f, cam)
        }
        MachineType.GHD -> {
            // Base rails, hip pad deck, and rear footplate/rollers.
            pool.addRigStrut(ax - 0.65f, 0.03f, -0.24f, ax + 0.48f, 0.03f, -0.24f, 3.5f, 0.85f, cam)
            pool.addRigStrut(ax - 0.65f, 0.03f, 0.24f, ax + 0.48f, 0.03f, 0.24f, 3.5f, 0.85f, cam)
            pool.addRigStrut(ax + 0.05f, 0.03f, -0.20f, ax + 0.05f, 0.86f, -0.20f, 4f, 0.9f, cam)
            pool.addRigStrut(ax + 0.05f, 0.03f, 0.20f, ax + 0.05f, 0.86f, 0.20f, 4f, 0.9f, cam)
            submitBox3D(
                x0 = ax - 0.10f, x1 = ax + 0.22f, y0 = 0.72f, y1 = 0.90f, z0 = -0.24f, z1 = 0.24f,
                topAccent = false, topBias = -0.015f, cam = cam, pool = pool
            )
            pool.addRigStrut(ax - 0.56f, 0.03f, -0.20f, ax - 0.56f, 0.78f, -0.20f, 3.5f, 0.85f, cam)
            pool.addRigStrut(ax - 0.56f, 0.03f, 0.20f, ax - 0.56f, 0.78f, 0.20f, 3.5f, 0.85f, cam)
            pool.addRigStrut(ax - 0.56f, 0.64f, -0.24f, ax - 0.56f, 0.64f, 0.24f, 4f, 0.95f, cam)
        }
        MachineType.SLED -> {
            // Twin floor skis, weight deck, upright posts, and live taut tow straps to hands.
            val x0 = ax - 0.34f
            val x1 = ax + 0.34f
            pool.addRigStrut(x0 - 0.08f, 0.02f, -0.24f, x1 + 0.08f, 0.02f, -0.24f, 4f, 0.95f, cam)
            pool.addRigStrut(x0 - 0.08f, 0.02f, 0.24f, x1 + 0.08f, 0.02f, 0.24f, 4f, 0.95f, cam)
            submitBox3D(
                x0 = x0, x1 = x1, y0 = 0.04f, y1 = 0.15f, z0 = -0.24f, z1 = 0.24f,
                topAccent = true, topBias = -0.01f, cam = cam, pool = pool
            )
            pool.addRigStrut(x0 + 0.08f, 0.15f, -0.20f, x0 + 0.08f, 0.96f, -0.20f, 3.4f, 0.9f, cam)
            pool.addRigStrut(x0 + 0.08f, 0.15f, 0.20f, x0 + 0.08f, 0.96f, 0.20f, 3.4f, 0.9f, cam)
            // Live tow straps connecting sled front anchor to left/right hands
            pool.addVoltLine(x1, 0.12f, -0.18f, p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, 2.0f, 0.78f, cam)
            pool.addVoltLine(x1, 0.12f, 0.18f, p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 2.0f, 0.84f, cam)
        }
    }
}

internal fun DrawScope.drawQuad3D(
    prim: Primitive3D,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val pA = pool.pA; val pB = pool.pB; val pC = pool.pC; val pD = pool.pD
    val path = pool.scratchPath
    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
    cam.projectInto(prim.cx, prim.cy, prim.cz, pC)
    cam.projectInto(prim.dx, prim.dy, prim.dz, pD)

    path.reset()
    path.moveTo(pA.x, pA.y)
    path.lineTo(pB.x, pB.y)
    path.lineTo(pC.x, pC.y)
    path.lineTo(pD.x, pD.y)
    path.close()

    val fill = lerp(WodColors.CanvasElevated, WodColors.PanelHover, prim.light).copy(alpha = 0.94f)
    val strokeColor = if (prim.flag) {
        WodColors.Volt.copy(alpha = 0.62f)
    } else {
        WodColors.StageRig.copy(alpha = 0.45f + 0.40f * prim.light)
    }
    drawPath(path = path, color = fill)
    drawPath(path = path, color = strokeColor, style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round))
}

internal fun DrawScope.drawWallQuad3D(
    prim: Primitive3D,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val pA = pool.pA; val pB = pool.pB; val pC = pool.pC; val pD = pool.pD
    val path = pool.scratchPath
    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
    cam.projectInto(prim.cx, prim.cy, prim.cz, pC)
    cam.projectInto(prim.dx, prim.dy, prim.dz, pD)

    path.reset()
    path.moveTo(pA.x, pA.y)
    path.lineTo(pB.x, pB.y)
    path.lineTo(pC.x, pC.y)
    path.lineTo(pD.x, pD.y)
    path.close()

    drawPath(path = path, color = WodColors.PanelHover.copy(alpha = 0.30f))
    drawPath(path = path, color = WodColors.LineStrong.copy(alpha = 0.65f), style = Stroke(width = 1.4.dp.toPx()))
}

internal fun DrawScope.drawBarbellPlate3D(
    wx: Float,
    wy: Float,
    wz: Float,
    radius: Float,
    shade: Float,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D,
    path: Path
) {
    // Extruded twin bumper-plate rims give genuine 3D thickness from 3/4 and Front orbit angles.
    val halfThick = 0.022f
    val backZ = if (cam.eyeZ >= wz) wz - halfThick else wz + halfThick
    val frontZ = if (cam.eyeZ >= wz) wz + halfThick else wz - halfThick
    val rimColor = lerp(WodColors.FigureFar, WodColors.StageRig, shade)

    buildXYDiscPath(wx, wy, backZ, radius, cam, scratch, path)
    drawPath(path = path, color = WodColors.CanvasElevated.copy(alpha = 0.85f))
    drawPath(path = path, color = rimColor.copy(alpha = 0.65f), style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round))

    buildXYDiscPath(wx, wy, frontZ, radius, cam, scratch, path)
    drawPath(path = path, color = WodColors.Panel.copy(alpha = 0.78f))
    drawPath(path = path, color = rimColor, style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round))

    buildXYDiscPath(wx, wy, frontZ, radius * 0.30f, cam, scratch, path)
    drawPath(path = path, color = WodColors.InkMuted.copy(alpha = 0.72f), style = Stroke(width = 1.4.dp.toPx()))

    cam.projectInto(wx, wy, frontZ, scratch)
    drawCircle(WodColors.Volt.copy(alpha = 0.68f + 0.32f * shade), radius = 2.3.dp.toPx(), center = Offset(scratch.x, scratch.y))
}

internal fun DrawScope.drawRingLoop3D(
    wx: Float,
    wy: Float,
    wz: Float,
    radius: Float,
    color: Color,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D,
    path: Path
) {
    buildXYDiscPath(wx, wy, wz, radius, cam, scratch, path)
    drawPath(path = path, color = color, style = Stroke(width = 2.8.dp.toPx(), join = StrokeJoin.Round))
}

internal fun DrawScope.drawDumbbell3D(
    wx: Float,
    wy: Float,
    wz: Float,
    headRadius: Float,
    handleHalfLen: Float,
    orientation: DumbbellOrientation,
    shade: Float,
    cam: StageCamera3D,
    pA: ProjectedPoint3D,
    pB: ProjectedPoint3D
) {
    val strokeColor = lerp(WodColors.FigureFar, WodColors.StageRig, shade)
    val fillColor = lerp(WodColors.CanvasElevated, WodColors.PanelHover, shade)

    when (orientation) {
        DumbbellOrientation.INLINE_X -> {
            cam.projectInto(wx - handleHalfLen, wy, wz, pA)
            cam.projectInto(wx + handleHalfLen, wy, wz, pB)
        }
        DumbbellOrientation.LATERAL_Z -> {
            cam.projectInto(wx, wy, wz - handleHalfLen, pA)
            cam.projectInto(wx, wy, wz + handleHalfLen, pB)
        }
        DumbbellOrientation.VERTICAL_GOBLET -> {
            cam.projectInto(wx, wy - handleHalfLen * 1.15f, wz, pA)
            cam.projectInto(wx, wy + handleHalfLen * 1.15f, wz, pB)
        }
    }

    val rA = (headRadius * pA.scale).coerceIn(3.2.dp.toPx(), 10.dp.toPx())
    val rB = (headRadius * pB.scale).coerceIn(3.2.dp.toPx(), 10.dp.toPx())

    val aNearer = pA.depth > pB.depth
    val backPt = if (aNearer) pB else pA
    val backR = if (aNearer) rB else rA
    val frontPt = if (aNearer) pA else pB
    val frontR = if (aNearer) rA else rB

    drawCircle(WodColors.Canvas.copy(alpha = 0.72f), radius = backR + 1.2.dp.toPx(), center = Offset(backPt.x, backPt.y))
    drawCircle(fillColor, radius = backR, center = Offset(backPt.x, backPt.y))
    drawCircle(strokeColor, radius = backR, center = Offset(backPt.x, backPt.y), style = Stroke(width = 1.8.dp.toPx()))
    drawLine(strokeColor, Offset(backPt.x, backPt.y), Offset(frontPt.x, frontPt.y), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(WodColors.Canvas.copy(alpha = 0.72f), radius = frontR + 1.2.dp.toPx(), center = Offset(frontPt.x, frontPt.y))
    drawCircle(fillColor, radius = frontR, center = Offset(frontPt.x, frontPt.y))
    drawCircle(strokeColor, radius = frontR, center = Offset(frontPt.x, frontPt.y), style = Stroke(width = 1.8.dp.toPx()))
}

internal fun DrawScope.drawKettlebell3D(
    handX: Float,
    handY: Float,
    handZ: Float,
    dirX: Float,
    dirY: Float,
    bodyRadius: Float,
    handleHeight: Float,
    shade: Float,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val pGripL = pool.pA; val pGripR = pool.pB
    val pBellL = pool.pC; val pBellR = pool.pD; val pBody = pool.pE

    val bodyX = handX + dirX * (handleHeight + bodyRadius * 0.72f)
    val bodyY = handY + dirY * (handleHeight + bodyRadius * 0.72f)
    val hornX = handX + dirX * (handleHeight + bodyRadius * 0.15f)
    val hornY = handY + dirY * (handleHeight + bodyRadius * 0.15f)

    val gripHalfZ = 0.062f
    val hornHalfZ = 0.044f
    cam.projectInto(handX, handY, handZ - gripHalfZ, pGripL)
    cam.projectInto(handX, handY, handZ + gripHalfZ, pGripR)
    cam.projectInto(hornX, hornY, handZ - hornHalfZ, pBellL)
    cam.projectInto(hornX, hornY, handZ + hornHalfZ, pBellR)
    cam.projectInto(bodyX, bodyY, handZ, pBody)

    val bellR = (bodyRadius * pBody.scale).coerceIn(5.dp.toPx(), 13.dp.toPx())
    val rigColor = lerp(WodColors.FigureFar, WodColors.StageRig, (shade * 0.65f + 0.35f).coerceIn(0f, 1f))

    drawLine(rigColor, Offset(pGripL.x, pGripL.y), Offset(pBellL.x, pBellL.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(rigColor, Offset(pGripR.x, pGripR.y), Offset(pBellR.x, pBellR.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(
        color = WodColors.Volt.copy(alpha = 0.85f),
        start = Offset(pGripL.x, pGripL.y),
        end = Offset(pGripR.x, pGripR.y),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
    )

    drawCircle(color = WodColors.Canvas.copy(alpha = 0.78f), radius = bellR + 1.4.dp.toPx(), center = Offset(pBody.x, pBody.y))
    drawCircle(color = WodColors.PanelHover, radius = bellR, center = Offset(pBody.x, pBody.y))
    drawCircle(color = rigColor, radius = bellR, center = Offset(pBody.x, pBody.y), style = Stroke(width = 2.2.dp.toPx()))
    drawCircle(color = WodColors.Volt.copy(alpha = 0.75f), radius = 2.2.dp.toPx(), center = Offset(pBody.x, pBody.y))
}

internal fun DrawScope.drawMedBall3D(
    wx: Float,
    wy: Float,
    wz: Float,
    radius: Float,
    shade: Float,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D
) {
    cam.projectInto(wx, wy, wz, scratch)
    val r = (radius * scratch.scale).coerceIn(6.dp.toPx(), 18.dp.toPx())
    val center = Offset(scratch.x, scratch.y)
    val rimColor = lerp(WodColors.FigureFar, WodColors.StageRig, (shade * 0.6f + 0.4f).coerceIn(0f, 1f))
    drawCircle(WodColors.Canvas.copy(alpha = 0.78f), radius = r + 1.5.dp.toPx(), center = center)
    drawCircle(WodColors.PanelHover, radius = r, center = center)
    drawCircle(rimColor, radius = r, center = center, style = Stroke(width = 2.dp.toPx()))
    // Cross-seam accent so sphere reads unmistakably as a medicine ball.
    drawLine(
        color = WodColors.Volt.copy(alpha = 0.68f),
        start = Offset(center.x - r * 0.62f, center.y),
        end = Offset(center.x + r * 0.62f, center.y),
        strokeWidth = 1.6.dp.toPx(),
        cap = StrokeCap.Round
    )
}

private fun buildXYDiscPath(
    cx: Float,
    cy: Float,
    cz: Float,
    radius: Float,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D,
    path: Path
) {
    path.reset()
    val step = (2.0 * PI / DISC_SEGMENTS).toFloat()
    for (i in 0 until DISC_SEGMENTS) {
        val ang = i * step
        cam.projectInto(cx + cos(ang) * radius, cy + sin(ang) * radius, cz, scratch)
        if (i == 0) path.moveTo(scratch.x, scratch.y) else path.lineTo(scratch.x, scratch.y)
    }
    path.close()
}
