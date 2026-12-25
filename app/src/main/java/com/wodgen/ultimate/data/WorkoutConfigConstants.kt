package com.wodgen.ultimate.data

object WorkoutConfigConstants {
    val CLASH_TAGS: Set<String> = setOf("shoulders", "legs", "grip", "core", "overhead")

    val FOCUS_PATTERNS: Map<String, Set<String>> = mapOf(
        "Cardio" to setOf("Cardio"),
        "Strength" to setOf("Squat", "Hinge", "Push", "Pull"),
        "Gymnastics" to setOf("Pull", "Core", "Push"),
        "Core" to setOf("Core")
    )

    val INTERVAL_TEMPLATES: Set<String> = setOf("EMOM", "Tabata", "Death By")

    const val BUY_IN_CHANCE = 0.2
    const val BUY_IN_MIN_DURATION = 10
    const val BUY_IN_CALORIES = 40
    const val BUY_IN_DEFAULT_REPS = 50

    val BUY_IN_PATTERNS: Map<String, List<String>> = mapOf(
        "Default" to listOf("Cardio", "Core"),
        "Cardio" to listOf("Core"),
        "Core" to listOf("Cardio"),
        "Strength" to listOf("Cardio")
    )

    // Excluded from buy-in: high-impact plyo, rhabdo/high-strain core, ambiguous/slow openers.
    val BUY_IN_EXCLUDED_IDS: Set<String> = setOf(
        "inchworm", "bear_crawl", "broad_jump", "box_jump", "box_jump_over", "tuck_jump", "pogo_jump", "high_knees",
        "ghd_situp", "ttb", "v_up", "windshield_wiper", "ab_rollout", "medball_slam",
        "stair_climb", "burpee_broad_jump"
    )

    // Slow setup / heavy barbell lifts unsuitable for 20-second Tabata sprint intervals.
    val TABATA_EXCLUDED_IDS: Set<String> = setOf(
        "tgu", "rope_climb", "wall_walk", "hswalk", "farmers_walk", "sled_drag", "sled_push",
        "clean_bb", "snatch_bb", "ohs_bb", "cluster", "dl_bb", "rdl_bb", "bs_bb", "fs_bb",
        "bench_press", "good_morning_bb", "pendlay_row", "bent_row", "thruster_bb",
        "pwr_clean", "hang_pwr_clean", "pwr_snatch", "hang_pwr_snatch", "push_jerk_bb", "split_jerk_bb", "strict_press_bb", "push_press_bb", "upright_row"
    )

    const val SCALED_MULTIPLIER = 0.8
    const val BEGINNER_MULTIPLIER = 0.6
    const val DEFAULT_REPS = 15
    const val INTENSITY_HIGH_REPS = 10
    const val INTENSITY_VERY_HIGH_REPS = 6
    const val SPECIAL_DU_REPS = 40
    const val SPECIAL_SU_REPS = 60
    const val SPECIAL_SCALED_SU_REPS = 45
    const val SPECIAL_BEGINNER_JUMP_REPS = 30

    const val DURATION_SHORT = 12
    const val DURATION_EXTRA_LONG = 45
    const val DURATION_EXTREME = 80

    const val MACHINE_REPS_EXTREME = 25
    const val MACHINE_REPS_EXTRA_LONG = 20
    const val MACHINE_REPS_SHORT = 10
    const val MACHINE_REPS_DEFAULT = 15

    const val RUN_EXTREME = "1000m"
    const val RUN_EXTRA_LONG = "800m"
    const val RUN_SHORT = "200m"
    const val RUN_DEFAULT = "400m"

    val NON_CALORIE_MACHINE_IDS: Set<String> = setOf("sled_drag", "sled_push")
    val JUMP_ROPE_IDS: Set<String> = setOf("du", "su", "jumprope_crossover")

    // Buy-in may use these fixed-prescription moves; other distance/time/fixed-count moves are excluded.
    val BUY_IN_MONOSTRUCTURAL_IDS: Set<String> = setOf("run", "shuttle_run", "sled_drag", "sled_push", "row", "bike", "ski")

    // Ordered fallback chains so substitutions degrade cleanly based on enabled gear and focus.
    val SUBSTITUTIONS: Map<String, Map<String, List<String>>> = mapOf(
        "Beginner" to mapOf(
            "hspu" to listOf("pushup"),
            "bmu" to listOf("ring_row", "db_row", "kb_row", "bent_row"),
            "rmu" to listOf("ring_row", "db_row", "kb_row", "bent_row"),
            "c2b" to listOf("ring_row", "db_row", "kb_row", "bent_row"),
            "strict_pullup" to listOf("ring_row", "db_row", "kb_row", "bent_row"),
            "rope_climb" to listOf("ring_row", "db_row", "kb_row", "bent_row"),
            "pistol" to listOf("reverse_lunge", "air_squat"),
            "du" to listOf("su"),
            "jumprope_crossover" to listOf("su"),
            "ttb" to listOf("situp", "dead_bug"),
            "tgu" to listOf("dead_bug", "bird_dog"),
            "hswalk" to listOf("bear_crawl"),
            "wall_walk" to listOf("plank_shoulder_tap"),
            "ring_dip" to listOf("pushup"),
            "ring_pushup" to listOf("pushup"),
            "dragon_flag" to listOf("hollow_rock", "dead_bug"),
            "ohs_bb" to listOf("goblet", "kb_goblet", "air_squat"),
            "thruster_bb" to listOf("goblet", "kb_goblet", "air_squat"),
            "clean_bb" to listOf("db_clean", "kb_swing", "glute_bridge"),
            "snatch_bb" to listOf("db_snatch_hang", "kb_swing", "glute_bridge"),
            "push_jerk_bb" to listOf("strict_press_bb", "push_press_db", "pushup"),
            "split_jerk_bb" to listOf("push_press_bb", "push_press_db", "pushup"),
            "cluster" to listOf("goblet", "kb_goblet", "air_squat"),
            "db_thruster" to listOf("goblet", "kb_goblet", "air_squat"),
            "devil_press" to listOf("db_dl", "glute_bridge"),
            "oh_lunge_db" to listOf("reverse_lunge", "air_squat"),
            "jumping_lunge" to listOf("reverse_lunge", "air_squat"),
            "bbjo" to listOf("box_step_up", "pushup"),
            "box_jump_over" to listOf("box_step_up", "air_squat"),
            "burpee_broad_jump" to listOf("jumping_jack")
        ),
        "Scaled" to mapOf(
            "hspu" to listOf("pike_pushup", "push_press_db", "pushup"),
            "bmu" to listOf("pullup", "ring_row", "db_row", "kb_row"),
            "rmu" to listOf("pullup", "ring_row", "db_row", "kb_row"),
            "c2b" to listOf("pullup", "ring_row", "db_row", "kb_row"),
            "strict_pullup" to listOf("pullup", "ring_row", "db_row", "kb_row"),
            "rope_climb" to listOf("pullup", "ring_row", "db_row", "kb_row"),
            "pistol" to listOf("lunge_weighted", "reverse_lunge"),
            "du" to listOf("su"),
            "jumprope_crossover" to listOf("su"),
            "ttb" to listOf("v_up", "knee_raise", "situp"),
            "tgu" to listOf("weighted_situp", "hollow_rock"),
            "hswalk" to listOf("bear_crawl"),
            "wall_walk" to listOf("plank_shoulder_tap"),
            "ring_dip" to listOf("dip_bar", "pushup"),
            "ring_pushup" to listOf("pushup"),
            "dragon_flag" to listOf("leg_raise", "hollow_rock"),
            "ohs_bb" to listOf("fs_bb", "goblet", "kb_goblet", "air_squat"),
            "thruster_bb" to listOf("fs_bb", "goblet", "kb_goblet", "air_squat"),
            "clean_bb" to listOf("pwr_clean", "db_clean", "kb_swing"),
            "snatch_bb" to listOf("pwr_snatch", "snatch_db", "kb_swing"),
            "push_jerk_bb" to listOf("push_press_bb", "push_press_db", "pushup"),
            "split_jerk_bb" to listOf("push_jerk_bb", "push_press_bb", "push_press_db", "pushup"),
            "cluster" to listOf("fs_bb", "fs_db", "goblet", "kb_goblet", "air_squat"),
            "db_thruster" to listOf("fs_db", "goblet", "kb_goblet", "air_squat"),
            "devil_press" to listOf("db_clean", "burpee"),
            "oh_lunge_db" to listOf("lunge_weighted", "reverse_lunge"),
            "jumping_lunge" to listOf("lunge_weighted", "reverse_lunge"),
            "bbjo" to listOf("box_jump", "box_step_over", "burpee"),
            "box_jump_over" to listOf("box_step_over", "box_jump"),
            "burpee_broad_jump" to listOf("burpee", "broad_jump")
        )
    )
}
