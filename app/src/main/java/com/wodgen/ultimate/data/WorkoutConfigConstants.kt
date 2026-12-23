package com.wodgen.ultimate.data

object WorkoutConfigConstants {
    val CLASH_TAGS: Set<String> = setOf("shoulders", "legs", "grip", "core", "overhead")

    val FOCUS_PATTERNS: Map<String, Set<String>> = mapOf(
        "Cardio" to setOf("Cardio"),
        "Strength" to setOf("Squat", "Hinge", "Push", "Pull"),
        "Gymnastics" to setOf("Pull", "Core", "Push"),
        "Core" to setOf("Core")
    )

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
    // Excluded from buy-in counts: awkward/high-impact plyo, ambiguous unit (bear_crawl), or warmup-like (inchworm).
    val BUY_IN_EXCLUDED_IDS: Set<String> = setOf(
        "inchworm", "bear_crawl", "broad_jump", "box_jump", "tuck_jump", "pogo_jump", "high_knees"
    )

    const val BEGINNER_MULTIPLIER = 0.6
    const val DEFAULT_REPS = 15
    const val INTENSITY_HIGH_REPS = 10
    const val INTENSITY_VERY_HIGH_REPS = 6
    const val SPECIAL_DU_REPS = 40
    const val SPECIAL_SU_REPS = 60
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

    val NON_CALORIE_MACHINE_IDS: Set<String> = setOf("sled_drag")
    val JUMP_ROPE_IDS: Set<String> = setOf("du", "su", "jumprope_crossover")
    // Buy-in may use these fixed-prescription moves; other distance/time/fixed-count moves are excluded.
    val BUY_IN_MONOSTRUCTURAL_IDS: Set<String> = setOf("run", "shuttle_run", "sled_drag", "row", "row_sprint", "bike", "bike_sprint", "ski", "ski_sprint")

    val SUBSTITUTIONS: Map<String, Map<String, String>> = mapOf(
        "Beginner" to mapOf(
            "hspu" to "push_press_db",
            "bmu" to "pullup",
            "rmu" to "pullup",
            "c2b" to "pullup",
            "pistol" to "goblet",
            "du" to "su",
            "jumprope_crossover" to "su",
            "ttb" to "situp",
            "hswalk" to "bear_crawl",
            "wall_walk" to "plank_shoulder_tap",
            "strict_pullup" to "ring_row",
            "rope_climb" to "ring_row",
            "ring_dip" to "pushup",
            "dragon_flag" to "hollow_rock",
            "ohs_bb" to "goblet",
            "clean_bb" to "db_clean",
            "snatch_bb" to "db_snatch_hang",
            "cluster" to "db_thruster",
            "devil_press" to "burpee",
            "oh_lunge_db" to "lunge_weighted",
            "jumping_lunge" to "lunge_weighted",
            "burpee_broad_jump" to "burpee",
            "wall_ball_target" to "wall_ball"
        ),
        "Scaled" to mapOf(
            "hspu" to "push_press_db",
            "bmu" to "pullup",
            "rmu" to "c2b",
            "pistol" to "lunge_weighted",
            "du" to "su",
            "jumprope_crossover" to "su",
            "ttb" to "v_up",
            "hswalk" to "bear_crawl",
            "wall_walk" to "plank_shoulder_tap",
            "strict_pullup" to "pullup",
            "rope_climb" to "pullup",
            "ring_dip" to "dip_bar",
            "dragon_flag" to "leg_raise",
            "ohs_bb" to "fs_bb",
            "cluster" to "thruster_bb",
            "jumping_lunge" to "lunge_weighted",
            "burpee_broad_jump" to "burpee",
            "wall_ball_target" to "wall_ball"
        )
    )
}
