package com.wodgen.ultimate.engine.animation.gltf

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure-JVM verification suite for the glTF 2.0 + Filament animation pipeline:
 * 1. Pure-Kotlin engine invariant (zero Android/Compose/Filament imports in `engine/`).
 * 2. 100% coverage of all 150 `exercises.json` entries in `manifest.json`, `.glb` packs, `.glb` props, and `.webp` thumbnails.
 * 3. Canonical 21-bone + 6-prop-node contract, `metallicFactor == 0.0` across packs AND props,
 *    translation & scale restrictions, unit hemisphere-continuous quaternions, monotonic timestamps,
 *    loop closure (`<= 5 mm`) on bones AND animated prop nodes, manifest phase/duration parity,
 *    and runtime asset size budget (`<= 8 MB`).
 */
class GltfAssetIntegrityTest {

    companion object {
        private const val GLB_MAGIC = 0x46546C67
        private const val GLB_VERSION = 2
        private const val CHUNK_JSON = 0x4E4F534A
        private const val CHUNK_BIN = 0x004E4942
        private const val LOOP_CLOSURE_TOL_METERS = 0.005f
        private const val MAX_TOTAL_RUNTIME_ASSET_BYTES = 8L * 1024L * 1024L
        private const val DURATION_PARITY_TOL_SEC = 0.08f
    }

    private fun repoRoot(): File {
        val dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        if (File(dir, "app/src/main/assets").exists()) return dir
        val parent = dir.parentFile
        if (dir.name == "app" && parent != null && File(parent, "app/src/main/assets").exists()) return parent
        return dir
    }

    @Test
    fun engineAnimationPackageContainsZeroAndroidOrComposeImports() {
        val engineAnimDir = File(repoRoot(), "app/src/main/java/com/wodgen/ultimate/engine/animation")
        assertTrue("Expected engine/animation directory", engineAnimDir.isDirectory)
        val forbidden = listOf("import android.", "import androidx.", "import com.google.android.filament.")
        val violations = mutableListOf<String>()
        engineAnimDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            file.readLines().forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (forbidden.any { trimmed.startsWith(it) }) {
                    violations += "${file.name}:${idx + 1}: $trimmed"
                }
            }
        }
        assertTrue("Forbidden Android/Filament imports in engine/animation/:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    @Test
    fun allSharedPropGlbsHaveValidHeadersAndZeroMetallicFactor() {
        val propsDir = File(repoRoot(), "app/src/main/assets/animations/props")
        assertTrue("Missing animations/props directory", propsDir.isDirectory)
        val propFiles = propsDir.listFiles { f -> f.isFile && f.extension == "glb" }?.sortedBy { it.name }.orEmpty()
        assertTrue("Expected shared prop .glb assets", propFiles.isNotEmpty())

        for (propFile in propFiles) {
            val parsed = parseGlb(propFile.readBytes())
            assertTrue("Prop ${propFile.name} has no meshes", parsed.root["meshes"]?.jsonArray?.isNotEmpty() == true)
            for (matEl in parsed.materials) {
                val pbr = matEl.jsonObject["pbrMetallicRoughness"]?.jsonObject ?: continue
                val metallic = pbr["metallicFactor"]?.jsonPrimitive?.float ?: 0f
                assertEquals("metallicFactor must be 0.0 in prop ${propFile.name}", 0f, metallic, 1e-5f)
            }
        }
    }

    @Test
    fun all150ExercisesCoveredByManifestPacksPropsAndThumbnails() {
        val root = repoRoot()
        val assetsDir = File(root, "app/src/main/assets")
        val animAssetsDir = File(assetsDir, "animations")

        // 1. Load canonical exercise IDs from exercises.json
        val exercisesJson = Json.parseToJsonElement(File(assetsDir, "exercises.json").readText()).jsonArray
        val expectedIds = exercisesJson.map { it.jsonObject["id"]!!.jsonPrimitive.content }.toSet()
        assertEquals("Expected 150 exercises in exercises.json", 150, expectedIds.size)

        // 2. Load manifest.json and assert 100% coverage
        val manifestFile = File(animAssetsDir, "manifest.json")
        assertTrue("Missing manifest.json", manifestFile.exists())
        val manifest = Json.decodeFromString(AnimationManifest.serializer(), manifestFile.readText())
        assertEquals(AnimationManifest.CURRENT_VERSION, manifest.version)
        assertEquals(CanonicalRigNames.RIG_VERSION, manifest.rigVersion)
        assertEquals("manifest.json must cover all 150 exercises", expectedIds, manifest.clips.keys)

        // 3. Check total runtime asset size budget (packs + props + thumbs + manifest)
        val totalBytes = animAssetsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        println("GLTF + WebP Runtime Assets Total: ${"%.2f".format(totalBytes / (1024.0 * 1024.0))} MB")
        assertTrue(
            "Total runtime animation assets exceed 8 MB budget (${totalBytes / (1024.0 * 1024.0)} MB)",
            totalBytes <= MAX_TOTAL_RUNTIME_ASSET_BYTES
        )

        // 4. Verify all 150 WebP thumbnails, phase windows, framing bounds, & referenced prop .glb files
        for (entry in manifest.clips.values) {
            val thumb = File(animAssetsDir, "thumbs/${entry.exerciseId}.webp")
            assertTrue("Missing WebP thumbnail: ${thumb.name}", thumb.exists() && thumb.length() > 100L)
            assertTrue("Clip ${entry.exerciseId} must have >= 1 phase", entry.phases.isNotEmpty())
            assertTrue("Clip ${entry.exerciseId} durationSec must be > 0", entry.durationSec > 0f)
            assertTrue("Clip ${entry.exerciseId} teachingFrameT must be in [0,1]", entry.teachingFrameT in 0f..1f)
            assertTrue("Clip ${entry.exerciseId} cameraDist must be > 0", entry.cameraDist > 0f)
            for (phase in entry.phases) {
                assertTrue(
                    "Invalid phase bounds [${phase.startT}, ${phase.endT}] for ${entry.exerciseId}",
                    phase.startT >= 0f && phase.endT <= 1.0001f && phase.startT < phase.endT
                )
                assertTrue(
                    "Invalid phase inspectT ${phase.inspectT} for ${entry.exerciseId}",
                    phase.inspectT in 0f..1f
                )
            }
            for (prop in entry.props) {
                val propFile = File(assetsDir, prop.assetPath)
                assertTrue("Missing prop asset ${prop.assetPath} for ${entry.exerciseId}", propFile.exists())
                if (prop.attachNode != null) {
                    assertTrue(
                        "Invalid attachNode '${prop.attachNode}' for ${entry.exerciseId}",
                        prop.attachNode in CanonicalRigNames.PROP_NODES
                    )
                }
            }
        }

        // 5. Parse every pack .glb and verify canonical 21-bone rig, materials, channels, quaternions, & loop closure
        val clipsByPack = manifest.clips.values.groupBy { it.packAssetPath }
        val loopFailures = mutableListOf<String>()
        val durationFailures = mutableListOf<String>()
        val quatFailures = mutableListOf<String>()

        for ((packRelPath, entries) in clipsByPack) {
            val packFile = File(assetsDir, packRelPath)
            assertTrue("Missing pack $packRelPath", packFile.exists())
            val parsed = parseGlb(packFile.readBytes())

            val nodeNames = parsed.nodes.map { it.jsonObject["name"]!!.jsonPrimitive.content }
            assertEquals(CanonicalRigNames.RIG_ROOT, nodeNames[0])
            assertEquals(1, parsed.skins.size)
            val skinJoints = parsed.skins[0].jsonObject["joints"]!!.jsonArray.map {
                nodeNames[it.jsonPrimitive.int]
            }
            assertEquals("Pack $packRelPath must bind exact 21 deforming bones", CanonicalRigNames.DEFORMING_BONES, skinJoints)
            for (propNode in CanonicalRigNames.PROP_NODES) {
                assertTrue("Pack $packRelPath missing $propNode", propNode in nodeNames)
                assertTrue("Prop $propNode must not be in skin.joints", propNode !in skinJoints)
            }

            val matNames = parsed.materials.map { it.jsonObject["name"]!!.jsonPrimitive.content }
            assertEquals(
                "Pack $packRelPath must declare exact 17 canonical materials (3 base + 14 muscle zones)",
                CanonicalRigNames.MATERIALS,
                matNames
            )
            // Verify all 17 materials are actually referenced by distinct mesh primitives (guards against accidental dedup)
            val referencedMatIndices = parsed.root["meshes"]!!.jsonArray[0].jsonObject["primitives"]!!.jsonArray
                .map { it.jsonObject["material"]!!.jsonPrimitive.int }
                .toSet()
            assertEquals(
                "Pack $packRelPath must reference all 17 materials across mesh primitives",
                (0 until CanonicalRigNames.MATERIALS.size).toSet(),
                referencedMatIndices
            )

            for (matEl in parsed.materials) {
                val pbr = matEl.jsonObject["pbrMetallicRoughness"]!!.jsonObject
                val metallic = pbr["metallicFactor"]?.jsonPrimitive?.float ?: 0f
                assertEquals("metallicFactor must be 0.0 in $packRelPath", 0f, metallic, 1e-6f)
            }

            val animByName = parsed.animations.associateBy { it.jsonObject["name"]!!.jsonPrimitive.content }
            for (entry in entries) {
                val animObj = animByName[entry.clipName]?.jsonObject
                    ?: throw AssertionError("Clip '${entry.clipName}' missing from $packRelPath")

                val samplers = animObj["samplers"]!!.jsonArray
                var clipMaxTime = 0f

                for (chEl in animObj["channels"]!!.jsonArray) {
                    val ch = chEl.jsonObject
                    val target = ch["target"]!!.jsonObject
                    val nodeName = nodeNames[target["node"]!!.jsonPrimitive.int]
                    val path = target["path"]!!.jsonPrimitive.content
                    assertTrue(
                        "Forbidden channel path '$path' on '$nodeName' in ${entry.clipName}",
                        path == "translation" || path == "rotation"
                    )
                    if (path == "translation") {
                        assertTrue(
                            "Forbidden translation track on '$nodeName' in ${entry.clipName}",
                            nodeName in CanonicalRigNames.TRANSLATION_ALLOWED_NODES
                        )
                    }

                    val sampler = samplers[ch["sampler"]!!.jsonPrimitive.int].jsonObject
                    val times = parsed.readFloats(sampler["input"]!!.jsonPrimitive.int)
                    assertTrue("Empty keyframe timeline on $nodeName/$path in ${entry.clipName}", times.isNotEmpty())
                    assertTrue("Negative timestamp in ${entry.clipName}", times[0] >= -1e-5f)
                    for (k in 1 until times.size) {
                        assertTrue("Non-monotonic timestamps in ${entry.clipName} ($nodeName/$path)", times[k] >= times[k - 1] - 1e-6f)
                    }
                    if (times.last() > clipMaxTime) clipMaxTime = times.last()

                    if (path == "rotation") {
                        val vals = parsed.readFloats(sampler["output"]!!.jsonPrimitive.int)
                        var prevX = 0f; var prevY = 0f; var prevZ = 0f; var prevW = 1f
                        var hasPrev = false
                        var i = 0
                        while (i + 3 < vals.size) {
                            val qx = vals[i]; val qy = vals[i + 1]; val qz = vals[i + 2]; val qw = vals[i + 3]
                            val norm = sqrt(qx * qx + qy * qy + qz * qz + qw * qw)
                            if (abs(norm - 1f) > 1e-2f) {
                                quatFailures += "${entry.exerciseId}/$nodeName: non-unit quat norm=$norm"
                                break
                            }
                            if (hasPrev) {
                                val dot = prevX * qx + prevY * qy + prevZ * qz + prevW * qw
                                if (dot < -1e-3f) {
                                    quatFailures += "${entry.exerciseId}/$nodeName: hemisphere flip dot=$dot at key ${i / 4}"
                                    break
                                }
                            }
                            prevX = qx; prevY = qy; prevZ = qz; prevW = qw
                            hasPrev = true
                            i += 4
                        }
                    }
                }

                if (abs(clipMaxTime - entry.durationSec) > DURATION_PARITY_TOL_SEC) {
                    durationFailures += "${entry.exerciseId}: manifest=${entry.durationSec}s vs glb=${"%.3f".format(clipMaxTime)}s"
                }

                val loopGap = measureLoopGapMeters(parsed, animObj, nodeNames)
                if (loopGap > LOOP_CLOSURE_TOL_METERS) {
                    loopFailures += "${entry.exerciseId}: loopGap=${"%.2f".format(loopGap * 1000f)}mm"
                }
            }
        }
        assertTrue("Quaternion contract failures:\n${quatFailures.joinToString("\n")}", quatFailures.isEmpty())
        assertTrue("Duration parity failures:\n${durationFailures.joinToString("\n")}", durationFailures.isEmpty())
        assertTrue("Loop closure failures:\n${loopFailures.joinToString("\n")}", loopFailures.isEmpty())
    }

    private data class GlbDoc(val root: JsonObject, val bin: ByteArray) {
        val nodes: JsonArray get() = root["nodes"]!!.jsonArray
        val materials: JsonArray get() = root["materials"]?.jsonArray ?: JsonArray(emptyList())
        val skins: JsonArray get() = root["skins"]?.jsonArray ?: JsonArray(emptyList())
        val animations: JsonArray get() = root["animations"]?.jsonArray ?: JsonArray(emptyList())
        val accessors: JsonArray get() = root["accessors"]!!.jsonArray
        val bufferViews: JsonArray get() = root["bufferViews"]!!.jsonArray

        fun readFloats(accessorIdx: Int): FloatArray {
            val acc = accessors[accessorIdx].jsonObject
            val bv = bufferViews[acc["bufferView"]!!.jsonPrimitive.int].jsonObject
            val offset = (bv["byteOffset"]?.jsonPrimitive?.int ?: 0) + (acc["byteOffset"]?.jsonPrimitive?.int ?: 0)
            val count = acc["count"]!!.jsonPrimitive.int
            val comps = when (acc["type"]!!.jsonPrimitive.content) {
                "SCALAR" -> 1; "VEC2" -> 2; "VEC3" -> 3; "VEC4" -> 4; "MAT4" -> 16
                else -> error("Unsupported accessor type")
            }
            val out = FloatArray(count * comps)
            val bb = ByteBuffer.wrap(bin, offset, out.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in out.indices) out[i] = bb.float
            return out
        }
    }

    private fun parseGlb(bytes: ByteArray): GlbDoc {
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
        val binBytes = ByteArray(binLen).also { bb.get(it) }
        return GlbDoc(root, binBytes)
    }

    private fun measureLoopGapMeters(doc: GlbDoc, animObj: JsonObject, nodeNames: List<String>): Float {
        val restT = doc.nodes.map { el ->
            val arr = el.jsonObject["translation"]?.jsonArray
            if (arr != null) floatArrayOf(arr[0].jsonPrimitive.float, arr[1].jsonPrimitive.float, arr[2].jsonPrimitive.float)
            else floatArrayOf(0f, 0f, 0f)
        }
        val parentOf = IntArray(nodeNames.size) { -1 }
        doc.nodes.forEachIndexed { pIdx, el ->
            el.jsonObject["children"]?.jsonArray?.forEach { parentOf[it.jsonPrimitive.int] = pIdx }
        }
        val samplers = animObj["samplers"]!!.jsonArray
        val channels = animObj["channels"]!!.jsonArray
        val animatedPropNames = mutableSetOf<String>()

        fun evalEndpoint(useEnd: Boolean): Array<FloatArray> {
            val localT = restT.map { it.copyOf() }.toTypedArray()
            val localR = Array(nodeNames.size) { floatArrayOf(0f, 0f, 0f, 1f) }
            for (chEl in channels) {
                val ch = chEl.jsonObject
                val target = ch["target"]!!.jsonObject
                val nodeIdx = target["node"]!!.jsonPrimitive.int
                val nodeName = nodeNames[nodeIdx]
                if (nodeName in CanonicalRigNames.PROP_NODES) {
                    animatedPropNames += nodeName
                }
                val path = target["path"]!!.jsonPrimitive.content
                val sampler = samplers[ch["sampler"]!!.jsonPrimitive.int].jsonObject
                val vals = doc.readFloats(sampler["output"]!!.jsonPrimitive.int)
                if (path == "translation") {
                    val base = if (useEnd) vals.size - 3 else 0
                    localT[nodeIdx] = floatArrayOf(vals[base], vals[base + 1], vals[base + 2])
                } else if (path == "rotation") {
                    val base = if (useEnd) vals.size - 4 else 0
                    localR[nodeIdx] = floatArrayOf(vals[base], vals[base + 1], vals[base + 2], vals[base + 3])
                }
            }
            val worldP = Array(nodeNames.size) { floatArrayOf(0f, 0f, 0f) }
            val worldR = Array(nodeNames.size) { floatArrayOf(0f, 0f, 0f, 1f) }
            for (i in nodeNames.indices) {
                val p = parentOf[i]
                if (p < 0) {
                    worldP[i] = localT[i]
                    worldR[i] = localR[i]
                } else {
                    val rotT = quatRotate(worldR[p], localT[i])
                    worldP[i] = floatArrayOf(worldP[p][0] + rotT[0], worldP[p][1] + rotT[1], worldP[p][2] + rotT[2])
                    worldR[i] = quatMul(worldR[p], localR[i])
                }
            }
            return worldP
        }

        val startP = evalEndpoint(useEnd = false)
        val endP = evalEndpoint(useEnd = true)
        val idxByName = nodeNames.withIndex().associate { it.value to it.index }
        val checkedNodes = CanonicalRigNames.DEFORMING_BONES + animatedPropNames
        var maxGap = 0f
        for (node in checkedNodes) {
            val idx = idxByName[node] ?: continue
            val dx = startP[idx][0] - endP[idx][0]
            val dy = startP[idx][1] - endP[idx][1]
            val dz = startP[idx][2] - endP[idx][2]
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d > maxGap) maxGap = d
        }
        return maxGap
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
}
