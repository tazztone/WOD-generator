package com.wodgen.ultimate.engine.animation

/**
 * Registry of authored exercise form animations (6 base archetypes + 14 variants + 14 expansions = 34 movements).
 */
object ExerciseAnimationCatalog {

    private fun ExerciseAnimationSpec.derive(
        exerciseId: String,
        cycleDurationMs: Int = this.cycleDurationMs,
        prop: EquipmentProp = this.prop,
        viewport: WorldRect = this.viewport,
        teachingFrameT: Float = this.teachingFrameT,
        formGuide: FormGuide = this.formGuide,
        motionPathTarget: MotionPathTarget = this.motionPathTarget,
        phases: List<PhaseWindow> = this.phases,
        lateral: LateralProfile = this.lateral,
        poseTransform: (Keyframe) -> Keyframe
    ): ExerciseAnimationSpec = copy(
        exerciseId = exerciseId,
        cycleDurationMs = cycleDurationMs,
        prop = prop,
        viewport = viewport,
        teachingFrameT = teachingFrameT,
        formGuide = formGuide,
        motionPathTarget = motionPathTarget,
        phases = phases,
        lateral = lateral,
        keyframes = keyframes.map(poseTransform)
    )

    // --- Squat family variants (reusing air_squat lower-body kinematics) ---

    private val backSquat = ExerciseAnimationArchetypes.airSquat.derive(
        exerciseId = "bs_bb",
        cycleDurationMs = 3300,
        prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.BACK_RACK),
        viewport = WorldRect(minX = -0.90f, minY = -0.10f, maxX = 0.92f, maxY = 2.00f),
        lateral = ExerciseAnimationArchetypes.airSquat.lateral.copy(
            gripHalfWidth = 0.35f,
            elbowFlareZ = 0.14f,
            defaultYawDeg = 28f
        )
    ) { kf ->
        val p = kf.pose
        val torso = p.lumbarAngle + p.thoracicRelAngle
        kf.copy(
            pose = p.copy(
                shoulderAngle = torso - 205f,
                elbowRelAngle = -162f
            )
        )
    }

    private val frontSquat = ExerciseAnimationArchetypes.airSquat.derive(
        exerciseId = "fs_bb",
        cycleDurationMs = 3300,
        prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.FRONT_RACK),
        viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.96f, maxY = 2.00f),
        lateral = ExerciseAnimationArchetypes.airSquat.lateral.copy(
            gripHalfWidth = 0.24f,
            elbowFlareZ = 0.04f,
            defaultYawDeg = 28f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 7f else p.lumbarAngle
        kf.copy(
            pose = p.copy(
                lumbarAngle = uprightLumbar,
                shoulderAngle = 0f,
                elbowRelAngle = 166f
            )
        )
    }

    private val overheadSquat = ExerciseAnimationArchetypes.airSquat.derive(
        exerciseId = "ohs_bb",
        cycleDurationMs = 3400,
        prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
        viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.96f, maxY = 2.40f),
        lateral = ExerciseAnimationArchetypes.airSquat.lateral.copy(
            gripHalfWidth = 0.42f,
            elbowFlareZ = 0.22f,
            defaultYawDeg = 32f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 8f else p.lumbarAngle
        val armOverhead = if (p.lumbarAngle < 80f) 86f else 90f
        kf.copy(
            pose = p.copy(
                lumbarAngle = uprightLumbar,
                shoulderAngle = armOverhead,
                elbowRelAngle = 0f
            )
        )
    }

    private val gobletSquat = ExerciseAnimationArchetypes.airSquat.derive(
        exerciseId = "goblet",
        cycleDurationMs = 3100,
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.VERTICAL_GOBLET
        ),
        lateral = ExerciseAnimationArchetypes.airSquat.lateral.copy(
            gripHalfWidth = 0.075f,
            elbowFlareZ = 0.02f,
            defaultYawDeg = 30f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 6f else p.lumbarAngle
        val torso = uprightLumbar + p.thoracicRelAngle
        kf.copy(
            pose = p.copy(
                lumbarAngle = uprightLumbar,
                shoulderAngle = torso - 165f,
                elbowRelAngle = 145f
            )
        )
    }

    private val dbFrontSquat = ExerciseAnimationArchetypes.airSquat.derive(
        exerciseId = "fs_db",
        cycleDurationMs = 3200,
        prop = EquipmentProp.Dumbbell(headRadius = 0.065f, handleHalfLen = 0.055f),
        lateral = ExerciseAnimationArchetypes.airSquat.lateral.copy(
            gripHalfWidth = 0.22f,
            elbowFlareZ = 0.04f,
            defaultYawDeg = 30f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 6f else p.lumbarAngle
        kf.copy(
            pose = p.copy(
                lumbarAngle = uprightLumbar,
                shoulderAngle = -35f,
                elbowRelAngle = 150f
            )
        )
    }

    private val sumoSquat = ExerciseAnimationArchetypes.airSquat.derive(
        exerciseId = "sumo_squat",
        cycleDurationMs = 3000,
        lateral = LateralProfile(
            stanceHalfWidth = 0.31f,
            kneeOutZ = 0.085f,
            toeOutZ = 0.075f,
            gripHalfWidth = 0.16f,
            elbowFlareZ = 0.02f,
            defaultYawDeg = 34f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 8f else p.lumbarAngle
        val armAngle = if (p.lumbarAngle < 80f) 14f else p.shoulderAngle
        kf.copy(
            pose = p.copy(
                lumbarAngle = uprightLumbar,
                shoulderAngle = armAngle
            )
        )
    }

    // --- Hinge & Rowing family variants (reusing dl_bb hinge stance & bar kinematics) ---

    private val dbDeadlift = ExerciseAnimationArchetypes.deadlift.derive(
        exerciseId = "db_dl",
        cycleDurationMs = 3000,
        prop = EquipmentProp.Dumbbell(headRadius = 0.068f, handleHalfLen = 0.055f),
        formGuide = FormGuide.NONE,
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
                lumbarAngle = if (isBottom) 24f else p.lumbarAngle,
                shoulderAngle = if (isBottom) -90f else p.shoulderAngle
            ),
            contacts = setOf(Contact.FEET_FLAT)
        )
    }

    private val bentRow: ExerciseAnimationSpec = run {
        val hingeHang = PoseAngles(
            anchorX = 0f, shinAngle = 83f, thighRelAngle = 68f,
            lumbarAngle = 42f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            shoulderAngle = -90f, elbowRelAngle = 0f, footAngle = 0f
        )
        val hingeRow = hingeHang.copy(
            shoulderAngle = 175f,
            elbowRelAngle = 110f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "bent_row",
            cycleDurationMs = 2800,
            skeleton = ExerciseAnimationArchetypes.defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.86f, maxY = 1.65f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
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

    private val pendlayRow = bentRow.derive(
        exerciseId = "pendlay_row",
        cycleDurationMs = 2900,
        prop = EquipmentProp.Barbell(plateRadius = 0.225f, mount = BarbellMount.HANDS),
        viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.90f, maxY = 1.50f)
    ) { kf ->
        val isRowing = kf.pose.shoulderAngle > 0f
        val base = PoseAngles(
            anchorX = 0f, shinAngle = 84f, thighRelAngle = 70f,
            lumbarAngle = 12f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            shoulderAngle = if (isRowing) 148f else -90f,
            elbowRelAngle = if (isRowing) 122f else 0f,
            footAngle = 0f
        )
        kf.copy(
            pose = base,
            contacts = if (isRowing) setOf(Contact.FEET_FLAT) else setOf(Contact.FEET_FLAT, Contact.BAR_ON_FLOOR)
        )
    }

    private val dbRow = bentRow.derive(
        exerciseId = "db_row",
        cycleDurationMs = 2800,
        prop = EquipmentProp.Dumbbell(headRadius = 0.068f, handleHalfLen = 0.055f)
    ) { it }

    private val goodMorningBb = ExerciseAnimationArchetypes.deadlift.derive(
        exerciseId = "good_morning_bb",
        cycleDurationMs = 3200,
        prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.BACK_RACK),
        viewport = WorldRect(minX = -0.90f, minY = -0.10f, maxX = 0.94f, maxY = 2.00f),
        teachingFrameT = 0.49f,
        formGuide = FormGuide.NONE,
        motionPathTarget = MotionPathTarget.HIP,
        lateral = LateralProfile(
            stanceHalfWidth = 0.145f,
            gripHalfWidth = 0.34f,
            elbowFlareZ = 0.14f,
            defaultYawDeg = 26f
        ),
        phases = listOf(
            PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 0),
            PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
            PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
            PhaseWindow(0.56f, 0.86f, PhaseKey.DRIVE_UP, 0.72f, cueIndex = 2),
            PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
        )
    ) { kf ->
        // Invert deadlift timing: start tall (SET), hinge to horizontal (BOTTOM), drive back up.
        val t = kf.t
        val base = when {
            t <= 0.16f || t >= 0.88f -> PoseAngles(
                anchorX = 0f, shinAngle = 88f, thighRelAngle = 6f,
                lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f, footAngle = 0f
            )
            t in 0.42f..0.60f -> PoseAngles(
                anchorX = 0f, shinAngle = 85f, thighRelAngle = 48f,
                lumbarAngle = 16f, thoracicRelAngle = 1f, neckRelAngle = 0f, footAngle = 0f
            )
            else -> PoseAngles(
                anchorX = 0f, shinAngle = 86f, thighRelAngle = 28f,
                lumbarAngle = 52f, thoracicRelAngle = 1f, neckRelAngle = 0f, footAngle = 0f
            )
        }
        val torso = base.lumbarAngle + base.thoracicRelAngle
        kf.copy(
            pose = base.copy(
                shoulderAngle = torso - 205f,
                elbowRelAngle = -162f
            ),
            contacts = setOf(Contact.FEET_FLAT)
        )
    }

    // --- Pull-Up family variants (reusing pullup overhead bar IK) ---

    private val strictPullup = ExerciseAnimationArchetypes.pullup.derive(
        exerciseId = "strict_pullup",
        cycleDurationMs = 3400
    ) { kf ->
        kf.copy(
            pose = kf.pose.copy(
                shinAngle = 94f,
                thighRelAngle = 0f,
                footAngle = -30f
            )
        )
    }

    private val chestToBar = ExerciseAnimationArchetypes.pullup.derive(
        exerciseId = "c2b",
        cycleDurationMs = 2900,
        viewport = WorldRect(minX = -0.78f, minY = 0.05f, maxX = 0.84f, maxY = 2.82f)
    ) { kf ->
        val isPeak = kf.pose.anchorY > 2.25f
        kf.copy(
            pose = kf.pose.copy(
                anchorX = if (isPeak) -0.09f else kf.pose.anchorX,
                anchorY = if (isPeak) 2.40f else kf.pose.anchorY,
                lumbarAngle = if (isPeak) 99f else kf.pose.lumbarAngle
            )
        )
    }

    // --- Core family variant (reusing situp seated hip anchor + AbMat) ---

    private val weightedSitup = ExerciseAnimationArchetypes.situp.derive(
        exerciseId = "weighted_situp",
        cycleDurationMs = 3100,
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.065f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.LATERAL_Z
        ),
        viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 1.06f, maxY = 1.12f),
        lateral = ExerciseAnimationArchetypes.situp.lateral.copy(gripHalfWidth = 0.08f, defaultYawDeg = 26f),
        phases = listOf(
            PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
            PhaseWindow(0.14f, 0.44f, PhaseKey.CURL_UP, 0.28f, cueIndex = 1),
            PhaseWindow(0.44f, 0.58f, PhaseKey.REACH, 0.50f, cueIndex = 1),
            PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
            PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
        )
    ) { kf ->
        val p = kf.pose
        val torso = p.lumbarAngle + p.thoracicRelAngle
        kf.copy(
            pose = p.copy(
                shoulderAngle = torso - 155f,
                elbowRelAngle = 140f
            ),
            contacts = setOf(Contact.FEET_FLAT)
        )
    }

    private val specsById: Map<String, ExerciseAnimationSpec> = listOf(
        // Base archetypes (6)
        ExerciseAnimationArchetypes.airSquat,
        ExerciseAnimationArchetypes.ringRow,
        ExerciseAnimationArchetypes.pushup,
        ExerciseAnimationArchetypes.deadlift,
        ExerciseAnimationArchetypes.pullup,
        ExerciseAnimationArchetypes.situp,
        // Squat variants (6)
        backSquat,
        frontSquat,
        overheadSquat,
        gobletSquat,
        dbFrontSquat,
        sumoSquat,
        // Hinge & row variants (5)
        dbDeadlift,
        bentRow,
        pendlayRow,
        dbRow,
        goodMorningBb,
        // Pull-up variants (2)
        strictPullup,
        chestToBar,
        // Core variants (1)
        weightedSitup
    ).plus(ExerciseAnimationExpansions.all).associateBy { it.exerciseId }

    fun get(exerciseId: String): ExerciseAnimationSpec? = specsById[exerciseId]

    fun hasAnimation(exerciseId: String): Boolean = exerciseId in specsById

    fun allSpecs(): Collection<ExerciseAnimationSpec> = specsById.values
}
