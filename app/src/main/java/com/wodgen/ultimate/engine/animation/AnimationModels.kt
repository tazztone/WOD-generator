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
 * Fixed anatomical bone lengths & collision envelope radii in meters (~1.75 m adult athlete).
 * Shared between KinematicsEvaluator, ExerciseAnimationRenderer, and AnimationAudit so
 * rendering and collision verification always use identical body geometry.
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
    val forearm: Float = 0.28f,
    // Anterior-posterior body envelope radii (meters), matched by ExerciseAnimationRenderer.
    val hipDepth: Float = 0.086f,
    val waistDepth: Float = 0.070f,
    val chestDepth: Float = 0.098f,
    val neckRadius: Float = 0.034f,
    val thighTopRadius: Float = 0.064f,
    val kneeRadius: Float = 0.044f,
    val ankleRadius: Float = 0.028f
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
     * Near ankle stays pinned at (anchorX, anchorY + ankleHeight); legs are solved via FK angles
     * from ankle -> knee -> hip so bone lengths are exact and feet never slide.
     * Supports independent far leg (via farShinAngle/farThighRelAngle or 2-bone leg IK to farAnchorX/Y).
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
     * Hands stay locked to fixed overhead PullupBar/ClimbingRope via 2-bone arm IK while shoulder
     * drives vertical ascent/descent at (anchorX, anchorY) and torso/legs hang cleanly below.
     */
    OVERHEAD_BAR_HANG_IK,

    /**
     * Pelvis stays anchored on the floor at (anchorX, anchorY) ahead of an AbMat while
     * bent legs ground the feet and the multi-segment spine curls from supine to upright.
     */
    SEATED_HIP_ANCHOR,

    /**
     * Inverted handstand mode: hands stay pinned on the floor at (handAnchorX, 0.02f) via 2-bone arm IK
     * while shoulder drives vertical depth at (anchorX, anchorY), torso/legs extend upward, and head clears floor.
     */
    HANDS_PINNED_INVERTED,

    /**
     * Overhead support / dip / muscle-up mode: hands stay locked to PullupBar or Rings while shoulder
     * transitions smoothly both below and above the support anchor via 2-bone arm IK.
     */
    OVERHEAD_SUPPORT_IK,

    /**
     * Free pelvis root mode: pelvis driven directly at (anchorX, anchorY), spine solves upward,
     * both legs solve independently downward from hip (with optional foot IK), and arms use FK or world Hand IK.
     * Supports burpees, planks, side planks, hollow rock, glute bridges, dragon flags, crawls, and machines.
     */
    FREE_ROOT_HIP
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
    /** Vertical midfoot plumb line for barbell deadlift / press / squat bar-path tracking. */
    BAR_PATH_LINE,
    /** Horizontal chin-clearance bar line highlighted at pull-up peak. */
    CHIN_OVER_BAR,
    /** Dashed hip-to-shoulder neutral-spine reference line for hinges, rows, and hip thrusts. */
    NEUTRAL_SPINE,
    /** Vertical ear-shoulder-hip-foot alignment stack line highlighted during overhead LOCKOUT. */
    LOCKOUT_STACK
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
    /** Centered directly in the athlete's hands (deadlift, rows, presses, thrusters, overhead squat, Olympic lifts). */
    HANDS,
    /** Seated cleanly on the anterior deltoid shelf outside throat/chest (front squat). */
    FRONT_RACK,
    /** Seated cleanly on the upper trapezius shelf outside upper back (back squat, good morning). */
    BACK_RACK
}

enum class DumbbellOrientation {
    /** Handle aligned front-to-back along torso forward X (deadlift, rows, hammer curls, front-rack dumbbells). */
    INLINE_X,
    /** Handle aligned laterally along torso right Z (overhead presses, bench/floor press, bicep curls, chest-held situp). */
    LATERAL_Z,
    /** Dumbbell held vertically by one head along torso/forearm up Y (goblet squat, overhead tricep extension). */
    VERTICAL_GOBLET
}

/**
 * How a kettlebell sits relative to the athlete's hand & forearm in 3D space.
 */
enum class KettlebellPoseMode {
    /** Classic gravity / centrifugal pendulum (swings, deadlifts, carries, hanging bottom of clean). */
    PENDULUM,
    /** Bell seated in the forearm/bicep front-rack pocket resting against the anterior deltoid & collarbone. */
    FRONT_RACK,
    /** Bell resting cleanly against the back of the wrist/forearm in overhead lockout. */
    OVERHEAD,
    /** Bell held upside-down or upright by the side horns at chest height (goblet squat). */
    GOBLET
}

/**
 * How a handheld prop (Dumbbell / Kettlebell) attaches to left/right hands in 3D.
 */
enum class HandAttachment {
    /** One implement in each hand (dual dumbbells). */
    BOTH_HANDS,
    /** Single implement centered between both hands (goblet squat, KB swing, weighted situp). */
    CENTERED_BOTH,
    /** Single implement held in right (+Z) hand only (single-arm DB snatch, TGU, side bend). */
    RIGHT_ONLY,
    /** Single implement held in left (-Z) hand only. */
    LEFT_ONLY
}

enum class MachineType {
    ROWER,
    BIKE,
    SKIERG,
    GHD,
    SLED,
    SLED_PUSH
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
        val mount: BarbellMount = BarbellMount.HANDS,
        val shaftRadius: Float = 0.015f,
        val bench: Bench? = null,
        val plateThickness: Float = 0.046f
    ) : EquipmentProp

    data class Dumbbell(
        val headRadius: Float = 0.072f,
        val handleHalfLen: Float = 0.055f,
        val orientation: DumbbellOrientation = DumbbellOrientation.INLINE_X,
        val attachment: HandAttachment = HandAttachment.BOTH_HANDS,
        val bench: Bench? = null
    ) : EquipmentProp

    data class PullupBar(
        val anchor: Vec2,
        val rigBeamY: Float = anchor.y + 0.06f
    ) : EquipmentProp

    /** Parallel dip station for bar dips and L-sit holds. */
    data class DipBars(
        val x: Float = 0f,
        val height: Float = 1.25f,
        val halfWidth: Float = 0.27f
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
        val handleHeight: Float = 0.095f,
        val attachment: HandAttachment = HandAttachment.CENTERED_BOTH
    ) : EquipmentProp

    /** Weight bench (flat when inclineDeg == 0f, or inclined backrest pad rising behind seat when inclineDeg > 0f). */
    data class Bench(
        val x: Float = 0f,
        val length: Float = 1.22f,
        val height: Float = 0.44f,
        val width: Float = 0.32f,
        val hasRack: Boolean = false,
        val inclineDeg: Float = 0f
    ) : EquipmentProp

    /** Vertical studio wall plane at world X for wall balls, wall sits, HSPU, and wall walks. */
    data class Wall(
        val x: Float,
        val height: Float = 2.95f,
        val width: Float = 1.10f,
        val targetY: Float? = null
    ) : EquipmentProp

    /** Medicine ball (follows hands unless pose specifies dynamic propTargetX/Y flight). */
    data class MedBall(
        val radius: Float = 0.145f,
        val wall: Wall? = null
    ) : EquipmentProp

    /** Jump rope rotating continuously around wrist handles driven by PoseAngles.ropePhaseDeg. */
    data class JumpRope(
        val arcRadius: Float = 1.18f,
        val crossover: Boolean = false
    ) : EquipmentProp

    /** Vertical climbing rope anchored overhead down to floor. */
    data class ClimbingRope(
        val x: Float = 0.12f,
        val topY: Float = 2.60f
    ) : EquipmentProp

    /** Simplified geometric studio cardio/core machine rig. */
    data class MachineRig(
        val type: MachineType,
        val anchorX: Float = 0f
    ) : EquipmentProp
}

/**
 * Pre-sampled motion-path points plus turnaround peak metadata for directional cues.
 */
data class MotionPathData(
    val points: List<Vec2> = emptyList(),
    /** Optional true 3D motion path points preserving lateral Z offsets, roll, and unilateral swings. */
    val points3D: List<Vec3> = emptyList(),
    /** Index of the peak excursion along the primary axis (e.g., squat bottom, pull peak). */
    val peakIndex: Int = -1,
    /** Normalized unit direction vector approaching [peakIndex] in 2D world space (Y-UP). */
    val approachDir: Vec2 = Vec2(),
    /** Normalized 3D unit direction vector approaching [peakIndex] (preserves lateral Z travel). */
    val approachDir3D: Vec3 = Vec3(),
    /** Optional second 3D motion path for bilateral abduction or alternating left/right limb reps. */
    val secondaryPoints3D: List<Vec3> = emptyList(),
    val secondaryPeakIndex: Int = -1,
    val secondaryApproachDir3D: Vec3 = Vec3(),
    /** True when paths track independent right/left limbs rather than a single midpoint. */
    val isBilateralLimb: Boolean = false
)

/**
 * Angles in degrees, right-handed world space (0 = +X right, 90 = +Y up, -90 = -Y down)
 * for primary root segments, and relative bends where noted.
 *
 * Optional world-space IK targets ([handTargetX]/[handTargetY]) drive straight, collision-free
 * barbell/dumbbell/kettlebell paths via closed-form 2-bone arm IK.
 * Optional far-side leg fields enable independent split-stance, lunge, pistol, and running strides.
 */
data class PoseAngles(
    /** Primary anchor X position (meters): floor foot/hip X, or shoulder X in overhead/inverted modes. */
    val anchorX: Float = 0f,
    /** Optional vertical anchor Y (meters): foot elevation, shoulder height, or hip height. */
    val anchorY: Float = 0f,
    /** Optional pinned floor hand X (meters) in TOE_PIVOT_HANDS_IK or HANDS_PINNED_INVERTED. */
    val handAnchorX: Float = 0f,
    /**
     * For FEET_PINNED_FK / OVERHEAD_* / HANDS_PINNED_INVERTED: shin angle (90 = vertical up).
     * For HEEL_PIVOT_RING_IK / TOE_PIVOT_HANDS_IK: full body plank angle from ankle -> knee -> hip.
     * For SEATED_HIP_ANCHOR / FREE_ROOT_HIP: world shin angle from knee -> ankle.
     */
    val shinAngle: Float,
    /**
     * Knee angle relative to shin (0 = straight leg, positive = knee bends thigh CCW, negative = CW).
     * For SEATED_HIP_ANCHOR / FREE_ROOT_HIP: world thigh angle from hip -> knee.
     */
    val thighRelAngle: Float = 0f,
    /** Lower spine world angle from hip -> midSpine (90 = vertical upright). */
    val lumbarAngle: Float,
    /** Upper spine angle relative to lower spine (0 = neutral straight back, positive = extend CCW, negative = flex CW). */
    val thoracicRelAngle: Float = 0f,
    /** Neck angle relative to upper spine (0 = aligned neutral neck). */
    val neckRelAngle: Float = 0f,
    /** Near upper-arm world angle from shoulder -> elbow (-90 = hanging straight down, 0 = straight forward). */
    val shoulderAngle: Float = -90f,
    /** Near forearm angle relative to upper arm (0 = straight arm). */
    val elbowRelAngle: Float = 0f,
    /** Far upper-arm world angle override (if null, mirrors near side). */
    val farShoulderAngle: Float? = null,
    /** Far forearm relative angle override. */
    val farElbowRelAngle: Float? = null,
    /** Foot angle in degrees relative to horizontal floor (0 = flat foot). */
    val footAngle: Float = 0f,
    /** Ring strap swing angle in degrees relative to straight down (0 = plumb vertical, negative = tilted left). */
    val propSwingAngle: Float = 0f,
    /** 2-bone IK bend direction for near arm (+1 CCW, -1 CW). */
    val armBendDir: Float = -1f,
    /** Optional 2-bone IK bend direction override for far arm. */
    val farArmBendDir: Float? = null,
    /** Optional world-space hand/barbell target X (meters). When paired with [handTargetY], solves near arm via 2-bone IK. */
    val handTargetX: Float? = null,
    /** Optional world-space hand/barbell target Y (meters). */
    val handTargetY: Float? = null,
    /** Optional independent world-space far-hand target X (meters). */
    val farHandTargetX: Float? = null,
    /** Optional independent world-space far-hand target Y (meters). */
    val farHandTargetY: Float? = null,
    /** Optional independent far-leg ankle target X (meters) for pinned split stances / step-ups. */
    val farAnchorX: Float? = null,
    /** Optional independent far-leg floor/box elevation Y (meters). */
    val farAnchorY: Float? = null,
    /** Optional independent far-leg shin world angle (degrees, knee -> ankle when solved from hip). */
    val farShinAngle: Float? = null,
    /** Optional independent far-leg thigh world angle (degrees, hip -> knee when solved from hip). */
    val farThighRelAngle: Float? = null,
    /** Optional independent far-foot angle (degrees). */
    val farFootAngle: Float? = null,
    /** 2-bone IK knee bend direction for pinned far leg (+1 or -1). */
    val farLegBendDir: Float = 1f,
    /** Optional 3D body roll around world X axis in degrees (e.g., 90° for side plank). */
    val bodyRollDeg: Float = 0f,
    /** Optional 3D torso twist around spine axis in degrees (e.g., Russian twist, bicycle crunch). */
    val torsoTwistDeg: Float = 0f,
    /** Optional frontal-plane upper-body side bend in degrees (positive bends toward +Z right side, e.g. side bend). */
    val lateralBendDeg: Float = 0f,
    /** Optional frontal-plane lower-body roll around hip X axis in degrees (e.g. supine windshield wipers). */
    val legSweepZDeg: Float = 0f,
    /** Optional world-Z offset on right (+Z) hand (negative crosses midline, e.g. plank shoulder taps). */
    val nearHandZOffset: Float = 0f,
    /** Optional world-Z offset on left (-Z) hand (positive crosses midline). */
    val farHandZOffset: Float = 0f,
    /** Optional normalized [0..1] frontal-plane limb abduction (e.g., jumping jacks). */
    val lateralAbduction: Float = 0f,
    /** Optional world Z lateral body translation in meters (e.g., lateral hops). */
    val lateralOffsetZ: Float = 0f,
    /** Optional free-flight prop target X (e.g., thrown wall ball). */
    val propTargetX: Float? = null,
    /** Optional free-flight prop target Y (e.g., thrown wall ball). */
    val propTargetY: Float? = null,
    /** Jump rope revolution phase in degrees (0 = overhead, 180 = under feet). */
    val ropePhaseDeg: Float = 0f,
    /** Optional frontal-plane arm abduction in degrees (0 = sagittal, 85 = horizontal out to ±Z for lateral raises & rear-delt flies). */
    val armAbductionDeg: Float = 0f,
    /** Optional world-Z offset on far (-Z) foot & knee (positive crosses left leg behind right leg for curtsy lunges). */
    val farFootZOffset: Float = 0f,
    /** Optional per-keyframe dumbbell handle yaw in degrees (0 = inline +X, 90 = lateral +Z, 45 = angled press/rack; null uses spec default). */
    val dbAxisYawDeg: Float? = null,
    /** Optional [0..1] blend tilting dumbbell head orientation to track the forearm axis (curls, overhead tricep ext, DB rack). */
    val dbForearmAlign: Float = 0f,
    /** Per-keyframe kettlebell posture (pendulum hang/swing, front-rack forearm pocket, overhead wrist rest, or goblet horns). */
    val kbPoseMode: KettlebellPoseMode = KettlebellPoseMode.PENDULUM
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
    val propTarget: Vec2?,
    val bodyRollDeg: Float = 0f,
    val torsoTwistDeg: Float = 0f,
    val lateralBendDeg: Float = 0f,
    val legSweepZDeg: Float = 0f,
    val nearHandZOffset: Float = 0f,
    val farHandZOffset: Float = 0f,
    val lateralAbduction: Float = 0f,
    val lateralOffsetZ: Float = 0f,
    val ropePhaseDeg: Float = 0f,
    val armAbductionDeg: Float = 0f,
    val farFootZOffset: Float = 0f,
    val dbAxisYawDeg: Float = Float.NaN,
    val dbForearmAlign: Float = 0f,
    val kbPoseMode: KettlebellPoseMode = KettlebellPoseMode.PENDULUM,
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
    val propTarget = MutableVec2()
    var hasPropTarget: Boolean = false
    var bodyRollDeg: Float = 0f
    var torsoTwistDeg: Float = 0f
    var lateralBendDeg: Float = 0f
    var legSweepZDeg: Float = 0f
    var nearHandZOffset: Float = 0f
    var farHandZOffset: Float = 0f
    var lateralAbduction: Float = 0f
    var lateralOffsetZ: Float = 0f
    var ropePhaseDeg: Float = 0f
    var armAbductionDeg: Float = 0f
    var farFootZOffset: Float = 0f
    var dbAxisYawDeg: Float = Float.NaN
    var dbForearmAlign: Float = 0f
    var kbPoseModeA: KettlebellPoseMode = KettlebellPoseMode.PENDULUM
    var kbPoseModeB: KettlebellPoseMode = KettlebellPoseMode.PENDULUM
    var kbPoseBlend: Float = 0f
    var invertedFacingForward: Boolean = false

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
            propTarget = if (hasPropTarget) propTarget.toVec2() else null,
            bodyRollDeg = bodyRollDeg,
            torsoTwistDeg = torsoTwistDeg,
            lateralBendDeg = lateralBendDeg,
            legSweepZDeg = legSweepZDeg,
            nearHandZOffset = nearHandZOffset,
            farHandZOffset = farHandZOffset,
            lateralAbduction = lateralAbduction,
            lateralOffsetZ = lateralOffsetZ,
            ropePhaseDeg = ropePhaseDeg,
            armAbductionDeg = armAbductionDeg,
            farFootZOffset = farFootZOffset,
            dbAxisYawDeg = dbAxisYawDeg,
            dbForearmAlign = dbForearmAlign,
            kbPoseMode = if (kbPoseBlend < 0.5f) kbPoseModeA else kbPoseModeB,
            activeContacts = activeContacts
        )
    )
}
