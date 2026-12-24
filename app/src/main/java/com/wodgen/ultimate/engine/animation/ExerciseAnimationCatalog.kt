package com.wodgen.ultimate.engine.animation

/**
 * Registry of authored exercise form animations.
 * Stage 1 prototype covers Air Squat (Squat/Bodyweight) and Ring Row (Pull/Rings).
 */
object ExerciseAnimationCatalog {
    private val defaultSkeleton = Skeleton()

    private val airSquat = ExerciseAnimationSpec(
        exerciseId = "air_squat",
        cycleDurationMs = 3000,
        skeleton = defaultSkeleton,
        anchorMode = AnchorMode.FEET_PINNED_FK,
        prop = EquipmentProp.None,
        viewport = WorldRect(
            minX = -0.82f,
            minY = -0.10f,
            maxX = 0.92f,
            maxY = 1.92f
        ),
        teachingFrameT = 0.48f, // Bottom of squat: hip below knee, neutral spine, flat heels
        formGuide = FormGuide.SQUAT_DEPTH_LINE,
        motionPathTarget = MotionPathTarget.HIP,
        keyframes = listOf(
            Keyframe(
                t = 0.00f,
                pose = PoseAngles(
                    anchorX = 0f,
                    shinAngle = 88f,
                    thighRelAngle = 4f,
                    lumbarAngle = 90f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    shoulderAngle = -84f,
                    elbowRelAngle = 10f,
                    footAngle = 0f
                ),
                easing = SegmentEasing.HOLD,
                contacts = setOf(Contact.FEET_FLAT)
            ),
            Keyframe(
                t = 0.14f,
                pose = PoseAngles(
                    anchorX = 0f,
                    shinAngle = 88f,
                    thighRelAngle = 4f,
                    lumbarAngle = 90f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    shoulderAngle = -84f,
                    elbowRelAngle = 10f,
                    footAngle = 0f
                ),
                easing = SegmentEasing.EASE_IN,
                contacts = setOf(Contact.FEET_FLAT)
            ),
            Keyframe(
                t = 0.28f,
                pose = PoseAngles(
                    anchorX = 0f,
                    shinAngle = 74f,
                    thighRelAngle = 64f,
                    lumbarAngle = 72f,
                    thoracicRelAngle = 1f,
                    neckRelAngle = 6f,
                    shoulderAngle = -28f,
                    elbowRelAngle = 10f,
                    footAngle = 0f
                ),
                easing = SegmentEasing.EASE_OUT,
                contacts = setOf(Contact.FEET_FLAT)
            ),
            Keyframe(
                t = 0.42f,
                pose = PoseAngles(
                    anchorX = 0f,
                    shinAngle = 62f,
                    thighRelAngle = 130f, // thighWorld = 192 deg -> hip crease clearly below knee
                    lumbarAngle = 56f,    // neutral proud chest parallel to shin angle
                    thoracicRelAngle = 2f,
                    neckRelAngle = 12f,
                    shoulderAngle = 6f,
                    elbowRelAngle = 6f,
                    footAngle = 0f
                ),
                easing = SegmentEasing.HOLD,
                contacts = setOf(Contact.FEET_FLAT)
            ),
            Keyframe(
                t = 0.56f,
                pose = PoseAngles(
                    anchorX = 0f,
                    shinAngle = 62f,
                    thighRelAngle = 130f,
                    lumbarAngle = 56f,
                    thoracicRelAngle = 2f,
                    neckRelAngle = 12f,
                    shoulderAngle = 6f,
                    elbowRelAngle = 6f,
                    footAngle = 0f
                ),
                easing = SegmentEasing.EASE_IN,
                contacts = setOf(Contact.FEET_FLAT)
            ),
            Keyframe(
                t = 0.72f,
                pose = PoseAngles(
                    anchorX = 0f,
                    shinAngle = 75f,
                    thighRelAngle = 60f,
                    lumbarAngle = 73f,
                    thoracicRelAngle = 1f,
                    neckRelAngle = 6f,
                    shoulderAngle = -30f,
                    elbowRelAngle = 10f,
                    footAngle = 0f
                ),
                easing = SegmentEasing.EASE_OUT,
                contacts = setOf(Contact.FEET_FLAT)
            ),
            Keyframe(
                t = 0.88f,
                pose = PoseAngles(
                    anchorX = 0f,
                    shinAngle = 88f,
                    thighRelAngle = 4f,
                    lumbarAngle = 90f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    shoulderAngle = -84f,
                    elbowRelAngle = 10f,
                    footAngle = 0f
                ),
                easing = SegmentEasing.HOLD,
                contacts = setOf(Contact.FEET_FLAT)
            ),
            Keyframe(
                t = 1.00f,
                pose = PoseAngles(
                    anchorX = 0f,
                    shinAngle = 88f,
                    thighRelAngle = 4f,
                    lumbarAngle = 90f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    shoulderAngle = -84f,
                    elbowRelAngle = 10f,
                    footAngle = 0f
                ),
                easing = SegmentEasing.HOLD,
                contacts = setOf(Contact.FEET_FLAT)
            )
        ),
        phases = listOf(
            PhaseWindow(startT = 0.00f, endT = 0.14f, phaseKey = PhaseKey.SET, inspectT = 0.05f, cueIndex = 0),
            PhaseWindow(startT = 0.14f, endT = 0.42f, phaseKey = PhaseKey.DESCEND, inspectT = 0.28f, cueIndex = 1),
            PhaseWindow(startT = 0.42f, endT = 0.56f, phaseKey = PhaseKey.BOTTOM, inspectT = 0.48f, cueIndex = 1),
            PhaseWindow(startT = 0.56f, endT = 0.88f, phaseKey = PhaseKey.DRIVE_UP, inspectT = 0.72f, cueIndex = 2),
            PhaseWindow(startT = 0.88f, endT = 1.00f, phaseKey = PhaseKey.LOCKOUT, inspectT = 0.94f, cueIndex = 2)
        )
    )

    private val ringRow = ExerciseAnimationSpec(
        exerciseId = "ring_row",
        cycleDurationMs = 3100,
        skeleton = defaultSkeleton,
        anchorMode = AnchorMode.HEEL_PIVOT_RING_IK,
        prop = EquipmentProp.Rings(
            anchor = Vec2(-0.28f, 2.30f),
            strapLength = 1.19f, // Center at 1.19m + ringRadius 0.09m -> bottom rim grip at 1.28m
            ringRadius = 0.09f,
            rigBeamY = 2.36f
        ),
        viewport = WorldRect(
            minX = -1.16f,
            minY = -0.10f,
            maxX = 0.98f,
            maxY = 2.48f
        ),
        teachingFrameT = 0.49f, // Squeeze at top: rings at sides of chest, rigid plank
        formGuide = FormGuide.PLANK_ALIGNMENT,
        motionPathTarget = MotionPathTarget.CHEST,
        keyframes = listOf(
            Keyframe(
                t = 0.00f,
                pose = PoseAngles(
                    anchorX = 0.65f,
                    shinAngle = 159f, // 21 deg rigid plank incline
                    thighRelAngle = 0f,
                    lumbarAngle = 159f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    footAngle = 69f,
                    propSwingAngle = -4f,
                    armBendDir = -1f
                ),
                easing = SegmentEasing.HOLD,
                contacts = setOf(Contact.HEELS_PINNED, Contact.RINGS_GRIP)
            ),
            Keyframe(
                t = 0.14f,
                pose = PoseAngles(
                    anchorX = 0.65f,
                    shinAngle = 159f,
                    thighRelAngle = 0f,
                    lumbarAngle = 159f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    footAngle = 69f,
                    propSwingAngle = -4f,
                    armBendDir = -1f
                ),
                easing = SegmentEasing.EASE_IN_OUT,
                contacts = setOf(Contact.HEELS_PINNED, Contact.RINGS_GRIP)
            ),
            Keyframe(
                t = 0.43f,
                pose = PoseAngles(
                    anchorX = 0.65f,
                    shinAngle = 132f, // 48 deg rigid plank incline, chest pulled to rings
                    thighRelAngle = 0f,
                    lumbarAngle = 132f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    footAngle = 42f,
                    propSwingAngle = 3f,
                    armBendDir = -1f
                ),
                easing = SegmentEasing.HOLD,
                contacts = setOf(Contact.HEELS_PINNED, Contact.RINGS_GRIP)
            ),
            Keyframe(
                t = 0.58f,
                pose = PoseAngles(
                    anchorX = 0.65f,
                    shinAngle = 132f,
                    thighRelAngle = 0f,
                    lumbarAngle = 132f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    footAngle = 42f,
                    propSwingAngle = 3f,
                    armBendDir = -1f
                ),
                easing = SegmentEasing.EASE_IN_OUT,
                contacts = setOf(Contact.HEELS_PINNED, Contact.RINGS_GRIP)
            ),
            Keyframe(
                t = 0.90f,
                pose = PoseAngles(
                    anchorX = 0.65f,
                    shinAngle = 159f,
                    thighRelAngle = 0f,
                    lumbarAngle = 159f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    footAngle = 69f,
                    propSwingAngle = -4f,
                    armBendDir = -1f
                ),
                easing = SegmentEasing.HOLD,
                contacts = setOf(Contact.HEELS_PINNED, Contact.RINGS_GRIP)
            ),
            Keyframe(
                t = 1.00f,
                pose = PoseAngles(
                    anchorX = 0.65f,
                    shinAngle = 159f,
                    thighRelAngle = 0f,
                    lumbarAngle = 159f,
                    thoracicRelAngle = 0f,
                    neckRelAngle = 0f,
                    footAngle = 69f,
                    propSwingAngle = -4f,
                    armBendDir = -1f
                ),
                easing = SegmentEasing.HOLD,
                contacts = setOf(Contact.HEELS_PINNED, Contact.RINGS_GRIP)
            )
        ),
        phases = listOf(
            PhaseWindow(startT = 0.00f, endT = 0.14f, phaseKey = PhaseKey.SET, inspectT = 0.05f, cueIndex = 2),
            PhaseWindow(startT = 0.14f, endT = 0.43f, phaseKey = PhaseKey.PULL, inspectT = 0.28f, cueIndex = 1),
            PhaseWindow(startT = 0.43f, endT = 0.58f, phaseKey = PhaseKey.SQUEEZE, inspectT = 0.49f, cueIndex = 1),
            PhaseWindow(startT = 0.58f, endT = 0.90f, phaseKey = PhaseKey.LOWER, inspectT = 0.74f, cueIndex = 0),
            PhaseWindow(startT = 0.90f, endT = 1.00f, phaseKey = PhaseKey.SET, inspectT = 0.95f, cueIndex = 2)
        )
    )

    private val specsById: Map<String, ExerciseAnimationSpec> = listOf(
        airSquat,
        ringRow
    ).associateBy { it.exerciseId }

    fun get(exerciseId: String): ExerciseAnimationSpec? = specsById[exerciseId]

    fun hasAnimation(exerciseId: String): Boolean = exerciseId in specsById

    fun allSpecs(): Collection<ExerciseAnimationSpec> = specsById.values
}
