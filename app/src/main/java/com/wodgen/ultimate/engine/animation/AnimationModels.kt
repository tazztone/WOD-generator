package com.wodgen.ultimate.engine.animation

/**
 * Pure-Kotlin world-space 2D vector (meters, right-handed Y-UP).
 * Floor is at y = 0f. Positive x is forward.
 */
data class Vec2(val x: Float = 0f, val y: Float = 0f)

/**
 * Mutable 2D vector used strictly inside the zero-allocation draw buffer.
 */
class MutableVec2(var x: Float = 0f, var y: Float = 0f) {
    fun set(x: Float, y: Float) {
        this.x = x
        this.y = y
    }

    fun copyFrom(other: Vec2) {
        x = other.x
        y = other.y
    }

    fun toVec2(): Vec2 = Vec2(x, y)
}

/**
 * Pure-Kotlin world-space 3D vector (meters, right-handed Y-UP, +Z toward right/near side).
 */
data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

/**
 * Mutable 3D vector used strictly inside the zero-allocation 3D pose & projection buffers.
 */
class MutableVec3(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f) {
    fun set(x: Float, y: Float, z: Float) {
        this.x = x
        this.y = y
        this.z = z
    }

    fun toVec3(): Vec3 = Vec3(x, y, z)
}

/**
 * Per-exercise bilateral widths & default 3D camera yaw (meters / degrees).
 * Makes rotating to 3/4 and Front views teach real stance width, knee tracking, grip width, and elbow flare.
 */
data class LateralProfile(
    val hipHalfWidth: Float = 0.105f,
    val shoulderHalfWidth: Float = 0.185f,
    val stanceHalfWidth: Float = 0.145f,
    val kneeOutZ: Float = 0.025f,
    val toeOutZ: Float = 0.02f,
    val gripHalfWidth: Float = 0.21f,
    val elbowFlareZ: Float = 0.04f,
    val defaultYawDeg: Float = 26f
)

/**
 * World-space camera viewport fitted with a single uniform scale factor.
 */
data class WorldRect(
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
) {
    val width: Float get() = maxX - minX
    val height: Float get() = maxY - minY
}

/**
 * Fixed anatomical bone lengths in meters (~1.75 m adult athlete).
 * Interpolating angles over these lengths prevents limb stretching.
 */
data class Skeleton(
    val thigh: Float = 0.44f,
    val shin: Float = 0.43f,
    val ankleHeight: Float = 0.08f,
    val heelBack: Float = 0.08f,
    val toeForward: Float = 0.17f,
    val lowerSpine: Float = 0.25f,
    val upperSpine: Float = 0.27f,
    val neck: Float = 0.10f,
    val headOffset: Float = 0.11f,
    val headRadius: Float = 0.105f,
    val upperArm: Float = 0.30f,
    val forearm: Float = 0.28f
)

enum class SegmentEasing {
    LINEAR,
    EASE_IN_OUT,
    EASE_IN,
    EASE_OUT,
    HOLD,
    /** Decelerating launch arc (monotonic 0->1; pair with EASE_IN for gravity descent). */
    BALLISTIC
}

enum class Contact {
    FEET_FLAT,
    HEELS_PINNED,
    TOES_PINNED,
    HANDS_PINNED,
    RINGS_GRIP,
    BAR_GRIP,
    BAR_ON_FLOOR
}

enum class AnchorMode {
    /**
     * Ankles stay pinned at (anchorX, ankleHeight); legs are solved via FK angles
     * from ankle -> knee -> hip so bone lengths are exact and feet never slide.
     */
    FEET_PINNED_FK,

    /**
     * Heels stay pinned at (anchorX, 0f); rigid leg+torso body pivots around ankle
     * along plankAngle, and arms solve 2-bone IK to the constant-length ring prop.
     */
    HEEL_PIVOT_RING_IK,

    /**
     * Toes stay pinned at (anchorX, 0f); rigid prone plank pivots around forefoot,
     * and arms solve 2-bone IK to floor hands pinned at (handAnchorX, 0.02f).
     */
    TOE_PIVOT_HANDS_IK,

    /**
     * Hands stay locked to fixed overhead PullupBar via 2-bone arm IK while shoulder
     * drives vertical ascent/descent at (anchorX, anchorY) and torso/legs hang cleanly below.
     */
    OVERHEAD_BAR_HANG_IK,

    /**
     * Pelvis stays anchored on the floor at (anchorX, anchorY) ahead of an AbMat while
     * bent legs ground the feet and the multi-segment spine curls from supine to upright.
     */
    SEATED_HIP_ANCHOR
}

/**
 * Phase-triggered canvas telemetry overlay for teaching movement standards.
 */
enum class FormGuide {
    NONE,
    /** Horizontal knee-height parallel reference line during squat BOTTOM. */
    SQUAT_DEPTH_LINE,
    /** Rigid ankle-to-shoulder plank alignment guide during ring row / push-up active phases. */
    PLANK_ALIGNMENT,
    /** Vertical midfoot plumb line for barbell deadlift / hinge bar-path tracking. */
    BAR_PATH_LINE,
    /** Horizontal chin-clearance bar line highlighted at pull-up peak. */
    CHIN_OVER_BAR
}

/**
 * Joint sampled into a static faint motion-path arc behind the athlete.
 */
enum class MotionPathTarget {
    NONE,
    HIP,
    CHEST,
    HAND,
    FOOT
}

/**
 * Where a Barbell rests relative to the athlete in side profile.
 */
enum class BarbellMount {
    /** Centered directly in the athlete's hands (deadlift, rows, overhead squat). */
    HANDS,
    /** Seated on the front deltoids / clavicle rack (front squat). */
    FRONT_RACK,
    /** Seated on the upper traps behind the neck (back squat, good morning). */
    BACK_RACK
}

enum class DumbbellOrientation {
    /** Handle aligned front-to-back along world X (deadlift, rows, front-rack dumbbells). */
    INLINE_X,
    /** Handle aligned laterally along world Z (overhead presses, thrusters, chest-held situp). */
    LATERAL_Z,
    /** Dumbbell held vertically by one head along world Y (goblet squat). */
    VERTICAL_GOBLET
}

sealed interface EquipmentProp {
    data object None : EquipmentProp

    /**
     * Overhead gymnastic rings hanging from a fixed anchor with constant strap length.
     * [strapLength] measures from [anchor] to ring center; hand grips the bottom rim
     * at distance (strapLength + ringRadius) along the taut strap vector.
     */
    data class Rings(
        val anchor: Vec2,
        val strapLength: Float,
        val ringRadius: Float = 0.095f,
        val rigBeamY: Float = anchor.y + 0.06f
    ) : EquipmentProp

    data class Barbell(
        val plateRadius: Float = 0.225f,
        val mount: BarbellMount = BarbellMount.HANDS
    ) : EquipmentProp

    data class Dumbbell(
        val headRadius: Float = 0.072f,
        val handleHalfLen: Float = 0.055f,
        val orientation: DumbbellOrientation = DumbbellOrientation.INLINE_X
    ) : EquipmentProp

    data class PullupBar(
        val anchor: Vec2,
        val rigBeamY: Float = anchor.y + 0.06f
    ) : EquipmentProp

    data class PlyoBox(
        val x: Float,
        val width: Float,
        val height: Float,
        val depth: Float = 0.56f
    ) : EquipmentProp

    data class AbMat(val x: Float, val width: Float = 0.34f, val height: Float = 0.075f) : EquipmentProp

    data class Kettlebell(
        val bodyRadius: Float = 0.095f,
        val handleHeight: Float = 0.095f
    ) : EquipmentProp
}

/**
 * Pre-sampled motion-path points plus turnaround peak metadata for directional cues.
 */
data class MotionPathData(
    val points: List<Vec2> = emptyList(),
    /** Index of the peak excursion along the primary axis (e.g., squat bottom, pull peak). */
    val peakIndex: Int = -1,
    /** Normalized unit direction vector approaching [peakIndex] in world space (Y-UP). */
    val approachDir: Vec2 = Vec2()
)

/**
 * Angles in degrees, right-handed world space (0 = +X right, 90 = +Y up, -90 = -Y down)
 * for primary root segments, and relative bends where noted.
 */
data class PoseAngles(
    /** Primary anchor X position (meters): floor foot/hip X, or shoulder X in OVERHEAD_BAR_HANG_IK. */
    val anchorX: Float = 0f,
    /** Optional vertical anchor Y (meters): shoulder height in OVERHEAD_BAR_HANG_IK, or hip height in SEATED_HIP_ANCHOR. */
    val anchorY: Float = 0f,
    /** Optional pinned floor hand X (meters) in TOE_PIVOT_HANDS_IK. */
    val handAnchorX: Float = 0f,
    /**
     * For FEET_PINNED_FK / OVERHEAD_BAR_HANG_IK: shin angle from ankle -> knee (90 = vertical up).
     * For HEEL_PIVOT_RING_IK / TOE_PIVOT_HANDS_IK: full body plank angle from ankle -> knee -> hip.
     * For SEATED_HIP_ANCHOR: shin angle from knee -> ankle (negative = downward toward floor).
     */
    val shinAngle: Float,
    /**
     * Knee angle relative to shin (0 = straight leg, positive = knee bends thigh CCW, negative = CW).
     * For SEATED_HIP_ANCHOR: world thigh angle from hip -> knee.
     */
    val thighRelAngle: Float = 0f,
    /** Lower spine world angle from hip -> midSpine (90 = vertical upright). */
    val lumbarAngle: Float,
    /** Upper spine angle relative to lower spine (0 = neutral straight back, positive = arch/extend back CCW, negative = flex/round forward CW). */
    val thoracicRelAngle: Float = 0f,
    /** Neck angle relative to upper spine (0 = aligned neutral neck). */
    val neckRelAngle: Float = 0f,
    /** Near upper-arm world angle from shoulder -> elbow (-90 = hanging straight down, 0 = straight forward). */
    val shoulderAngle: Float = -90f,
    /** Near forearm angle relative to upper arm (0 = straight arm). */
    val elbowRelAngle: Float = 0f,
    /** Far upper-arm world angle override (if null, mirrors near side with slight depth offset). */
    val farShoulderAngle: Float? = null,
    /** Far forearm relative angle override. */
    val farElbowRelAngle: Float? = null,
    /** Foot angle in degrees relative to horizontal floor (0 = flat foot). */
    val footAngle: Float = 0f,
    /** Ring strap swing angle in degrees relative to straight down (0 = plumb vertical, negative = tilted left). */
    val propSwingAngle: Float = 0f,
    /** 2-bone IK bend direction for arms (+1 CCW, -1 CW). Used in ring/floor/bar IK modes. */
    val armBendDir: Float = -1f
)

data class Keyframe(
    val t: Float,
    val pose: PoseAngles,
    val easing: SegmentEasing = SegmentEasing.EASE_IN_OUT,
    val contacts: Set<Contact> = emptySet()
)

enum class PhaseKey {
    SET,
    DESCEND,
    BOTTOM,
    DRIVE_UP,
    PULL,
    SQUEEZE,
    LOWER,
    PUSH,
    LOCKOUT,
    CURL_UP,
    REACH,
    LOAD,
    JUMP,
    LAND,
    STEP_DOWN
}

/**
 * Phase window decoupled from pose keyframes so labels, cue sync, and inspection stops can be tuned independently.
 * Covers [startT, endT) in normalized cycle space [0, 1).
 */
data class PhaseWindow(
    val startT: Float,
    val endT: Float,
    val phaseKey: PhaseKey,
    val inspectT: Float,
    /** 0-based index into ExerciseGuideEntry.cues highlighted during this phase. */
    val cueIndex: Int? = null
)

data class ExerciseAnimationSpec(
    val exerciseId: String,
    val cycleDurationMs: Int,
    val skeleton: Skeleton,
    val anchorMode: AnchorMode,
    val prop: EquipmentProp,
    val viewport: WorldRect,
    val keyframes: List<Keyframe>,
    val phases: List<PhaseWindow>,
    val teachingFrameT: Float,
    val formGuide: FormGuide = FormGuide.NONE,
    val motionPathTarget: MotionPathTarget = MotionPathTarget.NONE,
    val lateral: LateralProfile = LateralProfile()
)

/**
 * Immutable evaluated world-space pose (returned by pure evaluate() API and used in unit tests).
 */
data class WorldPose(
    val heel: Vec2,
    val ankle: Vec2,
    val toe: Vec2,
    val knee: Vec2,
    val farKnee: Vec2,
    val hip: Vec2,
    val farHip: Vec2,
    val midSpine: Vec2,
    val shoulder: Vec2,
    val farShoulder: Vec2,
    val neckTop: Vec2,
    val head: Vec2,
    val nearElbow: Vec2,
    val nearHand: Vec2,
    val farElbow: Vec2,
    val farHand: Vec2,
    val farHeel: Vec2,
    val farAnkle: Vec2,
    val farToe: Vec2,
    val ringCenter: Vec2?,
    val ringAnchor: Vec2?,
    val ringStrapEnd: Vec2?,
    val ringGrip: Vec2?,
    val barbellCenter: Vec2?,
    val activeContacts: Set<Contact>
)

data class EvaluatedPose(
    val t: Float,
    val phase: PhaseWindow,
    val world: WorldPose
)

/**
 * Mutable evaluated pose buffer reused across Canvas frames to avoid per-frame allocations.
 */
class MutableEvaluatedPose {
    var t: Float = 0f
    var phaseKey: PhaseKey = PhaseKey.SET
    var phaseIndex: Int = 0
    var activeContacts: Set<Contact> = emptySet()

    val heel = MutableVec2()
    val ankle = MutableVec2()
    val toe = MutableVec2()
    val knee = MutableVec2()
    val farKnee = MutableVec2()
    val hip = MutableVec2()
    val farHip = MutableVec2()
    val midSpine = MutableVec2()
    val shoulder = MutableVec2()
    val farShoulder = MutableVec2()
    val neckTop = MutableVec2()
    val head = MutableVec2()
    val nearElbow = MutableVec2()
    val nearHand = MutableVec2()
    val farElbow = MutableVec2()
    val farHand = MutableVec2()
    val farHeel = MutableVec2()
    val farAnkle = MutableVec2()
    val farToe = MutableVec2()
    val ringCenter = MutableVec2()
    val ringAnchor = MutableVec2()
    val ringStrapEnd = MutableVec2()
    val ringGrip = MutableVec2()
    var hasRing: Boolean = false
    val barbellCenter = MutableVec2()
    var hasBarbell: Boolean = false

    fun toImmutable(spec: ExerciseAnimationSpec): EvaluatedPose = EvaluatedPose(
        t = t,
        phase = spec.phases[phaseIndex],
        world = WorldPose(
            heel = heel.toVec2(),
            ankle = ankle.toVec2(),
            toe = toe.toVec2(),
            knee = knee.toVec2(),
            farKnee = farKnee.toVec2(),
            hip = hip.toVec2(),
            farHip = farHip.toVec2(),
            midSpine = midSpine.toVec2(),
            shoulder = shoulder.toVec2(),
            farShoulder = farShoulder.toVec2(),
            neckTop = neckTop.toVec2(),
            head = head.toVec2(),
            nearElbow = nearElbow.toVec2(),
            nearHand = nearHand.toVec2(),
            farElbow = farElbow.toVec2(),
            farHand = farHand.toVec2(),
            farHeel = farHeel.toVec2(),
            farAnkle = farAnkle.toVec2(),
            farToe = farToe.toVec2(),
            ringCenter = if (hasRing) ringCenter.toVec2() else null,
            ringAnchor = if (hasRing) ringAnchor.toVec2() else null,
            ringStrapEnd = if (hasRing) ringStrapEnd.toVec2() else null,
            ringGrip = if (hasRing) ringGrip.toVec2() else null,
            barbellCenter = if (hasBarbell) barbellCenter.toVec2() else null,
            activeContacts = activeContacts
        )
    )
}
