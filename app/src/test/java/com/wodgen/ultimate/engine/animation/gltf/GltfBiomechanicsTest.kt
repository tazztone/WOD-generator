package com.wodgen.ultimate.engine.animation.gltf

import com.wodgen.ultimate.engine.animation.FormGuide
import com.wodgen.ultimate.engine.animation.MotionPathTarget
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Strict biomechanical, collision, attachment, floor-contact, and clean-stage regression suite
 * covering all 150 packed glTF animation clips in `app/src/main/assets/animations/`.
 *
 * Pure JVM (zero Android/Compose/Filament dependencies). Runs as part of `:app:testDebugUnitTest`.
 */
class GltfBiomechanicsTest {

    companion object {
        private const val GLB_MAGIC = 0x46546C67
        private const val GLB_VERSION = 2
        private const val CHUNK_JSON = 0x4E4F534A
        private const val CHUNK_BIN = 0x004E4942

        private const val SAMPLES_PER_CLIP = 32

        // Anatomical joint limits
        private const val MAX_SPINE_CHEST_DEG = 55.0
        private const val MAX_NECK_DEG = 60.0
        private const val MAX_SHOULDER_DEG = 48.0
        private const val MAX_ELBOW_FLEX_DEG = 150.0
        private const val MAX_ELBOW_TWIST_EXCESS_DEG = 45.0
        private const val MAX_SINGLE_STEP_DEG = 100.0

        // Collision, attachment, and floor clearance gates (meters)
        private const val MIN_BAR_LEG_CLEARANCE_M = 0.085f
        private const val MIN_BAR_HEAD_CLEARANCE_M = 0.105f
        private const val MAX_BAR_HAND_DISTANCE_M = 0.045f
        private const val MAX_HAND_PROP_DISTANCE_M = 0.065f
        private const val MIN_FLOOR_Y_M = -0.025f

        private val CONTINUITY_BONES = listOf(
            CanonicalRigNames.SPINE,
            CanonicalRigNames.CHEST,
            CanonicalRigNames.UPPER_ARM_L,
            CanonicalRigNames.UPPER_ARM_R,
            CanonicalRigNames.LOWER_ARM_L,
            CanonicalRigNames.LOWER_ARM_R
        )

        private val EXPECTED_HARDENED_AUTHORED_IDS = listOf(
            "hspu",
            "hswalk",
            "incline_db_press",
            "clean_bb",
            "pwr_clean",
            "hang_pwr_clean",
            "snatch_bb",
            "pwr_snatch",
            "hang_pwr_snatch",
            "split_jerk_bb",
            "push_jerk_bb",
            "thruster_bb"
        )
    }

    private fun repoRoot(): File {
        val dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        if (File(dir, "app/src/main/assets").exists()) return dir
        val parent = dir.parentFile
        if (dir.name == "app" && parent != null && File(parent, "app/src/main/assets").exists()) return parent
        return dir
    }

    private val assetsDir: File by lazy { File(repoRoot(), "app/src/main/assets") }

    private val manifest: AnimationManifest by lazy {
        val manifestFile = File(assetsDir, "animations/manifest.json")
        assertTrue("Missing manifest.json", manifestFile.exists())
        Json.decodeFromString(AnimationManifest.serializer(), manifestFile.readText())
    }

    private val packCache: Map<String, ParsedPack> by lazy {
        manifest.clips.values
            .map { it.packAssetPath }
            .distinct()
            .associateWith { relPath ->
                val file = File(assetsDir, relPath)
                assertTrue("Missing pack $relPath", file.exists())
                parsePack(file.readBytes())
            }
    }

    @Test
    fun cleanStageAndPropAssignmentsHoldAcrossAll150Exercises() {
        assertEquals("Expected 150 clips in manifest.json", 150, manifest.clips.size)

        // Verify incline_db_press uses the dedicated incline_bench.glb (never flat bench.glb)
        val inclineEntry = manifest.clips["incline_db_press"]
            ?: throw AssertionError("Missing incline_db_press entry in manifest.json")
        val inclineProps = inclineEntry.props.map { it.assetPath }
        assertTrue(
            "incline_db_press must bind animations/props/incline_bench.glb, got $inclineProps",
            "animations/props/incline_bench.glb" in inclineProps
        )
        assertFalse(
            "incline_db_press must not bind flat animations/props/bench.glb",
            "animations/props/bench.glb" in inclineProps
        )
        assertTrue(
            "Missing incline_bench.glb asset",
            File(assetsDir, "animations/props/incline_bench.glb").exists()
        )

        // Verify hardened Olympic, handstand, and incline press clips are marked AUTHORED
        for (id in EXPECTED_HARDENED_AUTHORED_IDS) {
            val entry = manifest.clips[id] ?: throw AssertionError("Missing clip $id")
            assertEquals("Clip $id must be AUTHORED", ClipProvenance.AUTHORED, entry.provenance)
        }

        // Verify all 150 clips have clean studio stage settings (no dot paths or dotted form guides)
        val overlayViolations = mutableListOf<String>()
        for ((id, entry) in manifest.clips) {
            if (entry.formGuide != FormGuide.NONE) {
                overlayViolations += "$id: formGuide=${entry.formGuide}"
            }
            if (entry.motionPathTarget != MotionPathTarget.NONE) {
                overlayViolations += "$id: motionPathTarget=${entry.motionPathTarget}"
            }
        }
        assertTrue(
            "Clean studio stage violation (expected FormGuide.NONE and MotionPathTarget.NONE):\n${overlayViolations.joinToString("\n")}",
            overlayViolations.isEmpty()
        )
    }

    @Test
    fun all150ExercisesPassAnatomicalJointLimitsAndTemporalContinuity() {
        val failures = mutableListOf<String>()

        for ((exerciseId, entry) in manifest.clips.toSortedMap()) {
            val pack = packCache.getValue(entry.packAssetPath)
            val clip = pack.clipsByName[entry.clipName]
                ?: throw AssertionError("Clip '${entry.clipName}' missing from ${entry.packAssetPath}")

            var maxSpine = 0.0
            var maxNeck = 0.0
            var maxShoulder = 0.0
            var maxElbowFlex = 0.0
            var maxElbowExcess = 0.0
            var maxStepDeg = 0.0
            var maxStepBone = ""
            var prevLocalR: Array<FloatArray>? = null

            for (sampleIdx in 0 until SAMPLES_PER_CLIP) {
                val t = (sampleIdx.toFloat() / SAMPLES_PER_CLIP.toFloat()) * clip.durationSec
                val pose = evaluatePose(pack, clip, t)

                val spineAng = quatAngleDeg(pose.localR[pack.idx(CanonicalRigNames.SPINE)])
                val chestAng = quatAngleDeg(pose.localR[pack.idx(CanonicalRigNames.CHEST)])
                val neckAng = quatAngleDeg(pose.localR[pack.idx(CanonicalRigNames.NECK)])
                val shLAng = quatAngleDeg(pose.localR[pack.idx(CanonicalRigNames.SHOULDER_L)])
                val shRAng = quatAngleDeg(pose.localR[pack.idx(CanonicalRigNames.SHOULDER_R)])

                if (spineAng > maxSpine) maxSpine = spineAng
                if (chestAng > maxSpine) maxSpine = chestAng
                if (neckAng > maxNeck) maxNeck = neckAng
                if (shLAng > maxShoulder) maxShoulder = shLAng
                if (shRAng > maxShoulder) maxShoulder = shRAng

                for (side in listOf("L", "R")) {
                    val ua = pose.worldP[pack.idx("UpperArm_$side")]
                    val la = pose.worldP[pack.idx("LowerArm_$side")]
                    val ha = pose.worldP[pack.idx("Hand_$side")]
                    val v1 = vecNorm(vecSub(la, ua))
                    val v2 = vecNorm(vecSub(ha, la))
                    val flex = Math.toDegrees(acos(vecDot(v1, v2).toDouble().coerceIn(-1.0, 1.0)))
                    if (flex > maxElbowFlex) maxElbowFlex = flex

                    val localAng = quatAngleDeg(pose.localR[pack.idx("LowerArm_$side")])
                    val excess = (localAng - flex).coerceAtLeast(0.0)
                    if (excess > maxElbowExcess) maxElbowExcess = excess
                }

                val prev = prevLocalR
                if (prev != null) {
                    for (bone in CONTINUITY_BONES) {
                        val bIdx = pack.idx(bone)
                        val delta = quatDeltaDeg(prev[bIdx], pose.localR[bIdx])
                        if (delta > maxStepDeg) {
                            maxStepDeg = delta
                            maxStepBone = bone
                        }
                    }
                }
                prevLocalR = pose.localR
            }

            val reasons = mutableListOf<String>()
            if (maxSpine > MAX_SPINE_CHEST_DEG) reasons += "spine/chest=${"%.1f".format(maxSpine)}deg"
            if (maxNeck > MAX_NECK_DEG) reasons += "neck=${"%.1f".format(maxNeck)}deg"
            if (maxShoulder > MAX_SHOULDER_DEG) reasons += "shoulder=${"%.1f".format(maxShoulder)}deg"
            if (maxElbowFlex > MAX_ELBOW_FLEX_DEG) reasons += "elbowFlex=${"%.1f".format(maxElbowFlex)}deg"
            if (maxElbowExcess > MAX_ELBOW_TWIST_EXCESS_DEG) reasons += "elbowTwist=${"%.1f".format(maxElbowExcess)}deg"
            if (maxStepDeg > MAX_SINGLE_STEP_DEG) reasons += "poleFlip=$maxStepBone(${"%.1f".format(maxStepDeg)}deg/step)"

            if (reasons.isNotEmpty()) {
                failures += "$exerciseId: ${reasons.joinToString(", ")}"
            }
        }

        assertTrue(
            "Anatomical joint-limit / continuity failures (${failures.size}/150):\n${failures.joinToString("\n")}",
            failures.isEmpty()
        )
    }

    @Test
    fun all150ExercisesPassCollisionAttachmentAndFloorContactChecks() {
        val failures = mutableListOf<String>()

        for ((exerciseId, entry) in manifest.clips.toSortedMap()) {
            val pack = packCache.getValue(entry.packAssetPath)
            val clip = pack.clipsByName[entry.clipName]
                ?: throw AssertionError("Clip '${entry.clipName}' missing from ${entry.packAssetPath}")

            val boundNodes = entry.props.mapNotNull { it.attachNode }.toSet()
            val hasBarbell = CanonicalRigNames.PROP_BARBELL in boundNodes &&
                clip.hasTranslation(pack.idx(CanonicalRigNames.PROP_BARBELL))

            var minBarLeg = Float.POSITIVE_INFINITY
            var minBarHead = Float.POSITIVE_INFINITY
            var maxBarHand = 0f
            var maxHandProp = 0f
            var minFloorY = Float.POSITIVE_INFINITY
            var minFloorBone = ""

            for (sampleIdx in 0 until SAMPLES_PER_CLIP) {
                val t = (sampleIdx.toFloat() / SAMPLES_PER_CLIP.toFloat()) * clip.durationSec
                val pose = evaluatePose(pack, clip, t)

                if (hasBarbell) {
                    val barIdx = pack.idx(CanonicalRigNames.PROP_BARBELL)
                    val bp = pose.worldP[barIdx]
                    val bx = quatRotate(pose.worldR[barIdx], floatArrayOf(1f, 0f, 0f))
                    val barA = vecSub(bp, vecScale(bx, 0.55f))
                    val barB = vecAdd(bp, vecScale(bx, 0.55f))

                    for (side in listOf("L", "R")) {
                        val thighD = closestSegmentSegmentDist(
                            barA, barB,
                            pose.worldP[pack.idx("UpperLeg_$side")],
                            pose.worldP[pack.idx("LowerLeg_$side")]
                        )
                        val shinD = closestSegmentSegmentDist(
                            barA, barB,
                            pose.worldP[pack.idx("LowerLeg_$side")],
                            pose.worldP[pack.idx("Foot_$side")]
                        )
                        if (thighD < minBarLeg) minBarLeg = thighD
                        if (shinD < minBarLeg) minBarLeg = shinD

                        val handD = closestPointSegmentDist(pose.worldP[pack.idx("Hand_$side")], barA, barB)
                        if (handD > maxBarHand) maxBarHand = handD
                    }

                    val headIdx = pack.idx(CanonicalRigNames.HEAD)
                    val headCenter = vecAdd(
                        pose.worldP[headIdx],
                        quatRotate(pose.worldR[headIdx], floatArrayOf(0f, 0.085f, 0f))
                    )
                    val headD = closestPointSegmentDist(headCenter, barA, barB)
                    if (headD < minBarHead) minBarHead = headD
                }

                for (side in listOf("L", "R")) {
                    val propNode = "Prop_Hand_$side"
                    val propIdx = pack.idx(propNode)
                    if (propNode in boundNodes && clip.hasTranslation(propIdx)) {
                        val d = vecLen(vecSub(pose.worldP[propIdx], pose.worldP[pack.idx("Hand_$side")]))
                        if (d > maxHandProp) maxHandProp = d
                    }
                }

                for (bone in CanonicalRigNames.DEFORMING_BONES) {
                    val y = pose.worldP[pack.idx(bone)][1]
                    if (y < minFloorY) {
                        minFloorY = y
                        minFloorBone = bone
                    }
                }
            }

            val reasons = mutableListOf<String>()
            if (hasBarbell && minBarLeg < MIN_BAR_LEG_CLEARANCE_M) {
                reasons += "barLeg=${"%.2f".format(minBarLeg * 100f)}cm"
            }
            if (hasBarbell && minBarHead < MIN_BAR_HEAD_CLEARANCE_M) {
                reasons += "barHead=${"%.2f".format(minBarHead * 100f)}cm"
            }
            if (hasBarbell && maxBarHand > MAX_BAR_HAND_DISTANCE_M) {
                reasons += "barHand=${"%.2f".format(maxBarHand * 100f)}cm"
            }
            if (maxHandProp > MAX_HAND_PROP_DISTANCE_M) {
                reasons += "handProp=${"%.2f".format(maxHandProp * 100f)}cm"
            }
            if (minFloorY < MIN_FLOOR_Y_M) {
                reasons += "floor=${"%.2f".format(minFloorY * 100f)}cm($minFloorBone)"
            }

            if (reasons.isNotEmpty()) {
                failures += "$exerciseId: ${reasons.joinToString(", ")}"
            }
        }

        assertTrue(
            "Collision / attachment / floor-contact failures (${failures.size}/150):\n${failures.joinToString("\n")}",
            failures.isEmpty()
        )
    }

    // -------------------------------------------------------------------------
    // Lightweight GLB + FK / Quaternion / Segment Geometry helpers
    // -------------------------------------------------------------------------

    private data class ChannelData(
        val nodeIdx: Int,
        val isTranslation: Boolean,
        val times: FloatArray,
        val values: FloatArray
    )

    private data class ParsedClip(
        val durationSec: Float,
        val channels: List<ChannelData>,
        val animatedTranslationNodes: Set<Int>
    ) {
        fun hasTranslation(nodeIdx: Int): Boolean = nodeIdx in animatedTranslationNodes
    }

    private data class ParsedPack(
        val nodeNames: List<String>,
        val idxByName: Map<String, Int>,
        val parentOf: IntArray,
        val restT: Array<FloatArray>,
        val clipsByName: Map<String, ParsedClip>
    ) {
        fun idx(name: String): Int = idxByName[name]
            ?: throw AssertionError("Node '$name' missing from rig pack")
    }

    private data class EvaluatedPose(
        val localR: Array<FloatArray>,
        val worldP: Array<FloatArray>,
        val worldR: Array<FloatArray>
    )

    private fun parsePack(bytes: ByteArray): ParsedPack {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(GLB_MAGIC, bb.int)
        assertEquals(GLB_VERSION, bb.int)
        assertEquals(bytes.size, bb.int)
        val jsonLen = bb.int
        assertEquals(CHUNK_JSON, bb.int)
        val jsonBytes = ByteArray(jsonLen).also { bb.get(it) }
        val root = Json.parseToJsonElement(String(jsonBytes, StandardCharsets.UTF_8).trimEnd('\u0000', ' ')).jsonObject
        val binLen = bb.int
        assertEquals(CHUNK_BIN, bb.int)
        val bin = ByteArray(binLen).also { bb.get(it) }

        val nodes = root["nodes"]!!.jsonArray
        val accessors = root["accessors"]!!.jsonArray
        val bufferViews = root["bufferViews"]!!.jsonArray
        val animations = root["animations"]?.jsonArray ?: JsonArray(emptyList())

        fun readFloats(accIdx: Int): FloatArray {
            val acc = accessors[accIdx].jsonObject
            val bv = bufferViews[acc["bufferView"]!!.jsonPrimitive.int].jsonObject
            val offset = (bv["byteOffset"]?.jsonPrimitive?.int ?: 0) + (acc["byteOffset"]?.jsonPrimitive?.int ?: 0)
            val count = acc["count"]!!.jsonPrimitive.int
            val comps = when (acc["type"]!!.jsonPrimitive.content) {
                "SCALAR" -> 1; "VEC2" -> 2; "VEC3" -> 3; "VEC4" -> 4; "MAT4" -> 16
                else -> error("Unsupported accessor type")
            }
            val out = FloatArray(count * comps)
            val slice = ByteBuffer.wrap(bin, offset, out.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in out.indices) out[i] = slice.float
            return out
        }

        val nodeNames = nodes.map { it.jsonObject["name"]!!.jsonPrimitive.content }
        val idxByName = nodeNames.withIndex().associate { it.value to it.index }
        val parentOf = IntArray(nodeNames.size) { -1 }
        nodes.forEachIndexed { pIdx, el ->
            el.jsonObject["children"]?.jsonArray?.forEach { parentOf[it.jsonPrimitive.int] = pIdx }
        }
        val restT = Array(nodeNames.size) { i ->
            val arr = nodes[i].jsonObject["translation"]?.jsonArray
            if (arr != null) floatArrayOf(arr[0].jsonPrimitive.float, arr[1].jsonPrimitive.float, arr[2].jsonPrimitive.float)
            else floatArrayOf(0f, 0f, 0f)
        }

        val clipsByName = mutableMapOf<String, ParsedClip>()
        for (animEl in animations) {
            val animObj = animEl.jsonObject
            val clipName = animObj["name"]!!.jsonPrimitive.content
            val samplers = animObj["samplers"]!!.jsonArray
            val channels = mutableListOf<ChannelData>()
            val transNodes = mutableSetOf<Int>()
            var maxTime = 0f

            for (chEl in animObj["channels"]!!.jsonArray) {
                val ch = chEl.jsonObject
                val target = ch["target"]!!.jsonObject
                val nodeIdx = target["node"]!!.jsonPrimitive.int
                val path = target["path"]!!.jsonPrimitive.content
                val sampler = samplers[ch["sampler"]!!.jsonPrimitive.int].jsonObject
                val times = readFloats(sampler["input"]!!.jsonPrimitive.int)
                val vals = readFloats(sampler["output"]!!.jsonPrimitive.int)
                if (times.isNotEmpty() && times.last() > maxTime) maxTime = times.last()
                val isTrans = path == "translation"
                if (isTrans) transNodes += nodeIdx
                channels += ChannelData(nodeIdx, isTrans, times, vals)
            }
            clipsByName[clipName] = ParsedClip(
                durationSec = if (maxTime > 1e-4f) maxTime else 1f,
                channels = channels,
                animatedTranslationNodes = transNodes
            )
        }

        return ParsedPack(nodeNames, idxByName, parentOf, restT, clipsByName)
    }

    private fun evaluatePose(pack: ParsedPack, clip: ParsedClip, timeSec: Float): EvaluatedPose {
        val n = pack.nodeNames.size
        val localT = Array(n) { pack.restT[it].copyOf() }
        val localR = Array(n) { floatArrayOf(0f, 0f, 0f, 1f) }

        for (ch in clip.channels) {
            val times = ch.times
            if (times.isEmpty()) continue
            val i0: Int
            val i1: Int
            val alpha: Float
            when {
                timeSec <= times.first() -> {
                    i0 = 0; i1 = 0; alpha = 0f
                }
                timeSec >= times.last() -> {
                    i0 = times.lastIndex; i1 = times.lastIndex; alpha = 0f
                }
                else -> {
                    var lo = 0
                    var hi = times.lastIndex
                    while (hi - lo > 1) {
                        val mid = (lo + hi) ushr 1
                        if (times[mid] <= timeSec) lo = mid else hi = mid
                    }
                    i0 = lo
                    i1 = hi
                    val dt = times[i1] - times[i0]
                    alpha = if (dt > 1e-7f) (timeSec - times[i0]) / dt else 0f
                }
            }
            if (ch.isTranslation) {
                val b0 = i0 * 3
                val b1 = i1 * 3
                localT[ch.nodeIdx] = floatArrayOf(
                    ch.values[b0] + alpha * (ch.values[b1] - ch.values[b0]),
                    ch.values[b0 + 1] + alpha * (ch.values[b1 + 1] - ch.values[b0 + 1]),
                    ch.values[b0 + 2] + alpha * (ch.values[b1 + 2] - ch.values[b0 + 2])
                )
            } else {
                val b0 = i0 * 4
                val b1 = i1 * 4
                val q0 = floatArrayOf(ch.values[b0], ch.values[b0 + 1], ch.values[b0 + 2], ch.values[b0 + 3])
                val q1 = floatArrayOf(ch.values[b1], ch.values[b1 + 1], ch.values[b1 + 2], ch.values[b1 + 3])
                localR[ch.nodeIdx] = quatSlerp(q0, q1, alpha)
            }
        }

        val worldP = Array(n) { floatArrayOf(0f, 0f, 0f) }
        val worldR = Array(n) { floatArrayOf(0f, 0f, 0f, 1f) }
        for (i in 0 until n) {
            val p = pack.parentOf[i]
            if (p < 0) {
                worldP[i] = localT[i]
                worldR[i] = localR[i]
            } else {
                val rotT = quatRotate(worldR[p], localT[i])
                worldP[i] = floatArrayOf(
                    worldP[p][0] + rotT[0],
                    worldP[p][1] + rotT[1],
                    worldP[p][2] + rotT[2]
                )
                worldR[i] = quatMul(worldR[p], localR[i])
            }
        }
        return EvaluatedPose(localR, worldP, worldR)
    }

    private fun quatAngleDeg(q: FloatArray): Double {
        val w = abs(q[3]).toDouble().coerceIn(-1.0, 1.0)
        return 2.0 * acos(w) * (180.0 / PI)
    }

    private fun quatDeltaDeg(q1: FloatArray, q2: FloatArray): Double {
        val dot = abs(q1[0] * q2[0] + q1[1] * q2[1] + q1[2] * q2[2] + q1[3] * q2[3]).toDouble().coerceIn(-1.0, 1.0)
        return 2.0 * acos(dot) * (180.0 / PI)
    }

    private fun quatSlerp(q0: FloatArray, q1: FloatArray, a: Float): FloatArray {
        var bx = q1[0]; var by = q1[1]; var bz = q1[2]; var bw = q1[3]
        var dot = q0[0] * bx + q0[1] * by + q0[2] * bz + q0[3] * bw
        if (dot < 0f) {
            bx = -bx; by = -by; bz = -bz; bw = -bw; dot = -dot
        }
        val x: Float; val y: Float; val z: Float; val w: Float
        if (dot > 0.9995f) {
            x = q0[0] + a * (bx - q0[0])
            y = q0[1] + a * (by - q0[1])
            z = q0[2] + a * (bz - q0[2])
            w = q0[3] + a * (bw - q0[3])
        } else {
            val theta = acos(dot.toDouble().coerceIn(-1.0, 1.0))
            val sinT = sin(theta)
            val w0 = (sin((1.0 - a) * theta) / sinT).toFloat()
            val w1 = (sin(a * theta) / sinT).toFloat()
            x = w0 * q0[0] + w1 * bx
            y = w0 * q0[1] + w1 * by
            z = w0 * q0[2] + w1 * bz
            w = w0 * q0[3] + w1 * bw
        }
        val len = sqrt(x * x + y * y + z * z + w * w).coerceAtLeast(1e-7f)
        return floatArrayOf(x / len, y / len, z / len, w / len)
    }

    private fun quatMul(a: FloatArray, b: FloatArray): FloatArray {
        val ax = a[0]; val ay = a[1]; val az = a[2]; val aw = a[3]
        val bx = b[0]; val by = b[1]; val bz = b[2]; val bw = b[3]
        val x = aw * bx + ax * bw + ay * bz - az * by
        val y = aw * by - ax * bz + ay * bw + az * bx
        val z = aw * bz + ax * by - ay * bx + az * bw
        val w = aw * bw - ax * bx - ay * by - az * bz
        val len = sqrt(x * x + y * y + z * z + w * w).coerceAtLeast(1e-7f)
        return floatArrayOf(x / len, y / len, z / len, w / len)
    }

    private fun quatRotate(q: FloatArray, v: FloatArray): FloatArray {
        val qx = q[0]; val qy = q[1]; val qz = q[2]; val qw = q[3]
        val vx = v[0]; val vy = v[1]; val vz = v[2]
        val tx = 2f * (qy * vz - qz * vy)
        val ty = 2f * (qz * vx - qx * vz)
        val tz = 2f * (qx * vy - qy * vx)
        return floatArrayOf(
            vx + qw * tx + (qy * tz - qz * ty),
            vy + qw * ty + (qz * tx - qx * tz),
            vz + qw * tz + (qx * ty - qy * tx)
        )
    }

    private fun vecAdd(a: FloatArray, b: FloatArray) = floatArrayOf(a[0] + b[0], a[1] + b[1], a[2] + b[2])
    private fun vecSub(a: FloatArray, b: FloatArray) = floatArrayOf(a[0] - b[0], a[1] - b[1], a[2] - b[2])
    private fun vecScale(a: FloatArray, s: Float) = floatArrayOf(a[0] * s, a[1] * s, a[2] * s)
    private fun vecDot(a: FloatArray, b: FloatArray): Float = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun vecLen(a: FloatArray): Float = sqrt(vecDot(a, a))
    private fun vecNorm(a: FloatArray): FloatArray {
        val len = vecLen(a)
        return if (len > 1e-7f) floatArrayOf(a[0] / len, a[1] / len, a[2] / len) else floatArrayOf(0f, 1f, 0f)
    }

    private fun closestPointSegmentDist(pt: FloatArray, a: FloatArray, b: FloatArray): Float {
        val d = vecSub(b, a)
        val dl2 = vecDot(d, d)
        val t = if (dl2 < 1e-10f) 0f else (vecDot(vecSub(pt, a), d) / dl2).coerceIn(0f, 1f)
        val proj = vecAdd(a, vecScale(d, t))
        return vecLen(vecSub(pt, proj))
    }

    private fun closestSegmentSegmentDist(p1: FloatArray, q1: FloatArray, p2: FloatArray, q2: FloatArray): Float {
        var best = Float.POSITIVE_INFINITY
        val d1 = vecSub(q1, p1)
        val d2 = vecSub(q2, p2)
        val dl2 = vecDot(d2, d2)
        for (i in 0..12) {
            val u = i / 12f
            val a = vecAdd(p1, vecScale(d1, u))
            val v = if (dl2 < 1e-10f) 0f else (vecDot(vecSub(a, p2), d2) / dl2).coerceIn(0f, 1f)
            val b = vecAdd(p2, vecScale(d2, v))
            val dist = vecLen(vecSub(a, b))
            if (dist < best) best = dist
        }
        return best
    }
}
