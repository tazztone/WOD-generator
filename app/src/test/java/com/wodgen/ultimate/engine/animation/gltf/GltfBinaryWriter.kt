package com.wodgen.ultimate.engine.animation.gltf

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class GltfKeyframeTrack(
    val nodeName: String,
    val path: String, // "translation" or "rotation"
    val times: FloatArray,
    val values: FloatArray // 3 floats per keyframe (translation) or 4 floats (rotation)
)

internal data class GltfAnimationClip(
    val name: String,
    val durationSec: Float,
    val tracks: List<GltfKeyframeTrack>
)

internal data class MeshPrimitiveData(
    val positions: FloatArray,
    val normals: FloatArray,
    val indices: ShortArray,
    val materialIndex: Int,
    val joints: ByteArray? = null, // 4 unsigned bytes per vertex (optional skinned)
    val weights: FloatArray? = null // 4 floats per vertex (optional skinned)
)

internal data class PbrMaterialSpec(
    val name: String,
    val baseColor: FloatArray, // RGBA linear
    val metallicFactor: Float = 0f,
    val roughnessFactor: Float = 0.65f
)

/**
 * Deterministic, pure-Kotlin glTF 2.0 `.glb` binary writer & reader.
 * - Writes canonical 21-bone skinned mannequin + 6 prop attachment nodes + named animation clips.
 * - Writes static/animated shared prop `.glb` assets (`studio_floor.glb`, `barbell.glb`, etc.).
 * - Reads back `.glb` binaries for independent FK parity and integrity testing.
 */
internal object GltfBinaryWriter {
    const val GLB_MAGIC: Int = 0x46546C67 // "glTF"
    const val GLB_VERSION: Int = 2
    const val CHUNK_JSON: Int = 0x4E4F534A // "JSON"
    const val CHUNK_BIN: Int = 0x004E4942 // "BIN\0"

    private const val COMP_UNSIGNED_BYTE = 5121
    private const val COMP_UNSIGNED_SHORT = 5123
    private const val COMP_FLOAT = 5126

    private val compactJson = Json {
        prettyPrint = false
        encodeDefaults = true
    }

    private class BinBuilder {
        private val out = ByteArrayOutputStream()
        val bufferViews = mutableListOf<JsonObject>()
        val accessors = mutableListOf<JsonObject>()

        fun align4() {
            while (out.size() % 4 != 0) out.write(0)
        }

        fun addFloatAccessor(
            data: FloatArray,
            type: String,
            componentCount: Int,
            target: Int? = null,
            includeMinMax: Boolean = false
        ): Int {
            align4()
            val offset = out.size()
            val bb = ByteBuffer.allocate(data.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (v in data) {
                // Canonicalize -0.0f to +0.0f for deterministic binary output
                bb.putFloat(if (v == 0f) 0f else v)
            }
            val bytes = bb.array()
            out.write(bytes)

            val bvIndex = bufferViews.size
            bufferViews += buildJsonObject {
                put("buffer", 0)
                put("byteOffset", offset)
                put("byteLength", bytes.size)
                if (target != null) put("target", target)
            }

            val count = data.size / componentCount
            val accIndex = accessors.size
            accessors += buildJsonObject {
                put("bufferView", bvIndex)
                put("componentType", COMP_FLOAT)
                put("count", count)
                put("type", type)
                if (includeMinMax && count > 0) {
                    val mins = FloatArray(componentCount) { Float.POSITIVE_INFINITY }
                    val maxs = FloatArray(componentCount) { Float.NEGATIVE_INFINITY }
                    for (i in 0 until count) {
                        for (c in 0 until componentCount) {
                            val v = data[i * componentCount + c]
                            if (v < mins[c]) mins[c] = v
                            if (v > maxs[c]) maxs[c] = v
                        }
                    }
                    put("min", buildJsonArray { mins.forEach { add(JsonPrimitive(cleanZero(it))) } })
                    put("max", buildJsonArray { maxs.forEach { add(JsonPrimitive(cleanZero(it))) } })
                }
            }
            return accIndex
        }

        fun addUShortIndices(indices: ShortArray): Int {
            align4()
            val offset = out.size()
            val bb = ByteBuffer.allocate(indices.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (idx in indices) bb.putShort(idx)
            val bytes = bb.array()
            out.write(bytes)

            val bvIndex = bufferViews.size
            bufferViews += buildJsonObject {
                put("buffer", 0)
                put("byteOffset", offset)
                put("byteLength", bytes.size)
                put("target", 34963) // ELEMENT_ARRAY_BUFFER
            }

            val accIndex = accessors.size
            accessors += buildJsonObject {
                put("bufferView", bvIndex)
                put("componentType", COMP_UNSIGNED_SHORT)
                put("count", indices.size)
                put("type", "SCALAR")
            }
            return accIndex
        }

        fun addUByteVec4(data: ByteArray): Int {
            align4()
            val offset = out.size()
            out.write(data)

            val bvIndex = bufferViews.size
            bufferViews += buildJsonObject {
                put("buffer", 0)
                put("byteOffset", offset)
                put("byteLength", data.size)
                put("target", 34962) // ARRAY_BUFFER
            }

            val accIndex = accessors.size
            accessors += buildJsonObject {
                put("bufferView", bvIndex)
                put("componentType", COMP_UNSIGNED_BYTE)
                put("count", data.size / 4)
                put("type", "VEC4")
            }
            return accIndex
        }

        fun toByteArray(): ByteArray {
            align4()
            return out.toByteArray()
        }
    }

    /**
     * Writes a canonical skinned mannequin `.glb` containing zero or more named animation clips.
     * Obeys `docs/ANIMATION_RIG_CONTRACT.md` strictly:
     * - Node 0 = `RigRoot`
     * - Nodes 1..21 = 21 deforming humanoid bones (`CanonicalRigNames.DEFORMING_BONES`)
     * - Nodes 22..27 = 6 non-deforming prop attachment nodes (`CanonicalRigNames.PROP_NODES`)
     * - Node 28 = `MannequinMesh` (skinned to `skin 0`)
     */
    fun writeCanonicalMannequinGlb(clips: List<GltfAnimationClip>): ByteArray {
        val bin = BinBuilder()
        val bones = CanonicalRigNames.DEFORMING_BONES
        val props = CanonicalRigNames.PROP_NODES
        val nodeIndexByName = LinkedHashMap<String, Int>()
        nodeIndexByName[CanonicalRigNames.RIG_ROOT] = 0
        bones.forEachIndexed { idx, name -> nodeIndexByName[name] = 1 + idx }
        props.forEachIndexed { idx, name -> nodeIndexByName[name] = 1 + bones.size + idx }
        val meshNodeIndex = 1 + bones.size + props.size

        val restWorld = computeCanonicalRestWorldPositions()

        // Build children map for the hierarchy
        val childrenByParent = LinkedHashMap<Int, MutableList<Int>>()
        fun addChild(parentIdx: Int, childIdx: Int) {
            childrenByParent.getOrPut(parentIdx) { mutableListOf() }.add(childIdx)
        }
        for (bone in bones) {
            val parentName = CanonicalRigNames.BONE_PARENTS[bone]!!
            addChild(nodeIndexByName[parentName]!!, nodeIndexByName[bone]!!)
        }
        for (prop in props) {
            addChild(0, nodeIndexByName[prop]!!)
        }
        addChild(0, meshNodeIndex)

        // Build placeholder stylized athletic mannequin mesh skinned to the 21 bones
        val primitives = buildCanonicalMannequinPrimitives(restWorld)
        val materials = listOf(
            PbrMaterialSpec(CanonicalRigNames.MAT_BODY, floatArrayOf(0.72f, 0.77f, 0.84f, 1f), 0f, 0.65f),
            PbrMaterialSpec(CanonicalRigNames.MAT_JOINT, floatArrayOf(0.08f, 0.11f, 0.16f, 1f), 0f, 0.55f),
            PbrMaterialSpec(CanonicalRigNames.MAT_ACCENT, floatArrayOf(1f, 1f, 1f, 1f), 0f, 0.45f)
        )

        val gltfPrimitives = primitives.map { prim ->
            val posAcc = bin.addFloatAccessor(prim.positions, "VEC3", 3, target = 34962, includeMinMax = true)
            val normAcc = bin.addFloatAccessor(prim.normals, "VEC3", 3, target = 34962)
            val idxAcc = bin.addUShortIndices(prim.indices)
            val jointsAcc = prim.joints?.let { bin.addUByteVec4(it) }
            val weightsAcc = prim.weights?.let { bin.addFloatAccessor(it, "VEC4", 4, target = 34962) }
            buildJsonObject {
                put("attributes", buildJsonObject {
                    put("POSITION", posAcc)
                    put("NORMAL", normAcc)
                    if (jointsAcc != null) put("JOINTS_0", jointsAcc)
                    if (weightsAcc != null) put("WEIGHTS_0", weightsAcc)
                })
                put("indices", idxAcc)
                put("material", prim.materialIndex)
            }
        }

        // Inverse bind matrices for the 21 deforming bones (identity rest rotation -> pure -restWorld translation)
        val ibmData = FloatArray(bones.size * 16)
        bones.forEachIndexed { idx, bone ->
            val w = restWorld[bone]!!
            val mat = translationMat4ColumnMajor(-w.x, -w.y, -w.z)
            System.arraycopy(mat, 0, ibmData, idx * 16, 16)
        }
        val ibmAccessor = bin.addFloatAccessor(ibmData, "MAT4", 16)

        // Build animations
        val animationsJson = buildJsonArray {
            for (clip in clips) {
                val samplers = mutableListOf<JsonObject>()
                val channels = mutableListOf<JsonObject>()
                for (track in clip.tracks) {
                    val targetNode = nodeIndexByName[track.nodeName]
                        ?: error("Unknown node '${track.nodeName}' in clip '${clip.name}'")
                    val inputAcc = bin.addFloatAccessor(track.times, "SCALAR", 1, includeMinMax = true)
                    val (valType, compCount) = when (track.path) {
                        "translation" -> "VEC3" to 3
                        "rotation" -> "VEC4" to 4
                        else -> error("Unsupported track path '${track.path}'")
                    }
                    val outputAcc = bin.addFloatAccessor(track.values, valType, compCount)
                    val samplerIdx = samplers.size
                    samplers += buildJsonObject {
                        put("input", inputAcc)
                        put("interpolation", "LINEAR")
                        put("output", outputAcc)
                    }
                    channels += buildJsonObject {
                        put("sampler", samplerIdx)
                        put("target", buildJsonObject {
                            put("node", targetNode)
                            put("path", track.path)
                        })
                    }
                }
                add(buildJsonObject {
                    put("name", clip.name)
                    put("channels", JsonArray(channels))
                    put("samplers", JsonArray(samplers))
                })
            }
        }

        // Build nodes array in deterministic index order
        val nodesJson = buildJsonArray {
            // Node 0: RigRoot
            add(buildJsonObject {
                put("name", CanonicalRigNames.RIG_ROOT)
                put("children", buildJsonArray { childrenByParent[0]?.forEach { add(JsonPrimitive(it)) } })
            })
            // Nodes 1..21: deforming bones
            for (bone in bones) {
                val idx = nodeIndexByName[bone]!!
                val off = CanonicalRigNames.REST_LOCAL_OFFSETS[bone]!!
                add(buildJsonObject {
                    put("name", bone)
                    put("translation", vec3Json(off.x, off.y, off.z))
                    put("rotation", quatJson(0f, 0f, 0f, 1f))
                    val kids = childrenByParent[idx]
                    if (!kids.isNullOrEmpty()) {
                        put("children", buildJsonArray { kids.forEach { add(JsonPrimitive(it)) } })
                    }
                })
            }
            // Nodes 22..27: prop attachment nodes
            for (prop in props) {
                add(buildJsonObject {
                    put("name", prop)
                    put("translation", vec3Json(0f, 0f, 0f))
                    put("rotation", quatJson(0f, 0f, 0f, 1f))
                })
            }
            // Node 28: MannequinMesh
            add(buildJsonObject {
                put("name", "MannequinMesh")
                put("mesh", 0)
                put("skin", 0)
            })
        }

        val binBytes = bin.toByteArray()
        val rootJson = buildJsonObject {
            put("asset", buildJsonObject {
                put("version", "2.0")
                put("generator", "WOD-Gen BootstrapGltfExporter v1")
            })
            put("scene", 0)
            put("scenes", buildJsonArray {
                add(buildJsonObject {
                    put("name", "Scene")
                    put("nodes", buildJsonArray { add(JsonPrimitive(0)) })
                })
            })
            put("nodes", nodesJson)
            put("materials", buildMaterialsJson(materials))
            put("meshes", buildJsonArray {
                add(buildJsonObject {
                    put("name", "Mannequin")
                    put("primitives", JsonArray(gltfPrimitives))
                })
            })
            put("skins", buildJsonArray {
                add(buildJsonObject {
                    put("name", "MannequinSkin")
                    put("inverseBindMatrices", ibmAccessor)
                    put("skeleton", nodeIndexByName[CanonicalRigNames.HIPS]!!)
                    put("joints", buildJsonArray {
                        bones.forEach { add(JsonPrimitive(nodeIndexByName[it]!!)) }
                    })
                })
            })
            if (clips.isNotEmpty()) {
                put("animations", animationsJson)
            }
            put("accessors", JsonArray(bin.accessors))
            put("bufferViews", JsonArray(bin.bufferViews))
            put("buffers", buildJsonArray {
                add(buildJsonObject { put("byteLength", binBytes.size) })
            })
        }

        return packGlb(rootJson, binBytes)
    }

    /**
     * Writes a simple non-skinned prop `.glb` asset (e.g., `studio_floor.glb`, `kettlebell.glb`, `barbell.glb`).
     */
    fun writeStaticPropGlb(
        name: String,
        primitives: List<MeshPrimitiveData>,
        materials: List<PbrMaterialSpec>
    ): ByteArray {
        val bin = BinBuilder()
        val gltfPrimitives = primitives.map { prim ->
            val posAcc = bin.addFloatAccessor(prim.positions, "VEC3", 3, target = 34962, includeMinMax = true)
            val normAcc = bin.addFloatAccessor(prim.normals, "VEC3", 3, target = 34962)
            val idxAcc = bin.addUShortIndices(prim.indices)
            buildJsonObject {
                put("attributes", buildJsonObject {
                    put("POSITION", posAcc)
                    put("NORMAL", normAcc)
                })
                put("indices", idxAcc)
                put("material", prim.materialIndex)
            }
        }
        val binBytes = bin.toByteArray()
        val rootJson = buildJsonObject {
            put("asset", buildJsonObject {
                put("version", "2.0")
                put("generator", "WOD-Gen PropBuilder v1")
            })
            put("scene", 0)
            put("scenes", buildJsonArray {
                add(buildJsonObject {
                    put("name", "Scene")
                    put("nodes", buildJsonArray { add(JsonPrimitive(0)) })
                })
            })
            put("nodes", buildJsonArray {
                add(buildJsonObject {
                    put("name", name)
                    put("mesh", 0)
                })
            })
            put("materials", buildMaterialsJson(materials))
            put("meshes", buildJsonArray {
                add(buildJsonObject {
                    put("name", name)
                    put("primitives", JsonArray(gltfPrimitives))
                })
            })
            put("accessors", JsonArray(bin.accessors))
            put("bufferViews", JsonArray(bin.bufferViews))
            put("buffers", buildJsonArray {
                add(buildJsonObject { put("byteLength", binBytes.size) })
            })
        }
        return packGlb(rootJson, binBytes)
    }

    private fun buildMaterialsJson(materials: List<PbrMaterialSpec>): JsonArray = buildJsonArray {
        for (mat in materials) {
            add(buildJsonObject {
                put("name", mat.name)
                put("pbrMetallicRoughness", buildJsonObject {
                    put("baseColorFactor", buildJsonArray {
                        mat.baseColor.forEach { add(JsonPrimitive(cleanZero(it))) }
                    })
                    put("metallicFactor", cleanZero(mat.metallicFactor))
                    put("roughnessFactor", cleanZero(mat.roughnessFactor))
                })
            })
        }
    }

    private fun packGlb(rootJson: JsonObject, binBytes: ByteArray): ByteArray {
        val rawJson = compactJson.encodeToString(JsonObject.serializer(), rootJson)
            .toByteArray(StandardCharsets.UTF_8)
        val jsonPad = (4 - (rawJson.size % 4)) % 4
        val jsonChunkLen = rawJson.size + jsonPad

        val binPad = (4 - (binBytes.size % 4)) % 4
        val binChunkLen = binBytes.size + binPad

        val totalLen = 12 + 8 + jsonChunkLen + 8 + binChunkLen
        val bb = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        bb.putInt(GLB_MAGIC)
        bb.putInt(GLB_VERSION)
        bb.putInt(totalLen)

        bb.putInt(jsonChunkLen)
        bb.putInt(CHUNK_JSON)
        bb.put(rawJson)
        repeat(jsonPad) { bb.put(0x20.toByte()) }

        bb.putInt(binChunkLen)
        bb.putInt(CHUNK_BIN)
        bb.put(binBytes)
        repeat(binPad) { bb.put(0x00.toByte()) }

        return bb.array()
    }

    private fun vec3Json(x: Float, y: Float, z: Float): JsonArray = buildJsonArray {
        add(JsonPrimitive(cleanZero(x)))
        add(JsonPrimitive(cleanZero(y)))
        add(JsonPrimitive(cleanZero(z)))
    }

    private fun quatJson(x: Float, y: Float, z: Float, w: Float): JsonArray = buildJsonArray {
        add(JsonPrimitive(cleanZero(x)))
        add(JsonPrimitive(cleanZero(y)))
        add(JsonPrimitive(cleanZero(z)))
        add(JsonPrimitive(cleanZero(w)))
    }

    private fun cleanZero(v: Float): Float = if (v == 0f) 0f else v

    // -------------------------------------------------------------------------
    // Clean low-poly skinned placeholder mannequin geometry (swappable 1:1 with Blender mesh)
    // -------------------------------------------------------------------------
    private class SkinnedMeshAccumulator(val materialIndex: Int) {
        private val pos = ArrayList<Float>(1024)
        private val norm = ArrayList<Float>(1024)
        private val idx = ArrayList<Short>(1024)
        private val jnt = ArrayList<Byte>(1024)
        private val wgt = ArrayList<Float>(1024)

        fun addTaperedSegment(a: Vec3f, b: Vec3f, rA: Float, rB: Float, jointIdx: Int, sides: Int = 10) {
            val dir = (b - a)
            val len = dir.length()
            if (len < 1e-4f) return
            val axis = dir * (1f / len)
            val ref = if (kotlin.math.abs(axis.y) < 0.9f) Vec3f(0f, 1f, 0f) else Vec3f(1f, 0f, 0f)
            val u = axis.cross(ref).normalized()
            val v = axis.cross(u).normalized()

            val baseVert = pos.size / 3
            val step = (2.0 * PI / sides).toFloat()
            // Ring A (0..sides-1) and Ring B (sides..2*sides-1)
            for (i in 0 until sides) {
                val ang = i * step
                val c = cos(ang); val s = sin(ang)
                val n = (u * c + v * s).normalized()
                pushVert(a + n * rA, n, jointIdx)
            }
            for (i in 0 until sides) {
                val ang = i * step
                val c = cos(ang); val s = sin(ang)
                val n = (u * c + v * s).normalized()
                pushVert(b + n * rB, n, jointIdx)
            }
            for (i in 0 until sides) {
                val j = (i + 1) % sides
                val a0 = (baseVert + i).toShort()
                val a1 = (baseVert + j).toShort()
                val b0 = (baseVert + sides + i).toShort()
                val b1 = (baseVert + sides + j).toShort()
                // Outward CCW winding: (a1 - a0) x (b0 - a0) = +v x +axis = +u (outward)
                idx.add(a0); idx.add(a1); idx.add(b1)
                idx.add(a0); idx.add(b1); idx.add(b0)
            }
            // End caps
            val capA = (pos.size / 3).toShort()
            pushVert(a, -axis, jointIdx)
            val capB = (pos.size / 3).toShort()
            pushVert(b, axis, jointIdx)
            for (i in 0 until sides) {
                val j = (i + 1) % sides
                idx.add(capA); idx.add((baseVert + j).toShort()); idx.add((baseVert + i).toShort())
                idx.add(capB); idx.add((baseVert + sides + i).toShort()); idx.add((baseVert + sides + j).toShort())
            }
        }

        fun addSphere(center: Vec3f, radius: Float, jointIdx: Int, rings: Int = 6, sectors: Int = 10) {
            val baseVert = pos.size / 3
            for (r in 0..rings) {
                val phi = (PI * r / rings).toFloat()
                val y = cos(phi)
                val sinPhi = sin(phi)
                for (s in 0 until sectors) {
                    val theta = (2.0 * PI * s / sectors).toFloat()
                    val n = Vec3f(sinPhi * cos(theta), y, sinPhi * sin(theta))
                    pushVert(center + n * radius, n, jointIdx)
                }
            }
            for (r in 0 until rings) {
                for (s in 0 until sectors) {
                    val nextS = (s + 1) % sectors
                    val v00 = (baseVert + r * sectors + s).toShort()
                    val v01 = (baseVert + r * sectors + nextS).toShort()
                    val v10 = (baseVert + (r + 1) * sectors + s).toShort()
                    val v11 = (baseVert + (r + 1) * sectors + nextS).toShort()
                    // Outward CCW winding: (v01 - v00) x (v10 - v00) points along +n
                    idx.add(v00); idx.add(v01); idx.add(v11)
                    idx.add(v00); idx.add(v11); idx.add(v10)
                }
            }
        }

        private fun pushVert(p: Vec3f, n: Vec3f, jointIdx: Int) {
            pos.add(p.x); pos.add(p.y); pos.add(p.z)
            norm.add(n.x); norm.add(n.y); norm.add(n.z)
            jnt.add(jointIdx.toByte()); jnt.add(0); jnt.add(0); jnt.add(0)
            wgt.add(1f); wgt.add(0f); wgt.add(0f); wgt.add(0f)
        }

        fun build(): MeshPrimitiveData = MeshPrimitiveData(
            positions = pos.toFloatArray(),
            normals = norm.toFloatArray(),
            indices = idx.toShortArray(),
            materialIndex = materialIndex,
            joints = jnt.toByteArray(),
            weights = wgt.toFloatArray()
        )
    }

    private fun buildCanonicalMannequinPrimitives(restWorld: Map<String, Vec3f>): List<MeshPrimitiveData> {
        val jointIdx = CanonicalRigNames.DEFORMING_BONES.withIndex().associate { it.value to it.index }
        val body = SkinnedMeshAccumulator(materialIndex = 0)
        val joint = SkinnedMeshAccumulator(materialIndex = 1)
        val accent = SkinnedMeshAccumulator(materialIndex = 2)

        fun pt(name: String): Vec3f = restWorld[name]!!
        fun j(name: String): Int = jointIdx[name]!!

        // Torso & Head (Mat_Body)
        body.addTaperedSegment(pt(CanonicalRigNames.HIPS), pt(CanonicalRigNames.SPINE), 0.115f, 0.095f, j(CanonicalRigNames.HIPS), 12)
        body.addTaperedSegment(pt(CanonicalRigNames.SPINE), pt(CanonicalRigNames.CHEST), 0.095f, 0.135f, j(CanonicalRigNames.SPINE), 12)
        body.addTaperedSegment(pt(CanonicalRigNames.CHEST), pt(CanonicalRigNames.NECK), 0.048f, 0.042f, j(CanonicalRigNames.CHEST), 8)
        body.addSphere(pt(CanonicalRigNames.HEAD), 0.105f, j(CanonicalRigNames.HEAD), rings = 8, sectors = 12)

        // Visor accent on front (+Z) of Head (Mat_Joint)
        joint.addTaperedSegment(
            pt(CanonicalRigNames.HEAD) + Vec3f(-0.055f, 0.01f, 0.092f),
            pt(CanonicalRigNames.HEAD) + Vec3f(0.055f, 0.01f, 0.092f),
            0.018f, 0.018f, j(CanonicalRigNames.HEAD), 6
        )

        // Waist belt trim (Mat_Accent — dynamically tinted by LocalModeAccent at runtime!)
        accent.addTaperedSegment(
            pt(CanonicalRigNames.HIPS) + Vec3f(0f, 0.03f, 0f),
            pt(CanonicalRigNames.HIPS) + Vec3f(0f, 0.07f, 0f),
            0.118f, 0.112f, j(CanonicalRigNames.HIPS), 12
        )

        // Legs & Feet
        for ((up, lo, ft, to) in listOf(
            listOf(CanonicalRigNames.UPPER_LEG_L, CanonicalRigNames.LOWER_LEG_L, CanonicalRigNames.FOOT_L, CanonicalRigNames.TOES_L),
            listOf(CanonicalRigNames.UPPER_LEG_R, CanonicalRigNames.LOWER_LEG_R, CanonicalRigNames.FOOT_R, CanonicalRigNames.TOES_R)
        )) {
            body.addTaperedSegment(pt(up), pt(lo), 0.072f, 0.048f, j(up), 10)
            body.addTaperedSegment(pt(lo), pt(ft), 0.046f, 0.032f, j(lo), 10)
            body.addTaperedSegment(pt(ft), pt(to), 0.038f, 0.028f, j(ft), 8)
            joint.addSphere(pt(up), 0.058f, j(up), 5, 8)
            joint.addSphere(pt(lo), 0.046f, j(lo), 5, 8)
            joint.addSphere(pt(ft), 0.034f, j(ft), 5, 8)
        }

        // Clavicles, Arms & Hands
        for ((sh, ua, la, ha) in listOf(
            listOf(CanonicalRigNames.SHOULDER_L, CanonicalRigNames.UPPER_ARM_L, CanonicalRigNames.LOWER_ARM_L, CanonicalRigNames.HAND_L),
            listOf(CanonicalRigNames.SHOULDER_R, CanonicalRigNames.UPPER_ARM_R, CanonicalRigNames.LOWER_ARM_R, CanonicalRigNames.HAND_R)
        )) {
            body.addTaperedSegment(pt(sh), pt(ua), 0.046f, 0.046f, j(sh), 8)
            body.addTaperedSegment(pt(ua), pt(la), 0.044f, 0.032f, j(ua), 10)
            body.addTaperedSegment(pt(la), pt(ha), 0.031f, 0.024f, j(la), 8)
            body.addSphere(pt(ha), 0.032f, j(ha), 5, 8)
            joint.addSphere(pt(ua), 0.048f, j(ua), 5, 8)
            joint.addSphere(pt(la), 0.034f, j(la), 5, 8)
            // Wrist cuff accent
            val wristDir = (pt(la) - pt(ha)).normalized()
            accent.addTaperedSegment(pt(ha) + wristDir * 0.02f, pt(ha) + wristDir * 0.05f, 0.028f, 0.028f, j(la), 8)
        }

        return listOf(body.build(), joint.build(), accent.build())
    }

    /** Builds a simple lit dark studio floor disc `.glb` (avoids needing custom `matc` shadow-catcher material). */
    fun writeStudioFloorGlb(): ByteArray {
        val sides = 32
        val radius = 2.6f
        val pos = FloatArray((sides + 1) * 3)
        val norm = FloatArray((sides + 1) * 3)
        val idx = ShortArray(sides * 3)
        pos[0] = 0f; pos[1] = 0f; pos[2] = 0f
        norm[0] = 0f; norm[1] = 1f; norm[2] = 0f
        val step = (2.0 * PI / sides).toFloat()
        for (i in 0 until sides) {
            val ang = i * step
            val v = i + 1
            pos[v * 3] = cos(ang) * radius
            pos[v * 3 + 1] = 0f
            pos[v * 3 + 2] = sin(ang) * radius
            norm[v * 3] = 0f
            norm[v * 3 + 1] = 1f
            norm[v * 3 + 2] = 0f
            idx[i * 3] = 0
            idx[i * 3 + 1] = ((i + 1) % sides + 1).toShort()
            idx[i * 3 + 2] = (i + 1).toShort()
        }
        return writeStaticPropGlb(
            name = "StudioFloor",
            primitives = listOf(MeshPrimitiveData(pos, norm, idx, materialIndex = 0)),
            materials = listOf(
                PbrMaterialSpec("Mat_Floor", floatArrayOf(0.012f, 0.016f, 0.022f, 1f), 0f, 0.92f)
            )
        )
    }

    /** Builds a clean low-poly kettlebell `.glb` centered on handle grip (0,0,0), bell hanging along -Y. */
    fun writeKettlebellGlb(): ByteArray {
        val body = SkinnedMeshAccumulator(0)
        val accent = SkinnedMeshAccumulator(1)
        body.addSphere(Vec3f(0f, -0.16f, 0f), 0.095f, 0, rings = 7, sectors = 12)
        // Handle arch
        body.addTaperedSegment(Vec3f(-0.075f, 0f, 0f), Vec3f(0.075f, 0f, 0f), 0.016f, 0.016f, 0, 8)
        body.addTaperedSegment(Vec3f(-0.075f, 0f, 0f), Vec3f(-0.065f, -0.095f, 0f), 0.015f, 0.017f, 0, 8)
        body.addTaperedSegment(Vec3f(0.075f, 0f, 0f), Vec3f(0.065f, -0.095f, 0f), 0.015f, 0.017f, 0, 8)
        accent.addTaperedSegment(Vec3f(-0.068f, -0.068f, 0f), Vec3f(-0.064f, -0.088f, 0f), 0.019f, 0.019f, 0, 8)
        accent.addTaperedSegment(Vec3f(0.068f, -0.068f, 0f), Vec3f(0.064f, -0.088f, 0f), 0.019f, 0.019f, 0, 8)
        val p0 = body.build().copy(joints = null, weights = null)
        val p1 = accent.build().copy(joints = null, weights = null)
        return writeStaticPropGlb(
            name = "Kettlebell",
            primitives = listOf(p0, p1),
            materials = listOf(
                PbrMaterialSpec("Mat_Kettlebell", floatArrayOf(0.06f, 0.08f, 0.11f, 1f), 0f, 0.55f),
                PbrMaterialSpec(CanonicalRigNames.MAT_ACCENT, floatArrayOf(1f, 1f, 1f, 1f), 0f, 0.45f)
            )
        )
    }

    /** Builds an Olympic barbell `.glb` centered on shaft origin, aligned along ±X. */
    fun writeBarbellGlb(): ByteArray {
        val shaft = SkinnedMeshAccumulator(0)
        val plates = SkinnedMeshAccumulator(1)
        val accent = SkinnedMeshAccumulator(2)
        shaft.addTaperedSegment(Vec3f(-0.72f, 0f, 0f), Vec3f(0.72f, 0f, 0f), 0.015f, 0.015f, 0, 10)
        plates.addTaperedSegment(Vec3f(-0.52f, 0f, 0f), Vec3f(-0.46f, 0f, 0f), 0.225f, 0.225f, 0, 18)
        plates.addTaperedSegment(Vec3f(0.46f, 0f, 0f), Vec3f(0.52f, 0f, 0f), 0.225f, 0.225f, 0, 18)
        accent.addTaperedSegment(Vec3f(-0.525f, 0f, 0f), Vec3f(-0.518f, 0f, 0f), 0.14f, 0.14f, 0, 14)
        accent.addTaperedSegment(Vec3f(0.518f, 0f, 0f), Vec3f(0.525f, 0f, 0f), 0.14f, 0.14f, 0, 14)
        return writeStaticPropGlb(
            name = "Barbell",
            primitives = listOf(
                shaft.build().copy(joints = null, weights = null),
                plates.build().copy(joints = null, weights = null),
                accent.build().copy(joints = null, weights = null)
            ),
            materials = listOf(
                PbrMaterialSpec("Mat_BarShaft", floatArrayOf(0.45f, 0.50f, 0.58f, 1f), 0f, 0.40f),
                PbrMaterialSpec("Mat_BumperPlate", floatArrayOf(0.05f, 0.06f, 0.08f, 1f), 0f, 0.65f),
                PbrMaterialSpec(CanonicalRigNames.MAT_ACCENT, floatArrayOf(1f, 1f, 1f, 1f), 0f, 0.45f)
            )
        )
    }

    /** Builds a hex dumbbell `.glb` centered on handle origin, aligned along ±X. */
    fun writeDumbbellGlb(): ByteArray {
        val handle = SkinnedMeshAccumulator(0)
        val heads = SkinnedMeshAccumulator(1)
        handle.addTaperedSegment(Vec3f(-0.06f, 0f, 0f), Vec3f(0.06f, 0f, 0f), 0.015f, 0.015f, 0, 8)
        heads.addTaperedSegment(Vec3f(-0.14f, 0f, 0f), Vec3f(-0.06f, 0f, 0f), 0.072f, 0.072f, 0, 6)
        heads.addTaperedSegment(Vec3f(0.06f, 0f, 0f), Vec3f(0.14f, 0f, 0f), 0.072f, 0.072f, 0, 6)
        return writeStaticPropGlb(
            name = "Dumbbell",
            primitives = listOf(
                handle.build().copy(joints = null, weights = null),
                heads.build().copy(joints = null, weights = null)
            ),
            materials = listOf(
                PbrMaterialSpec("Mat_Handle", floatArrayOf(0.45f, 0.50f, 0.58f, 1f), 0f, 0.42f),
                PbrMaterialSpec("Mat_Rubber", floatArrayOf(0.06f, 0.07f, 0.10f, 1f), 0f, 0.68f)
            )
        )
    }

    /** Builds a medicine ball `.glb` centered on origin (radius 0.145m). */
    fun writeMedBallGlb(): ByteArray {
        val shell = SkinnedMeshAccumulator(0)
        val band = SkinnedMeshAccumulator(1)
        shell.addSphere(Vec3f(0f, 0f, 0f), 0.145f, 0, rings = 8, sectors = 14)
        band.addTaperedSegment(Vec3f(0f, -0.015f, 0f), Vec3f(0f, 0.015f, 0f), 0.148f, 0.148f, 0, 14)
        return writeStaticPropGlb(
            name = "MedBall",
            primitives = listOf(
                shell.build().copy(joints = null, weights = null),
                band.build().copy(joints = null, weights = null)
            ),
            materials = listOf(
                PbrMaterialSpec("Mat_MedBall", floatArrayOf(0.07f, 0.09f, 0.13f, 1f), 0f, 0.68f),
                PbrMaterialSpec(CanonicalRigNames.MAT_ACCENT, floatArrayOf(1f, 1f, 1f, 1f), 0f, 0.45f)
            )
        )
    }

    /** Builds a gymnastic ring `.glb` centered on ring origin (radius 0.095m). */
    fun writeRingGlb(): ByteArray {
        val ring = SkinnedMeshAccumulator(0)
        val segs = 14
        val r = 0.095f
        val step = (2.0 * PI / segs).toFloat()
        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = ((i + 1) % segs) * step
            ring.addTaperedSegment(
                Vec3f(0f, cos(a0) * r, sin(a0) * r),
                Vec3f(0f, cos(a1) * r, sin(a1) * r),
                0.015f, 0.015f, 0, 6
            )
        }
        return writeStaticPropGlb(
            name = "GymRing",
            primitives = listOf(ring.build().copy(joints = null, weights = null)),
            materials = listOf(
                PbrMaterialSpec(CanonicalRigNames.MAT_ACCENT, floatArrayOf(1f, 1f, 1f, 1f), 0f, 0.48f)
            )
        )
    }

    /** Unit 1x1x1m box (y in [0, 1]) scaled & positioned via ManifestPropBinding.staticScale/staticPosition. */
    fun writeUnitBoxGlb(name: String = "UnitBox", topAccent: Boolean = false): ByteArray {
        val hw = 0.5f; val hd = 0.5f
        val pos = floatArrayOf(
            // Front (+Z)
            -hw, 0f, hd,  hw, 0f, hd,  hw, 1f, hd, -hw, 1f, hd,
            // Back (-Z)
            hw, 0f, -hd, -hw, 0f, -hd, -hw, 1f, -hd, hw, 1f, -hd,
            // Left (+X)
            hw, 0f, hd,   hw, 0f, -hd, hw, 1f, -hd,  hw, 1f, hd,
            // Right (-X)
            -hw, 0f, -hd, -hw, 0f, hd, -hw, 1f, hd, -hw, 1f, -hd,
            // Top (+Y)
            -hw, 1f, hd,  hw, 1f, hd,  hw, 1f, -hd, -hw, 1f, -hd
        )
        val norm = floatArrayOf(
            0f, 0f, 1f,  0f, 0f, 1f,  0f, 0f, 1f,  0f, 0f, 1f,
            0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f,
            1f, 0f, 0f,  1f, 0f, 0f,  1f, 0f, 0f,  1f, 0f, 0f,
            -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f,
            0f, 1f, 0f,  0f, 1f, 0f,  0f, 1f, 0f,  0f, 1f, 0f
        )
        val sideIdx = shortArrayOf(
            0, 1, 2, 0, 2, 3,
            4, 5, 6, 4, 6, 7,
            8, 9, 10, 8, 10, 11,
            12, 13, 14, 12, 14, 15
        )
        val topIdx = shortArrayOf(16, 17, 18, 16, 18, 19)
        return writeStaticPropGlb(
            name = name,
            primitives = listOf(
                MeshPrimitiveData(pos, norm, sideIdx, materialIndex = 0),
                MeshPrimitiveData(pos, norm, topIdx, materialIndex = if (topAccent) 1 else 0)
            ),
            materials = listOf(
                PbrMaterialSpec("Mat_PropBody", floatArrayOf(0.08f, 0.10f, 0.14f, 1f), 0f, 0.72f),
                PbrMaterialSpec(CanonicalRigNames.MAT_ACCENT, floatArrayOf(1f, 1f, 1f, 1f), 0f, 0.50f)
            )
        )
    }

    /** Pull-up rig frame centered on x=0, z=0, bar at y=2.22m (scaled vertically if needed). */
    fun writePullupBarGlb(): ByteArray {
        val rig = SkinnedMeshAccumulator(0)
        val bar = SkinnedMeshAccumulator(1)
        val halfX = 0.56f
        val barY = 2.22f
        rig.addTaperedSegment(Vec3f(-halfX, 0f, 0f), Vec3f(-halfX, barY + 0.06f, 0f), 0.022f, 0.022f, 0, 8)
        rig.addTaperedSegment(Vec3f(halfX, 0f, 0f), Vec3f(halfX, barY + 0.06f, 0f), 0.022f, 0.022f, 0, 8)
        bar.addTaperedSegment(Vec3f(-halfX, barY, 0f), Vec3f(halfX, barY, 0f), 0.016f, 0.016f, 0, 10)
        return writeStaticPropGlb(
            name = "PullupBar",
            primitives = listOf(
                rig.build().copy(joints = null, weights = null),
                bar.build().copy(joints = null, weights = null)
            ),
            materials = listOf(
                PbrMaterialSpec("Mat_RigFrame", floatArrayOf(0.14f, 0.18f, 0.24f, 1f), 0f, 0.65f),
                PbrMaterialSpec("Mat_Bar", floatArrayOf(0.45f, 0.50f, 0.58f, 1f), 0f, 0.42f)
            )
        )
    }

    /** Parallel dip bars centered on x=0, z=0, height=1.25m, halfWidth=0.27m. */
    fun writeDipBarsGlb(): ByteArray {
        val rig = SkinnedMeshAccumulator(0)
        val h = 1.25f; val hw = 0.27f; val hz = 0.36f
        for (sx in listOf(-hw, hw)) {
            rig.addTaperedSegment(Vec3f(sx, h, -hz), Vec3f(sx, h, hz), 0.020f, 0.020f, 0, 8)
            rig.addTaperedSegment(Vec3f(sx, 0f, -hz + 0.06f), Vec3f(sx, h, -hz + 0.06f), 0.020f, 0.020f, 0, 8)
            rig.addTaperedSegment(Vec3f(sx, 0f, hz - 0.06f), Vec3f(sx, h, hz - 0.06f), 0.020f, 0.020f, 0, 8)
        }
        return writeStaticPropGlb(
            name = "DipBars",
            primitives = listOf(rig.build().copy(joints = null, weights = null)),
            materials = listOf(PbrMaterialSpec("Mat_RigFrame", floatArrayOf(0.22f, 0.28f, 0.36f, 1f), 0f, 0.58f))
        )
    }
}

/**
 * Independent pure-Kotlin glTF 2.0 `.glb` parser for FK parity & asset integrity verification.
 */
internal class ParsedGlb(
    val root: JsonObject,
    val bin: ByteArray
) {
    val nodes: JsonArray get() = root["nodes"]!!.jsonArray
    val materials: JsonArray get() = root["materials"]?.jsonArray ?: JsonArray(emptyList())
    val skins: JsonArray get() = root["skins"]?.jsonArray ?: JsonArray(emptyList())
    val animations: JsonArray get() = root["animations"]?.jsonArray ?: JsonArray(emptyList())
    val accessors: JsonArray get() = root["accessors"]!!.jsonArray
    val bufferViews: JsonArray get() = root["bufferViews"]!!.jsonArray

    fun readFloatAccessor(accessorIndex: Int): FloatArray {
        val acc = accessors[accessorIndex].jsonObject
        val bv = bufferViews[acc["bufferView"]!!.jsonPrimitive.int].jsonObject
        val byteOffset = (bv["byteOffset"]?.jsonPrimitive?.int ?: 0) +
            (acc["byteOffset"]?.jsonPrimitive?.int ?: 0)
        val count = acc["count"]!!.jsonPrimitive.int
        val compCount = when (val type = acc["type"]!!.jsonPrimitive.content) {
            "SCALAR" -> 1
            "VEC2" -> 2
            "VEC3" -> 3
            "VEC4" -> 4
            "MAT4" -> 16
            else -> error("Unsupported accessor type $type")
        }
        val out = FloatArray(count * compCount)
        val bb = ByteBuffer.wrap(bin, byteOffset, out.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in out.indices) out[i] = bb.float
        return out
    }

    companion object {
        fun parse(bytes: ByteArray): ParsedGlb {
            require(bytes.size >= 28) { "GLB too small (${bytes.size} bytes)" }
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val magic = bb.int
            val version = bb.int
            val length = bb.int
            require(magic == GltfBinaryWriter.GLB_MAGIC) { "Invalid GLB magic: 0x${magic.toString(16)}" }
            require(version == GltfBinaryWriter.GLB_VERSION) { "Unsupported GLB version: $version" }
            require(length == bytes.size) { "GLB header length $length != actual ${bytes.size}" }

            val jsonLen = bb.int
            val jsonType = bb.int
            require(jsonType == GltfBinaryWriter.CHUNK_JSON) { "First chunk is not JSON" }
            val jsonBytes = ByteArray(jsonLen)
            bb.get(jsonBytes)
            val jsonStr = String(jsonBytes, StandardCharsets.UTF_8).trimEnd('\u0000', ' ')
            val root = Json.parseToJsonElement(jsonStr).jsonObject

            val binLen = bb.int
            val binType = bb.int
            require(binType == GltfBinaryWriter.CHUNK_BIN) { "Second chunk is not BIN" }
            val binBytes = ByteArray(binLen)
            bb.get(binBytes)
            return ParsedGlb(root, binBytes)
        }
    }
}
