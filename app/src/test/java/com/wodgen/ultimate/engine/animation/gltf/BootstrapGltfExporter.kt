package com.wodgen.ultimate.engine.animation.gltf

import com.wodgen.ultimate.engine.animation.EquipmentProp
import com.wodgen.ultimate.engine.animation.ExerciseAnimationCatalog
import com.wodgen.ultimate.engine.animation.ExerciseAnimationSpec
import com.wodgen.ultimate.engine.animation.HandAttachment
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.MutableEvaluatedPose
import com.wodgen.ultimate.engine.animation.MutablePose3D
import com.wodgen.ultimate.engine.animation.MutableVec3
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin bootstrap converter from legacy 2.5D [ExerciseAnimationSpec]s to canonical
 * 21-bone glTF 2.0 `.glb` animations + `manifest.json`.
 *
 * Lives strictly under `app/src/test/` (zero bytes compiled into APK).
 * Enforces source-of-truth provenance: refuses to overwrite any clip marked [ClipProvenance.AUTHORED].
 */
internal object BootstrapGltfExporter {

    data class BoneLengthVarianceReport(
        val exerciseId: String,
        val maxSegmentVarianceMeters: Float,
        val worstSegment: String,
        val segmentVariances: Map<String, Float>
    )

    data class ExportedClipResult(
        val clip: GltfAnimationClip,
        val manifestEntry: GltfClipEntry,
        val varianceReport: BoneLengthVarianceReport
    )

    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    /**
     * Converts a single [ExerciseAnimationSpec] into a canonical 21-bone [GltfAnimationClip]
     * and [GltfClipEntry] with exact orientation frames and quaternion hemisphere continuity.
     */
    fun convertSpec(
        spec: ExerciseAnimationSpec,
        packAssetPath: String,
        fps: Int = 120
    ): ExportedClipResult {
        val durationSec = (spec.cycleDurationMs / 1000f).coerceAtLeast(0.5f)
        val frameCount = max(30, (durationSec * fps).roundToInt())

        // Union of uniform 60fps grid + exact keyframe timestamps so sharp HOLD/BALLISTIC corners never round off.
        val sampleTs = sortedSetOf<Float>()
        for (i in 0..frameCount) {
            sampleTs += if (i == frameCount) 1f else i.toFloat() / frameCount
        }
        for (kf in spec.keyframes) {
            sampleTs += kf.t.coerceIn(0f, 1f)
        }
        val normTs = sampleTs.toFloatArray()
        val sampleCount = normTs.size
        val times = FloatArray(sampleCount) { i ->
            if (i == sampleCount - 1) durationSec else normTs[i] * durationSec
        }

        val pose2D = MutableEvaluatedPose()
        val p3 = MutablePose3D()
        val kbDir3D = MutableVec3()
        val midElbow3D = MutableVec3()
        val midHand3D = MutableVec3()

        // Track arrays per node
        val hipsTrans = FloatArray(sampleCount * 3)
        val boneRots = CanonicalRigNames.DEFORMING_BONES.associateWith { FloatArray(sampleCount * 4) }
        val prevQuats = HashMap<String, Quat>(32)

        // Optional animated prop tracks
        val needsBarbell = spec.prop is EquipmentProp.Barbell
        val needsKbFree = spec.prop is EquipmentProp.Kettlebell && spec.prop.attachment == HandAttachment.CENTERED_BOTH
        val needsKbRight = spec.prop is EquipmentProp.Kettlebell &&
            (spec.prop.attachment == HandAttachment.RIGHT_ONLY || spec.prop.attachment == HandAttachment.BOTH_HANDS)
        val needsKbLeft = spec.prop is EquipmentProp.Kettlebell &&
            (spec.prop.attachment == HandAttachment.LEFT_ONLY || spec.prop.attachment == HandAttachment.BOTH_HANDS)
        val needsDbFree = spec.prop is EquipmentProp.Dumbbell && spec.prop.attachment == HandAttachment.CENTERED_BOTH
        val needsDbRight = spec.prop is EquipmentProp.Dumbbell &&
            (spec.prop.attachment == HandAttachment.RIGHT_ONLY || spec.prop.attachment == HandAttachment.BOTH_HANDS)
        val needsDbLeft = spec.prop is EquipmentProp.Dumbbell &&
            (spec.prop.attachment == HandAttachment.LEFT_ONLY || spec.prop.attachment == HandAttachment.BOTH_HANDS)
        val needsMedBall = spec.prop is EquipmentProp.MedBall
        val needsRings = spec.prop is EquipmentProp.Rings

        val propTrans = LinkedHashMap<String, FloatArray>()
        val propRots = LinkedHashMap<String, FloatArray>()
        fun ensurePropTrack(nodeName: String) {
            propTrans.getOrPut(nodeName) { FloatArray(sampleCount * 3) }
            propRots.getOrPut(nodeName) { FloatArray(sampleCount * 4) }
        }
        if (needsBarbell) ensurePropTrack(CanonicalRigNames.PROP_BARBELL)
        if (needsKbFree || needsDbFree || needsMedBall) ensurePropTrack(CanonicalRigNames.PROP_FREE)
        if (needsKbRight || needsDbRight) ensurePropTrack(CanonicalRigNames.PROP_HAND_R)
        if (needsKbLeft || needsDbLeft) ensurePropTrack(CanonicalRigNames.PROP_HAND_L)
        if (needsRings) {
            ensurePropTrack(CanonicalRigNames.PROP_RING_R)
            ensurePropTrack(CanonicalRigNames.PROP_RING_L)
        }

        // Track segment length min/max for variance reporting
        val segMin = LinkedHashMap<String, Float>()
        val segMax = LinkedHashMap<String, Float>()
        fun recordSeg(name: String, a: Vec3f, b: Vec3f) {
            val d = a.distTo(b)
            segMin[name] = min(segMin[name] ?: Float.POSITIVE_INFINITY, d)
            segMax[name] = max(segMax[name] ?: Float.NEGATIVE_INFINITY, d)
        }

        val restOffsets = CanonicalRigNames.REST_LOCAL_OFFSETS.mapValues { it.value.toVec3f() }

        for (frame in 0 until sampleCount) {
            // Exact loop closure: last frame evaluates identical pose to frame 0
            val t = if (frame == sampleCount - 1) 0f else normTs[frame]
            KinematicsEvaluator.evaluateInto(spec, t, pose2D)
            p3.liftFrom(pose2D, spec.lateral, spec.skeleton)

            // Convert all 3D joints & frames once from legacy (+X fwd, +Z right) -> glTF (+Z fwd, +X left)
            val hipCenter = legacyToGltf(p3.hipCenter)
            val midSpine = legacyToGltf(p3.midSpine)
            val shoulderCenter = legacyToGltf(p3.shoulderCenter)
            val neckTop = legacyToGltf(p3.neckTop)
            val head = legacyToGltf(p3.head)

            val hipL = legacyToGltf(p3.leftHip)
            val kneeL = legacyToGltf(p3.leftKnee)
            val ankleL = legacyToGltf(p3.leftAnkle)
            val toeL = legacyToGltf(p3.leftToe)
            val heelL = legacyToGltf(p3.leftHeel)

            val hipR = legacyToGltf(p3.rightHip)
            val kneeR = legacyToGltf(p3.rightKnee)
            val ankleR = legacyToGltf(p3.rightAnkle)
            val toeR = legacyToGltf(p3.rightToe)
            val heelR = legacyToGltf(p3.rightHeel)

            val shL = legacyToGltf(p3.leftShoulder)
            val elL = legacyToGltf(p3.leftElbow)
            val haL = legacyToGltf(p3.leftHand)

            val shR = legacyToGltf(p3.rightShoulder)
            val elR = legacyToGltf(p3.rightElbow)
            val haR = legacyToGltf(p3.rightHand)

            val hipFwd = legacyToGltf(p3.hipForward).normalized(Vec3f(0f, 0f, 1f))
            val hipLeft = (-legacyToGltf(p3.hipRight)).normalized(Vec3f(1f, 0f, 0f))
            val midFwd = legacyToGltf(p3.midSpineForward).normalized(hipFwd)
            val shFwd = legacyToGltf(p3.shoulderForward).normalized(midFwd)
            val shLeft = (-legacyToGltf(p3.shoulderRight)).normalized(hipLeft)
            val headUp = legacyToGltf(p3.headUp).normalized(Vec3f(0f, 1f, 0f))
            val headFwd = legacyToGltf(p3.headForward).normalized(shFwd)

            // Record segment lengths
            recordSeg("lowerSpine", hipCenter, midSpine)
            recordSeg("upperSpine", midSpine, shoulderCenter)
            recordSeg("neck", shoulderCenter, neckTop)
            recordSeg("headOffset", neckTop, head)
            recordSeg("thigh_L", hipL, kneeL)
            recordSeg("shin_L", kneeL, ankleL)
            recordSeg("foot_L", ankleL, toeL)
            recordSeg("thigh_R", hipR, kneeR)
            recordSeg("shin_R", kneeR, ankleR)
            recordSeg("foot_R", ankleR, toeR)
            recordSeg("upperArm_L", shL, elL)
            recordSeg("forearm_L", elL, haL)
            recordSeg("upperArm_R", shR, elR)
            recordSeg("forearm_R", elR, haR)

            // Store Hips translation
            hipsTrans[frame * 3] = hipCenter.x
            hipsTrans[frame * 3 + 1] = hipCenter.y
            hipsTrans[frame * 3 + 2] = hipCenter.z

            val worldQuat = HashMap<String, Quat>(24)
            val actualPos = HashMap<String, Vec3f>(24)

            // 1. Hips: aligns Spine (+Y) and hipLeft (+X) so Spine, UpperLeg_L, and UpperLeg_R all land exact
            val qHips = Quat.rotationFromTwoAxes(
                uRest = Vec3f(0f, 1f, 0f),
                vRestHint = Vec3f(1f, 0f, 0f),
                uTgt = (midSpine - hipCenter).normalized(Vec3f(0f, 1f, 0f)),
                vTgtHint = (hipL - hipR).normalized(hipLeft)
            )
            worldQuat[CanonicalRigNames.HIPS] = qHips
            actualPos[CanonicalRigNames.HIPS] = hipCenter

            // 2. Spine -> Chest
            val actualSpine = hipCenter + qHips.rotate(restOffsets[CanonicalRigNames.SPINE]!!)
            actualPos[CanonicalRigNames.SPINE] = actualSpine
            val qSpine = Quat.rotationFromTwoAxes(
                uRest = Vec3f(0f, 1f, 0f),
                vRestHint = Vec3f(0f, 0f, 1f),
                uTgt = (shoulderCenter - actualSpine).normalized(Vec3f(0f, 1f, 0f)),
                vTgtHint = midFwd
            )
            worldQuat[CanonicalRigNames.SPINE] = qSpine

            // 3. Chest -> Shoulder line (+X) & Neck (+Y): prioritize shoulder line so both clavicles/arms stay exact
            val actualChest = actualSpine + qSpine.rotate(restOffsets[CanonicalRigNames.CHEST]!!)
            actualPos[CanonicalRigNames.CHEST] = actualChest
            val qChest = Quat.rotationFromTwoAxes(
                uRest = Vec3f(1f, 0f, 0f),
                vRestHint = Vec3f(0f, 1f, 0f),
                uTgt = (shL - shR).normalized(shLeft),
                vTgtHint = (neckTop - actualChest).normalized(Vec3f(0f, 1f, 0f))
            )
            worldQuat[CanonicalRigNames.CHEST] = qChest

            // 4. Neck -> Head
            val actualNeck = actualChest + qChest.rotate(restOffsets[CanonicalRigNames.NECK]!!)
            actualPos[CanonicalRigNames.NECK] = actualNeck
            val qNeck = Quat.rotationFromTwoAxes(
                uRest = Vec3f(0f, 1f, 0f),
                vRestHint = Vec3f(0f, 0f, 1f),
                uTgt = (head - actualNeck).normalized(headUp),
                vTgtHint = headFwd
            )
            worldQuat[CanonicalRigNames.NECK] = qNeck
            worldQuat[CanonicalRigNames.HEAD] = qNeck

            // 5. Legs (L & R): use continuous hipLeft (+X anatomical knee-hinge axis) to avoid sign-flip pops
            val pelvisLeft = (hipL - hipR).normalized(hipLeft)
            fun solveLeg(
                upName: String, loName: String, ftName: String, toName: String,
                targetKnee: Vec3f, targetAnkle: Vec3f, targetToe: Vec3f, targetHeel: Vec3f
            ) {
                val actualHip = hipCenter + qHips.rotate(restOffsets[upName]!!)
                actualPos[upName] = actualHip
                val thighDir = (targetKnee - actualHip).normalized(Vec3f(0f, -1f, 0f))
                val qUp = Quat.rotationFromTwoAxes(
                    uRest = restOffsets[loName]!!.normalized(),
                    vRestHint = Vec3f(1f, 0f, 0f),
                    uTgt = thighDir,
                    vTgtHint = pelvisLeft
                )
                worldQuat[upName] = qUp

                val actualKnee = actualHip + qUp.rotate(restOffsets[loName]!!)
                actualPos[loName] = actualKnee
                val qLo = Quat.rotationFromTwoAxes(
                    uRest = restOffsets[ftName]!!.normalized(),
                    vRestHint = Vec3f(1f, 0f, 0f),
                    uTgt = (targetAnkle - actualKnee).normalized(Vec3f(0f, -1f, 0f)),
                    vTgtHint = pelvisLeft
                )
                worldQuat[loName] = qLo

                val actualAnkle = actualKnee + qLo.rotate(restOffsets[ftName]!!)
                actualPos[ftName] = actualAnkle
                val footVec = (targetToe - actualAnkle).normalized(Vec3f(0f, 0f, 1f))
                val soleDir = (targetToe - targetHeel).normalized(footVec)
                val footUpHint = (actualAnkle - targetHeel).let { v ->
                    val proj = v - soleDir * v.dot(soleDir)
                    if (proj.length() > 1e-3f) proj.normalized() else Vec3f(0f, 1f, 0f)
                }
                val qFt = Quat.rotationFromTwoAxes(
                    uRest = restOffsets[toName]!!.normalized(),
                    vRestHint = Vec3f(0f, 1f, 0f),
                    uTgt = footVec,
                    vTgtHint = footUpHint
                )
                worldQuat[ftName] = qFt
                worldQuat[toName] = qFt
            }

            solveLeg(
                CanonicalRigNames.UPPER_LEG_L, CanonicalRigNames.LOWER_LEG_L,
                CanonicalRigNames.FOOT_L, CanonicalRigNames.TOES_L,
                kneeL, ankleL, toeL, heelL
            )
            solveLeg(
                CanonicalRigNames.UPPER_LEG_R, CanonicalRigNames.LOWER_LEG_R,
                CanonicalRigNames.FOOT_R, CanonicalRigNames.TOES_R,
                kneeR, ankleR, toeR, heelR
            )

            // 6. Clavicles & Arms (L & R): use shoulder line (+X) reference so overhead (+Y) & floor-post (-Y) arms never hit gimbal flip
            val shoulderAxis = (shL - shR).normalized(shLeft)
            fun solveArm(
                shName: String, uaName: String, laName: String, haName: String,
                targetShoulder: Vec3f, targetElbow: Vec3f, targetHand: Vec3f
            ) {
                val actualClav = actualChest + qChest.rotate(restOffsets[shName]!!)
                actualPos[shName] = actualClav
                val qSh = Quat.rotationFromTwoAxes(
                    uRest = restOffsets[uaName]!!.normalized(),
                    vRestHint = Vec3f(0f, 0f, 1f),
                    uTgt = (targetShoulder - actualClav).normalized(restOffsets[uaName]!!.normalized()),
                    vTgtHint = shFwd
                )
                worldQuat[shName] = qSh

                val actualSh = actualClav + qSh.rotate(restOffsets[uaName]!!)
                actualPos[uaName] = actualSh
                val uaDir = (targetElbow - actualSh).normalized(Vec3f(0f, -1f, 0f))
                val qUa = Quat.rotationFromTwoAxes(
                    uRest = restOffsets[laName]!!.normalized(),
                    vRestHint = Vec3f(1f, 0f, 0f),
                    uTgt = uaDir,
                    vTgtHint = shoulderAxis
                )
                worldQuat[uaName] = qUa

                val actualEl = actualSh + qUa.rotate(restOffsets[laName]!!)
                actualPos[laName] = actualEl
                val qLa = Quat.rotationFromTwoAxes(
                    uRest = restOffsets[haName]!!.normalized(),
                    vRestHint = Vec3f(1f, 0f, 0f),
                    uTgt = (targetHand - actualEl).normalized(uaDir),
                    vTgtHint = shoulderAxis
                )
                worldQuat[laName] = qLa
                worldQuat[haName] = qLa
            }

            solveArm(
                CanonicalRigNames.SHOULDER_L, CanonicalRigNames.UPPER_ARM_L,
                CanonicalRigNames.LOWER_ARM_L, CanonicalRigNames.HAND_L,
                shL, elL, haL
            )
            solveArm(
                CanonicalRigNames.SHOULDER_R, CanonicalRigNames.UPPER_ARM_R,
                CanonicalRigNames.LOWER_ARM_R, CanonicalRigNames.HAND_R,
                shR, elR, haR
            )

            // Convert world rotations to parent-local unit quaternions with hemisphere continuity
            for (bone in CanonicalRigNames.DEFORMING_BONES) {
                val parent = CanonicalRigNames.BONE_PARENTS[bone]!!
                val qW = worldQuat[bone]!!
                val qLocalRaw = if (parent == CanonicalRigNames.RIG_ROOT) {
                    qW
                } else {
                    (worldQuat[parent]!!.conjugate() * qW).normalized()
                }
                val prev = prevQuats[bone]
                val qLocal = if (prev != null) qLocalRaw.ensureHemisphere(prev) else qLocalRaw
                prevQuats[bone] = qLocal
                val arr = boneRots[bone]!!
                arr[frame * 4] = qLocal.x
                arr[frame * 4 + 1] = qLocal.y
                arr[frame * 4 + 2] = qLocal.z
                arr[frame * 4 + 3] = qLocal.w
            }

            // Write animated prop node tracks (all under RigRoot -> world == local)
            fun writePropSample(nodeName: String, pos: Vec3f, rotRaw: Quat) {
                val tArr = propTrans[nodeName]!!
                tArr[frame * 3] = pos.x
                tArr[frame * 3 + 1] = pos.y
                tArr[frame * 3 + 2] = pos.z
                val prev = prevQuats[nodeName]
                val rot = if (prev != null) rotRaw.ensureHemisphere(prev) else rotRaw
                prevQuats[nodeName] = rot
                val rArr = propRots[nodeName]!!
                rArr[frame * 4] = rot.x
                rArr[frame * 4 + 1] = rot.y
                rArr[frame * 4 + 2] = rot.z
                rArr[frame * 4 + 3] = rot.w
            }

            if (needsBarbell && p3.hasBarbell) {
                val barPos = legacyToGltf(p3.barbellCenter)
                val barAxis = (haL - haR).normalized(Vec3f(1f, 0f, 0f))
                val barRot = Quat.rotationFromTwoAxes(Vec3f(1f, 0f, 0f), Vec3f(0f, 1f, 0f), barAxis, Vec3f(0f, 1f, 0f))
                writePropSample(CanonicalRigNames.PROP_BARBELL, barPos, barRot)
            }
            if (needsKbFree) {
                midElbow3D.set(
                    (p3.rightElbow.x + p3.leftElbow.x) * 0.5f,
                    (p3.rightElbow.y + p3.leftElbow.y) * 0.5f,
                    (p3.rightElbow.z + p3.leftElbow.z) * 0.5f
                )
                midHand3D.set(
                    (p3.rightHand.x + p3.leftHand.x) * 0.5f,
                    (p3.rightHand.y + p3.leftHand.y) * 0.5f,
                    (p3.rightHand.z + p3.leftHand.z) * 0.5f
                )
                KinematicsEvaluator.computeKettlebellDir3DInto(
                    p3.kbPoseModeA, p3.kbPoseModeB, p3.kbPoseBlend,
                    p3.shoulderCenter, midElbow3D, midHand3D,
                    p3.shoulderForward, p3.shoulderRight, 0f, kbDir3D
                )
                val kbDirGltf = legacyToGltf(kbDir3D).normalized(Vec3f(0f, -1f, 0f))
                val kbRot = Quat.rotationFromTwoAxes(Vec3f(0f, -1f, 0f), Vec3f(1f, 0f, 0f), kbDirGltf, shLeft)
                writePropSample(CanonicalRigNames.PROP_FREE, legacyToGltf(midHand3D), kbRot)
            }
            if (needsKbRight) {
                KinematicsEvaluator.computeKettlebellDir3DInto(
                    p3.kbPoseModeA, p3.kbPoseModeB, p3.kbPoseBlend,
                    p3.rightShoulder, p3.rightElbow, p3.rightHand,
                    p3.shoulderForward, p3.shoulderRight, 1f, kbDir3D
                )
                val kbDirGltf = legacyToGltf(kbDir3D).normalized(Vec3f(0f, -1f, 0f))
                val kbRot = Quat.rotationFromTwoAxes(Vec3f(0f, -1f, 0f), Vec3f(1f, 0f, 0f), kbDirGltf, shLeft)
                writePropSample(CanonicalRigNames.PROP_HAND_R, haR, kbRot)
            }
            if (needsKbLeft) {
                KinematicsEvaluator.computeKettlebellDir3DInto(
                    p3.kbPoseModeA, p3.kbPoseModeB, p3.kbPoseBlend,
                    p3.leftShoulder, p3.leftElbow, p3.leftHand,
                    p3.shoulderForward, p3.shoulderRight, -1f, kbDir3D
                )
                val kbDirGltf = legacyToGltf(kbDir3D).normalized(Vec3f(0f, -1f, 0f))
                val kbRot = Quat.rotationFromTwoAxes(Vec3f(0f, -1f, 0f), Vec3f(1f, 0f, 0f), kbDirGltf, shLeft)
                writePropSample(CanonicalRigNames.PROP_HAND_L, haL, kbRot)
            }
            if (needsDbFree) {
                val mid = (haL + haR) * 0.5f
                writePropSample(CanonicalRigNames.PROP_FREE, mid, worldQuat[CanonicalRigNames.CHEST]!!)
            }
            if (needsDbRight) {
                writePropSample(CanonicalRigNames.PROP_HAND_R, haR, worldQuat[CanonicalRigNames.HAND_R]!!)
            }
            if (needsDbLeft) {
                writePropSample(CanonicalRigNames.PROP_HAND_L, haL, worldQuat[CanonicalRigNames.HAND_L]!!)
            }
            if (needsMedBall) {
                val mbPos = if (p3.hasPropTarget) legacyToGltf(p3.propTarget) else (haL + haR) * 0.5f
                writePropSample(CanonicalRigNames.PROP_FREE, mbPos, Quat.IDENTITY)
            }
            if (needsRings && p3.hasRing) {
                writePropSample(CanonicalRigNames.PROP_RING_R, legacyToGltf(p3.rightRingCenter), Quat.IDENTITY)
                writePropSample(CanonicalRigNames.PROP_RING_L, legacyToGltf(p3.leftRingCenter), Quat.IDENTITY)
            }
        }

        // Assemble glTF tracks (translation ONLY on Hips and Prop_*, rotation on bones + animated props)
        // Decimate 60fps samples via Ramer-Douglas-Peucker with tighter root/torso tolerances so distal chains stay <= 5mm.
        val rootTorsoBones = setOf(
            CanonicalRigNames.HIPS, CanonicalRigNames.SPINE, CanonicalRigNames.CHEST,
            CanonicalRigNames.SHOULDER_L, CanonicalRigNames.SHOULDER_R
        )
        val tracks = mutableListOf<GltfKeyframeTrack>()
        tracks += decimateTranslationTrack(CanonicalRigNames.HIPS, times, hipsTrans, tolMeters = 0.0008f)
        for (bone in CanonicalRigNames.DEFORMING_BONES) {
            val tolRad = if (bone in rootTorsoBones) 0.00175f else 0.0026f // 0.10 deg root/torso, 0.15 deg distal
            tracks += decimateRotationTrack(bone, times, boneRots[bone]!!, tolRad = tolRad)
        }
        for (propNode in propTrans.keys) {
            tracks += decimateTranslationTrack(propNode, times, propTrans[propNode]!!, tolMeters = 0.0012f)
            tracks += decimateRotationTrack(propNode, times, propRots[propNode]!!, tolRad = 0.0035f)
        }

        val variances = segMin.keys.associateWith { k -> (segMax[k]!! - segMin[k]!!).coerceAtLeast(0f) }
        val worstSeg = variances.maxByOrNull { it.value }
        val varianceReport = BoneLengthVarianceReport(
            exerciseId = spec.exerciseId,
            maxSegmentVarianceMeters = worstSeg?.value ?: 0f,
            worstSegment = worstSeg?.key ?: "none",
            segmentVariances = variances
        )

        val vp = spec.viewport
        val targetLegacyX = (vp.minX + vp.maxX) * 0.5f
        val targetLegacyY = (vp.minY + vp.maxY) * 0.5f
        val targetGltf = legacyToGltf(targetLegacyX, targetLegacyY, 0f)
        val camDist = max(vp.width, vp.height).coerceAtLeast(1.24f) * 2.55f

        val manifestProps = buildList {
            add(ManifestPropBinding(assetPath = "animations/props/studio_floor.glb", attachNode = null))
            fun addBench(b: EquipmentProp.Bench) {
                // Legacy X -> glTF Z, Legacy Z -> glTF X
                add(
                    ManifestPropBinding(
                        assetPath = "animations/props/bench.glb",
                        attachNode = null,
                        staticPosition = Vec3Data(0f, 0f, b.x),
                        staticScale = Vec3Data(b.width, b.height, b.length)
                    )
                )
            }
            when (val prop = spec.prop) {
                is EquipmentProp.Barbell -> {
                    add(ManifestPropBinding("animations/props/barbell.glb", attachNode = CanonicalRigNames.PROP_BARBELL))
                    prop.bench?.let { addBench(it) }
                }
                is EquipmentProp.Kettlebell -> when (prop.attachment) {
                    HandAttachment.CENTERED_BOTH ->
                        add(ManifestPropBinding("animations/props/kettlebell.glb", attachNode = CanonicalRigNames.PROP_FREE))
                    HandAttachment.RIGHT_ONLY ->
                        add(ManifestPropBinding("animations/props/kettlebell.glb", attachNode = CanonicalRigNames.PROP_HAND_R))
                    HandAttachment.LEFT_ONLY ->
                        add(ManifestPropBinding("animations/props/kettlebell.glb", attachNode = CanonicalRigNames.PROP_HAND_L))
                    HandAttachment.BOTH_HANDS -> {
                        add(ManifestPropBinding("animations/props/kettlebell.glb", attachNode = CanonicalRigNames.PROP_HAND_R))
                        add(ManifestPropBinding("animations/props/kettlebell.glb", attachNode = CanonicalRigNames.PROP_HAND_L))
                    }
                }
                is EquipmentProp.Dumbbell -> {
                    when (prop.attachment) {
                        HandAttachment.CENTERED_BOTH ->
                            add(ManifestPropBinding("animations/props/dumbbell.glb", attachNode = CanonicalRigNames.PROP_FREE))
                        HandAttachment.RIGHT_ONLY ->
                            add(ManifestPropBinding("animations/props/dumbbell.glb", attachNode = CanonicalRigNames.PROP_HAND_R))
                        HandAttachment.LEFT_ONLY ->
                            add(ManifestPropBinding("animations/props/dumbbell.glb", attachNode = CanonicalRigNames.PROP_HAND_L))
                        HandAttachment.BOTH_HANDS -> {
                            add(ManifestPropBinding("animations/props/dumbbell.glb", attachNode = CanonicalRigNames.PROP_HAND_R))
                            add(ManifestPropBinding("animations/props/dumbbell.glb", attachNode = CanonicalRigNames.PROP_HAND_L))
                        }
                    }
                    prop.bench?.let { addBench(it) }
                }
                is EquipmentProp.MedBall -> {
                    add(ManifestPropBinding("animations/props/med_ball.glb", attachNode = CanonicalRigNames.PROP_FREE))
                    prop.wall?.let { w ->
                        add(
                            ManifestPropBinding(
                                assetPath = "animations/props/wall.glb",
                                attachNode = null,
                                staticPosition = Vec3Data(0f, 0f, w.x),
                                staticScale = Vec3Data(w.width, w.height, 0.05f)
                            )
                        )
                    }
                }
                is EquipmentProp.Rings -> {
                    add(ManifestPropBinding("animations/props/ring.glb", attachNode = CanonicalRigNames.PROP_RING_R))
                    add(ManifestPropBinding("animations/props/ring.glb", attachNode = CanonicalRigNames.PROP_RING_L))
                }
                is EquipmentProp.PlyoBox -> add(
                    ManifestPropBinding(
                        assetPath = "animations/props/plyo_box.glb",
                        attachNode = null,
                        staticPosition = Vec3Data(0f, 0f, prop.x),
                        staticScale = Vec3Data(prop.depth, prop.height, prop.width)
                    )
                )
                is EquipmentProp.Bench -> addBench(prop)
                is EquipmentProp.PullupBar -> add(
                    ManifestPropBinding(
                        assetPath = "animations/props/pullup_bar.glb",
                        attachNode = null,
                        staticPosition = Vec3Data(0f, 0f, prop.anchor.x),
                        staticScale = Vec3Data(1f, prop.anchor.y / 2.22f, 1f)
                    )
                )
                is EquipmentProp.DipBars -> add(
                    ManifestPropBinding(
                        assetPath = "animations/props/dip_bars.glb",
                        attachNode = null,
                        staticPosition = Vec3Data(0f, 0f, prop.x),
                        staticScale = Vec3Data(prop.halfWidth / 0.27f, prop.height / 1.25f, 1f)
                    )
                )
                is EquipmentProp.Wall -> add(
                    ManifestPropBinding(
                        assetPath = "animations/props/wall.glb",
                        attachNode = null,
                        staticPosition = Vec3Data(0f, 0f, prop.x),
                        staticScale = Vec3Data(prop.width, prop.height, 0.05f)
                    )
                )
                is EquipmentProp.AbMat -> add(
                    ManifestPropBinding(
                        assetPath = "animations/props/bench.glb",
                        attachNode = null,
                        staticPosition = Vec3Data(0f, 0f, prop.x),
                        staticScale = Vec3Data(0.32f, prop.height, prop.width)
                    )
                )
                else -> Unit
            }
        }

        val entry = GltfClipEntry(
            exerciseId = spec.exerciseId,
            provenance = ClipProvenance.BOOTSTRAP,
            packAssetPath = packAssetPath,
            clipName = spec.exerciseId,
            durationSec = durationSec,
            teachingFrameT = spec.teachingFrameT,
            defaultYawDeg = spec.lateral.defaultYawDeg,
            target = targetGltf.toVec3Data(),
            cameraDist = camDist,
            formGuide = spec.formGuide,
            motionPathTarget = spec.motionPathTarget,
            phases = spec.phases.map { p ->
                ManifestPhaseWindow(
                    startT = p.startT,
                    endT = p.endT,
                    phaseKey = p.phaseKey,
                    inspectT = p.inspectT,
                    cueIndex = p.cueIndex
                )
            },
            props = manifestProps
        )

        return ExportedClipResult(
            clip = GltfAnimationClip(spec.exerciseId, durationSec, tracks),
            manifestEntry = entry,
            varianceReport = varianceReport
        )
    }

    /**
     * Writes pilot or full packs to [repoRoot], refusing to overwrite any clip whose existing
     * manifest provenance is [ClipProvenance.AUTHORED] unless [forceOverwriteAuthored] is true.
     */
    fun exportSpecsToDisk(
        repoRoot: File,
        exerciseIds: List<String>,
        packName: String,
        forceOverwriteAuthored: Boolean = false
    ): List<ExportedClipResult> {
        val assetsRoot = File(repoRoot, "app/src/main/assets/animations")
        val packsDir = File(assetsRoot, "packs").apply { mkdirs() }
        val propsDir = File(assetsRoot, "props").apply { mkdirs() }
        val artRigDir = File(repoRoot, "art/rig").apply { mkdirs() }
        val manifestFile = File(assetsRoot, "manifest.json")

        val existingManifest = if (manifestFile.exists()) {
            prettyJson.decodeFromString(AnimationManifest.serializer(), manifestFile.readText())
        } else {
            AnimationManifest()
        }

        // Write canonical base mannequin + shared prop assets
        File(artRigDir, "mannequin.glb").writeBytes(GltfBinaryWriter.writeCanonicalMannequinGlb(emptyList()))
        File(propsDir, "studio_floor.glb").writeBytes(GltfBinaryWriter.writeStudioFloorGlb())
        File(propsDir, "kettlebell.glb").writeBytes(GltfBinaryWriter.writeKettlebellGlb())
        File(propsDir, "barbell.glb").writeBytes(GltfBinaryWriter.writeBarbellGlb())
        File(propsDir, "dumbbell.glb").writeBytes(GltfBinaryWriter.writeDumbbellGlb())
        File(propsDir, "med_ball.glb").writeBytes(GltfBinaryWriter.writeMedBallGlb())
        File(propsDir, "ring.glb").writeBytes(GltfBinaryWriter.writeRingGlb())
        File(propsDir, "plyo_box.glb").writeBytes(GltfBinaryWriter.writeUnitBoxGlb("PlyoBox", topAccent = true))
        File(propsDir, "bench.glb").writeBytes(GltfBinaryWriter.writeUnitBoxGlb("Bench", topAccent = false))
        File(propsDir, "wall.glb").writeBytes(GltfBinaryWriter.writeUnitBoxGlb("Wall", topAccent = false))
        File(propsDir, "pullup_bar.glb").writeBytes(GltfBinaryWriter.writePullupBarGlb())
        File(propsDir, "dip_bars.glb").writeBytes(GltfBinaryWriter.writeDipBarsGlb())

        val packAssetPath = "animations/packs/$packName.glb"
        val results = mutableListOf<ExportedClipResult>()
        val clipsForPack = mutableListOf<GltfAnimationClip>()
        val mergedClipsMap = LinkedHashMap(existingManifest.clips)

        for (id in exerciseIds) {
            val prevEntry = existingManifest.clips[id]
            if (prevEntry != null && prevEntry.provenance == ClipProvenance.AUTHORED && !forceOverwriteAuthored) {
                throw IllegalStateException(
                    "Refusing to overwrite AUTHORED clip '$id' (source of truth is Blender art/animations/)"
                )
            }
            val spec = requireNotNull(ExerciseAnimationCatalog.get(id)) { "Unknown exerciseId '$id'" }
            val res = convertSpec(spec, packAssetPath)
            results += res
            clipsForPack += res.clip
            mergedClipsMap[id] = res.manifestEntry

            // Write standalone Blender-editable .glb under art/animations/<pack>/<id>.glb
            val packKey = ExerciseAnimationCatalog.packKeyFor(id)
            val artClipDir = File(repoRoot, "art/animations/$packKey").apply { mkdirs() }
            File(artClipDir, "$id.glb").writeBytes(
                GltfBinaryWriter.writeCanonicalMannequinGlb(listOf(res.clip))
            )
        }

        // Write deduplicated pack .glb into app/src/main/assets/animations/packs/
        File(packsDir, "$packName.glb").writeBytes(
            GltfBinaryWriter.writeCanonicalMannequinGlb(clipsForPack)
        )

        val updatedManifest = AnimationManifest(
            version = AnimationManifest.CURRENT_VERSION,
            rigVersion = CanonicalRigNames.RIG_VERSION,
            clips = mergedClipsMap.toSortedMap()
        )
        manifestFile.writeText(prettyJson.encodeToString(AnimationManifest.serializer(), updatedManifest) + "\n")
        return results
    }

    /**
     * Exports all 150 exercises across all 15 family packs into deduplicated runtime packs
     * (`app/src/main/assets/animations/packs/<pack>.glb`), standalone Blender-editable `.glb`s
     * (`art/animations/<pack>/<id>.glb`), shared props, and unified `manifest.json`.
     * Removes temporary `pilot.glb` once replaced by full family packs.
     */
    fun exportAll150PacksToDisk(
        repoRoot: File,
        forceOverwriteAuthored: Boolean = false
    ): List<ExportedClipResult> {
        val allResults = mutableListOf<ExportedClipResult>()
        val pilotFile = File(repoRoot, "app/src/main/assets/animations/packs/pilot.glb")
        if (pilotFile.exists()) pilotFile.delete()
        for (pack in ExerciseAnimationCatalog.packs) {
            val ids = pack.specs.map { it.exerciseId }
            allResults += exportSpecsToDisk(
                repoRoot = repoRoot,
                exerciseIds = ids,
                packName = pack.key,
                forceOverwriteAuthored = forceOverwriteAuthored
            )
        }
        return allResults
    }

    private fun decimateTranslationTrack(
        nodeName: String,
        times: FloatArray,
        values: FloatArray,
        tolMeters: Float
    ): GltfKeyframeTrack {
        val n = times.size
        val keep = BooleanArray(n)
        keep[0] = true
        keep[n - 1] = true
        fun rdp(start: Int, end: Int) {
            if (end <= start + 1) return
            val t0 = times[start]; val span = (times[end] - t0).coerceAtLeast(1e-6f)
            val a = Vec3f(values[start * 3], values[start * 3 + 1], values[start * 3 + 2])
            val b = Vec3f(values[end * 3], values[end * 3 + 1], values[end * 3 + 2])
            var maxErr = -1f
            var splitIdx = -1
            for (i in (start + 1) until end) {
                val u = (times[i] - t0) / span
                val interp = lerpVec3(a, b, u)
                val actual = Vec3f(values[i * 3], values[i * 3 + 1], values[i * 3 + 2])
                val err = interp.distTo(actual)
                if (err > maxErr) {
                    maxErr = err
                    splitIdx = i
                }
            }
            if (maxErr > tolMeters && splitIdx > start) {
                keep[splitIdx] = true
                rdp(start, splitIdx)
                rdp(splitIdx, end)
            }
        }
        rdp(0, n - 1)
        val count = keep.count { it }
        val outT = FloatArray(count)
        val outV = FloatArray(count * 3)
        var k = 0
        for (i in 0 until n) {
            if (!keep[i]) continue
            outT[k] = times[i]
            outV[k * 3] = values[i * 3]
            outV[k * 3 + 1] = values[i * 3 + 1]
            outV[k * 3 + 2] = values[i * 3 + 2]
            k++
        }
        return GltfKeyframeTrack(nodeName, "translation", outT, outV)
    }

    private fun decimateRotationTrack(
        nodeName: String,
        times: FloatArray,
        values: FloatArray,
        tolRad: Float
    ): GltfKeyframeTrack {
        val n = times.size
        val keep = BooleanArray(n)
        keep[0] = true
        keep[n - 1] = true
        fun rdp(start: Int, end: Int) {
            if (end <= start + 1) return
            val t0 = times[start]; val span = (times[end] - t0).coerceAtLeast(1e-6f)
            val a = Quat(values[start * 4], values[start * 4 + 1], values[start * 4 + 2], values[start * 4 + 3])
            val b = Quat(values[end * 4], values[end * 4 + 1], values[end * 4 + 2], values[end * 4 + 3])
            var maxErr = -1f
            var splitIdx = -1
            for (i in (start + 1) until end) {
                val u = (times[i] - t0) / span
                val interp = Quat.slerp(a, b, u)
                val actual = Quat(values[i * 4], values[i * 4 + 1], values[i * 4 + 2], values[i * 4 + 3])
                val err = interp.angleToRad(actual)
                if (err > maxErr) {
                    maxErr = err
                    splitIdx = i
                }
            }
            if (maxErr > tolRad && splitIdx > start) {
                keep[splitIdx] = true
                rdp(start, splitIdx)
                rdp(splitIdx, end)
            }
        }
        rdp(0, n - 1)
        val count = keep.count { it }
        val outT = FloatArray(count)
        val outV = FloatArray(count * 4)
        var k = 0
        var prev: Quat? = null
        for (i in 0 until n) {
            if (!keep[i]) continue
            outT[k] = times[i]
            val raw = Quat(values[i * 4], values[i * 4 + 1], values[i * 4 + 2], values[i * 4 + 3])
            val q = if (prev != null) raw.ensureHemisphere(prev!!) else raw
            prev = q
            outV[k * 4] = q.x
            outV[k * 4 + 1] = q.y
            outV[k * 4 + 2] = q.z
            outV[k * 4 + 3] = q.w
            k++
        }
        return GltfKeyframeTrack(nodeName, "rotation", outT, outV)
    }
}
