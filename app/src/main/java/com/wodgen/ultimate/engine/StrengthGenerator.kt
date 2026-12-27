package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.StrengthConfig
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import java.security.SecureRandom
import java.util.UUID

/**
 * High-level strength split programs grouping related training days.
 */
enum class SplitProgram(val id: String, val days: List<String>) {
    FULL_BODY("full_body", listOf("Full Body")),
    UPPER_LOWER("upper_lower", listOf("Upper", "Lower")),
    PUSH_PULL_LEGS("ppl", listOf("Push", "Pull", "Legs"))
}

/**
 * Pure Kotlin structured Strength Training workout generator.
 * Produces split-based, goal-prescribed strength sessions ordered from primary compounds
 * to accessories and isolations, with optional muscle focus area emphasis, superset pairing,
 * and tailored ramp-up warmups.
 */
object StrengthGenerator {
    private val random = SecureRandom()

    val SPLITS: List<String> = listOf("Full Body", "Upper", "Lower", "Push", "Pull", "Legs")
    val LEGACY_SPLITS: Set<String> = setOf("Glutes")
    val GOALS: List<String> = listOf("Strength", "Hypertrophy", "Powerbuilding", "Endurance")
    val FOCUS_AREAS: List<String> = listOf(
        "Glutes", "Core", "Arms", "Shoulders", "Back", "Chest", "Quads", "Hamstrings"
    )

    val FOCUS_MUSCLES: Map<String, Set<String>> = mapOf(
        "Glutes" to setOf("glutes"),
        "Core" to setOf("core"),
        "Arms" to setOf("biceps", "triceps", "forearms"),
        "Shoulders" to setOf("shoulders", "rear_delts", "traps"),
        "Back" to setOf("lats", "upper_back", "traps"),
        "Chest" to setOf("chest"),
        "Quads" to setOf("quads"),
        "Hamstrings" to setOf("hamstrings")
    )

    private val FOCUS_PATTERNS: Map<String, Set<String>> = mapOf(
        "Glutes" to setOf("Hinge", "Squat"),
        "Core" to setOf("Core"),
        "Arms" to setOf("Push", "Pull"),
        "Shoulders" to setOf("Push", "Pull"),
        "Back" to setOf("Pull", "Hinge"),
        "Chest" to setOf("Push"),
        "Quads" to setOf("Squat"),
        "Hamstrings" to setOf("Hinge")
    )

    // Metcon/cardio/plyo/skill drills excluded from structured strength training sessions.
    private val STRENGTH_EXCLUDED_IDS: Set<String> = setOf(
        "run", "shuttle_run", "row", "bike", "ski", "du", "su", "jumprope_crossover",
        "burpee", "bbjo", "burpee_broad_jump", "mtn_climber", "jumping_jack", "high_knees",
        "butt_kicks", "lateral_hop", "pogo_jump", "broad_jump", "tuck_jump", "box_jump",
        "box_jump_over", "wall_ball", "medball_slam", "bear_crawl", "inchworm", "stair_climb",
        "hswalk", "wall_walk", "rope_climb", "tgu", "devil_press", "cluster",
        "clean_bb", "snatch_bb", "pwr_clean", "hang_pwr_clean", "pwr_snatch", "hang_pwr_snatch",
        "snatch_db", "db_snatch_hang", "kb_snatch", "db_clean", "kb_clean",
        "thruster_bb", "db_thruster", "push_jerk_bb", "split_jerk_bb",
        "bmu", "rmu", "kipping_pullup", "jumping_lunge", "skater_jump", "sled_drag", "sled_push"
    )

    // Primary compound anchors prioritized for slot 1 (and slot 2 on Full Body / Upper / Lower / Glutes).
    private val PRIMARY_COMPOUND_IDS: Set<String> = setOf(
        "bs_bb", "fs_bb", "dl_bb", "rdl_bb", "db_rdl", "bench_press", "db_bench_press", "incline_db_press",
        "strict_press_bb", "push_press_bb", "push_press_db", "bent_row", "pendlay_row",
        "strict_pullup", "pullup", "chinup", "c2b", "bb_hip_thrust", "db_hip_thrust", "hip_thrust",
        "dip_bar", "ring_dip", "bulgarian_split_squat", "goblet", "kb_goblet", "db_sumo_squat",
        "kb_sumo_deadlift", "db_dl", "db_row", "kb_row", "pushup"
    )

    private val ISOLATION_IDS: Set<String> = setOf(
        "db_lateral_raise", "db_tricep_ext", "skull_crusher", "bb_bicep_curl", "db_bicep_curl",
        "db_hammer_curl", "db_rear_delt_fly", "bb_shrug", "standing_calf_raise",
        "glute_bridge", "single_leg_glute_bridge", "frog_pump", "glute_kickback",
        "back_extension", "superman"
    )

    private val UPPER_PUSH_PATTERNS = setOf("Push")
    private val UPPER_PULL_PATTERNS = setOf("Pull")
    private val LOWER_PATTERNS = setOf("Squat", "Hinge")
    private val UPPER_PATTERNS = setOf("Push", "Pull")

    private data class SlotSpec(
        val allowedPatterns: Set<String>,
        val preferredRoles: List<String>,
        val slotRole: String
    )

    private data class Prescription(
        val sets: Int,
        val repRange: String,
        val restSeconds: Int,
        val rpeTarget: String
    )

    fun programForSplit(split: String): SplitProgram = when (split) {
        "Upper", "Lower", "Glutes" -> SplitProgram.UPPER_LOWER
        "Push", "Pull", "Legs" -> SplitProgram.PUSH_PULL_LEGS
        else -> SplitProgram.FULL_BODY
    }

    /**
     * Normalizes persisted or user-supplied split + focusArea pairs.
     * Legacy "Glutes" split transparently migrates to "Lower" with "Glutes" muscle emphasis.
     */
    fun normalizeSplitAndFocus(split: String, focusArea: String?): Pair<String, String?> {
        if (split == "Glutes") {
            return "Lower" to "Glutes"
        }
        val safeSplit = split.takeIf { it in SPLITS } ?: "Full Body"
        val compatible = compatibleFocusAreas(safeSplit)
        val safeFocus = focusArea?.takeIf { it in FOCUS_AREAS && it in compatible }
        return safeSplit to safeFocus
    }

    /**
     * Suggests the next training day in a multi-day [SplitProgram] based on the most recent
     * logged strength session matching that program (history is newest-first).
     */
    fun suggestedNextDay(program: SplitProgram, history: List<HistoryEntry>): String? {
        if (program.days.size <= 1) return null
        val lastMatchingSplit = history.firstNotNullOfOrNull { entry ->
            if (TrainingMode.fromId(entry.mode) != TrainingMode.STRENGTH) return@firstNotNullOfOrNull null
            val rawSplit = entry.strengthSplit ?: entry.template
            val (normalized, _) = normalizeSplitAndFocus(rawSplit, entry.strengthFocus)
            normalized.takeIf { it in program.days }
        } ?: return null
        val idx = program.days.indexOf(lastMatchingSplit)
        if (idx < 0) return null
        return program.days[(idx + 1) % program.days.size]
    }

    fun compatibleFocusAreas(split: String): Set<String> = when (split) {
        "Full Body" -> FOCUS_AREAS.toSet()
        "Lower", "Legs" -> setOf("Glutes", "Quads", "Hamstrings", "Core")
        "Glutes" -> setOf("Glutes", "Hamstrings", "Quads", "Core")
        "Upper" -> setOf("Chest", "Back", "Shoulders", "Arms", "Core")
        "Push" -> setOf("Chest", "Shoulders", "Arms", "Core")
        "Pull" -> setOf("Back", "Arms", "Shoulders", "Core")
        else -> FOCUS_AREAS.toSet()
    }

    fun naturalSplitForFocus(focusArea: String): String = when (focusArea) {
        "Glutes", "Quads", "Hamstrings" -> "Lower"
        "Chest", "Back", "Shoulders", "Arms" -> "Upper"
        else -> "Full Body"
    }

    fun matchesFocus(ex: Exercise, focusArea: String?): Boolean {
        if (focusArea.isNullOrBlank()) return false
        val targetMuscles = FOCUS_MUSCLES[focusArea] ?: return false
        return ex.muscles.any { it in targetMuscles }
    }

    fun isPrimaryFocusMatch(ex: Exercise, focusArea: String?): Boolean {
        if (focusArea.isNullOrBlank()) return false
        val targetMuscles = FOCUS_MUSCLES[focusArea] ?: return false
        return ex.muscles.firstOrNull() in targetMuscles
    }

    fun focusQuotaForCount(targetCount: Int): Int = if (targetCount >= 5) 3 else 2

    fun recommendedExerciseCount(strengthConfig: StrengthConfig): Int {
        if (!strengthConfig.autoExerciseCount) {
            return strengthConfig.numExercises.coerceIn(3, 8)
        }
        val d = strengthConfig.duration.coerceIn(20, 90)
        val base = when {
            d <= 25 -> 3
            d <= 35 -> 4
            d <= 50 -> 5
            d <= 65 -> 6
            d <= 78 -> 7
            else -> 8
        }
        // Heavy Strength rest periods take longer per lift than Endurance circuits.
        val goalAdjust = when (strengthConfig.goal) {
            "Strength" -> if (d <= 45) -1 else 0
            "Endurance" -> if (d >= 45) 1 else 0
            else -> 0
        }
        return (base + goalAdjust).coerceIn(3, 8)
    }

    fun effectiveRole(ex: Exercise): String {
        if (ex.role in setOf("primary", "compound", "accessory", "isolation")) {
            if (ex.role == "compound" && ex.id in PRIMARY_COMPOUND_IDS && ex.equipment in setOf("Barbell", "Dumbbell", "Kettlebell", "PullupBar", "Box")) {
                return "primary"
            }
            return ex.role
        }
        return when {
            ex.id in ISOLATION_IDS -> "isolation"
            ex.id in PRIMARY_COMPOUND_IDS -> "primary"
            ex.pattern == "Core" -> "accessory"
            else -> "compound"
        }
    }

    data class StrengthPrescription(
        val sets: Int,
        val repRange: String,
        val restSeconds: Int,
        val rpeTarget: String
    )

    fun isMetconDrill(ex: Exercise): Boolean =
        ex.pattern == "Cardio" || ex.id in STRENGTH_EXCLUDED_IDS

    fun defaultPrescription(
        goal: String,
        role: String,
        difficulty: String,
        isFirstPrimary: Boolean = false
    ): StrengthPrescription {
        val rx = prescribe(goal, role, difficulty, isFirstPrimary)
        return StrengthPrescription(rx.sets, rx.repRange, rx.restSeconds, rx.rpeTarget)
    }

    fun buildWarmupForWorkout(
        split: String,
        focusArea: String?,
        exercises: List<WorkoutExercise>,
        forbiddenTags: Set<String>
    ): List<String> = buildWarmupSteps(split, focusArea, exercises, forbiddenTags)

    fun isStrengthEligible(
        ex: Exercise,
        config: WorkoutConfig,
        forbiddenTags: Set<String>
    ): Boolean {
        if (!EngineUtils.isExerciseValid(ex, config, forbiddenTags, requiredMode = "strength")) return false
        if (ex.pattern == "Cardio") return false
        if (ex.id in STRENGTH_EXCLUDED_IDS) return false
        if (config.difficulty == "Beginner" && ("skill" in ex.tags || ex.intensity == "High" && ex.equipment == "PullupBar")) {
            return false
        }
        return true
    }

    fun matchesSplit(ex: Exercise, split: String, focusArea: String? = null): Boolean {
        if (focusArea != null && focusArea in compatibleFocusAreas(split) && matchesFocus(ex, focusArea)) {
            if (focusArea == "Core" && ex.pattern == "Core") return true
        }
        return when (split) {
            "Upper" -> ex.pattern in UPPER_PATTERNS
            "Lower", "Legs" -> ex.pattern in LOWER_PATTERNS || ex.pattern == "Core"
            "Glutes" -> "glutes" in ex.muscles
            "Push" -> ex.pattern in UPPER_PUSH_PATTERNS
            "Pull" -> ex.pattern in UPPER_PULL_PATTERNS
            else -> ex.pattern in setOf("Squat", "Hinge", "Push", "Pull", "Core")
        }
    }

    fun countValidExercises(
        config: WorkoutConfig,
        exerciseDb: List<Exercise>,
        injuryMap: Map<String, List<String>>
    ): Int {
        val forbidden = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)
        val (split, focus) = normalizeSplitAndFocus(config.strengthConfig.split, config.strengthConfig.focusArea)
        val pool = exerciseDb.filter { isStrengthEligible(it, config, forbidden) }
        val splitMatched = pool.filter { matchesSplit(it, split, focus) }
        return if (splitMatched.isNotEmpty()) splitMatched.size else pool.size
    }

    fun generateWorkout(
        config: WorkoutConfig,
        exerciseDb: List<Exercise>,
        injuryMap: Map<String, List<String>>,
        recentExerciseIds: List<List<String>> = emptyList()
    ): Workout {
        val sc = config.strengthConfig
        val (split, focusArea) = normalizeSplitAndFocus(sc.split, sc.focusArea)
        val goal = sc.goal.takeIf { it in GOALS } ?: "Hypertrophy"
        val duration = sc.duration.coerceIn(20, 90)
        val forbiddenTags = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)

        val eligibleAll = exerciseDb
            .filter { isStrengthEligible(it, config, forbiddenTags) }
            .distinctBy { it.id }

        val primarySplitPool = eligibleAll.filter { matchesSplit(it, split, focusArea) }
        val splitPool = if (primarySplitPool.isNotEmpty()) primarySplitPool else eligibleAll

        val targetCount = minOf(recommendedExerciseCount(sc), splitPool.size.coerceAtLeast(1))
        val slotPlan = buildSlotPlan(split, targetCount, focusArea)
        val recentPenalty = Pipeline.recentPenalties(recentExerciseIds)
        val focusQuota = if (focusArea != null) focusQuotaForCount(targetCount) else 0

        val picked = mutableListOf<Pair<Exercise, String>>() // exercise -> slotRole
        val pickedIds = mutableSetOf<String>()
        var focusPickedCount = 0

        for (slot in slotPlan) {
            val remaining = splitPool.filter { it.id !in pickedIds }
                .ifEmpty { eligibleAll.filter { it.id !in pickedIds } }
            if (remaining.isEmpty()) break

            val chosen = pickForSlot(
                pool = remaining,
                slot = slot,
                split = split,
                focusArea = focusArea,
                focusNeedActive = focusArea != null && focusPickedCount < focusQuota,
                focusQuotaMet = focusArea != null && focusPickedCount >= focusQuota,
                alreadyPicked = picked.map { it.first },
                recentPenalty = recentPenalty,
                difficulty = config.difficulty
            ) ?: break

            picked.add(chosen to slot.slotRole)
            pickedIds.add(chosen.id)
            if (focusArea != null && matchesFocus(chosen, focusArea)) {
                focusPickedCount++
            }
        }

        // Order: primary -> compound -> accessory -> isolation
        val roleOrder = mapOf("primary" to 0, "compound" to 1, "accessory" to 2, "isolation" to 3)
        val ordered = picked.sortedWith(
            compareBy<Pair<Exercise, String>> { roleOrder[it.second] ?: 2 }
        )

        var workoutExercises = ordered.mapIndexed { idx, (ex, slotRole) ->
            val rx = prescribe(goal, slotRole, config.difficulty, idx == 0)
            WorkoutExercise(
                exercise = ex,
                reps = RepValue.Label("${rx.sets} × ${rx.repRange}"),
                sets = rx.sets,
                repRange = rx.repRange,
                restSeconds = rx.restSeconds,
                supersetGroup = null,
                rpeTarget = rx.rpeTarget,
                role = slotRole
            )
        }

        if (sc.supersetAccessories && workoutExercises.size >= 4) {
            workoutExercises = assignSupersetGroups(workoutExercises)
        }

        val warmupSteps = if (sc.includeWarmup) {
            buildWarmupSteps(split, focusArea, workoutExercises, forbiddenTags)
        } else {
            emptyList()
        }

        return Workout(
            id = "str-${UUID.randomUUID()}",
            mode = TrainingMode.STRENGTH.id,
            template = split,
            timeCap = duration,
            rounds = null,
            ladderScheme = null,
            exercises = workoutExercises,
            buyIn = null,
            isPartner = false,
            difficulty = config.difficulty,
            focus = goal,
            strengthSplit = split,
            strengthGoal = goal,
            strengthFocus = focusArea,
            generatedAt = WorkoutGenerator.nowIso(),
            warmup = warmupSteps,
            strength = null
        )
    }

    private fun buildSlotPlan(split: String, count: Int, focusArea: String?): List<SlotSpec> {
        val base: List<SlotSpec> = when (split) {
            "Full Body" -> listOf(
                SlotSpec(setOf("Squat"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Push"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Pull"), listOf("primary", "compound"), "compound"),
                SlotSpec(setOf("Hinge"), listOf("primary", "compound"), "compound"),
                SlotSpec(setOf("Push", "Pull", "Hinge", "Squat"), listOf("accessory", "isolation"), "accessory"),
                SlotSpec(setOf("Core"), listOf("accessory", "compound"), "accessory"),
                SlotSpec(setOf("Push", "Pull", "Squat", "Hinge"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Pull", "Push", "Core", "Hinge"), listOf("isolation", "accessory"), "isolation")
            )
            "Upper" -> listOf(
                SlotSpec(setOf("Push"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Pull"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Push"), listOf("compound", "accessory"), "compound"),
                SlotSpec(setOf("Pull"), listOf("compound", "accessory"), "compound"),
                SlotSpec(setOf("Push"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Pull"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Push", "Pull"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Pull", "Push"), listOf("isolation", "accessory"), "isolation")
            )
            "Lower", "Legs" -> listOf(
                SlotSpec(setOf("Squat"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Hinge"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Squat"), listOf("compound", "accessory"), "compound"),
                SlotSpec(setOf("Hinge"), listOf("compound", "accessory"), "compound"),
                SlotSpec(setOf("Squat", "Hinge"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Core"), listOf("accessory", "compound"), "accessory"),
                SlotSpec(setOf("Squat", "Hinge"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Core", "Squat", "Hinge"), listOf("accessory", "isolation"), "isolation")
            )
            "Glutes" -> listOf(
                SlotSpec(setOf("Hinge", "Squat"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Squat", "Hinge"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Squat", "Hinge"), listOf("compound", "accessory"), "compound"),
                SlotSpec(setOf("Hinge", "Squat"), listOf("accessory", "compound"), "accessory"),
                SlotSpec(setOf("Hinge"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Squat", "Hinge"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Hinge", "Core"), listOf("accessory", "isolation"), "accessory"),
                SlotSpec(setOf("Hinge", "Squat"), listOf("isolation", "accessory"), "isolation")
            )
            "Push" -> listOf(
                SlotSpec(setOf("Push"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Push"), listOf("primary", "compound"), "compound"),
                SlotSpec(setOf("Push"), listOf("compound", "accessory"), "accessory"),
                SlotSpec(setOf("Push"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Push"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Push"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Push"), listOf("accessory", "compound"), "accessory"),
                SlotSpec(setOf("Push"), listOf("isolation", "accessory"), "isolation")
            )
            "Pull" -> listOf(
                SlotSpec(setOf("Pull"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Pull"), listOf("primary", "compound"), "compound"),
                SlotSpec(setOf("Pull"), listOf("compound", "accessory"), "accessory"),
                SlotSpec(setOf("Pull"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Pull"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Pull"), listOf("isolation", "accessory"), "isolation"),
                SlotSpec(setOf("Pull"), listOf("accessory", "compound"), "accessory"),
                SlotSpec(setOf("Pull"), listOf("isolation", "accessory"), "isolation")
            )
            else -> listOf(
                SlotSpec(setOf("Squat", "Hinge"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Push"), listOf("primary", "compound"), "primary"),
                SlotSpec(setOf("Pull"), listOf("primary", "compound"), "compound"),
                SlotSpec(setOf("Core", "Push", "Pull"), listOf("accessory", "isolation"), "accessory")
            )
        }

        val trimmed = base.take(count).toMutableList()
        if (focusArea != null) {
            val focusPatterns = FOCUS_PATTERNS[focusArea].orEmpty()
            val quota = focusQuotaForCount(count)
            val alreadyCapable = trimmed.count { slot -> slot.allowedPatterns.any { it in focusPatterns } }
            if (alreadyCapable < quota && focusPatterns.isNotEmpty()) {
                // Widen trailing accessory/compound slots so the focus quota is always structurally reachable.
                var needed = quota - alreadyCapable
                for (i in trimmed.indices.reversed()) {
                    if (needed <= 0) break
                    val slot = trimmed[i]
                    if (slot.allowedPatterns.none { it in focusPatterns }) {
                        trimmed[i] = slot.copy(
                            allowedPatterns = slot.allowedPatterns + focusPatterns,
                            preferredRoles = if (focusArea == "Core") listOf("accessory", "isolation", "compound") else slot.preferredRoles
                        )
                        needed--
                    }
                }
            }
        }
        return trimmed
    }

    private fun pickForSlot(
        pool: List<Exercise>,
        slot: SlotSpec,
        split: String,
        focusArea: String?,
        focusNeedActive: Boolean,
        focusQuotaMet: Boolean,
        alreadyPicked: List<Exercise>,
        recentPenalty: Map<String, Double>,
        difficulty: String
    ): Exercise? {
        val patternMatched = pool.filter { it.pattern in slot.allowedPatterns }.ifEmpty { pool }
        val pickedMuscles = alreadyPicked.flatMap { it.muscles }.toSet()
        val pickedEquip = alreadyPicked.groupingBy { it.equipment }.eachCount()
        val lastPattern = alreadyPicked.lastOrNull()?.pattern

        // When focus quota is still unmet and this slot has focus candidates, restrict/strongly bias toward them.
        val focusMatchedInSlot = if (focusNeedActive && focusArea != null) {
            patternMatched.filter { matchesFocus(it, focusArea) }
        } else {
            emptyList()
        }
        val candidates = if (focusMatchedInSlot.isNotEmpty()) focusMatchedInSlot else patternMatched

        val scored = candidates.map { ex ->
            val role = effectiveRole(ex)
            var weight = 10.0

            // Role match boost
            val roleIdx = slot.preferredRoles.indexOf(role)
            weight *= when (roleIdx) {
                0 -> 4.0
                1 -> 2.2
                else -> 0.55
            }

            // Primary slot prefers loaded compound barbells/dumbbells/kettlebells/pull-up bars
            if (slot.slotRole == "primary") {
                if (ex.equipment in setOf("Barbell", "Dumbbell", "Kettlebell")) weight *= 2.4
                if (ex.id in PRIMARY_COMPOUND_IDS) weight *= 1.8
            }

            // Glutes emphasis on Lower/Legs: prioritize primary glute movers and alternate Squat <-> Hinge
            if ((split == "Lower" || split == "Legs") && focusArea == "Glutes") {
                if (lastPattern != null && ex.pattern != lastPattern && ex.pattern in LOWER_PATTERNS) {
                    weight *= 1.5
                }
            }

            // Layered Focus Area weighting: reward primary mover over secondary synergist
            if (focusArea != null) {
                val primaryHit = isPrimaryFocusMatch(ex, focusArea)
                val anyHit = matchesFocus(ex, focusArea)
                if (focusNeedActive) {
                    weight *= when {
                        primaryHit -> 3.6
                        anyHit -> 1.5
                        else -> 0.2
                    }
                } else if (focusQuotaMet && anyHit) {
                    // Once 2–3 focus lifts are locked in, gently rebalance remaining slots across the split.
                    weight *= if (primaryHit) 0.55 else 0.8
                }
            }

            // Isolation/accessory slot rewards hitting uncovered muscles
            if (slot.slotRole in setOf("accessory", "isolation") && ex.muscles.isNotEmpty()) {
                val freshMuscles = ex.muscles.count { it !in pickedMuscles }
                if (freshMuscles > 0) weight *= (1.0 + 0.6 * freshMuscles)
            }

            // Avoid duplicating exact same equipment endlessly when variety exists
            val equipCount = pickedEquip[ex.equipment] ?: 0
            if (equipCount >= 2 && ex.equipment != "Barbell" && ex.equipment != "Dumbbell") {
                weight *= 0.7
            }

            // Beginner slightly favors simpler gear
            if (difficulty == "Beginner" && ex.equipment in setOf("Dumbbell", "Bodyweight", "None", "Kettlebell")) {
                weight *= 1.3
            }

            // Recent session rotation decay
            val pen = recentPenalty[ex.id] ?: 1.0
            weight *= pen

            ex to weight.coerceAtLeast(0.1)
        }

        val total = scored.sumOf { it.second }
        if (total <= 0.0) return candidates.firstOrNull()
        var r = random.nextDouble() * total
        for ((ex, w) in scored) {
            r -= w
            if (r <= 0.0) return ex
        }
        return scored.lastOrNull()?.first
    }

    private fun prescribe(
        goal: String,
        role: String,
        difficulty: String,
        isFirstPrimary: Boolean
    ): Prescription {
        val base = when (goal) {
            "Strength" -> when (role) {
                "primary" -> Prescription(sets = if (isFirstPrimary) 5 else 4, repRange = "3-5", restSeconds = 180, rpeTarget = "RPE 8.5")
                "compound" -> Prescription(sets = 4, repRange = "4-6", restSeconds = 150, rpeTarget = "RPE 8")
                "accessory" -> Prescription(sets = 3, repRange = "6-8", restSeconds = 120, rpeTarget = "RPE 8")
                else -> Prescription(sets = 3, repRange = "8-10", restSeconds = 90, rpeTarget = "RPE 8")
            }
            "Powerbuilding" -> when (role) {
                "primary" -> Prescription(sets = if (isFirstPrimary) 4 else 4, repRange = "4-6", restSeconds = 165, rpeTarget = "RPE 8.5")
                "compound" -> Prescription(sets = 3, repRange = "6-10", restSeconds = 120, rpeTarget = "RPE 8")
                "accessory" -> Prescription(sets = 3, repRange = "8-12", restSeconds = 90, rpeTarget = "RPE 8.5")
                else -> Prescription(sets = 3, repRange = "12-15", restSeconds = 60, rpeTarget = "RPE 9")
            }
            "Endurance" -> when (role) {
                "primary" -> Prescription(sets = 3, repRange = "12-15", restSeconds = 60, rpeTarget = "RPE 7.5")
                "compound" -> Prescription(sets = 3, repRange = "15-20", restSeconds = 45, rpeTarget = "RPE 7.5")
                "accessory" -> Prescription(sets = 3, repRange = "15-20", restSeconds = 45, rpeTarget = "RPE 8")
                else -> Prescription(sets = 2, repRange = "18-25", restSeconds = 40, rpeTarget = "RPE 8")
            }
            else -> /* Hypertrophy */ when (role) {
                "primary" -> Prescription(sets = 4, repRange = "6-10", restSeconds = 120, rpeTarget = "RPE 8")
                "compound" -> Prescription(sets = 3, repRange = "8-12", restSeconds = 90, rpeTarget = "RPE 8")
                "accessory" -> Prescription(sets = 3, repRange = "10-12", restSeconds = 75, rpeTarget = "RPE 8.5")
                else -> Prescription(sets = 3, repRange = "12-15", restSeconds = 60, rpeTarget = "RPE 9")
            }
        }

        val adjustedSets = when (difficulty) {
            "Beginner" -> (base.sets - 1).coerceAtLeast(2)
            "Scaled" -> if (base.sets >= 5) 4 else base.sets
            else -> base.sets
        }
        return base.copy(sets = adjustedSets)
    }

    private fun assignSupersetGroups(exercises: List<WorkoutExercise>): List<WorkoutExercise> {
        val result = exercises.toMutableList()
        // Leave primary compounds as straight sets; pair remaining accessories/isolations.
        val pairableIndices = result.indices.filter { result[it].role != "primary" }
        var groupLetter = 'A'
        var i = 0
        while (i + 1 < pairableIndices.size) {
            val idx1 = pairableIndices[i]
            val idx2 = pairableIndices[i + 1]
            val ex1 = result[idx1]
            val ex2 = result[idx2]
            val sharedSets = minOf(ex1.sets ?: 3, ex2.sets ?: 3)
            result[idx1] = ex1.copy(
                sets = sharedSets,
                reps = RepValue.Label("$sharedSets × ${ex1.repRange ?: "10-12"}"),
                supersetGroup = "${groupLetter}1"
            )
            result[idx2] = ex2.copy(
                sets = sharedSets,
                reps = RepValue.Label("$sharedSets × ${ex2.repRange ?: "10-12"}"),
                supersetGroup = "${groupLetter}2"
            )
            groupLetter++
            i += 2
        }
        return result
    }

    private fun buildWarmupSteps(
        split: String,
        focusArea: String?,
        exercises: List<WorkoutExercise>,
        forbiddenTags: Set<String>
    ): List<String> {
        val steps = mutableListOf<String>()
        when (split) {
            "Upper", "Push", "Pull" -> {
                if ("shoulders" !in forbiddenTags) steps.add("str_wu_shoulders")
                steps.add("str_wu_thoracic")
            }
            "Lower", "Legs", "Glutes" -> {
                steps.add("str_wu_hips")
                if ("legs" !in forbiddenTags && "knees" !in forbiddenTags) steps.add("str_wu_glutes")
            }
            else -> {
                steps.add("str_wu_hips")
                if (focusArea == "Glutes" && "legs" !in forbiddenTags && "knees" !in forbiddenTags) {
                    steps.add("str_wu_glutes")
                } else if ("shoulders" !in forbiddenTags) {
                    steps.add("str_wu_shoulders")
                }
            }
        }
        if (exercises.any { it.exercise.equipment in setOf("Barbell", "Dumbbell", "Kettlebell") }) {
            steps.add("str_wu_rampup")
        }
        return steps
    }

    fun swapCandidates(
        workout: Workout,
        index: Int,
        config: WorkoutConfig,
        exerciseDb: List<Exercise>,
        injuryMap: Map<String, List<String>>
    ): List<Exercise> {
        if (index !in workout.exercises.indices) return emptyList()
        val current = workout.exercises[index]
        val existingIds = workout.exercises.map { it.exercise.id }.toSet()
        val forbidden = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)
        val split = workout.strengthSplit ?: config.strengthConfig.split
        val effectiveFocus = workout.strengthFocus ?: if (split == "Glutes") "Glutes" else null

        val pool = exerciseDb.filter { ex ->
            ex.id !in existingIds && isStrengthEligible(ex, config, forbidden)
        }

        val focusAndPattern = if (effectiveFocus != null) {
            pool.filter { matchesFocus(it, effectiveFocus) && it.pattern == current.exercise.pattern }
                .sortedByDescending { isPrimaryFocusMatch(it, effectiveFocus) }
        } else {
            emptyList()
        }
        val focusOtherPattern = if (effectiveFocus != null) {
            pool.filter { matchesFocus(it, effectiveFocus) && it.pattern != current.exercise.pattern }
                .sortedByDescending { isPrimaryFocusMatch(it, effectiveFocus) }
        } else {
            emptyList()
        }
        val samePattern = pool.filter { it.pattern == current.exercise.pattern }
        val sameSplit = pool.filter { it.pattern != current.exercise.pattern && matchesSplit(it, split, effectiveFocus) }
        val rest = pool.filter { it.pattern != current.exercise.pattern && !matchesSplit(it, split, effectiveFocus) }
        return (focusAndPattern + focusOtherPattern + samePattern + sameSplit + rest).distinctBy { it.id }
    }

    /**
     * Pure immutable swap for Strength workouts: preserves slot role, superset group, and goal prescription.
     */
    fun swapExercise(
        workout: Workout,
        index: Int,
        newExerciseId: String,
        config: WorkoutConfig,
        exerciseMap: Map<String, Exercise>,
        injuryMap: Map<String, List<String>>
    ): Workout {
        if (index !in workout.exercises.indices) return workout
        val replacement = exerciseMap[newExerciseId] ?: return workout
        val forbidden = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)
        if (!isStrengthEligible(replacement, config, forbidden)) return workout
        if (workout.exercises.withIndex().any { (i, we) -> i != index && we.exercise.id == replacement.id }) {
            return workout
        }
        val oldSlot = workout.exercises[index]
        val goal = workout.strengthGoal ?: config.strengthConfig.goal
        val role = oldSlot.role ?: effectiveRole(replacement)
        val rx = prescribe(goal, role, workout.difficulty, index == 0)
        val sets = oldSlot.sets ?: rx.sets
        val repRange = oldSlot.repRange ?: rx.repRange
        val newSlot = oldSlot.copy(
            exercise = replacement,
            reps = RepValue.Label("$sets × $repRange"),
            sets = sets,
            repRange = repRange,
            restSeconds = oldSlot.restSeconds ?: rx.restSeconds,
            rpeTarget = oldSlot.rpeTarget ?: rx.rpeTarget,
            role = role
        )
        val updatedExercises = workout.exercises.toMutableList().apply {
            this[index] = newSlot
        }.toList()
        val split = workout.strengthSplit ?: workout.template
        val warmup = if (workout.warmup.isNotEmpty()) {
            buildWarmupSteps(split, workout.strengthFocus, updatedExercises, forbidden)
        } else {
            emptyList()
        }
        return workout.copy(exercises = updatedExercises, warmup = warmup)
    }
}
