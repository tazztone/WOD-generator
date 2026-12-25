package com.wodgen.ultimate.engine.animation

/**
 * Shared authoring helpers and default anatomical rig used across all modular movement-family packs.
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object AnimationAuthoringHelpers {
    val defaultSkeleton = Skeleton()

    fun ExerciseAnimationSpec.derive(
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
}
