package com.wodgen.ultimate.engine.animation

/**
 * Unified registry of all 113 authored 3D exercise form animations (100% coverage of exercises.json),
 * organized cleanly across 14 modular movement-family packs:
 * - [SquatAnimations] (7): air_squat, bs_bb, fs_bb, ohs_bb, goblet, fs_db, sumo_squat
 * - [LungeBoxSquatAnimations] (10): lunge_weighted, oh_lunge_db, reverse_lunge, jumping_lunge, pistol, wall_sit, box_step_up, box_step_over, wall_ball, cluster
 * - [HingeRowAnimations] (10): dl_bb, db_dl, bent_row, pendlay_row, db_row, good_morning_bb, good_morning_bw, kb_swing, sdlhp_kb, upright_row
 * - [OlympicHingeAnimations] (12): clean_bb, pwr_clean, snatch_bb, pwr_snatch, snatch_db, db_snatch_hang, db_clean, devil_press, sl_deadlift, glute_bridge, single_leg_glute_bridge, back_extension
 * - [PressPushAnimations] (6): pushup, strict_press_bb, push_press_bb, push_press_db, thruster_bb, db_thruster
 * - [PushInvertedAnimations] (9): push_jerk_bb, bench_press, hspu, hswalk, wall_walk, ring_dip, dip_bar, burpee, bbjo
 * - [PullGymnasticsAnimations] (6): ring_row, pullup, strict_pullup, c2b, knee_raise, ttb
 * - [GymnasticsSkillsAnimations] (5): bmu, rmu, rope_climb, renegade, l_sit
 * - [CoreFloorAnimations] (3): situp, weighted_situp, v_up
 * - [PlankIsometricAnimations] (11): plank, side_plank, copenhagen_plank, plank_shoulder_tap, plank_reach, hollow_rock, superman, dead_bug, bird_dog, flutter_kick, bicycle_crunch
 * - [DynamicCoreAnimations] (12): leg_raise, reverse_crunch, tuck_crunch, russian_twist, windshield_wiper, dragon_flag, ab_rollout, side_bend_db, medball_slam, farmers_walk, tgu, ghd_situp
 * - [CardioPlyoAnimations] (2): box_jump, tuck_jump
 * - [LocomotionJumpAnimations] (16): du, su, jumprope_crossover, run, high_knees, butt_kicks, stair_climb, shuttle_run, broad_jump, pogo_jump, jumping_jack, lateral_hop, burpee_broad_jump, inchworm, bear_crawl, mtn_climber
 * - [MachineCardioAnimations] (4): row, bike, ski, sled_drag
 */
object ExerciseAnimationCatalog {

    private val specsById: Map<String, ExerciseAnimationSpec> = buildList {
        addAll(SquatAnimations.all)
        addAll(LungeBoxSquatAnimations.all)
        addAll(HingeRowAnimations.all)
        addAll(OlympicHingeAnimations.all)
        addAll(PressPushAnimations.all)
        addAll(PushInvertedAnimations.all)
        addAll(PullGymnasticsAnimations.all)
        addAll(GymnasticsSkillsAnimations.all)
        addAll(CoreFloorAnimations.all)
        addAll(PlankIsometricAnimations.all)
        addAll(DynamicCoreAnimations.all)
        addAll(CardioPlyoAnimations.all)
        addAll(LocomotionJumpAnimations.all)
        addAll(MachineCardioAnimations.all)
    }.associateBy { it.exerciseId }

    fun get(exerciseId: String): ExerciseAnimationSpec? = specsById[exerciseId]

    fun hasAnimation(exerciseId: String): Boolean = exerciseId in specsById

    fun allSpecs(): Collection<ExerciseAnimationSpec> = specsById.values
}
