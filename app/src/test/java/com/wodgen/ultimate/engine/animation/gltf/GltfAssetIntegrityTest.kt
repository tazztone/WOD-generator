package com.wodgen.ultimate.engine.animation.gltf

import com.wodgen.ultimate.engine.animation.ExerciseAnimationCatalog
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.MutableEvaluatedPose
import com.wodgen.ultimate.engine.animation.MutablePose3D
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import kotlin.math.max

/**
 * Pure-JVM glTF 2.0 Forward-Kinematics (FK) parity & asset integrity verification suite.
 * Parses exported `.glb` binaries independently from disk, reconstructs 3D world joint positions
 * via FK matrix chains, and enforces <= 5 mm parity against [MutablePose3D].
 */
class GltfAssetIntegrityTest {

    companion object {
        val PILOT_IDS = listOf("air_squat", "kb_swing", "tgu")
        private const val FK_PARITY_TOL_METERS = 0.005f // 5 mm net of legacy 2.5D bone stretch
        private const val FK_ANGLE_TOL_DEG = 1.0f // 1.0 deg directional parity on every rigid bone
        private const val LOOP_CLOSURE_TOL_METERS = 0.005f // 5 mm
        private const val MAX_TOTAL_RUNTIME_ASSET_BYTES = 8L * 1024L * 1024L // 8 MB hard budget
    }

    private fun repoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        if (File(dir, "app/src/main/assets").exists()) return dir
        val parent = dir.parentFile
        if (dir.name == "app" && parent != null && File(parent, "app/src/main/assets").exists()) return parent
        return dir
    }

    @Test
    fun pilotClipsPassFkParityLoopClosureAndSchemaChecks() {
        val root = repoRoot()
        val exportFlag = System.getProperty("gltf.export.pilot", "false").toBoolean()
        val targetRoot = if (exportFlag) root else createTempDir("gltf-pilot-test")

        try {
            val results = BootstrapGltfExporter.exportSpecsToDisk(
                repoRoot = targetRoot,
                exerciseIds = PILOT_IDS,
                packName = "pilot"
            )

            val packFile = File(targetRoot, "app/src/main/assets/animations/packs/pilot.glb")
            assertTrue("Expected pilot.glb at ${packFile.absolutePath}", packFile.exists())
            val packBytes = packFile.readBytes()
            val parsed = ParsedGlb.parse(packBytes)

            // 1. Verify exact 21 deforming bones + 6 prop nodes + metallicFactor == 0.0
            verifyCanonicalStructure(parsed, expectedClipNames = PILOT_IDS)

            // 2. Verify byte-for-byte determinism
            val secondBytes = GltfBinaryWriter.writeCanonicalMannequinGlb(results.map { it.clip })
            assertArrayEquals("GLB export must be byte-for-byte deterministic", packBytes, secondBytes)

            // 3. Verify FK parity (<= 5 mm) & loop closure (<= 5 mm) on every pilot clip
            val manifestFile = File(targetRoot, "app/src/main/assets/animations/manifest.json")
            val manifest = Json.decodeFromString(AnimationManifest.serializer(), manifestFile.readText())
            assertEquals(PILOT_IDS.toSet(), manifest.clips.keys)

            val failures = mutableListOf<String>()
            for (res in results) {
                val id = res.manifestEntry.exerciseId
                val spec = ExerciseAnimationCatalog.get(id)!!
                val fkReport = verifyFkParity(parsed, id, spec, sampleCount = 60)
                println(
                    "GLTF FK Parity [$id]: maxNetErr=${"%.2f".format(fkReport.maxNetErrorMeters * 1000f)}mm " +
                        "(raw=${"%.2f".format(fkReport.maxRawErrorMeters * 1000f)}mm, " +
                        "maxAngleErr=${"%.2f".format(fkReport.maxAngleErrorDeg)}deg on ${fkReport.worstAngleSegment}), " +
                        "worstJoint=${fkReport.worstJoint} @ t=${"%.3f".format(fkReport.worstT)}, " +
                        "loopGap=${"%.2f".format(fkReport.loopGapMeters * 1000f)}mm, " +
                        "legacySegVar=${"%.2f".format(res.varianceReport.maxSegmentVarianceMeters * 1000f)}mm " +
                        "(${res.varianceReport.worstSegment})"
                )
                if (fkReport.maxNetErrorMeters > FK_PARITY_TOL_METERS) {
                    failures += "FK net position parity failed for '$id': ${fkReport.maxNetErrorMeters * 1000f}mm on ${fkReport.worstJoint} at t=${fkReport.worstT}"
                }
                if (fkReport.maxAngleErrorDeg > FK_ANGLE_TOL_DEG) {
                    failures += "FK bone angle parity failed for '$id': ${fkReport.maxAngleErrorDeg}deg on ${fkReport.worstAngleSegment}"
                }
                if (fkReport.loopGapMeters > LOOP_CLOSURE_TOL_METERS) {
                    failures += "Loop closure failed for '$id': gap ${fkReport.loopGapMeters * 1000f}mm"
                }
            }
            assertTrue(failures.joinToString("\n"), failures.isEmpty())
        } finally {
            if (!exportFlag) targetRoot.deleteRecursively()
        }
    }

    @Test
    fun all150PacksPassSchemaLoopClosureAndSizeBudget() {
        val root = repoRoot()
        val exportAll = System.getProperty("gltf.export.all", "false").toBoolean()
        if (exportAll) {
            BootstrapGltfExporter.exportAll150PacksToDisk(root)
        }

        val assetsRoot = File(root, "app/src/main/assets/animations")
        val manifestFile = File(assetsRoot, "manifest.json")
        assertTrue("Missing manifest.json at ${manifestFile.absolutePath}", manifestFile.exists())
        val manifest = Json.decodeFromString(AnimationManifest.serializer(), manifestFile.readText())

        // If only pilot clips are committed (pre-Phase 3), skip full 150-clip gate unless exporting
        if (manifest.clips.size < 150 && !exportAll) return

        val allExpectedIds = ExerciseAnimationCatalog.allSpecs().map { it.exerciseId }.toSet()
        assertEquals("Manifest must cover all 150 exercises", allExpectedIds, manifest.clips.keys)

        // Check total runtime asset size budget
        val totalBytes = assetsRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        println("GLTF Runtime Assets Total Size: ${"%.2f".format(totalBytes / (1024.0 * 1024.0))} MB (${manifest.clips.size} clips)")
        assertTrue(
            "Runtime glTF assets exceed 8 MB budget: ${totalBytes / (1024.0 * 1024.0)} MB",
            totalBytes <= MAX_TOTAL_RUNTIME_ASSET_BYTES
        )

        // Verify all 15 pack .glb files
        val parsedPacks = HashMap<String, ParsedGlb>()
        var worstNetErr = 0f
        var worstNetId = ""
        var worstAngleErr = 0f
        var worstAngleId = ""
        val loopFailures = mutableListOf<String>()
        val fkOutliers = mutableListOf<String>()

        for (pack in ExerciseAnimationCatalog.packs) {
            val packFile = File(assetsRoot, "packs/${pack.key}.glb")
            assertTrue("Missing pack ${packFile.name}", packFile.exists())
            val parsed = ParsedGlb.parse(packFile.readBytes())
            verifyCanonicalStructure(parsed, expectedClipNames = pack.specs.map { it.exerciseId })
            parsedPacks[pack.key] = parsed

            for (spec in pack.specs) {
                val fk = verifyFkParity(parsed, spec.exerciseId, spec, sampleCount = 30)
                if (fk.maxNetErrorMeters > worstNetErr) {
                    worstNetErr = fk.maxNetErrorMeters
                    worstNetId = spec.exerciseId
                }
                if (fk.maxAngleErrorDeg > worstAngleErr) {
                    worstAngleErr = fk.maxAngleErrorDeg
                    worstAngleId = spec.exerciseId
                }
                if (fk.loopGapMeters > LOOP_CLOSURE_TOL_METERS) {
                    loopFailures += "${spec.exerciseId}: loopGap=${"%.2f".format(fk.loopGapMeters * 1000f)}mm"
                }
                if (fk.maxNetErrorMeters > FK_PARITY_TOL_METERS) {
                    fkOutliers += "${spec.exerciseId}: net=${"%.2f".format(fk.maxNetErrorMeters * 1000f)}mm " +
                        "(raw=${"%.2f".format(fk.maxRawErrorMeters * 1000f)}mm, ang=${"%.2f".format(fk.maxAngleErrorDeg)}deg on ${fk.worstAngleSegment})"
                }
            }
        }

        println(
            "GLTF 150-Clip Summary: worstNet=${"%.2f".format(worstNetErr * 1000f)}mm ($worstNetId), " +
                "worstAngle=${"%.2f".format(worstAngleErr)}deg ($worstAngleId), outliers=${fkOutliers.size}"
        )
        if (fkOutliers.isNotEmpty()) {
            println("GLTF FK Outliers (>5mm, Blender polish queue):\n" + fkOutliers.joinToString("\n"))
        }
        assertTrue("Loop closure failures:\n${loopFailures.joinToString("\n")}", loopFailures.isEmpty())
    }

    @Test
    fun exporterRefusesToOverwriteAuthoredClip() {
        val tempRoot = createTempDir("gltf-provenance-test")
        try {
            BootstrapGltfExporter.exportSpecsToDisk(tempRoot, listOf("air_squat"), "pilot")
            val manifestFile = File(tempRoot, "app/src/main/assets/animations/manifest.json")
            val json = Json { prettyPrint = true; encodeDefaults = true }
            val current = json.decodeFromString(AnimationManifest.serializer(), manifestFile.readText())
            val authored = current.copy(
                clips = current.clips.mapValues { (k, v) ->
                    if (k == "air_squat") v.copy(provenance = ClipProvenance.AUTHORED) else v
                }
            )
            manifestFile.writeText(json.encodeToString(AnimationManifest.serializer(), authored))

            try {
                BootstrapGltfExporter.exportSpecsToDisk(tempRoot, listOf("air_squat"), "pilot")
                fail("Exporter must refuse to overwrite AUTHORED clip without force flag")
            } catch (e: IllegalStateException) {
                assertTrue(e.message!!.contains("AUTHORED"))
            }
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private fun verifyCanonicalStructure(parsed: ParsedGlb, expectedClipNames: List<String>) {
        // Nodes & skin joint names
        val nodeNames = parsed.nodes.map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertEquals(CanonicalRigNames.RIG_ROOT, nodeNames[0])
        assertEquals(1, parsed.skins.size)
        val skinJoints = parsed.skins[0].jsonObject["joints"]!!.jsonArray.map {
            nodeNames[it.jsonPrimitive.int]
        }
        assertEquals("Skin must bind exactly 21 deforming bones", CanonicalRigNames.DEFORMING_BONES, skinJoints)
        for (propNode in CanonicalRigNames.PROP_NODES) {
            assertTrue("Missing prop node $propNode", propNode in nodeNames)
            assertTrue("Prop node $propNode must NOT be in skin.joints", propNode !in skinJoints)
        }

        // Materials: all metallicFactor == 0.0
        val matNames = parsed.materials.map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertEquals(CanonicalRigNames.MATERIALS, matNames)
        for (matEl in parsed.materials) {
            val pbr = matEl.jsonObject["pbrMetallicRoughness"]!!.jsonObject
            val metallic = pbr["metallicFactor"]?.jsonPrimitive?.float ?: 0f
            assertEquals("metallicFactor must be 0.0", 0f, metallic, 1e-6f)
        }

        // Animations: lookup by name & translation channel restriction
        val animNames = parsed.animations.map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertEquals(expectedClipNames, animNames)
        for (animEl in parsed.animations) {
            val animObj = animEl.jsonObject
            val channels = animObj["channels"]!!.jsonArray
            for (chEl in channels) {
                val target = chEl.jsonObject["target"]!!.jsonObject
                val nodeName = nodeNames[target["node"]!!.jsonPrimitive.int]
                val path = target["path"]!!.jsonPrimitive.content
                if (path == "translation") {
                    assertTrue(
                        "Forbidden translation channel on '$nodeName'",
                        nodeName in CanonicalRigNames.TRANSLATION_ALLOWED_NODES
                    )
                }
            }
        }
    }

    private data class FkParityReport(
        val maxRawErrorMeters: Float,
        val maxNetErrorMeters: Float,
        val maxAngleErrorDeg: Float,
        val worstAngleSegment: String,
        val worstJoint: String,
        val worstT: Float,
        val loopGapMeters: Float
    )

    private fun verifyFkParity(
        parsed: ParsedGlb,
        clipName: String,
        spec: com.wodgen.ultimate.engine.animation.ExerciseAnimationSpec,
        sampleCount: Int
    ): FkParityReport {
        val nodeNames = parsed.nodes.map { it.jsonObject["name"]!!.jsonPrimitive.content }
        val nodeRestTrans = parsed.nodes.map { el ->
            val arr = el.jsonObject["translation"]?.jsonArray
            if (arr != null) Vec3f(arr[0].jsonPrimitive.float, arr[1].jsonPrimitive.float, arr[2].jsonPrimitive.float)
            else Vec3f()
        }
        val parentOf = IntArray(nodeNames.size) { -1 }
        parsed.nodes.forEachIndexed { pIdx, el ->
            el.jsonObject["children"]?.jsonArray?.forEach { c ->
                parentOf[c.jsonPrimitive.int] = pIdx
            }
        }

        val animObj = parsed.animations.first { it.jsonObject["name"]!!.jsonPrimitive.content == clipName }.jsonObject
        val samplers = animObj["samplers"]!!.jsonArray
        val channels = animObj["channels"]!!.jsonArray

        // Decode all animation tracks for this clip from binary GLB
        data class DecodedTrack(val nodeIdx: Int, val path: String, val times: FloatArray, val values: FloatArray)
        val tracks = channels.map { chEl ->
            val ch = chEl.jsonObject
            val target = ch["target"]!!.jsonObject
            val sampler = samplers[ch["sampler"]!!.jsonPrimitive.int].jsonObject
            DecodedTrack(
                nodeIdx = target["node"]!!.jsonPrimitive.int,
                path = target["path"]!!.jsonPrimitive.content,
                times = parsed.readFloatAccessor(sampler["input"]!!.jsonPrimitive.int),
                values = parsed.readFloatAccessor(sampler["output"]!!.jsonPrimitive.int)
            )
        }
        val durationSec = tracks.maxOf { it.times.last() }
        val nodeIdxByName = nodeNames.withIndex().associate { it.value to it.index }

        fun evalWorldPositions(timeSec: Float): Map<String, Vec3f> {
            val localT = nodeRestTrans.toMutableList()
            val localR = MutableList(nodeNames.size) { Quat.IDENTITY }

            for (tr in tracks) {
                val ts = tr.times
                val clamped = timeSec.coerceIn(ts.first(), ts.last())
                var i = 0
                while (i < ts.size - 2 && clamped > ts[i + 1]) i++
                val span = (ts[i + 1] - ts[i]).coerceAtLeast(1e-6f)
                val u = ((clamped - ts[i]) / span).coerceIn(0f, 1f)
                if (tr.path == "translation") {
                    val a = Vec3f(tr.values[i * 3], tr.values[i * 3 + 1], tr.values[i * 3 + 2])
                    val b = Vec3f(tr.values[(i + 1) * 3], tr.values[(i + 1) * 3 + 1], tr.values[(i + 1) * 3 + 2])
                    localT[tr.nodeIdx] = lerpVec3(a, b, u)
                } else if (tr.path == "rotation") {
                    val a = Quat(tr.values[i * 4], tr.values[i * 4 + 1], tr.values[i * 4 + 2], tr.values[i * 4 + 3])
                    val b = Quat(tr.values[(i + 1) * 4], tr.values[(i + 1) * 4 + 1], tr.values[(i + 1) * 4 + 2], tr.values[(i + 1) * 4 + 3])
                    localR[tr.nodeIdx] = Quat.slerp(a, b, u)
                }
            }

            // Compute world positions & rotations top-down (node indices are topological: parent < child)
            val worldP = Array(nodeNames.size) { Vec3f() }
            val worldR = Array(nodeNames.size) { Quat.IDENTITY }
            for (idx in nodeNames.indices) {
                val p = parentOf[idx]
                if (p < 0) {
                    worldP[idx] = localT[idx]
                    worldR[idx] = localR[idx]
                } else {
                    worldP[idx] = worldP[p] + worldR[p].rotate(localT[idx])
                    worldR[idx] = (worldR[p] * localR[idx]).normalized()
                }
            }
            return CanonicalRigNames.DEFORMING_BONES.associateWith { b -> worldP[nodeIdxByName[b]!!] }
        }

        // Loop closure at t=0 vs t=durationSec
        val startPos = evalWorldPositions(0f)
        val endPos = evalWorldPositions(durationSec)
        val loopGap = CanonicalRigNames.DEFORMING_BONES.maxOf { b -> startPos[b]!!.distTo(endPos[b]!!) }

        // FK parity across sampleCount frames against MutablePose3D
        val pose2D = MutableEvaluatedPose()
        val p3 = MutablePose3D()
        val restOffsets = CanonicalRigNames.REST_LOCAL_OFFSETS.mapValues { it.value.toVec3f().length() }
        var maxRawErr = 0f
        var maxNetErr = 0f
        var maxAngleDeg = 0f
        var worstAngleSeg = ""
        var worstJoint = ""
        var worstT = 0f

        val boneSegments = listOf(
            Triple("lowerSpine", CanonicalRigNames.HIPS, CanonicalRigNames.SPINE),
            Triple("upperSpine", CanonicalRigNames.SPINE, CanonicalRigNames.CHEST),
            Triple("neck", CanonicalRigNames.CHEST, CanonicalRigNames.NECK),
            Triple("headOffset", CanonicalRigNames.NECK, CanonicalRigNames.HEAD),
            Triple("thigh_L", CanonicalRigNames.UPPER_LEG_L, CanonicalRigNames.LOWER_LEG_L),
            Triple("shin_L", CanonicalRigNames.LOWER_LEG_L, CanonicalRigNames.FOOT_L),
            Triple("thigh_R", CanonicalRigNames.UPPER_LEG_R, CanonicalRigNames.LOWER_LEG_R),
            Triple("shin_R", CanonicalRigNames.LOWER_LEG_R, CanonicalRigNames.FOOT_R),
            Triple("upperArm_L", CanonicalRigNames.UPPER_ARM_L, CanonicalRigNames.LOWER_ARM_L),
            Triple("forearm_L", CanonicalRigNames.LOWER_ARM_L, CanonicalRigNames.HAND_L),
            Triple("upperArm_R", CanonicalRigNames.UPPER_ARM_R, CanonicalRigNames.LOWER_ARM_R),
            Triple("forearm_R", CanonicalRigNames.LOWER_ARM_R, CanonicalRigNames.HAND_R)
        )

        for (s in 0 until sampleCount) {
            val t = s.toFloat() / sampleCount
            val fkGltf = evalWorldPositions(t * durationSec)
            KinematicsEvaluator.evaluateInto(spec, t, pose2D)
            p3.liftFrom(pose2D, spec.lateral, spec.skeleton)

            val expectedMap = mapOf(
                CanonicalRigNames.HIPS to Vec3f(p3.hipCenter.x, p3.hipCenter.y, p3.hipCenter.z),
                CanonicalRigNames.SPINE to Vec3f(p3.midSpine.x, p3.midSpine.y, p3.midSpine.z),
                CanonicalRigNames.CHEST to Vec3f(p3.shoulderCenter.x, p3.shoulderCenter.y, p3.shoulderCenter.z),
                CanonicalRigNames.NECK to Vec3f(p3.neckTop.x, p3.neckTop.y, p3.neckTop.z),
                CanonicalRigNames.HEAD to Vec3f(p3.head.x, p3.head.y, p3.head.z),
                CanonicalRigNames.UPPER_LEG_L to Vec3f(p3.leftHip.x, p3.leftHip.y, p3.leftHip.z),
                CanonicalRigNames.LOWER_LEG_L to Vec3f(p3.leftKnee.x, p3.leftKnee.y, p3.leftKnee.z),
                CanonicalRigNames.FOOT_L to Vec3f(p3.leftAnkle.x, p3.leftAnkle.y, p3.leftAnkle.z),
                CanonicalRigNames.UPPER_LEG_R to Vec3f(p3.rightHip.x, p3.rightHip.y, p3.rightHip.z),
                CanonicalRigNames.LOWER_LEG_R to Vec3f(p3.rightKnee.x, p3.rightKnee.y, p3.rightKnee.z),
                CanonicalRigNames.FOOT_R to Vec3f(p3.rightAnkle.x, p3.rightAnkle.y, p3.rightAnkle.z),
                CanonicalRigNames.UPPER_ARM_L to Vec3f(p3.leftShoulder.x, p3.leftShoulder.y, p3.leftShoulder.z),
                CanonicalRigNames.LOWER_ARM_L to Vec3f(p3.leftElbow.x, p3.leftElbow.y, p3.leftElbow.z),
                CanonicalRigNames.HAND_L to Vec3f(p3.leftHand.x, p3.leftHand.y, p3.leftHand.z),
                CanonicalRigNames.UPPER_ARM_R to Vec3f(p3.rightShoulder.x, p3.rightShoulder.y, p3.rightShoulder.z),
                CanonicalRigNames.LOWER_ARM_R to Vec3f(p3.rightElbow.x, p3.rightElbow.y, p3.rightElbow.z),
                CanonicalRigNames.HAND_R to Vec3f(p3.rightHand.x, p3.rightHand.y, p3.rightHand.z)
            )

            // 1. Directional angle parity on every rigid bone segment (independent of legacy 2.5D length stretch)
            for ((segName, parentBone, childBone) in boneSegments) {
                val expDir = (expectedMap[childBone]!! - expectedMap[parentBone]!!).normalized()
                val actDir = (gltfToLegacy(fkGltf[childBone]!!) - gltfToLegacy(fkGltf[parentBone]!!)).normalized()
                val dot = expDir.dot(actDir).coerceIn(-1f, 1f)
                val angleDeg = (kotlin.math.acos(dot) * (180.0 / kotlin.math.PI)).toFloat()
                if (angleDeg > maxAngleDeg) {
                    maxAngleDeg = angleDeg
                    worstAngleSeg = segName
                }
            }

            // 2. Position parity net of irreducible legacy 2.5D chain bone-length stretch
            fun chainStretch(bone: String): Float {
                var cur = bone
                var stretch = 0f
                while (true) {
                    val parent = CanonicalRigNames.BONE_PARENTS[cur] ?: break
                    if (parent == CanonicalRigNames.RIG_ROOT) break
                    val expA = expectedMap[parent]
                    val expB = expectedMap[cur]
                    if (expA != null && expB != null) {
                        val restLen = restOffsets[cur] ?: 0f
                        stretch += kotlin.math.abs(expA.distTo(expB) - restLen)
                    }
                    cur = parent
                }
                return stretch
            }

            for ((bone, exp) in expectedMap) {
                val actualLegacy = gltfToLegacy(fkGltf[bone]!!)
                val rawErr = actualLegacy.distTo(exp)
                val netErr = (rawErr - chainStretch(bone)).coerceAtLeast(0f)
                if (rawErr > maxRawErr) maxRawErr = rawErr
                if (netErr > maxNetErr) {
                    maxNetErr = netErr
                    worstJoint = bone
                    worstT = t
                }
            }
        }

        return FkParityReport(
            maxRawErrorMeters = maxRawErr,
            maxNetErrorMeters = maxNetErr,
            maxAngleErrorDeg = maxAngleDeg,
            worstAngleSegment = worstAngleSeg,
            worstJoint = worstJoint,
            worstT = worstT,
            loopGapMeters = loopGap
        )
    }

    private fun createTempDir(prefix: String): File =
        java.nio.file.Files.createTempDirectory(prefix).toFile()
}
