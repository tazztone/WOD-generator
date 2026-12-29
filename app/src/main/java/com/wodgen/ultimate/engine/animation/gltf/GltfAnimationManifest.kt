package com.wodgen.ultimate.engine.animation.gltf

import com.wodgen.ultimate.engine.animation.FormGuide
import com.wodgen.ultimate.engine.animation.MotionPathTarget
import com.wodgen.ultimate.engine.animation.OrbitCameraMath
import com.wodgen.ultimate.engine.animation.PhaseKey
import kotlinx.serialization.Serializable

/**
 * Source-of-truth provenance for a glTF exercise animation clip.
 * Once a clip is edited in Blender, its provenance flips to [AUTHORED] and the Kotlin
 * bootstrap exporter refuses to overwrite it.
 */
@Serializable
enum class ClipProvenance {
    BOOTSTRAP,
    AUTHORED
}

/**
 * Pure-Kotlin serializable 3D vector (meters or degrees depending on field).
 */
@Serializable
data class Vec3Data(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
)

/**
 * Phase window exported into manifest.json (from legacy specs or Blender `PHASE:` markers).
 * Covers [startT, endT) in normalized cycle space [0, 1).
 */
@Serializable
data class ManifestPhaseWindow(
    val startT: Float,
    val endT: Float,
    val phaseKey: PhaseKey,
    val inspectT: Float,
    val cueIndex: Int? = null
)

/**
 * Runtime prop binding for a glTF clip.
 * - Animated/held props set [attachNode] to one of [CanonicalRigNames.PROP_NODES].
 * - Static studio props (bench, box, wall, rig, floor) leave [attachNode] null and
 *   provide world-space [staticPosition] / [staticRotationDeg] / [staticScale].
 */
@Serializable
data class ManifestPropBinding(
    val assetPath: String,
    val attachNode: String? = null,
    val staticPosition: Vec3Data? = null,
    val staticRotationDeg: Vec3Data? = null,
    val staticScale: Vec3Data? = null
)

/**
 * Runtime metadata for one exercise clip packed into an `assets/animations/packs/<pack>.glb` file.
 */
@Serializable
data class GltfClipEntry(
    val exerciseId: String,
    val provenance: ClipProvenance = ClipProvenance.BOOTSTRAP,
    val packAssetPath: String,
    val clipName: String = exerciseId,
    val durationSec: Float,
    val teachingFrameT: Float,
    val defaultYawDeg: Float = 26f,
    val target: Vec3Data = Vec3Data(0f, 0.90f, 0f),
    val cameraDist: Float = 4.2f,
    val formGuide: FormGuide = FormGuide.NONE,
    val motionPathTarget: MotionPathTarget = MotionPathTarget.NONE,
    val phases: List<ManifestPhaseWindow> = emptyList(),
    val props: List<ManifestPropBinding> = emptyList()
) {
    fun resolvePhaseIndex(t: Float): Int {
        if (phases.isEmpty()) return 0
        val w = OrbitCameraMath.wrapUnit(t)
        for (i in phases.indices) {
            val p = phases[i]
            if (w >= p.startT && w < p.endT) return i
        }
        return phases.lastIndex
    }

    fun nextPhaseInspectT(currentPhaseIndex: Int): Float {
        if (phases.isEmpty()) return teachingFrameT
        val safeIdx = currentPhaseIndex.coerceIn(0, phases.lastIndex)
        val currentKey = phases[safeIdx].phaseKey
        val n = phases.size
        for (step in 1..n) {
            val idx = (safeIdx + step) % n
            if (phases[idx].phaseKey != currentKey) return phases[idx].inspectT
        }
        return phases[(safeIdx + 1) % n].inspectT
    }

    fun inspectTForCue(cueIndex: Int): Float? =
        phases.lastOrNull { it.cueIndex == cueIndex }?.inspectT
}

/**
 * Root runtime manifest committed at `app/src/main/assets/animations/manifest.json`.
 */
@Serializable
data class AnimationManifest(
    val version: Int = CURRENT_VERSION,
    val rigVersion: Int = CanonicalRigNames.RIG_VERSION,
    val clips: Map<String, GltfClipEntry> = emptyMap()
) {
    companion object {
        const val CURRENT_VERSION: Int = 1
    }
}

/**
 * Canonical node, bone, prop, material, and marker identifiers matching
 * `docs/ANIMATION_RIG_CONTRACT.md`.
 */
object CanonicalRigNames {
    const val RIG_VERSION: Int = 1
    const val RIG_ROOT: String = "RigRoot"

    // 21 deforming humanoid bones
    const val HIPS: String = "Hips"
    const val SPINE: String = "Spine"
    const val CHEST: String = "Chest"
    const val NECK: String = "Neck"
    const val HEAD: String = "Head"

    const val UPPER_LEG_L: String = "UpperLeg_L"
    const val LOWER_LEG_L: String = "LowerLeg_L"
    const val FOOT_L: String = "Foot_L"
    const val TOES_L: String = "Toes_L"

    const val UPPER_LEG_R: String = "UpperLeg_R"
    const val LOWER_LEG_R: String = "LowerLeg_R"
    const val FOOT_R: String = "Foot_R"
    const val TOES_R: String = "Toes_R"

    const val SHOULDER_L: String = "Shoulder_L"
    const val UPPER_ARM_L: String = "UpperArm_L"
    const val LOWER_ARM_L: String = "LowerArm_L"
    const val HAND_L: String = "Hand_L"

    const val SHOULDER_R: String = "Shoulder_R"
    const val UPPER_ARM_R: String = "UpperArm_R"
    const val LOWER_ARM_R: String = "LowerArm_R"
    const val HAND_R: String = "Hand_R"

    val DEFORMING_BONES: List<String> = listOf(
        HIPS, SPINE, CHEST, NECK, HEAD,
        UPPER_LEG_L, LOWER_LEG_L, FOOT_L, TOES_L,
        UPPER_LEG_R, LOWER_LEG_R, FOOT_R, TOES_R,
        SHOULDER_L, UPPER_ARM_L, LOWER_ARM_L, HAND_L,
        SHOULDER_R, UPPER_ARM_R, LOWER_ARM_R, HAND_R
    )

    val BONE_PARENTS: Map<String, String> = mapOf(
        HIPS to RIG_ROOT,
        SPINE to HIPS,
        CHEST to SPINE,
        NECK to CHEST,
        HEAD to NECK,
        UPPER_LEG_L to HIPS,
        LOWER_LEG_L to UPPER_LEG_L,
        FOOT_L to LOWER_LEG_L,
        TOES_L to FOOT_L,
        UPPER_LEG_R to HIPS,
        LOWER_LEG_R to UPPER_LEG_R,
        FOOT_R to LOWER_LEG_R,
        TOES_R to FOOT_R,
        SHOULDER_L to CHEST,
        UPPER_ARM_L to SHOULDER_L,
        LOWER_ARM_L to UPPER_ARM_L,
        HAND_L to LOWER_ARM_L,
        SHOULDER_R to CHEST,
        UPPER_ARM_R to SHOULDER_R,
        LOWER_ARM_R to UPPER_ARM_R,
        HAND_R to LOWER_ARM_R
    )

    /**
     * Exact A-pose local rest-pose offsets `[dx, dy, dz]` in glTF native meters
     * (`+Y` up, `+Z` forward, `+X` athlete's left), derived from `Skeleton` defaults.
     */
    val REST_LOCAL_OFFSETS: Map<String, Vec3Data> = mapOf(
        HIPS to Vec3Data(0f, 0.950f, 0f),
        SPINE to Vec3Data(0f, 0.250f, 0f),
        CHEST to Vec3Data(0f, 0.270f, 0f),
        NECK to Vec3Data(0f, 0.100f, 0f),
        HEAD to Vec3Data(0f, 0.110f, 0f),
        UPPER_LEG_L to Vec3Data(0.105f, 0f, 0f),
        LOWER_LEG_L to Vec3Data(0f, -0.440f, 0f),
        FOOT_L to Vec3Data(0f, -0.430f, 0f),
        TOES_L to Vec3Data(0f, -0.080f, 0.170f),
        UPPER_LEG_R to Vec3Data(-0.105f, 0f, 0f),
        LOWER_LEG_R to Vec3Data(0f, -0.440f, 0f),
        FOOT_R to Vec3Data(0f, -0.430f, 0f),
        TOES_R to Vec3Data(0f, -0.080f, 0.170f),
        SHOULDER_L to Vec3Data(0.055f, 0f, 0f),
        UPPER_ARM_L to Vec3Data(0.130f, 0f, 0f),
        LOWER_ARM_L to Vec3Data(0.245746f, -0.172073f, 0f),
        HAND_L to Vec3Data(0.229363f, -0.160601f, 0f),
        SHOULDER_R to Vec3Data(-0.055f, 0f, 0f),
        UPPER_ARM_R to Vec3Data(-0.130f, 0f, 0f),
        LOWER_ARM_R to Vec3Data(-0.245746f, -0.172073f, 0f),
        HAND_R to Vec3Data(-0.229363f, -0.160601f, 0f)
    )

    // 6 non-deforming prop attachment nodes (direct children of RigRoot)
    const val PROP_BARBELL: String = "Prop_Barbell"
    const val PROP_HAND_R: String = "Prop_Hand_R"
    const val PROP_HAND_L: String = "Prop_Hand_L"
    const val PROP_FREE: String = "Prop_Free"
    const val PROP_RING_R: String = "Prop_Ring_R"
    const val PROP_RING_L: String = "Prop_Ring_L"

    val PROP_NODES: List<String> = listOf(
        PROP_BARBELL,
        PROP_HAND_R,
        PROP_HAND_L,
        PROP_FREE,
        PROP_RING_R,
        PROP_RING_L
    )

    /** Only [HIPS] and [PROP_NODES] may carry glTF translation animation channels. */
    val TRANSLATION_ALLOWED_NODES: Set<String> = buildSet {
        add(HIPS)
        addAll(PROP_NODES)
    }

    // 3 base mannequin PBR materials + 14 anatomical muscle-zone heatmap materials (all metallicFactor = 0.0)
    const val MAT_BODY: String = "Mat_Body"
    const val MAT_JOINT: String = "Mat_Joint"
    const val MAT_ACCENT: String = "Mat_Accent"
    const val MUSCLE_MATERIAL_PREFIX: String = "Mat_Muscle_"

    val MUSCLE_KEYS: List<String> = listOf(
        "chest",
        "shoulders",
        "rear_delts",
        "traps",
        "upper_back",
        "lats",
        "biceps",
        "triceps",
        "forearms",
        "core",
        "glutes",
        "quads",
        "hamstrings",
        "calves"
    )

    fun muscleMaterialName(muscleKey: String): String = "$MUSCLE_MATERIAL_PREFIX$muscleKey"

    val MATERIALS: List<String> = buildList {
        add(MAT_BODY)
        add(MAT_JOINT)
        add(MAT_ACCENT)
        MUSCLE_KEYS.forEach { add(muscleMaterialName(it)) }
    }

    // Blender timeline marker conventions
    const val MARKER_PHASE_PREFIX: String = "PHASE:"
    const val MARKER_TEACHING_FRAME: String = "TEACHING_FRAME"
}
