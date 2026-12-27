package com.wodgen.ultimate.engine.animation

data class AnimationPack(
    val key: String,
    val title: String,
    val specs: List<ExerciseAnimationSpec>
)

/**
 * Unified registry of all 142 authored 3D exercise form animations (100% coverage of exercises.json),
 * organized cleanly across 15 modular movement-family packs.
 */
object ExerciseAnimationCatalog {

    val packs: List<AnimationPack> = listOf(
        AnimationPack("squat", "Squat", SquatAnimations.all),
        AnimationPack("lunge_box", "Lunge & Box Squat", LungeBoxSquatAnimations.all),
        AnimationPack("hinge_row", "Hinge & Row", HingeRowAnimations.all),
        AnimationPack("olympic", "Olympic & Hinge", OlympicHingeAnimations.all),
        AnimationPack("press_push", "Press & Push", PressPushAnimations.all),
        AnimationPack("push_inverted", "Push & Inverted", PushInvertedAnimations.all),
        AnimationPack("pull_gymnastics", "Pull & Gymnastics", PullGymnasticsAnimations.all),
        AnimationPack("gymnastics_skills", "Gymnastics Skills", GymnasticsSkillsAnimations.all),
        AnimationPack("core_floor", "Core Floor", CoreFloorAnimations.all),
        AnimationPack("plank_iso", "Plank & Isometric", PlankIsometricAnimations.all),
        AnimationPack("dynamic_core", "Dynamic Core", DynamicCoreAnimations.all),
        AnimationPack("cardio_plyo", "Cardio & Plyo", CardioPlyoAnimations.all),
        AnimationPack("locomotion", "Locomotion & Jump", LocomotionJumpAnimations.all),
        AnimationPack("machine_cardio", "Machine Cardio", MachineCardioAnimations.all),
        AnimationPack("strength_gym", "Strength Gym", StrengthGymAnimations.all)
    ).map { pack ->
        pack.copy(
            specs = pack.specs.map { spec ->
                spec.copy(viewport = StageCamera3D.autoFitViewport(spec))
            }
        )
    }

    private val specsById: Map<String, ExerciseAnimationSpec> =
        packs.flatMap { it.specs }.associateBy { it.exerciseId }

    private val packKeyByExerciseId: Map<String, String> =
        packs.flatMap { pack -> pack.specs.map { it.exerciseId to pack.key } }.toMap()

    fun get(exerciseId: String): ExerciseAnimationSpec? = specsById[exerciseId]

    fun hasAnimation(exerciseId: String): Boolean = exerciseId in specsById

    fun packKeyFor(exerciseId: String): String = packKeyByExerciseId[exerciseId] ?: "unknown"

    fun specsForPack(packKey: String): List<ExerciseAnimationSpec> =
        packs.firstOrNull { it.key.equals(packKey, ignoreCase = true) }?.specs.orEmpty()

    fun allSpecs(): Collection<ExerciseAnimationSpec> = specsById.values
}
