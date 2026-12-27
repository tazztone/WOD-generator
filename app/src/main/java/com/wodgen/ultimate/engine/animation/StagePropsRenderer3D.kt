package com.wodgen.ultimate.engine.animation

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val BARBELL_SLEEVE_HALF_Z = 0.56f
private const val DISC_SEGMENTS = 18
private const val JUMP_ROPE_SEGMENTS = 14

/**
 * Pure-Kotlin 3D prop submission and drawing routines shared between Compose Canvas
 * and the headless JVM visual inspection renderer.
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
                val sleeveHalf = maxOf(BARBELL_SLEEVE_HALF_Z, gripZ + 0.16f)
                val plateZ = maxOf(BARBELL_PLATE_Z, gripZ + 0.08f)
                val innerSplit = minOf(0.11f, gripZ * 0.65f)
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
                pool.scratchDir3D.set(ax + 0.78f, 0.52f, 0f)
                pool.addBarPlate(pool.scratchDir3D, 0f, 0.22f, cam)
            }
            MachineType.BIKE -> {
                pool.addRigStrut(ax - 0.45f, 0.02f, -0.22f, ax - 0.45f, 0.02f, 0.22f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax + 0.48f, 0.02f, -0.22f, ax + 0.48f, 0.02f, 0.22f, 3.5f, 0.85f, cam)
                pool.addRigStrut(ax - 0.42f, 0.05f, 0f, ax + 0.44f, 0.52f, 0f, 4f, 0.9f, cam)
                pool.addRigStrut(ax - 0.20f, 0.28f, 0f, ax - 0.28f, 0.84f, 0f, 4f, 0.9f, cam)
                submitBox3D(
                    x0 = ax - 0.39f, x1 = ax - 0.17f, y0 = 0.83f, y1 = 0.89f, z0 = -0.10f, z1 = 0.10f,
                    topAccent = false, topBias = -0.01f, cam = cam, pool = pool
                )
                pool.addRigStrut(ax + 0.44f, 0.52f, -0.22f, p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, 3.2f, 0.92f, cam)
                pool.addRigStrut(ax + 0.44f, 0.52f, 0.22f, p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 3.2f, 0.92f, cam)
                val bbX = ax - 0.04f; val bbY = 0.34f
                pool.addRigStrut(bbX, bbY, -0.15f, p3.leftToe.x, p3.leftToe.y, p3.leftToe.z, 2.4f, 0.8f, cam)
                pool.addRigStrut(bbX, bbY, 0.15f, p3.rightToe.x, p3.rightToe.y, p3.rightToe.z, 2.4f, 0.8f, cam)
                pool.scratchDir3D.set(ax + 0.44f, 0.52f, 0f)
                pool.addBarPlate(pool.scratchDir3D, 0f, 0.27f, cam)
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
                pool.scratchDir3D.set(colX + 0.04f, 0.48f, 0f)
                pool.addBarPlate(pool.scratchDir3D, 0f, 0.21f, cam)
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
        pool: RenderPool3D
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
            StagePalette.withAlpha(StagePalette.VOLT, 0.62f)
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
        // Smoothly attenuate wall tint when the camera orbits behind the wall so the athlete stays legible.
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

    fun drawBarbellPlate3D(
        canvas: StageCanvas,
        wx: Float,
        wy: Float,
        wz: Float,
        radius: Float,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        val halfThick = 0.022f
        val backZ = if (cam.eyeZ >= wz) wz - halfThick else wz + halfThick
        val frontZ = if (cam.eyeZ >= wz) wz + halfThick else wz - halfThick
        val rimColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, shade)
        val scratch = pool.pA
        val xs = pool.polyX; val ys = pool.polyY

        buildXYDiscPoly(wx, wy, backZ, radius, cam, scratch, xs, ys)
        canvas.fillPolygon(xs, ys, DISC_SEGMENTS, StagePalette.withAlpha(StagePalette.CANVAS_ELEVATED, 0.85f))
        canvas.strokePolygon(xs, ys, DISC_SEGMENTS, StagePalette.withAlpha(rimColor, 0.65f), canvas.dpToPx(2.2f), roundJoin = true)

        buildXYDiscPoly(wx, wy, frontZ, radius, cam, scratch, xs, ys)
        canvas.fillPolygon(xs, ys, DISC_SEGMENTS, StagePalette.withAlpha(StagePalette.PANEL, 0.78f))
        canvas.strokePolygon(xs, ys, DISC_SEGMENTS, rimColor, canvas.dpToPx(2.6f), roundJoin = true)

        buildXYDiscPoly(wx, wy, frontZ, radius * 0.30f, cam, scratch, xs, ys)
        canvas.strokePolygon(xs, ys, DISC_SEGMENTS, StagePalette.withAlpha(StagePalette.INK_MUTED, 0.72f), canvas.dpToPx(1.4f), roundJoin = false)

        cam.projectInto(wx, wy, frontZ, scratch)
        canvas.fillCircle(scratch.x, scratch.y, canvas.dpToPx(2.3f), StagePalette.withAlpha(StagePalette.VOLT, 0.68f + 0.32f * shade))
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

    fun drawDumbbell3D(
        canvas: StageCanvas,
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
        val strokeColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, shade)
        val fillColor = StagePalette.lerpArgb(StagePalette.CANVAS_ELEVATED, StagePalette.PANEL_HOVER, shade)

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

        val rA = (headRadius * pA.scale).coerceIn(canvas.dpToPx(3.2f), canvas.dpToPx(10f))
        val rB = (headRadius * pB.scale).coerceIn(canvas.dpToPx(3.2f), canvas.dpToPx(10f))

        val aNearer = pA.depth > pB.depth
        val backPt = if (aNearer) pB else pA
        val backR = if (aNearer) rB else rA
        val frontPt = if (aNearer) pA else pB
        val frontR = if (aNearer) rA else rB

        val halo = StagePalette.withAlpha(StagePalette.CANVAS, 0.72f)
        val haloPad = canvas.dpToPx(1.2f)
        val rimStroke = canvas.dpToPx(1.8f)

        canvas.fillCircle(backPt.x, backPt.y, backR + haloPad, halo)
        canvas.fillCircle(backPt.x, backPt.y, backR, fillColor)
        canvas.strokeCircle(backPt.x, backPt.y, backR, strokeColor, rimStroke)
        canvas.drawLine(backPt.x, backPt.y, frontPt.x, frontPt.y, strokeColor, canvas.dpToPx(2.6f), roundCap = true)
        canvas.fillCircle(frontPt.x, frontPt.y, frontR + haloPad, halo)
        canvas.fillCircle(frontPt.x, frontPt.y, frontR, fillColor)
        canvas.strokeCircle(frontPt.x, frontPt.y, frontR, strokeColor, rimStroke)
    }

    fun drawKettlebell3D(
        canvas: StageCanvas,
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

        val bellR = (bodyRadius * pBody.scale).coerceIn(canvas.dpToPx(5f), canvas.dpToPx(13f))
        val rigColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, (shade * 0.65f + 0.35f).coerceIn(0f, 1f))

        canvas.drawLine(pGripL.x, pGripL.y, pBellL.x, pBellL.y, rigColor, canvas.dpToPx(2f), roundCap = true)
        canvas.drawLine(pGripR.x, pGripR.y, pBellR.x, pBellR.y, rigColor, canvas.dpToPx(2f), roundCap = true)
        canvas.drawLine(pGripL.x, pGripL.y, pGripR.x, pGripR.y, StagePalette.withAlpha(StagePalette.VOLT, 0.85f), canvas.dpToPx(2.6f), roundCap = true)

        canvas.fillCircle(pBody.x, pBody.y, bellR + canvas.dpToPx(1.4f), StagePalette.withAlpha(StagePalette.CANVAS, 0.78f))
        canvas.fillCircle(pBody.x, pBody.y, bellR, StagePalette.PANEL_HOVER)
        canvas.strokeCircle(pBody.x, pBody.y, bellR, rigColor, canvas.dpToPx(2.2f))
        canvas.fillCircle(pBody.x, pBody.y, canvas.dpToPx(2.2f), StagePalette.withAlpha(StagePalette.VOLT, 0.75f))
    }

    fun drawMedBall3D(
        canvas: StageCanvas,
        wx: Float,
        wy: Float,
        wz: Float,
        radius: Float,
        shade: Float,
        cam: StageCamera3D,
        scratch: ProjectedPoint3D
    ) {
        cam.projectInto(wx, wy, wz, scratch)
        val r = (radius * scratch.scale).coerceIn(canvas.dpToPx(6f), canvas.dpToPx(18f))
        val rimColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, (shade * 0.6f + 0.4f).coerceIn(0f, 1f))
        canvas.fillCircle(scratch.x, scratch.y, r + canvas.dpToPx(1.5f), StagePalette.withAlpha(StagePalette.CANVAS, 0.78f))
        canvas.fillCircle(scratch.x, scratch.y, r, StagePalette.PANEL_HOVER)
        canvas.strokeCircle(scratch.x, scratch.y, r, rimColor, canvas.dpToPx(2f))
        canvas.drawLine(
            scratch.x - r * 0.62f, scratch.y,
            scratch.x + r * 0.62f, scratch.y,
            argb = StagePalette.withAlpha(StagePalette.VOLT, 0.68f),
            strokePx = canvas.dpToPx(1.6f),
            roundCap = true
        )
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
