package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton
import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.derive

/**
 * Hinge, Row & Olympic-Prep movement family pack (10 specs; ready for cleans, snatches, clusters, single-leg DL).
 * All barbell/dumbbell/KB pulls use world-space 2-bone Hand/Bar IK so bar paths stay straight and never clip body.
 */
internal object HingeRowAnimations {

    val deadlift: ExerciseAnimationSpec = run {
        // Vertical midfoot bar path at x = 0.115 -> 0.110m; shins clear vertically before bar passes knee height.
        val floorSetup = PoseAngles(
            anchorX = 0f, shinAngle = 82f, thighRelAngle = 90f,
            lumbarAngle = 28f, thoracicRelAngle = 2f, neckRelAngle = 0f,
            handTargetX = 0.115f, handTargetY = 0.245f, armBendDir = -1f, footAngle = 0f
        )
        val passKnee = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 42f,
            lumbarAngle = 54f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.115f, handTargetY = 0.695f, armBendDir = -1f, footAngle = 0f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.110f, handTargetY = 0.905f, armBendDir = -1f, footAngle = 0f
        )
        val onFloor = setOf(Contact.FEET_FLAT, Contact.BAR_ON_FLOOR)
        val lifting = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "dl_bb",
            cycleDurationMs = 3200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.225f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.88f, maxY = 1.92f),
            teachingFrameT = 0.28f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.135f,
                kneeOutZ = 0.02f,
                toeOutZ = 0.02f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 20f
            ),
            keyframes = listOf(
                Keyframe(0.00f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(0.16f, floorSetup, SegmentEasing.EASE_IN, lifting),
                Keyframe(0.30f, passKnee, SegmentEasing.EASE_OUT, lifting),
                Keyframe(0.45f, lockout, SegmentEasing.HOLD, lifting),
                Keyframe(0.60f, lockout, SegmentEasing.EASE_IN, lifting),
                Keyframe(0.75f, passKnee, SegmentEasing.EASE_OUT, lifting),
                Keyframe(0.88f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(1.00f, floorSetup, SegmentEasing.HOLD, onFloor)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.16f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.16f, 0.45f, PhaseKey.DRIVE_UP, 0.30f, cueIndex = 1),
                PhaseWindow(0.45f, 0.60f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 2),
                PhaseWindow(0.60f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val dbDeadlift: ExerciseAnimationSpec = deadlift.derive(
        exerciseId = "db_dl",
        cycleDurationMs = 3000,
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.INLINE_X,
            attachment = HandAttachment.BOTH_HANDS
        ),
        teachingFrameT = 0.28f,
        formGuide = FormGuide.NEUTRAL_SPINE,
        lateral = deadlift.lateral.copy(gripHalfWidth = 0.265f, defaultYawDeg = 24f),
        phases = listOf(
            PhaseWindow(0.00f, 0.16f, PhaseKey.BOTTOM, 0.06f, cueIndex = 1),
            PhaseWindow(0.16f, 0.45f, PhaseKey.DRIVE_UP, 0.30f, cueIndex = 2),
            PhaseWindow(0.45f, 0.60f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 2),
            PhaseWindow(0.60f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 0),
            PhaseWindow(0.88f, 1.00f, PhaseKey.BOTTOM, 0.94f, cueIndex = 1)
        )
    ) { kf ->
        val p = kf.pose
        val isBottom = p.lumbarAngle < 35f
        kf.copy(
            pose = p.copy(
                lumbarAngle = if (isBottom) 25f else p.lumbarAngle,
                handTargetX = if (isBottom) 0.120f else p.handTargetX,
                handTargetY = if (isBottom) 0.220f else p.handTargetY
            ),
            contacts = setOf(Contact.FEET_FLAT)
        )
    }

    val bentRow: ExerciseAnimationSpec = run {
        // World-space Bar IK: starts cleanly ahead of knees and pulls to lower-chest exterior (zero thigh/belly clip).
        val hingeHang = PoseAngles(
            anchorX = 0f, shinAngle = 86f, thighRelAngle = 62f,
            lumbarAngle = 36f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.125f, handTargetY = 0.485f, armBendDir = -1f, footAngle = 0f
        )
        val hingeRow = hingeHang.copy(
            handTargetX = -0.015f,
            handTargetY = 0.815f,
            armBendDir = -1f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "bent_row",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.88f, maxY = 1.65f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NEUTRAL_SPINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.26f,
                elbowFlareZ = 0.10f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hingeHang, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, hingeHang, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, hingeRow, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, hingeRow, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, hingeHang, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, hingeHang, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.SQUEEZE, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val pendlayRow: ExerciseAnimationSpec = run {
        // Horizontal back + strict vertical floor-to-sternum Bar IK (never crosses shins or knees).
        val floorDeadStop = PoseAngles(
            anchorX = 0f, shinAngle = 86f, thighRelAngle = 68f,
            lumbarAngle = 10f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.146f, handTargetY = 0.230f, armBendDir = -1f, footAngle = 0f
        )
        val topPull = floorDeadStop.copy(
            handTargetX = 0.070f,
            handTargetY = 0.650f,
            armBendDir = -1f
        )
        val onFloor = setOf(Contact.FEET_FLAT, Contact.BAR_ON_FLOOR)
        val rowing = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "pendlay_row",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.225f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.88f, maxY = 1.24f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = bentRow.lateral.copy(defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, floorDeadStop, SegmentEasing.HOLD, onFloor),
                Keyframe(0.14f, floorDeadStop, SegmentEasing.BALLISTIC, rowing),
                Keyframe(0.42f, topPull, SegmentEasing.HOLD, rowing),
                Keyframe(0.56f, topPull, SegmentEasing.EASE_IN_OUT, rowing),
                Keyframe(0.86f, floorDeadStop, SegmentEasing.HOLD, onFloor),
                Keyframe(1.00f, floorDeadStop, SegmentEasing.HOLD, onFloor)
            ),
            phases = bentRow.phases
        )
    }

    val dbRow: ExerciseAnimationSpec = bentRow.derive(
        exerciseId = "db_row",
        cycleDurationMs = 2800,
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.INLINE_X,
            attachment = HandAttachment.BOTH_HANDS
        ),
        lateral = bentRow.lateral.copy(gripHalfWidth = 0.265f, elbowFlareZ = 0.045f)
    ) { it }

    val goodMorningBb: ExerciseAnimationSpec = run {
        // Back-rack bar stays balanced over midfoot via posterior hip counter-shift.
        val tall = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 6f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -117f, elbowRelAngle = -162f, footAngle = 0f
        )
        val mid = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 36f,
            lumbarAngle = 52f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            shoulderAngle = -152f, elbowRelAngle = -162f, footAngle = 0f
        )
        val bottom = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 66f,
            lumbarAngle = 18f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            shoulderAngle = -186f, elbowRelAngle = -162f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "good_morning_bb",
            cycleDurationMs = 3200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.BACK_RACK),
            viewport = WorldRect(minX = -0.90f, minY = -0.10f, maxX = 0.94f, maxY = 2.02f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NEUTRAL_SPINE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.34f,
                elbowFlareZ = 0.14f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, tall, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, tall, SegmentEasing.EASE_IN, feet),
                Keyframe(0.28f, mid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN, feet),
                Keyframe(0.72f, mid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.86f, tall, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, tall, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.DRIVE_UP, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    val goodMorningBw: ExerciseAnimationSpec = run {
        // World-space Hand IK keeps fingertips lightly behind the ears with flared elbows throughout the hinge.
        val tall = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 6f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = -0.056f, handTargetY = 1.659f, armBendDir = -1f, footAngle = 0f
        )
        val mid = PoseAngles(
            anchorX = 0f, shinAngle = 87f, thighRelAngle = 36f,
            lumbarAngle = 52f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.182f, handTargetY = 1.467f, armBendDir = -1f, footAngle = 0f
        )
        val bottom = PoseAngles(
            anchorX = 0f, shinAngle = 87f, thighRelAngle = 64f,
            lumbarAngle = 18f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.297f, handTargetY = 0.988f, armBendDir = -1f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "good_morning_bw",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.92f, maxY = 1.95f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NEUTRAL_SPINE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.13f,
                elbowFlareZ = 0.22f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, tall, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, tall, SegmentEasing.EASE_IN, feet),
                Keyframe(0.28f, mid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.44f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, bottom, SegmentEasing.EASE_IN, feet),
                Keyframe(0.74f, mid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.88f, tall, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, tall, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.BOTTOM, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.88f, PhaseKey.DRIVE_UP, 0.74f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    val kbSwing: ExerciseAnimationSpec = run {
        val hike = PoseAngles(
            anchorX = 0f, shinAngle = 82f, thighRelAngle = 56f,
            lumbarAngle = 30f, thoracicRelAngle = 2f, neckRelAngle = 2f,
            shoulderAngle = -112f, elbowRelAngle = 0f, footAngle = 0f
        )
        val snap = PoseAngles(
            anchorX = 0f, shinAngle = 87f, thighRelAngle = 16f,
            lumbarAngle = 76f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -42f, elbowRelAngle = 0f, footAngle = 0f
        )
        val floatTop = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 91f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = 6f, elbowRelAngle = 0f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "kb_swing",
            cycleDurationMs = 2300,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Kettlebell(),
            viewport = WorldRect(minX = -0.92f, minY = -0.10f, maxX = 1.06f, maxY = 1.92f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NEUTRAL_SPINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.20f,
                kneeOutZ = 0.04f,
                toeOutZ = 0.03f,
                gripHalfWidth = 0.065f,
                elbowFlareZ = 0.01f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hike, SegmentEasing.HOLD, feet),
                Keyframe(0.10f, hike, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.28f, snap, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.46f, floatTop, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, floatTop, SegmentEasing.EASE_IN, feet),
                Keyframe(0.76f, snap, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.92f, hike, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, hike, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.BOTTOM, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.90f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
                PhaseWindow(0.90f, 1.00f, PhaseKey.BOTTOM, 0.95f, cueIndex = 0)
            )
        )
    }

    val sdlhpKb: ExerciseAnimationSpec = run {
        // World-space Hand IK keeps KB pulling vertically close to torso with high flared elbows (zero 45cm swing!).
        val sumoBottom = PoseAngles(
            anchorX = 0f, shinAngle = 78f, thighRelAngle = 84f,
            lumbarAngle = 40f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            handTargetX = 0.165f, handTargetY = 0.430f, armBendDir = -1f, footAngle = 0f
        )
        val passKnee = PoseAngles(
            anchorX = 0f, shinAngle = 86f, thighRelAngle = 36f,
            lumbarAngle = 66f, thoracicRelAngle = 1f, neckRelAngle = 2f,
            handTargetX = 0.175f, handTargetY = 0.860f, armBendDir = -1f, footAngle = 0f
        )
        val hipExtend = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.180f, handTargetY = 0.960f, armBendDir = -1f, footAngle = 0f
        )
        val highPull = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.185f, handTargetY = 1.340f, armBendDir = -1f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "sdlhp_kb",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Kettlebell(),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.94f, maxY = 1.95f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.31f,
                kneeOutZ = 0.08f,
                toeOutZ = 0.07f,
                gripHalfWidth = 0.08f,
                elbowFlareZ = 0.22f,
                defaultYawDeg = 34f
            ),
            keyframes = listOf(
                Keyframe(0.00f, sumoBottom, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, sumoBottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.22f, passKnee, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.30f, hipExtend, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.46f, highPull, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, highPull, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.73f, hipExtend, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.81f, passKnee, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.89f, sumoBottom, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, sumoBottom, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.34f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.34f, 0.58f, PhaseKey.PULL, 0.50f, cueIndex = 2),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val uprightRow: ExerciseAnimationSpec = run {
        // World-space Bar IK: straight vertical close-to-body pull with high flared elbows above bar.
        val hang = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.125f, handTargetY = 0.910f, armBendDir = -1f, footAngle = 0f
        )
        val topPull = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.135f, handTargetY = 1.320f, armBendDir = -1f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "upright_row",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.195f, plateThickness = 0.034f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.88f, maxY = 1.95f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.22f,
                elbowFlareZ = 0.25f,
                defaultYawDeg = 32f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hang, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, hang, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.44f, topPull, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, topPull, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.88f, hang, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, hang, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val kbRow: ExerciseAnimationSpec = bentRow.derive(
        exerciseId = "kb_row",
        cycleDurationMs = 2800,
        prop = EquipmentProp.Kettlebell(
            bodyRadius = 0.086f,
            handleHeight = 0.082f,
            attachment = HandAttachment.RIGHT_ONLY
        ),
        lateral = bentRow.lateral.copy(gripHalfWidth = 0.24f, elbowFlareZ = 0.05f, defaultYawDeg = 28f)
    ) { kf ->
        val p = kf.pose
        // Keep free left arm softly hanging/braced while right hand pulls single-arm KB.
        kf.copy(pose = p.copy(farShoulderAngle = -126f, farElbowRelAngle = 22f))
    }

    val rdlBb: ExerciseAnimationSpec = run {
        // Romanian Deadlift: standing top -> slow hinge to mid-shin (bar never touches floor) -> hip drive.
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.110f, handTargetY = 0.905f, armBendDir = -1f, footAngle = 0f
        )
        val midHinge = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 32f,
            lumbarAngle = 58f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.115f, handTargetY = 0.760f, armBendDir = -1f, footAngle = 0f
        )
        val bottomShin = PoseAngles(
            anchorX = 0f, shinAngle = 86f, thighRelAngle = 56f,
            lumbarAngle = 30f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.120f, handTargetY = 0.480f, armBendDir = -1f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "rdl_bb",
            cycleDurationMs = 3200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.88f, maxY = 1.92f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = deadlift.lateral.copy(defaultYawDeg = 24f),
            keyframes = listOf(
                Keyframe(0.00f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, lockout, SegmentEasing.EASE_IN, feet),
                Keyframe(0.28f, midHinge, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.42f, bottomShin, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, bottomShin, SegmentEasing.EASE_IN, feet),
                Keyframe(0.72f, midHinge, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.86f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, lockout, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 2),
                PhaseWindow(0.56f, 0.86f, PhaseKey.DRIVE_UP, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 0)
            )
        )
    }

    // 13. Box-Elevated Hip Thrust (Feet pinned stationary on floor, upper back pivots on PlyoBox edge)
    val hipThrust: ExerciseAnimationSpec = run {
        val box = EquipmentProp.PlyoBox(x = -0.58f, width = 0.44f, height = 0.44f, depth = 0.56f)
        val bottom = PoseAngles(
            anchorX = 0.50f, anchorY = 0f,
            shinAngle = 108f, thighRelAngle = 122f, footAngle = 0f,
            lumbarAngle = 138f, thoracicRelAngle = 0f, neckRelAngle = 18f,
            shoulderAngle = -14f, elbowRelAngle = 18f
        )
        val lockout = PoseAngles(
            anchorX = 0.50f, anchorY = 0f,
            shinAngle = 92f, thighRelAngle = 88f, footAngle = 0f,
            lumbarAngle = 180f, thoracicRelAngle = 0f, neckRelAngle = -10f,
            shoulderAngle = -8f, elbowRelAngle = 16f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "hip_thrust",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = box,
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 0.96f, maxY = 1.05f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NEUTRAL_SPINE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.16f,
                kneeOutZ = 0.04f,
                gripHalfWidth = 0.22f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, bottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, lockout, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, bottom, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.58f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.86f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        deadlift,
        dbDeadlift,
        rdlBb,
        bentRow,
        pendlayRow,
        dbRow,
        kbRow,
        goodMorningBb,
        goodMorningBw,
        kbSwing,
        sdlhpKb,
        uprightRow,
        hipThrust
    )
}
