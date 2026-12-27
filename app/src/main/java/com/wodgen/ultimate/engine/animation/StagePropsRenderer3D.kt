package com.wodgen.ultimate.engine.animation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val BARBELL_SLEEVE_HALF_Z = 0.56f
private const val DISC_SEGMENTS = 18
private const val HEX_SEGMENTS = 6
private const val KB_BODY_SEGMENTS = 16
private const val JUMP_ROPE_SEGMENTS = 14
private const val DEG_TO_RAD = (PI / 180.0).toFloat()

/**
 * Pure-Kotlin 3D prop submission and drawing routines shared between Compose Canvas
 * and the headless JVM visual inspection renderer.
 * Renders full faceted 3D hex dumbbells, solid cylindrical bumper plates, sculpted flat-bottomed
 * kettlebells, shaded 3D medicine balls, inclined benches, and ergometer fan cages with zero
 * per-frame heap allocations.
 */
internal object StagePropsRenderer3D {
    const val BARBELL_PLATE_Z = 0.46f

    fun submitEnvironmentProps(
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
                // Grounded low-alpha vertical rig uprights + base feet so overhead bar feels anchored to floor.
                pool.addRigStrut(prop.anchor.x, 0.01f, -barHalfZ, prop.anchor.x, prop.rigBeamY, -barHalfZ, 2.2f, 0.36f, cam)
                pool.addRigStrut(prop.anchor.x, 0.01f, barHalfZ, prop.anchor.x, prop.rigBeamY, barHalfZ, 2.2f, 0.36f, cam)
                pool.addRigStrut(prop.anchor.x - 0.14f, 0.01f, -barHalfZ, prop.anchor.x + 0.14f, 0.01f, -barHalfZ, 2.4f, 0.34f, cam)
                pool.addRigStrut(prop.anchor.x - 0.14f, 0.01f, barHalfZ, prop.anchor.x + 0.14f, 0.01f, barHalfZ, 2.4f, 0.34f, cam)
                pool.addRigStrut(prop.anchor.x, prop.rigBeamY, -barHalfZ, prop.anchor.x, prop.rigBeamY, barHalfZ, 3f, 0.65f, cam)
                pool.addRigStrut(prop.anchor.x, prop.rigBeamY, -barHalfZ, prop.anchor.x, prop.anchor.y, -barHalfZ, 2.5f, 0.8f, cam)
                pool.addRigStrut(prop.anchor.x, prop.rigBeamY, barHalfZ, prop.anchor.x, prop.anchor.y, barHalfZ, 2.5f, 0.8f, cam)
                pool.addRigStrut(prop.anchor.x, prop.anchor.y, -barHalfZ, prop.anchor.x, prop.anchor.y, -gripZ, 4f, 1f, cam)
                pool.addRigStrut(prop.anchor.x, prop.anchor.y, -gripZ, prop.anchor.x, prop.anchor.y, gripZ, 4f, 1f, cam)
                pool.addRigStrut(prop.anchor.x, prop.anchor.y, gripZ, prop.anchor.x, prop.anchor.y, barHalfZ, 4f, 1f, cam)
            }

            is EquipmentProp.Rings -> {
                val halfSpan = maxOf(lateral.gripHalfWidth + 0.22f, 0.46f)
                pool.addRigStrut(prop.anchor.x, 0.01f, -halfSpan, prop.anchor.x, prop.rigBeamY, -halfSpan, 2.2f, 0.34f, cam)
                pool.addRigStrut(prop.anchor.x, 0.01f, halfSpan, prop.anchor.x, prop.rigBeamY, halfSpan, 2.2f, 0.34f, cam)
                pool.addRigStrut(prop.anchor.x - 0.14f, 0.01f, -halfSpan, prop.anchor.x + 0.14f, 0.01f, -halfSpan, 2.4f, 0.32f, cam)
                pool.addRigStrut(prop.anchor.x - 0.14f, 0.01f, halfSpan, prop.anchor.x + 0.14f, 0.01f, halfSpan, 2.4f, 0.32f, cam)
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
                pool.addRigStrut(x0, h, zL, x1, h, zL, 4.2f, 1.0f, cam)
                pool.addRigStrut(x0, h, zR, x1, h, zR, 4.2f, 1.0f, cam)
                pool.addRigStrut(x0 + 0.06f, 0.02f, zL, x0 + 0.06f, h, zL, 3.4f, 0.85f, cam)
                pool.addRigStrut(x1 - 0.06f, 0.02f, zL, x1 - 0.06f, h, zL, 3.4f, 0.85f, cam)
                pool.addRigStrut(x0 + 0.06f, 0.02f, zR, x0 + 0.06f, h, zR, 3.4f, 0.85f, cam)
                pool.addRigStrut(x1 - 0.06f, 0.02f, zR, x1 - 0.06f, h, zR, 3.4f, 0.85f, cam)
                pool.addRigStrut(x0, 0.02f, zL, x1, 0.02f, zL, 3.2f, 0.78f, cam)
                pool.addRigStrut(x0, 0.02f, zR, x1, 0.02f, zR, 3.2f, 0.78f, cam)
                pool.addRigStrut(x0 + 0.06f, 0.02f, zL, x0 + 0.06f, 0.02f, zR, 3.0f, 0.72f, cam)
            }

            is EquipmentProp.Bench -> submitBench3D(prop, lateral, cam, pool)

            is EquipmentProp.Barbell -> {
                prop.bench?.let { submitBench3D(it, lateral, cam, pool) }
            }

            is EquipmentProp.Dumbbell -> {
                prop.bench?.let { submitBench3D(it, lateral, cam, pool) }
            }

            is EquipmentProp.Wall -> submitWall3D(prop, cam, pool)

            is EquipmentProp.MedBall -> {
                prop.wall?.let { submitWall3D(it, cam, pool) }
            }

            is EquipmentProp.ClimbingRope -> {
                val beamHalfZ = 0.48f
                pool.addRigStrut(prop.x, 0.01f, -beamHalfZ, prop.x, prop.topY, -beamHalfZ, 2.2f, 0.34f, cam)
                pool.addRigStrut(prop.x, 0.01f, beamHalfZ, prop.x, prop.topY, beamHalfZ, 2.2f, 0.34f, cam)
                pool.addRigStrut(prop.x - 0.14f, 0.01f, -beamHalfZ, prop.x + 0.14f, 0.01f, -beamHalfZ, 2.4f, 0.32f, cam)
                pool.addRigStrut(prop.x - 0.14f, 0.01f, beamHalfZ, prop.x + 0.14f, 0.01f, beamHalfZ, 2.4f, 0.32f, cam)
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
        val padThick = 0.065f
        val padBottom = (prop.height - padThick).coerceAtLeast(0.05f)
        val z0 = -prop.width * 0.5f
        val z1 = prop.width * 0.5f
        val legOffset = prop.length * 0.36f
        val legZ = prop.width * 0.38f

        if (prop.inclineDeg > 1f) {
            // Inclined weight bench: flat forward seat + angled backrest pad + diagonal steel support strut.
            val hingeX = prop.x - 0.02f
            submitBox3D(
                x0 = hingeX, x1 = x1, y0 = padBottom, y1 = prop.height, z0 = z0, z1 = z1,
                topAccent = false, topBias = -0.022f, cam = cam, pool = pool
            )
            val rad = prop.inclineDeg.coerceIn(10f, 78f) * DEG_TO_RAD
            val alongX = -cos(rad)
            val alongY = sin(rad)
            // Normal pointing upward/forward perpendicular to backrest top surface.
            val normX = sin(rad)
            val normY = cos(rad)
            val backLen = 0.72f
            // Seat hinge starts cleanly at top-back of seat pad so athlete's torso rests on top face.
            val top0x = hingeX
            val top0y = prop.height
            val top1x = top0x + alongX * backLen
            val top1y = top0y + alongY * backLen
            val bot0x = top0x - normX * padThick
            val bot0y = top0y - normY * padThick
            val bot1x = top1x - normX * padThick
            val bot1y = top1y - normY * padThick

            // Top inclined cushion face (supports athlete's back).
            if (cam.isFaceVisible((top0x + top1x) * 0.5f, (top0y + top1y) * 0.5f, 0f, normX, normY, 0f)) {
                pool.addQuad3D(
                    top0x, top0y, z0, top1x, top1y, z0, top1x, top1y, z1, top0x, top0y, z1,
                    light = cam.faceLight(normX, normY, 0f), isTopAccent = false, depthBias = -0.024f, cam = cam
                )
            }
            // Underside face of backrest (positive depthBias so rear views occlude torso cleanly).
            if (cam.isFaceVisible((bot0x + bot1x) * 0.5f, (bot0y + bot1y) * 0.5f, 0f, -normX, -normY, 0f)) {
                pool.addQuad3D(
                    bot0x, bot0y, z0, bot1x, bot1y, z0, bot1x, bot1y, z1, bot0x, bot0y, z1,
                    light = cam.faceLight(-normX, -normY, 0f), isTopAccent = false, depthBias = 0.014f, cam = cam
                )
            }
            // Top edge cap at head end of backrest.
            if (cam.isFaceVisible((top1x + bot1x) * 0.5f, (top1y + bot1y) * 0.5f, 0f, alongX, alongY, 0f)) {
                pool.addQuad3D(
                    bot1x, bot1y, z0, top1x, top1y, z0, top1x, top1y, z1, bot1x, bot1y, z1,
                    light = cam.faceLight(alongX, alongY, 0f), isTopAccent = false, depthBias = 0f, cam = cam
                )
            }
            // +Z and -Z side faces of backrest pad.
            val midBx = (top0x + top1x + bot0x + bot1x) * 0.25f
            val midBy = (top0y + top1y + bot0y + bot1y) * 0.25f
            if (cam.isFaceVisible(midBx, midBy, z1, 0f, 0f, 1f)) {
                pool.addQuad3D(
                    bot0x, bot0y, z1, bot1x, bot1y, z1, top1x, top1y, z1, top0x, top0y, z1,
                    light = cam.faceLight(0f, 0f, 1f), isTopAccent = false, depthBias = 0f, cam = cam
                )
            }
            if (cam.isFaceVisible(midBx, midBy, z0, 0f, 0f, -1f)) {
                pool.addQuad3D(
                    bot0x, bot0y, z0, bot1x, bot1y, z0, top1x, top1y, z0, top0x, top0y, z0,
                    light = cam.faceLight(0f, 0f, -1f), isTopAccent = false, depthBias = 0f, cam = cam
                )
            }
            // Diagonal steel ladder support strut behind backrest.
            val strutTopX = bot0x + alongX * (backLen * 0.62f)
            val strutTopY = bot0y + alongY * (backLen * 0.62f)
            pool.addRigStrut(prop.x - legOffset, padBottom * 0.62f, 0f, strutTopX, strutTopY, 0f, 3.6f, 0.88f, cam)
        } else {
            submitBox3D(
                x0 = x0, x1 = x1, y0 = padBottom, y1 = prop.height, z0 = z0, z1 = z1,
                topAccent = false, topBias = -0.022f, cam = cam, pool = pool
            )
        }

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

    fun submitHandheldProps(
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
                val sleeveHalf = maxOf(BARBELL_SLEEVE_HALF_Z, gripZ + 0.17f)
                val plateZ = maxOf(BARBELL_PLATE_Z, gripZ + 0.08f)
                val collarZ = (plateZ - prop.plateThickness * 0.55f - 0.015f).coerceAtLeast(gripZ + 0.02f)
                val innerSplit = minOf(0.11f, gripZ * 0.65f)
                val plateHalfT = (prop.plateThickness * 0.5f).coerceIn(0.014f, 0.036f)
                // Thicker 50mm Olympic sleeves outside inner collar, 28mm shaft between hands.
                pool.addBarShaftSegment(p3.barbellCenter, -sleeveHalf, -collarZ, cam, isSleeve = true)
                pool.addBarShaftSegment(p3.barbellCenter, -collarZ, -gripZ, cam, isSleeve = false)
                pool.addBarShaftSegment(p3.barbellCenter, -gripZ, -innerSplit, cam, isSleeve = false)
                pool.addBarShaftSegment(p3.barbellCenter, -innerSplit, innerSplit, cam, isSleeve = false)
                pool.addBarShaftSegment(p3.barbellCenter, innerSplit, gripZ, cam, isSleeve = false)
                pool.addBarShaftSegment(p3.barbellCenter, gripZ, collarZ, cam, isSleeve = false)
                pool.addBarShaftSegment(p3.barbellCenter, collarZ, sleeveHalf, cam, isSleeve = true)
                pool.addBarPlate(p3.barbellCenter, -plateZ, prop.plateRadius, cam, halfThickness = plateHalfT)
                pool.addBarPlate(p3.barbellCenter, plateZ, prop.plateRadius, cam, halfThickness = plateHalfT)
            }

            prop is EquipmentProp.Dumbbell -> {
                val axis = pool.scratchAxis3D
                when (prop.attachment) {
                    HandAttachment.CENTERED_BOTH -> {
                        val cx = (p3.rightHand.x + p3.leftHand.x) * 0.5f
                        val cy = (p3.rightHand.y + p3.leftHand.y) * 0.5f
                        val cz = (p3.rightHand.z + p3.leftHand.z) * 0.5f
                        val ex = (p3.rightElbow.x + p3.leftElbow.x) * 0.5f
                        val ey = (p3.rightElbow.y + p3.leftElbow.y) * 0.5f
                        val ez = (p3.rightElbow.z + p3.leftElbow.z) * 0.5f
                        computeDumbbellAxisInto(prop.orientation, p3, ex, ey, ez, cx, cy, cz, sideSign = 1f, outAxis = axis)
                        pool.addDumbbell(cx, cy, cz, axis.x, axis.y, axis.z, prop.headRadius, prop.handleHalfLen, cam)
                    }
                    HandAttachment.RIGHT_ONLY -> {
                        computeDumbbellAxisInto(
                            prop.orientation, p3,
                            p3.rightElbow.x, p3.rightElbow.y, p3.rightElbow.z,
                            p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                            sideSign = 1f, outAxis = axis
                        )
                        pool.addDumbbell(
                            p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                            axis.x, axis.y, axis.z, prop.headRadius, prop.handleHalfLen, cam
                        )
                    }
                    HandAttachment.LEFT_ONLY -> {
                        computeDumbbellAxisInto(
                            prop.orientation, p3,
                            p3.leftElbow.x, p3.leftElbow.y, p3.leftElbow.z,
                            p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                            sideSign = -1f, outAxis = axis
                        )
                        pool.addDumbbell(
                            p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                            axis.x, axis.y, axis.z, prop.headRadius, prop.handleHalfLen, cam
                        )
                    }
                    HandAttachment.BOTH_HANDS -> {
                        if (lateral.gripHalfWidth <= 0.10f) {
                            val cx = (p3.rightHand.x + p3.leftHand.x) * 0.5f
                            val cy = (p3.rightHand.y + p3.leftHand.y) * 0.5f
                            val ex = (p3.rightElbow.x + p3.leftElbow.x) * 0.5f
                            val ey = (p3.rightElbow.y + p3.leftElbow.y) * 0.5f
                            computeDumbbellAxisInto(prop.orientation, p3, ex, ey, 0f, cx, cy, 0f, sideSign = 1f, outAxis = axis)
                            pool.addDumbbell(cx, cy, 0f, axis.x, axis.y, axis.z, prop.headRadius, prop.handleHalfLen, cam)
                        } else {
                            computeDumbbellAxisInto(
                                prop.orientation, p3,
                                p3.leftElbow.x, p3.leftElbow.y, p3.leftElbow.z,
                                p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                                sideSign = -1f, outAxis = axis
                            )
                            pool.addDumbbell(
                                p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                                axis.x, axis.y, axis.z, prop.headRadius, prop.handleHalfLen, cam
                            )
                            computeDumbbellAxisInto(
                                prop.orientation, p3,
                                p3.rightElbow.x, p3.rightElbow.y, p3.rightElbow.z,
                                p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                                sideSign = 1f, outAxis = axis
                            )
                            pool.addDumbbell(
                                p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                                axis.x, axis.y, axis.z, prop.headRadius, prop.handleHalfLen, cam
                            )
                        }
                    }
                }
            }

            prop is EquipmentProp.Kettlebell -> {
                val kbDir = pool.scratchDir3D
                val kbSpan = pool.scratchSpan3D
                val midHand = pool.scratchAxis3D
                val midElbow = pool.scratchJoint3D
                when (prop.attachment) {
                    HandAttachment.CENTERED_BOTH -> {
                        midHand.set(
                            (p3.rightHand.x + p3.leftHand.x) * 0.5f,
                            (p3.rightHand.y + p3.leftHand.y) * 0.5f,
                            (p3.rightHand.z + p3.leftHand.z) * 0.5f
                        )
                        midElbow.set(
                            (p3.rightElbow.x + p3.leftElbow.x) * 0.5f,
                            (p3.rightElbow.y + p3.leftElbow.y) * 0.5f,
                            (p3.rightElbow.z + p3.leftElbow.z) * 0.5f
                        )
                        KinematicsEvaluator.computeKettlebellDir3DInto(
                            p3.kbPoseModeA, p3.kbPoseModeB, p3.kbPoseBlend,
                            p3.shoulderCenter, midElbow, midHand,
                            p3.shoulderForward, p3.shoulderRight, sideSign = 0f, outDir = kbDir
                        )
                        computeKbHandleSpanInto(p3.shoulderRight, kbDir, kbSpan)
                        pool.addKettlebell(
                            midHand.x, midHand.y, midHand.z,
                            kbDir.x, kbDir.y, kbDir.z,
                            kbSpan.x, kbSpan.y, kbSpan.z,
                            prop.bodyRadius, prop.handleHeight, cam
                        )
                    }
                    HandAttachment.RIGHT_ONLY -> {
                        KinematicsEvaluator.computeKettlebellDir3DInto(
                            p3.kbPoseModeA, p3.kbPoseModeB, p3.kbPoseBlend,
                            p3.rightShoulder, p3.rightElbow, p3.rightHand,
                            p3.shoulderForward, p3.shoulderRight, sideSign = 1f, outDir = kbDir
                        )
                        computeKbHandleSpanInto(p3.shoulderRight, kbDir, kbSpan)
                        pool.addKettlebell(
                            p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                            kbDir.x, kbDir.y, kbDir.z,
                            kbSpan.x, kbSpan.y, kbSpan.z,
                            prop.bodyRadius, prop.handleHeight, cam
                        )
                    }
                    HandAttachment.LEFT_ONLY -> {
                        KinematicsEvaluator.computeKettlebellDir3DInto(
                            p3.kbPoseModeA, p3.kbPoseModeB, p3.kbPoseBlend,
                            p3.leftShoulder, p3.leftElbow, p3.leftHand,
                            p3.shoulderForward, p3.shoulderRight, sideSign = -1f, outDir = kbDir
                        )
                        computeKbHandleSpanInto(p3.shoulderRight, kbDir, kbSpan)
                        pool.addKettlebell(
                            p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                            kbDir.x, kbDir.y, kbDir.z,
                            kbSpan.x, kbSpan.y, kbSpan.z,
                            prop.bodyRadius, prop.handleHeight, cam
                        )
                    }
                    HandAttachment.BOTH_HANDS -> {
                        KinematicsEvaluator.computeKettlebellDir3DInto(
                            p3.kbPoseModeA, p3.kbPoseModeB, p3.kbPoseBlend,
                            p3.leftShoulder, p3.leftElbow, p3.leftHand,
                            p3.shoulderForward, p3.shoulderRight, sideSign = -1f, outDir = kbDir
                        )
                        computeKbHandleSpanInto(p3.shoulderRight, kbDir, kbSpan)
                        pool.addKettlebell(
                            p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                            kbDir.x, kbDir.y, kbDir.z,
                            kbSpan.x, kbSpan.y, kbSpan.z,
                            prop.bodyRadius, prop.handleHeight, cam
                        )
                        KinematicsEvaluator.computeKettlebellDir3DInto(
                            p3.kbPoseModeA, p3.kbPoseModeB, p3.kbPoseBlend,
                            p3.rightShoulder, p3.rightElbow, p3.rightHand,
                            p3.shoulderForward, p3.shoulderRight, sideSign = 1f, outDir = kbDir
                        )
                        computeKbHandleSpanInto(p3.shoulderRight, kbDir, kbSpan)
                        pool.addKettlebell(
                            p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                            kbDir.x, kbDir.y, kbDir.z,
                            kbSpan.x, kbSpan.y, kbSpan.z,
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
                val phaseRad = p3.ropePhaseDeg * DEG_TO_RAD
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

    /**
     * Resolves a true 3D unit handle axis for a dumbbell, rotating cleanly with the athlete's
     * torso frame (twist, lateral bend, body roll), optional per-keyframe [MutablePose3D.dbAxisYawDeg],
     * and optional [MutablePose3D.dbForearmAlign] forearm tracking for curls, presses, and tricep extensions.
     */
    private fun computeDumbbellAxisInto(
        defaultOrient: DumbbellOrientation,
        p3: MutablePose3D,
        elbowX: Float,
        elbowY: Float,
        elbowZ: Float,
        handX: Float,
        handY: Float,
        handZ: Float,
        sideSign: Float,
        outAxis: MutableVec3
    ) {
        val fwd = p3.shoulderForward
        val right = p3.shoulderRight
        // Torso local up = right x fwd (upright: (0,0,1) x (1,0,0) = (0,1,0)).
        var upX = right.y * fwd.z - right.z * fwd.y
        var upY = right.z * fwd.x - right.x * fwd.z
        var upZ = right.x * fwd.y - right.y * fwd.x
        val upLen = hypot(hypot(upX, upY), upZ)
        if (upLen > 1e-3f) {
            upX /= upLen; upY /= upLen; upZ /= upLen
        } else {
            upX = 0f; upY = 1f; upZ = 0f
        }

        // Compute base world-oriented handle axis in the athlete's rotated frame.
        var bx: Float
        var by: Float
        var bz: Float
        if (!p3.dbAxisYawDeg.isNaN()) {
            val yawRad = p3.dbAxisYawDeg * DEG_TO_RAD
            val cy = cos(yawRad)
            val sy = sin(yawRad) * sideSign
            // Horizontal forward/right plane rotated by torso twist/roll.
            val hFx = fwd.x; val hFz = fwd.z
            val hFLen = hypot(hFx, hFz)
            val rx: Float; val ry: Float; val rz: Float
            val fx: Float; val fy: Float; val fz: Float
            if (hFLen > 0.25f) {
                fx = hFx / hFLen; fy = 0f; fz = hFz / hFLen
                rx = right.x; ry = right.y; rz = right.z
            } else {
                // Supine/prone torso (e.g. bench/floor press): use torso up as longitudinal axis.
                fx = upX; fy = upY; fz = upZ
                rx = right.x; ry = right.y; rz = right.z
            }
            bx = fx * cy + rx * sy
            by = fy * cy + ry * sy
            bz = fz * cy + rz * sy
        } else {
            when (defaultOrient) {
                DumbbellOrientation.INLINE_X -> {
                    // Horizontal forward in torso's twist/roll plane (for supine floor/bench, aligns head-to-hip).
                    val hLen = hypot(fwd.x, fwd.z)
                    if (hLen > 0.25f) {
                        bx = fwd.x / hLen; by = 0f; bz = fwd.z / hLen
                    } else {
                        bx = upX; by = upY; bz = upZ
                    }
                }
                DumbbellOrientation.LATERAL_Z -> {
                    bx = right.x; by = right.y; bz = right.z
                }
                DumbbellOrientation.VERTICAL_GOBLET -> {
                    bx = upX; by = upY; bz = upZ
                }
            }
        }

        val bLen = hypot(hypot(bx, by), bz).coerceAtLeast(1e-4f)
        bx /= bLen; by /= bLen; bz /= bLen

        val align = p3.dbForearmAlign
        if (align > 0.01f) {
            val fdx = handX - elbowX
            val fdy = handY - elbowY
            val fdz = handZ - elbowZ
            val fLen = hypot(hypot(fdx, fdy), fdz)
            if (fLen > 0.05f) {
                val fx = fdx / fLen; val fy = fdy / fLen; val fz = fdz / fLen
                var tx: Float
                var ty: Float
                var tz: Float
                if (defaultOrient == DumbbellOrientation.VERTICAL_GOBLET && p3.dbAxisYawDeg.isNaN()) {
                    // Goblet / overhead tricep extension: align dumbbell barrel along forearm axis.
                    tx = fx; ty = fy; tz = fz
                } else {
                    // Remove component along forearm so handle stays perpendicular to wrist (hammer curl, rack, incline press).
                    val dot = bx * fx + by * fy + bz * fz
                    tx = bx - fx * dot
                    ty = by - fy * dot
                    tz = bz - fz * dot
                    val tLen = hypot(hypot(tx, ty), tz)
                    if (tLen < 0.15f) {
                        // Forearm nearly parallel to base axis: use right x forearm (sagittal perpendicular).
                        tx = right.y * fz - right.z * fy
                        ty = right.z * fx - right.x * fz
                        tz = right.x * fy - right.y * fx
                    }
                }
                val tNorm = hypot(hypot(tx, ty), tz).coerceAtLeast(1e-4f)
                tx /= tNorm; ty /= tNorm; tz /= tNorm
                // Keep hemisphere consistent so blending never flips 180°.
                if (tx * bx + ty * by + tz * bz < 0f && defaultOrient != DumbbellOrientation.VERTICAL_GOBLET) {
                    tx = -tx; ty = -ty; tz = -tz
                }
                bx = bx + (tx - bx) * align
                by = by + (ty - by) * align
                bz = bz + (tz - bz) * align
                val mLen = hypot(hypot(bx, by), bz).coerceAtLeast(1e-4f)
                bx /= mLen; by /= mLen; bz /= mLen
            }
        }

        outAxis.set(bx, by, bz)
    }

    private fun computeKbHandleSpanInto(
        torsoRight: MutableVec3,
        kbDir: MutableVec3,
        outSpan: MutableVec3
    ) {
        // Project torsoRight perpendicular to kbDir so handle window stays cleanly orthogonal to the bell axis.
        val dot = torsoRight.x * kbDir.x + torsoRight.y * kbDir.y + torsoRight.z * kbDir.z
        var sx = torsoRight.x - kbDir.x * dot
        var sy = torsoRight.y - kbDir.y * dot
        var sz = torsoRight.z - kbDir.z * dot
        var len = hypot(hypot(sx, sy), sz)
        if (len < 0.15f) {
            sx = 0f; sy = -kbDir.z; sz = kbDir.y
            len = hypot(hypot(sx, sy), sz).coerceAtLeast(1e-4f)
        }
        outSpan.set(sx / len, sy / len, sz / len)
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
                pool.addRigStrut(ax - 0.72f, 0.28f, 0f, ax + 0.58f, 0.28f, 0f, 4.5f, 0.9f, cam)
                pool.addRigStrut(ax - 0.68f, 0f, -0.18f, ax - 0.68f, 0.28f, 0f, 3f, 0.8f, cam)
                pool.addRigStrut(ax - 0.68f, 0f, 0.18f, ax - 0.68f, 0.28f, 0f, 3f, 0.8f, cam)
                pool.addRigStrut(ax + 0.55f, 0f, -0.22f, ax + 0.55f, 0.56f, 0f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax + 0.55f, 0f, 0.22f, ax + 0.55f, 0.56f, 0f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax + 0.55f, 0.56f, 0f, ax + 0.72f, 0.64f, 0f, 4f, 0.9f, cam)
                pool.addRigStrut(ax + 0.42f, 0.14f, -0.16f, ax + 0.48f, 0.36f, -0.16f, 3f, 0.85f, cam)
                pool.addRigStrut(ax + 0.42f, 0.14f, 0.16f, ax + 0.48f, 0.36f, 0.16f, 3f, 0.85f, cam)
                val seatX = p3.hipCenter.x.coerceIn(ax - 0.62f, ax + 0.34f)
                submitBox3D(
                    x0 = seatX - 0.12f, x1 = seatX + 0.12f, y0 = 0.28f, y1 = 0.34f, z0 = -0.14f, z1 = 0.14f,
                    topAccent = false, topBias = -0.01f, cam = cam, pool = pool
                )
                val hx = (p3.leftHand.x + p3.rightHand.x) * 0.5f
                val hy = (p3.leftHand.y + p3.rightHand.y) * 0.5f
                pool.addVoltLine(ax + 0.78f, 0.52f, 0f, hx, hy, 0f, 1.8f, 0.75f, cam)
                pool.addRigStrut(p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 3.2f, 0.95f, cam)
                pool.addFlywheel(ax + 0.78f, 0.52f, 0f, radius = 0.22f, halfThickness = 0.055f, cam = cam)
            }
            MachineType.BIKE -> {
                pool.addRigStrut(ax - 0.45f, 0.02f, -0.22f, ax - 0.45f, 0.02f, 0.22f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax + 0.48f, 0.02f, -0.22f, ax + 0.48f, 0.02f, 0.22f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax - 0.42f, 0.05f, 0f, ax + 0.44f, 0.52f, 0f, 4f, 0.9f, cam)
                pool.addRigStrut(ax - 0.20f, 0.28f, 0f, ax - 0.28f, 0.84f, 0f, 4f, 0.9f, cam)
                // Console stem rising cleanly from fan axle toward monitor.
                pool.addRigStrut(ax + 0.44f, 0.52f, 0f, ax + 0.34f, 1.12f, 0f, 3.4f, 0.85f, cam)
                submitBox3D(
                    x0 = ax - 0.39f, x1 = ax - 0.17f, y0 = 0.83f, y1 = 0.89f, z0 = -0.10f, z1 = 0.10f,
                    topAccent = false, topBias = -0.01f, cam = cam, pool = pool
                )
                pool.addRigStrut(ax + 0.44f, 0.52f, -0.22f, p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, 3.2f, 0.92f, cam)
                pool.addRigStrut(ax + 0.44f, 0.52f, 0.22f, p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 3.2f, 0.92f, cam)
                val bbX = ax - 0.04f; val bbY = 0.34f
                pool.addRigStrut(bbX, bbY, -0.15f, p3.leftToe.x, p3.leftToe.y, p3.leftToe.z, 2.4f, 0.8f, cam)
                pool.addRigStrut(bbX, bbY, 0.15f, p3.rightToe.x, p3.rightToe.y, p3.rightToe.z, 2.4f, 0.8f, cam)
                pool.addFlywheel(ax + 0.44f, 0.52f, 0f, radius = 0.27f, halfThickness = 0.072f, cam = cam)
            }
            MachineType.SKIERG -> {
                val colX = ax + 0.52f
                pool.addRigStrut(colX - 0.42f, 0.02f, -0.28f, colX + 0.08f, 0.02f, -0.28f, 3.5f, 0.8f, cam)
                pool.addRigStrut(colX - 0.42f, 0.02f, 0.28f, colX + 0.08f, 0.02f, 0.28f, 3.5f, 0.8f, cam)
                pool.addRigStrut(colX, 0.02f, -0.20f, colX, 2.08f, -0.20f, 3.8f, 0.9f, cam)
                pool.addRigStrut(colX, 0.02f, 0.20f, colX, 2.08f, 0.20f, 3.8f, 0.9f, cam)
                pool.addRigStrut(colX, 2.08f, -0.24f, colX, 2.08f, 0.24f, 4f, 0.95f, cam)
                pool.addVoltLine(colX, 2.06f, -0.18f, p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, 1.8f, 0.72f, cam)
                pool.addVoltLine(colX, 2.06f, 0.18f, p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 1.8f, 0.78f, cam)
                pool.addFlywheel(colX + 0.04f, 0.48f, 0f, radius = 0.21f, halfThickness = 0.052f, cam = cam)
            }
            MachineType.GHD -> {
                pool.addRigStrut(ax - 0.48f, 0.03f, -0.24f, ax + 0.65f, 0.03f, -0.24f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax - 0.48f, 0.03f, 0.24f, ax + 0.65f, 0.03f, 0.24f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax - 0.05f, 0.03f, -0.20f, ax - 0.05f, 0.86f, -0.20f, 4f, 0.9f, cam)
                pool.addRigStrut(ax - 0.05f, 0.03f, 0.20f, ax - 0.05f, 0.86f, 0.20f, 4f, 0.9f, cam)
                submitBox3D(
                    x0 = ax - 0.22f, x1 = ax + 0.10f, y0 = 0.72f, y1 = 0.90f, z0 = -0.24f, z1 = 0.24f,
                    topAccent = false, topBias = -0.015f, cam = cam, pool = pool
                )
                pool.addRigStrut(ax + 0.56f, 0.03f, -0.20f, ax + 0.56f, 0.78f, -0.20f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax + 0.56f, 0.03f, 0.20f, ax + 0.56f, 0.78f, 0.20f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax + 0.56f, 0.64f, -0.24f, ax + 0.56f, 0.64f, 0.24f, 4f, 0.95f, cam)
            }
            MachineType.SLED, MachineType.SLED_PUSH -> {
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
                if (prop.type == MachineType.SLED) {
                    pool.addVoltLine(x1, 0.12f, -0.18f, p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, 2.0f, 0.78f, cam)
                    pool.addVoltLine(x1, 0.12f, 0.18f, p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 2.0f, 0.84f, cam)
                }
            }
        }
    }

    fun drawQuad3D(
        canvas: StageCanvas,
        prim: Primitive3D,
        cam: StageCamera3D,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        val pA = pool.pA; val pB = pool.pB; val pC = pool.pC; val pD = pool.pD
        cam.projectInto(prim.ax, prim.ay, prim.az, pA)
        cam.projectInto(prim.bx, prim.by, prim.bz, pB)
        cam.projectInto(prim.cx, prim.cy, prim.cz, pC)
        cam.projectInto(prim.dx, prim.dy, prim.dz, pD)

        val xs = pool.hullX; val ys = pool.hullY
        xs[0] = pA.x; ys[0] = pA.y
        xs[1] = pB.x; ys[1] = pB.y
        xs[2] = pC.x; ys[2] = pC.y
        xs[3] = pD.x; ys[3] = pD.y

        val fill = StagePalette.withAlpha(
            StagePalette.lerpArgb(StagePalette.CANVAS_ELEVATED, StagePalette.PANEL_HOVER, prim.light),
            0.94f
        )
        val strokeColor = if (prim.flag) {
            StagePalette.withAlpha(accentArgb, 0.62f)
        } else {
            StagePalette.withAlpha(StagePalette.STAGE_RIG, 0.45f + 0.40f * prim.light)
        }
        canvas.fillPolygon(xs, ys, 4, fill)
        canvas.strokePolygon(xs, ys, 4, strokeColor, canvas.dpToPx(1.4f), roundJoin = true)
    }

    fun drawWallQuad3D(
        canvas: StageCanvas,
        prim: Primitive3D,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        val pA = pool.pA; val pB = pool.pB; val pC = pool.pC; val pD = pool.pD
        cam.projectInto(pool.pose3D.hipCenter.x, pool.pose3D.hipCenter.y, pool.pose3D.hipCenter.z, pA)
        val cameraSideFactor = ((prim.sortDepth - pA.depth) / 0.30f).coerceIn(0f, 1f)
        val fillAlpha = 0.30f - 0.19f * cameraSideFactor
        val strokeAlpha = 0.65f - 0.32f * cameraSideFactor

        cam.projectInto(prim.ax, prim.ay, prim.az, pA)
        cam.projectInto(prim.bx, prim.by, prim.bz, pB)
        cam.projectInto(prim.cx, prim.cy, prim.cz, pC)
        cam.projectInto(prim.dx, prim.dy, prim.dz, pD)

        val xs = pool.hullX; val ys = pool.hullY
        xs[0] = pA.x; ys[0] = pA.y
        xs[1] = pB.x; ys[1] = pB.y
        xs[2] = pC.x; ys[2] = pC.y
        xs[3] = pD.x; ys[3] = pD.y

        canvas.fillPolygon(xs, ys, 4, StagePalette.withAlpha(StagePalette.PANEL_HOVER, fillAlpha))
        canvas.strokePolygon(xs, ys, 4, StagePalette.withAlpha(StagePalette.LINE_STRONG, strokeAlpha), canvas.dpToPx(1.4f), roundJoin = false)
    }

    /**
     * Solid 3D cylindrical bumper plate with back-face-culled rubber tread quads connecting front
     * and back faces, recessed rubber bevel, chrome inner hub collar, and volt center accent.
     */
    fun drawBarbellPlate3D(
        canvas: StageCanvas,
        wx: Float,
        wy: Float,
        wz: Float,
        radius: Float,
        halfThickness: Float,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        val halfThick = halfThickness.coerceAtLeast(0.014f)
        val frontSign = if (cam.eyeZ >= wz) 1f else -1f
        val backZ = wz - frontSign * halfThick
        val frontZ = wz + frontSign * halfThick
        val rimColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, (0.45f + 0.55f * shade).coerceIn(0f, 1f))
        val contourColor = StagePalette.withAlpha(StagePalette.CANVAS, 0.86f)
        val scratch = pool.pA
        val frontX = pool.polyX; val frontY = pool.polyY
        val backX = pool.polyBX; val backY = pool.polyBY
        val qx = pool.hullX; val qy = pool.hullY

        buildXYDiscPoly(wx, wy, backZ, radius, cam, scratch, backX, backY)
        buildXYDiscPoly(wx, wy, frontZ, radius, cam, scratch, frontX, frontY)

        // Back disc dark base so zero subpixel gaps appear along silhouette.
        canvas.strokePolygon(backX, backY, DISC_SEGMENTS, contourColor, canvas.dpToPx(2.4f), roundJoin = true)
        canvas.fillPolygon(backX, backY, DISC_SEGMENTS, StagePalette.CANVAS_ELEVATED)

        // Solid cylindrical rubber tread connecting back and front rims (visible outward quads only).
        val step = (2.0 * PI / DISC_SEGMENTS).toFloat()
        for (i in 0 until DISC_SEGMENTS) {
            val j = (i + 1) % DISC_SEGMENTS
            val midAng = (i + 0.5f) * step
            val nx = cos(midAng)
            val ny = sin(midAng)
            if (!cam.isFaceVisible(wx + nx * radius, wy + ny * radius, wz, nx, ny, 0f)) continue
            val treadLight = cam.faceLight(nx, ny, 0f)
            val treadFill = StagePalette.lerpArgb(
                StagePalette.CANVAS_ELEVATED,
                StagePalette.STAGE_RIG,
                (0.18f + 0.44f * treadLight).coerceIn(0f, 0.72f)
            )
            qx[0] = backX[i]; qy[0] = backY[i]
            qx[1] = backX[j]; qy[1] = backY[j]
            qx[2] = frontX[j]; qy[2] = frontY[j]
            qx[3] = frontX[i]; qy[3] = frontY[i]
            canvas.fillPolygon(qx, qy, 4, treadFill)
            canvas.strokePolygon(qx, qy, 4, StagePalette.withAlpha(treadFill, 0.90f), canvas.dpToPx(0.8f), roundJoin = false)
        }

        // Front beveled plate face with directional studio lighting.
        val faceLight = cam.faceLight(0f, 0f, frontSign)
        val faceFill = StagePalette.lerpArgb(
            StagePalette.CANVAS_ELEVATED,
            StagePalette.PANEL_HOVER,
            (0.42f + 0.58f * faceLight).coerceIn(0f, 1f)
        )
        canvas.fillPolygon(frontX, frontY, DISC_SEGMENTS, faceFill)
        canvas.strokePolygon(frontX, frontY, DISC_SEGMENTS, rimColor, canvas.dpToPx(2.0f), roundJoin = true)

        // Recessed competition bumper lip ring.
        buildXYDiscPoly(wx, wy, frontZ, radius * 0.70f, cam, scratch, frontX, frontY)
        canvas.strokePolygon(frontX, frontY, DISC_SEGMENTS, StagePalette.withAlpha(StagePalette.LINE_STRONG, 0.55f), canvas.dpToPx(1.1f), roundJoin = true)

        // Metallic inner chrome hub collar + volt center pin.
        buildXYDiscPoly(wx, wy, frontZ, radius * 0.27f, cam, scratch, frontX, frontY)
        canvas.fillPolygon(frontX, frontY, DISC_SEGMENTS, StagePalette.lerpArgb(StagePalette.PANEL, StagePalette.STAGE_RIG, 0.42f + 0.30f * faceLight))
        canvas.strokePolygon(frontX, frontY, DISC_SEGMENTS, StagePalette.withAlpha(StagePalette.INK_MUTED, 0.82f), canvas.dpToPx(1.3f), roundJoin = true)

        cam.projectInto(wx, wy, frontZ, scratch)
        canvas.fillCircle(scratch.x, scratch.y, canvas.dpToPx(2.3f), StagePalette.withAlpha(accentArgb, 0.72f + 0.28f * shade))
    }

    /**
     * Dedicated 3D cylindrical ergometer flywheel / fan-cage housing with radial spokes & damper ring.
     */
    fun drawFlywheel3D(
        canvas: StageCanvas,
        wx: Float,
        wy: Float,
        wz: Float,
        radius: Float,
        halfThickness: Float,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        val halfThick = halfThickness.coerceAtLeast(0.040f)
        val frontSign = if (cam.eyeZ >= wz) 1f else -1f
        val backZ = wz - frontSign * halfThick
        val frontZ = wz + frontSign * halfThick
        val scratch = pool.pA
        val frontX = pool.polyX; val frontY = pool.polyY
        val backX = pool.polyBX; val backY = pool.polyBY
        val qx = pool.hullX; val qy = pool.hullY

        buildXYDiscPoly(wx, wy, backZ, radius, cam, scratch, backX, backY)
        buildXYDiscPoly(wx, wy, frontZ, radius, cam, scratch, frontX, frontY)

        canvas.strokePolygon(backX, backY, DISC_SEGMENTS, StagePalette.withAlpha(StagePalette.CANVAS, 0.85f), canvas.dpToPx(2.2f), roundJoin = true)
        canvas.fillPolygon(backX, backY, DISC_SEGMENTS, StagePalette.CANVAS_ELEVATED)

        val step = (2.0 * PI / DISC_SEGMENTS).toFloat()
        for (i in 0 until DISC_SEGMENTS) {
            val j = (i + 1) % DISC_SEGMENTS
            val midAng = (i + 0.5f) * step
            val nx = cos(midAng)
            val ny = sin(midAng)
            if (!cam.isFaceVisible(wx + nx * radius, wy + ny * radius, wz, nx, ny, 0f)) continue
            val light = cam.faceLight(nx, ny, 0f)
            val drumFill = StagePalette.lerpArgb(StagePalette.CANVAS_ELEVATED, StagePalette.PANEL_HOVER, 0.35f + 0.65f * light)
            qx[0] = backX[i]; qy[0] = backY[i]
            qx[1] = backX[j]; qy[1] = backY[j]
            qx[2] = frontX[j]; qy[2] = frontY[j]
            qx[3] = frontX[i]; qy[3] = frontY[i]
            canvas.fillPolygon(qx, qy, 4, drumFill)
            canvas.strokePolygon(qx, qy, 4, StagePalette.withAlpha(StagePalette.STAGE_RIG, 0.35f), canvas.dpToPx(0.8f), roundJoin = false)
        }

        // Front perforated fan shroud face.
        val faceLight = cam.faceLight(0f, 0f, frontSign)
        val shroudFill = StagePalette.lerpArgb(StagePalette.CANVAS, StagePalette.PANEL, 0.40f + 0.60f * faceLight)
        val rimColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, 0.50f + 0.50f * shade)
        canvas.fillPolygon(frontX, frontY, DISC_SEGMENTS, shroudFill)
        canvas.strokePolygon(frontX, frontY, DISC_SEGMENTS, rimColor, canvas.dpToPx(2.2f), roundJoin = true)

        // 6 radial fan-cage spokes projected in 3D XY plane.
        cam.projectInto(wx, wy, frontZ, pool.pB)
        val spokeColor = StagePalette.withAlpha(StagePalette.STAGE_RIG, 0.58f)
        val spokeStroke = canvas.dpToPx(1.2f)
        for (k in 0 until 6) {
            val ang = (k * PI / 3.0).toFloat()
            cam.projectInto(wx + cos(ang) * radius * 0.90f, wy + sin(ang) * radius * 0.90f, frontZ, scratch)
            canvas.drawLine(pool.pB.x, pool.pB.y, scratch.x, scratch.y, spokeColor, spokeStroke, roundCap = true)
        }

        // Inner fan vent ring + damper accent hub.
        buildXYDiscPoly(wx, wy, frontZ, radius * 0.56f, cam, scratch, frontX, frontY)
        canvas.strokePolygon(frontX, frontY, DISC_SEGMENTS, StagePalette.withAlpha(StagePalette.LINE_STRONG, 0.55f), canvas.dpToPx(1.1f), roundJoin = true)

        buildXYDiscPoly(wx, wy, frontZ, radius * 0.22f, cam, scratch, frontX, frontY)
        canvas.fillPolygon(frontX, frontY, DISC_SEGMENTS, StagePalette.PANEL_HOVER)
        canvas.strokePolygon(frontX, frontY, DISC_SEGMENTS, StagePalette.withAlpha(accentArgb, 0.70f), canvas.dpToPx(1.2f), roundJoin = true)
    }

    fun drawRingLoop3D(
        canvas: StageCanvas,
        wx: Float,
        wy: Float,
        wz: Float,
        radius: Float,
        color: Int,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        buildXYDiscPoly(wx, wy, wz, radius, cam, pool.pA, pool.polyX, pool.polyY)
        canvas.strokePolygon(pool.polyX, pool.polyY, DISC_SEGMENTS, color, canvas.dpToPx(2.8f), roundJoin = true)
    }

    /**
     * Full 3D hexagonal-prism dumbbell: two back-face-culled faceted hex rubber heads with beveled
     * end caps connected by a perspective-scaled metallic steel handle cylinder, depth-ordered
     * along the true 3D handle axis (ax, ay, az).
     */
    fun drawDumbbell3D(
        canvas: StageCanvas,
        wx: Float,
        wy: Float,
        wz: Float,
        axisX: Float,
        axisY: Float,
        axisZ: Float,
        headRadius: Float,
        handleHalfLen: Float,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        val aLen = hypot(hypot(axisX, axisY), axisZ).coerceAtLeast(1e-4f)
        val ax = axisX / aLen; val ay = axisY / aLen; val az = axisZ / aLen

        // Build orthonormal basis (u, v) perpendicular to handle axis a.
        val refX: Float; val refY: Float; val refZ: Float
        if (abs(ay) < 0.88f) {
            refX = 0f; refY = 1f; refZ = 0f
        } else {
            refX = 1f; refY = 0f; refZ = 0f
        }
        var ux = refY * az - refZ * ay
        var uy = refZ * ax - refX * az
        var uz = refX * ay - refY * ax
        val uLen = hypot(hypot(ux, uy), uz).coerceAtLeast(1e-4f)
        ux /= uLen; uy /= uLen; uz /= uLen

        val vx = ay * uz - az * uy
        val vy = az * ux - ax * uz
        val vz = ax * uy - ay * ux

        val headThick = (headRadius * 0.78f).coerceAtLeast(0.036f)
        val innerT = handleHalfLen.coerceAtLeast(0.035f)
        val outerT = innerT + headThick
        val midT = (innerT + outerT) * 0.5f

        cam.projectInto(wx - ax * midT, wy - ay * midT, wz - az * midT, pool.pA)
        cam.projectInto(wx + ax * midT, wy + ay * midT, wz + az * midT, pool.pB)
        val posNearer = pool.pB.depth >= pool.pA.depth

        val farSign = if (posNearer) -1f else 1f
        val nearSign = -farSign

        // 1. Farther 3D hexagonal head.
        drawHexHead3D(
            canvas, wx, wy, wz,
            ax, ay, az, ux, uy, uz, vx, vy, vz,
            innerT * farSign, outerT * farSign, farSign,
            headRadius, shade, cam, pool
        )

        // 2. Perspective-scaled metallic knurled steel handle connecting the two heads.
        cam.projectInto(wx - ax * innerT, wy - ay * innerT, wz - az * innerT, pool.pA)
        cam.projectInto(wx + ax * innerT, wy + ay * innerT, wz + az * innerT, pool.pB)
        val avgScale = (pool.pA.scale + pool.pB.scale) * 0.5f
        val handlePx = (0.032f * avgScale).coerceIn(canvas.dpToPx(2.2f), canvas.dpToPx(5.4f))
        val steelColor = StagePalette.lerpArgb(StagePalette.STAGE_RIG, StagePalette.INK, (0.35f + 0.45f * shade).coerceIn(0f, 1f))
        canvas.drawLine(
            pool.pA.x, pool.pA.y, pool.pB.x, pool.pB.y,
            argb = StagePalette.withAlpha(StagePalette.CANVAS, 0.85f),
            strokePx = handlePx + canvas.dpToPx(2.0f),
            roundCap = true
        )
        canvas.drawLine(
            pool.pA.x, pool.pA.y, pool.pB.x, pool.pB.y,
            argb = steelColor,
            strokePx = handlePx,
            roundCap = true
        )
        canvas.drawLine(
            pool.pA.x, pool.pA.y - handlePx * 0.18f,
            pool.pB.x, pool.pB.y - handlePx * 0.18f,
            argb = StagePalette.withAlpha(StagePalette.WHITE, 0.34f),
            strokePx = (handlePx * 0.30f).coerceAtLeast(canvas.dpToPx(0.8f)),
            roundCap = true
        )

        // 3. Nearer 3D hexagonal head.
        drawHexHead3D(
            canvas, wx, wy, wz,
            ax, ay, az, ux, uy, uz, vx, vy, vz,
            innerT * nearSign, outerT * nearSign, nearSign,
            headRadius, shade, cam, pool
        )
    }

    private fun drawHexHead3D(
        canvas: StageCanvas,
        wx: Float,
        wy: Float,
        wz: Float,
        ax: Float,
        ay: Float,
        az: Float,
        ux: Float,
        uy: Float,
        uz: Float,
        vx: Float,
        vy: Float,
        vz: Float,
        tInner: Float,
        tOuter: Float,
        outwardSign: Float,
        radius: Float,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        val inX = pool.polyX; val inY = pool.polyY
        val outX = pool.polyBX; val outY = pool.polyBY
        val qx = pool.hullX; val qy = pool.hullY
        val scratch = pool.pC

        val cInX = wx + ax * tInner; val cInY = wy + ay * tInner; val cInZ = wz + az * tInner
        val cOutX = wx + ax * tOuter; val cOutY = wy + ay * tOuter; val cOutZ = wz + az * tOuter
        val step = (2.0 * PI / HEX_SEGMENTS).toFloat()
        val offsetAng = (PI / 6.0).toFloat()

        for (i in 0 until HEX_SEGMENTS) {
            val ang = i * step + offsetAng
            val c = cos(ang) * radius
            val s = sin(ang) * radius
            val rx = ux * c + vx * s
            val ry = uy * c + vy * s
            val rz = uz * c + vz * s
            cam.projectInto(cInX + rx, cInY + ry, cInZ + rz, scratch)
            inX[i] = scratch.x; inY[i] = scratch.y
            cam.projectInto(cOutX + rx, cOutY + ry, cOutZ + rz, scratch)
            outX[i] = scratch.x; outY[i] = scratch.y
        }

        val midT = (tInner + tOuter) * 0.5f
        val cMidX = wx + ax * midT; val cMidY = wy + ay * midT; val cMidZ = wz + az * midT
        val contourColor = StagePalette.withAlpha(StagePalette.CANVAS, 0.86f)
        val contourPx = canvas.dpToPx(2.4f)
        val bevelEdgeColor = StagePalette.withAlpha(StagePalette.STAGE_RIG, 0.45f + 0.30f * shade)

        val innerVis = cam.isFaceVisible(cInX, cInY, cInZ, -ax * outwardSign, -ay * outwardSign, -az * outwardSign)
        val outerVis = cam.isFaceVisible(cOutX, cOutY, cOutZ, ax * outwardSign, ay * outwardSign, az * outwardSign)

        // Pass 1: silhouette contour on visible side faces & visible end cap.
        for (i in 0 until HEX_SEGMENTS) {
            val midAng = (i + 0.5f) * step + offsetAng
            val nx = ux * cos(midAng) + vx * sin(midAng)
            val ny = uy * cos(midAng) + vy * sin(midAng)
            val nz = uz * cos(midAng) + vz * sin(midAng)
            if (!cam.isFaceVisible(cMidX + nx * radius * 0.866f, cMidY + ny * radius * 0.866f, cMidZ + nz * radius * 0.866f, nx, ny, nz)) continue
            val j = (i + 1) % HEX_SEGMENTS
            qx[0] = inX[i]; qy[0] = inY[i]
            qx[1] = inX[j]; qy[1] = inY[j]
            qx[2] = outX[j]; qy[2] = outY[j]
            qx[3] = outX[i]; qy[3] = outY[i]
            canvas.strokePolygon(qx, qy, 4, contourColor, contourPx, roundJoin = true)
        }
        if (innerVis) canvas.strokePolygon(inX, inY, HEX_SEGMENTS, contourColor, contourPx, roundJoin = true)
        if (outerVis) canvas.strokePolygon(outX, outY, HEX_SEGMENTS, contourColor, contourPx, roundJoin = true)

        // Pass 2: shaded beveled hex side facets.
        for (i in 0 until HEX_SEGMENTS) {
            val midAng = (i + 0.5f) * step + offsetAng
            val nx = ux * cos(midAng) + vx * sin(midAng)
            val ny = uy * cos(midAng) + vy * sin(midAng)
            val nz = uz * cos(midAng) + vz * sin(midAng)
            if (!cam.isFaceVisible(cMidX + nx * radius * 0.866f, cMidY + ny * radius * 0.866f, cMidZ + nz * radius * 0.866f, nx, ny, nz)) continue
            val j = (i + 1) % HEX_SEGMENTS
            val light = cam.faceLight(nx, ny, nz)
            val faceFill = StagePalette.lerpArgb(
                StagePalette.CANVAS_ELEVATED,
                StagePalette.STAGE_RIG,
                (0.18f + 0.50f * light).coerceIn(0f, 0.78f)
            )
            qx[0] = inX[i]; qy[0] = inY[i]
            qx[1] = inX[j]; qy[1] = inY[j]
            qx[2] = outX[j]; qy[2] = outY[j]
            qx[3] = outX[i]; qy[3] = outY[i]
            canvas.fillPolygon(qx, qy, 4, faceFill)
            canvas.strokePolygon(qx, qy, 4, bevelEdgeColor, canvas.dpToPx(0.9f), roundJoin = true)
        }

        // Pass 3: visible hexagonal end cap + recessed inner bevel ring on outer face.
        if (innerVis) {
            val light = cam.faceLight(-ax * outwardSign, -ay * outwardSign, -az * outwardSign)
            val capFill = StagePalette.lerpArgb(StagePalette.CANVAS_ELEVATED, StagePalette.PANEL_HOVER, 0.35f + 0.65f * light)
            canvas.fillPolygon(inX, inY, HEX_SEGMENTS, capFill)
            canvas.strokePolygon(inX, inY, HEX_SEGMENTS, bevelEdgeColor, canvas.dpToPx(1.1f), roundJoin = true)
        } else if (outerVis) {
            val light = cam.faceLight(ax * outwardSign, ay * outwardSign, az * outwardSign)
            val capFill = StagePalette.lerpArgb(StagePalette.CANVAS_ELEVATED, StagePalette.PANEL_HOVER, 0.42f + 0.58f * light)
            canvas.fillPolygon(outX, outY, HEX_SEGMENTS, capFill)
            canvas.strokePolygon(outX, outY, HEX_SEGMENTS, bevelEdgeColor, canvas.dpToPx(1.2f), roundJoin = true)

            // Recessed inner hex bevel on outer face for authentic cast-rubber hex silhouette.
            val innerR = radius * 0.58f
            for (i in 0 until HEX_SEGMENTS) {
                val ang = i * step + offsetAng
                val c = cos(ang) * innerR
                val s = sin(ang) * innerR
                cam.projectInto(cOutX + ux * c + vx * s, cOutY + uy * c + vy * s, cOutZ + uz * c + vz * s, scratch)
                inX[i] = scratch.x; inY[i] = scratch.y
            }
            canvas.strokePolygon(inX, inY, HEX_SEGMENTS, StagePalette.withAlpha(StagePalette.INK_MUTED, 0.45f), canvas.dpToPx(0.95f), roundJoin = true)
        }
    }

    /**
     * Sculpted 3D flat-bottomed cast-iron kettlebell with a true 3D arched window handle & horns,
     * depth-ordered cleanly between bell body and handle window across all 360° camera orbits.
     */
    fun drawKettlebell3D(
        canvas: StageCanvas,
        handX: Float,
        handY: Float,
        handZ: Float,
        dirX: Float,
        dirY: Float,
        dirZ: Float,
        spanX: Float,
        spanY: Float,
        spanZ: Float,
        bodyRadius: Float,
        handleHeight: Float,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        val dLen = hypot(hypot(dirX, dirY), dirZ).coerceAtLeast(1e-4f)
        val dx = dirX / dLen; val dy = dirY / dLen; val dz = dirZ / dLen
        val sLen = hypot(hypot(spanX, spanY), spanZ).coerceAtLeast(1e-4f)
        val sx = spanX / sLen; val sy = spanY / sLen; val sz = spanZ / sLen

        val bodyDist = handleHeight + bodyRadius * 0.68f
        val bx = handX + dx * bodyDist
        val by = handY + dy * bodyDist
        val bz = handZ + dz * bodyDist

        cam.projectInto(handX, handY, handZ, pool.pA)
        cam.projectInto(bx, by, bz, pool.pB)
        val handleBehindBell = pool.pA.depth < pool.pB.depth - 0.015f

        val rigColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, (shade * 0.65f + 0.35f).coerceIn(0f, 1f))
        val contourColor = StagePalette.withAlpha(StagePalette.CANVAS, 0.85f)

        fun drawHandleArch() {
            val gripHalf = 0.064f
            val shoulderHornHalf = 0.072f
            val baseHalf = 0.052f
            val hornMidDist = handleHeight * 0.52f
            val baseDist = handleHeight + bodyRadius * 0.14f

            val xs = pool.polyBX; val ys = pool.polyBY
            val sc = pool.pC
            // 6-point D-arch loop: leftBase -> leftHorn -> leftGrip -> rightGrip -> rightHorn -> rightBase.
            cam.projectInto(handX + dx * baseDist - sx * baseHalf, handY + dy * baseDist - sy * baseHalf, handZ + dz * baseDist - sz * baseHalf, sc)
            xs[0] = sc.x; ys[0] = sc.y
            cam.projectInto(handX + dx * hornMidDist - sx * shoulderHornHalf, handY + dy * hornMidDist - sy * shoulderHornHalf, handZ + dz * hornMidDist - sz * shoulderHornHalf, sc)
            xs[1] = sc.x; ys[1] = sc.y
            cam.projectInto(handX - sx * gripHalf, handY - sy * gripHalf, handZ - sz * gripHalf, sc)
            xs[2] = sc.x; ys[2] = sc.y
            cam.projectInto(handX + sx * gripHalf, handY + sy * gripHalf, handZ + sz * gripHalf, sc)
            xs[3] = sc.x; ys[3] = sc.y
            cam.projectInto(handX + dx * hornMidDist + sx * shoulderHornHalf, handY + dy * hornMidDist + sy * shoulderHornHalf, handZ + dz * hornMidDist + sz * shoulderHornHalf, sc)
            xs[4] = sc.x; ys[4] = sc.y
            cam.projectInto(handX + dx * baseDist + sx * baseHalf, handY + dy * baseDist + sy * baseHalf, handZ + dz * baseDist + sz * baseHalf, sc)
            xs[5] = sc.x; ys[5] = sc.y

            val hornPx = (0.022f * pool.pA.scale).coerceIn(canvas.dpToPx(2.0f), canvas.dpToPx(4.4f))
            // Contour under-pass for clean separation against athlete limbs.
            for (i in 0 until 5) {
                canvas.drawLine(xs[i], ys[i], xs[i + 1], ys[i + 1], contourColor, hornPx + canvas.dpToPx(1.8f), roundCap = true)
            }
            // Cast-iron side horns.
            canvas.drawLine(xs[0], ys[0], xs[1], ys[1], rigColor, hornPx, roundCap = true)
            canvas.drawLine(xs[1], ys[1], xs[2], ys[2], rigColor, hornPx, roundCap = true)
            canvas.drawLine(xs[3], ys[3], xs[4], ys[4], rigColor, hornPx, roundCap = true)
            canvas.drawLine(xs[4], ys[4], xs[5], ys[5], rigColor, hornPx, roundCap = true)
            // Top grip bar with subtle accent grip highlight.
            canvas.drawLine(xs[2], ys[2], xs[3], ys[3], StagePalette.lerpArgb(rigColor, accentArgb, 0.58f), hornPx * 1.08f, roundCap = true)
        }

        fun drawSculptedBell() {
            val bellR = (bodyRadius * pool.pB.scale).coerceIn(canvas.dpToPx(5.5f), canvas.dpToPx(15f))
            cam.projectInto(bx + dx * bodyRadius, by + dy * bodyRadius, bz + dz * bodyRadius, pool.pD)
            val sdx = pool.pD.x - pool.pB.x
            val sdy = pool.pD.y - pool.pB.y
            val sScreenLen = hypot(sdx, sdy)
            val downX: Float; val downY: Float
            val flatFactor: Float
            if (sScreenLen > 1f) {
                downX = sdx / sScreenLen
                downY = sdy / sScreenLen
                // Reduce flat-bottom profile smoothly only when viewing dead-on from top/bottom along bell axis.
                flatFactor = (sScreenLen / bellR).coerceIn(0f, 1f)
            } else {
                downX = 0f; downY = 1f; flatFactor = 0f
            }
            val perpX = -downY
            val perpY = downX

            val polyX = pool.polyX; val polyY = pool.polyY
            val step = (2.0 * PI / KB_BODY_SEGMENTS).toFloat()
            val flatLimit = 1f - 0.24f * flatFactor
            for (i in 0 until KB_BODY_SEGMENTS) {
                val ang = i * step
                var along = cos(ang)
                val across = sin(ang)
                if (along > flatLimit) {
                    along = flatLimit
                }
                polyX[i] = pool.pB.x + (downX * along + perpX * across) * bellR
                polyY[i] = pool.pB.y + (downY * along + perpY * across) * bellR
            }

            val bodyFill = StagePalette.lerpArgb(StagePalette.CANVAS_ELEVATED, StagePalette.PANEL_HOVER, (0.48f + 0.52f * shade).coerceIn(0f, 1f))
            canvas.strokePolygon(polyX, polyY, KB_BODY_SEGMENTS, contourColor, canvas.dpToPx(2.8f), roundJoin = true)
            canvas.fillPolygon(polyX, polyY, KB_BODY_SEGMENTS, bodyFill)
            canvas.strokePolygon(polyX, polyY, KB_BODY_SEGMENTS, rigColor, canvas.dpToPx(1.8f), roundJoin = true)

            // Studio specular crescent highlight toward key light.
            val lx = pool.scratchLight2D.x; val ly = pool.scratchLight2D.y
            canvas.fillCircle(
                pool.pB.x + lx * bellR * 0.28f,
                pool.pB.y + ly * bellR * 0.28f,
                bellR * 0.42f,
                StagePalette.withAlpha(StagePalette.WHITE, (0.12f + 0.10f * shade).coerceIn(0f, 0.22f))
            )
            // Subtle competition weight band accent dot.
            canvas.fillCircle(pool.pB.x, pool.pB.y, canvas.dpToPx(2.1f), StagePalette.withAlpha(accentArgb, 0.78f))
        }

        if (handleBehindBell) {
            drawHandleArch()
            drawSculptedBell()
        } else {
            drawSculptedBell()
            drawHandleArch()
        }
    }

    /**
     * 3D shaded medicine ball with directional key-light crescent and camera-projected 3D equatorial seam.
     */
    fun drawMedBall3D(
        canvas: StageCanvas,
        wx: Float,
        wy: Float,
        wz: Float,
        radius: Float,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        val center = pool.pA
        cam.projectInto(wx, wy, wz, center)
        val r = (radius * center.scale).coerceIn(canvas.dpToPx(6f), canvas.dpToPx(18f))
        val rimColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, (shade * 0.6f + 0.4f).coerceIn(0f, 1f))
        val fill = StagePalette.lerpArgb(StagePalette.CANVAS_ELEVATED, StagePalette.PANEL_HOVER, (0.45f + 0.55f * shade).coerceIn(0f, 1f))
        canvas.fillCircle(center.x, center.y, r + canvas.dpToPx(1.6f), StagePalette.withAlpha(StagePalette.CANVAS, 0.80f))
        canvas.fillCircle(center.x, center.y, r, fill)

        val lx = pool.scratchLight2D.x; val ly = pool.scratchLight2D.y
        canvas.fillCircle(
            center.x + lx * r * 0.28f,
            center.y + ly * r * 0.28f,
            r * 0.44f,
            StagePalette.withAlpha(StagePalette.WHITE, (0.12f + 0.10f * shade).coerceIn(0f, 0.22f))
        )

        // True 3D camera-culled equatorial seam band.
        val seamSegs = 16
        val step = (2.0 * PI / seamSegs).toFloat()
        val p0 = pool.pB; val p1 = pool.pC
        val seamColor = StagePalette.withAlpha(accentArgb, 0.72f)
        val seamStroke = canvas.dpToPx(1.6f)
        for (i in 0 until seamSegs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val am = (a0 + a1) * 0.5f
            val nx = cos(am)
            val nz = sin(am)
            if (!cam.isFaceVisible(wx + nx * radius, wy, wz + nz * radius, nx, 0f, nz)) continue
            cam.projectInto(wx + cos(a0) * radius * 0.96f, wy, wz + sin(a0) * radius * 0.96f, p0)
            cam.projectInto(wx + cos(a1) * radius * 0.96f, wy, wz + sin(a1) * radius * 0.96f, p1)
            canvas.drawLine(p0.x, p0.y, p1.x, p1.y, seamColor, seamStroke, roundCap = true)
        }

        canvas.strokeCircle(center.x, center.y, r, rimColor, canvas.dpToPx(2f))
    }

    private fun buildXYDiscPoly(
        cx: Float,
        cy: Float,
        cz: Float,
        radius: Float,
        cam: StageCamera3D,
        scratch: ProjectedPoint3D,
        outX: FloatArray,
        outY: FloatArray
    ) {
        val step = (2.0 * PI / DISC_SEGMENTS).toFloat()
        for (i in 0 until DISC_SEGMENTS) {
            val ang = i * step
            cam.projectInto(cx + cos(ang) * radius, cy + sin(ang) * radius, cz, scratch)
            outX[i] = scratch.x
            outY[i] = scratch.y
        }
    }
}
