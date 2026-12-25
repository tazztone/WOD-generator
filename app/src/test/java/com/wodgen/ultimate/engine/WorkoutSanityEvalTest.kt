package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.EquipmentConfig
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TimerState
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random

/**
 * Sweeps random configs through the real generator and checks hard "does this workout make sense" invariants.
 * Statistical rates (focus share, adjacency, buy-in mix) are only written to the report, never asserted,
 * because the engine uses unseeded SecureRandom.
 * Report: app/build/reports/wod-eval/report.txt
 */
class WorkoutSanityEvalTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val assetsDir = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.exists() }
    private val db = json.decodeFromString<List<Exercise>>(File(assetsDir, "exercises.json").readText())
    private val injuries = json.decodeFromString<Map<String, List<String>>>(File(assetsDir, "injuries.json").readText())

    private class Ctx(val cfg: WorkoutConfig, val w: Workout, val forbidden: Set<String>) {
        val all: List<WorkoutExercise> = w.exercises + listOfNotNull(w.buyIn)
    }

    private val templates = listOf("AMRAP", "RFT", "EMOM", "Chipper", "Tabata", "Ladder", "Death By", "Random")
    private val difficulties = listOf("Rx", "Scaled", "Beginner")
    private val focuses = listOf("Balanced", "Strength", "Cardio", "Gymnastics", "Core")
    private val durations = listOf(5, 10, 12, 15, 20, 25, 30, 45, 60, 90, 120)
    private val full = EquipmentConfig()
    private val equipmentProfiles = listOf(
        full,
        EquipmentConfig(false, false, false, false, false, false, false, false),
        EquipmentConfig(barbell = false, kettlebell = false, pullupBar = false, rings = false, box = false, jumpRope = false, machine = false),
        full.copy(machine = false)
    )
    private val heavyImplements = setOf("Barbell", "Dumbbell", "Kettlebell", "Machine")
    // Independent oracle (not shared with the engine): moves prescribed by distance, time, calories, or a fixed low count.
    private val fixedPrescriptionIds = setOf(
        "run", "shuttle_run", "sled_drag", "sled_push", "hswalk", "farmers_walk", "bear_crawl",
        "plank", "side_plank", "plank_shoulder_tap", "plank_reach", "copenhagen_plank", "wall_sit", "l_sit", "stair_climb",
        "row", "bike", "ski",
        "rope_climb", "wall_walk", "tgu"
    )
    private val buyInMonostructuralIds = setOf("run", "shuttle_run", "sled_drag", "sled_push", "row", "bike", "ski")
    private val buyInExcludedIds = setOf(
        "inchworm", "bear_crawl", "broad_jump", "box_jump", "box_jump_over", "tuck_jump", "pogo_jump", "high_knees",
        "ghd_situp", "ttb", "v_up", "ab_rollout", "windshield_wiper", "dragon_flag", "medball_slam",
        "stair_climb", "burpee_broad_jump"
    )
    private val distanceIds = setOf("run", "shuttle_run", "sled_drag", "sled_push", "hswalk", "farmers_walk", "bear_crawl")
    private val jumpRopeIds = setOf("du", "su", "jumprope_crossover")
    // Independent oracle of FlowRules strength candidate equipment & tags.
    private val strengthOracle: Map<String, Pair<String, List<String>>> = mapOf(
        "benchPress" to ("Barbell" to listOf("shoulders", "push")),
        "floorPress" to ("Dumbbell" to listOf("shoulders", "push")),
        "overheadSquat" to ("Barbell" to listOf("shoulders", "overhead", "knees", "back", "heavy")),
        "gobletSquat" to ("DumbbellOrKB" to listOf("knees", "legs")),
        "powerClean" to ("Barbell" to listOf("shoulders", "back", "heavy", "impact", "knees")),
        "sumoDeadlift" to ("DumbbellOrKB" to listOf("back", "heavy", "hinge")),
        "deadlift" to ("Barbell" to listOf("back", "heavy", "hinge")),
        "backSquat" to ("Barbell" to listOf("knees", "back", "heavy", "legs")),
        "frontSquat" to ("Barbell" to listOf("knees", "shoulders", "heavy", "legs")),
        "pushPress" to ("Barbell" to listOf("shoulders", "overhead", "heavy")),
        "romanianDeadlift" to ("Barbell" to listOf("back", "heavy", "hinge")),
        "strictPress" to ("Barbell" to listOf("shoulders", "overhead")),
        "gluteBridge" to ("None" to listOf("glutes", "core")),
        "tempoPushup" to ("None" to listOf("shoulders", "push")),
        "splitSquat" to ("None" to listOf("knees", "legs")),
        "invertedRow" to ("PullupOrRings" to listOf("pull", "core")),
        "deadBugHold" to ("None" to listOf("core"))
    )

    private fun hasStrengthEquipment(req: String, eq: EquipmentConfig): Boolean = when (req) {
        "None" -> true
        "Barbell" -> eq.barbell
        "Dumbbell" -> eq.dumbbell
        "DumbbellOrKB" -> eq.dumbbell || eq.kettlebell
        "PullupOrRings" -> eq.pullupBar || eq.rings
        else -> true
    }

    private fun hasEquipment(ex: Exercise, eq: EquipmentConfig): Boolean = when (ex.equipment) {
        "Barbell" -> eq.barbell
        "Dumbbell" -> eq.dumbbell
        "Kettlebell" -> eq.kettlebell
        "PullupBar" -> eq.pullupBar
        "Rings" -> eq.rings
        "Box" -> eq.box
        "JumpRope" -> eq.jumpRope
        "Machine" -> eq.machine
        else -> true
    }

    private fun maxCount(ex: Exercise, partner: Boolean): Int {
        val base = when {
            ex.id in jumpRopeIds -> 150
            ex.id == "rope_climb" || ex.id == "wall_walk" -> 6
            ex.id == "tgu" -> 12
            else -> 60
        }
        return if (partner) base * 2 else base
    }

    private val rules: List<Pair<String, (Ctx) -> String?>> = listOf(
        "R1 movement count" to { c ->
            val expected = when (c.w.template) {
                "Death By" -> 1
                "EMOM", "Tabata" -> minOf(c.cfg.numExercises, c.w.rounds ?: c.cfg.numExercises)
                else -> c.cfg.numExercises
            }
            val n = c.w.exercises.size
            when {
                n < 1 || n > expected -> "got $n, expected <= $expected"
                c.cfg.equipment == full && c.cfg.avoid.isEmpty() && n != expected -> "got $n, expected $expected"
                else -> null
            }
        },
        "R2 equipment" to { c ->
            c.all.firstOrNull { !hasEquipment(it.exercise, c.cfg.equipment) }?.let { "${it.exercise.id} needs ${it.exercise.equipment}" }
        },
        "R3 injury tags" to { c ->
            c.all.firstOrNull { we -> we.exercise.tags.any { it in c.forbidden } }?.let { "${it.exercise.id} ${it.exercise.tags}" }
        },
        "R4 beginner & scaled safety" to { c ->
            when (c.cfg.difficulty) {
                "Beginner" -> c.all.firstOrNull { it.exercise.intensity == "VeryHigh" }?.let { "VeryHigh ${it.exercise.id}" }
                    ?: c.all.firstOrNull { "skill" in it.exercise.tags }?.let { "skill ${it.exercise.id}" }
                    ?: c.w.strength?.nameKey?.takeIf { it in setOf("overheadSquat", "powerClean") }?.let { "strength $it" }
                "Scaled" -> c.all.firstOrNull { it.exercise.intensity == "VeryHigh" }?.let { "Scaled VeryHigh ${it.exercise.id}" }
                    ?: c.w.strength?.nameKey?.takeIf { it == "overheadSquat" }?.let { "scaled strength $it" }
                else -> null
            }
        },
        "R5 unique ids" to { c ->
            val ids = c.all.map { it.exercise.id }
            if (ids.size != ids.toSet().size) "duplicates in $ids" else null
        },
        "R6 gymnastics implements" to { c ->
            if (c.cfg.focus != "Gymnastics") null
            else c.all.firstOrNull { it.exercise.equipment in heavyImplements }?.let { it.exercise.id }
        },
        "R7 unit fit (no rep scheme on fixed-prescription moves)" to { c ->
            c.w.exercises.firstOrNull { we ->
                val badScheme = we.exercise.id in fixedPrescriptionIds &&
                    (c.w.template == "Death By" || (c.w.ladderScheme != null && we.reps == RepValue.Label(c.w.ladderScheme)))
                val badEmomHswalk = c.w.template == "EMOM" && we.exercise.id == "hswalk" &&
                    we.reps is RepValue.Label && we.reps.text != "25ft"
                badScheme || badEmomHswalk
            }?.let { "${format(it)}" }
        },
        "R8 rep bounds" to { c ->
            c.all.firstOrNull { we ->
                val r = we.reps
                r is RepValue.Count && (r.amount < 1 || r.amount > maxCount(we.exercise, c.cfg.isPartner))
            }?.let { "${it.exercise.id}=${(it.reps as RepValue.Count).amount}" }
        },
        "R10 buy-in sanity" to { c ->
            val b = c.w.buyIn
            val cap = (if (c.cfg.difficulty == "Beginner") 30 else 50) * (if (c.cfg.isPartner) 2 else 1)
            val r = b?.reps
            when {
                b == null -> null
                b.exercise.id in fixedPrescriptionIds && b.exercise.id !in buyInMonostructuralIds -> "fixed-prescription ${format(b)}"
                b.exercise.id in buyInExcludedIds -> "excluded buy-in ${format(b)}"
                "skill" in b.exercise.tags || b.exercise.intensity == "VeryHigh" -> "skill/VeryHigh ${format(b)}"
                b.exercise.id in setOf("run", "shuttle_run") && (r !is RepValue.Label || !r.text.endsWith("m")) -> "run ${format(b)}"
                b.exercise.id !in jumpRopeIds && r is RepValue.Count && r.amount > cap -> "count ${format(b)} > $cap"
                else -> null
            }
        },
        "R11 template params" to { c ->
            val w = c.w
            val d = c.cfg.duration
            val deathByCap = if (c.cfg.isPartner) 20 else 15
            when {
                w.template == "Death By" && (w.timeCap != minOf(d, deathByCap) || w.rounds != minOf(d, deathByCap)) -> "Death By ${w.timeCap}/${w.rounds} for d=$d"
                w.template == "Tabata" && (w.timeCap != d.coerceIn(4, 20) || w.rounds != 2 * w.timeCap) -> "Tabata ${w.timeCap}/${w.rounds}"
                w.template !in setOf("Tabata", "Death By") && w.timeCap != d -> "timeCap ${w.timeCap} != $d"
                w.template == "EMOM" && w.rounds != d -> "EMOM rounds ${w.rounds}"
                w.template == "Chipper" && w.rounds != 1 -> "Chipper rounds ${w.rounds} != 1"
                w.template == "RFT" && (w.rounds ?: 0) !in 2..8 -> "RFT rounds ${w.rounds}"
                w.template == "Ladder" && (w.ladderScheme.isNullOrBlank() || w.ladderScheme == "10-9-8...1-2...10") -> "Ladder scheme ${w.ladderScheme}"
                else -> null
            }
        },
        "R12 adjacent same pattern (unconstrained pool)" to { c ->
            if (c.cfg.equipment != full || c.cfg.avoid.isNotEmpty() || c.cfg.numExercises > 6) null
            else c.w.exercises.zipWithNext().firstOrNull { (a, b) -> a.exercise.pattern == b.exercise.pattern }
                ?.let { (a, b) -> "${a.exercise.id} -> ${b.exercise.id}" }
        },
        "R13 interval formats hit every movement" to { c ->
            val rounds = c.w.rounds ?: 0
            if (c.w.template in setOf("EMOM", "Tabata") && c.w.exercises.size > rounds) "${c.w.exercises.size} moves > $rounds intervals" else null
        },
        "R14 distance moves use distance" to { c ->
            c.all.firstOrNull { it.exercise.id in distanceIds && it.reps !is RepValue.Label }?.let { format(it) }
        },
        "R15 Chipper volume scales with duration" to { c ->
            if (c.w.template != "Chipper") null
            else {
                val mult = if (c.cfg.isPartner) 2 else 1
                val cap = if (c.cfg.duration < 15) 30 * mult else 60 * mult
                c.w.exercises.firstOrNull { we ->
                    we.exercise.id !in jumpRopeIds &&
                        !(we.exercise.equipment == "Machine" && we.exercise.pattern == "Cardio") &&
                        we.reps is RepValue.Count && we.reps.amount > cap
                }?.let { "${format(it)} > $cap" }
            }
        },
        "R16 strength block validity" to { c ->
            val s = c.w.strength
            if (s == null) null
            else {
                val entry = strengthOracle[s.nameKey]
                when {
                    entry == null -> "unknown strength ${s.nameKey}"
                    !hasStrengthEquipment(entry.first, c.cfg.equipment) -> "${s.nameKey} needs ${entry.first}"
                    // deadBugHold is FlowRules' unconditional safe fallback if every candidate is filtered out.
                    s.nameKey != "deadBugHold" && entry.second.any { it in c.forbidden } -> "${s.nameKey} conflicts with ${c.forbidden}"
                    else -> null
                }
            }
        },
        "R17 warmup safety" to { c ->
            val w = c.w.warmup
            val avoidKnees = "knees" in c.forbidden || "impact" in c.forbidden
            val avoidBack = "back" in c.forbidden || "heavy" in c.forbidden
            val avoidShoulders = "shoulders" in c.forbidden || "overhead" in c.forbidden
            val hasPullRig = c.cfg.equipment.pullupBar || c.cfg.equipment.rings
            when {
                avoidKnees && "airSquats" in w -> "airSquats with knee avoid"
                avoidBack && "hingeWarmup" in w -> "hingeWarmup with back avoid"
                avoidShoulders && "pushWarmup" in w -> "pushWarmup with shoulder avoid"
                (avoidShoulders || !hasPullRig) && "pullWarmup" in w -> "pullWarmup invalid"
                else -> null
            }
        },
        "R18 pacing feasibility" to { c ->
            when (c.w.template) {
                "EMOM" -> c.w.exercises.firstOrNull { we ->
                    ScalingEngine.estimateWorkSeconds(we.exercise, we.reps, c.cfg.difficulty, isPartner = false) > 45.0
                }?.let { "EMOM slot > 45s: ${format(it)}" }
                "Chipper" -> if (c.cfg.duration >= 10 && c.cfg.numExercises <= 6) {
                    val buyInSec = c.w.buyIn?.let { ScalingEngine.estimateSlotSeconds(it, c.cfg.difficulty, c.cfg.isPartner) } ?: 0.0
                    val workSec = c.w.exercises.sumOf { ScalingEngine.estimateSlotSeconds(it, c.cfg.difficulty, c.cfg.isPartner) }
                    val limit = c.w.timeCap * 60.0 * 1.1
                    if (buyInSec + workSec > limit) "Chipper est=${(buyInSec + workSec).toInt()}s > ${limit.toInt()}s" else null
                } else null
                "RFT" -> if (c.cfg.duration >= 10 && c.cfg.numExercises <= 6) {
                    val buyInSec = c.w.buyIn?.let { ScalingEngine.estimateSlotSeconds(it, c.cfg.difficulty, c.cfg.isPartner) } ?: 0.0
                    val roundSec = c.w.exercises.sumOf { ScalingEngine.estimateSlotSeconds(it, c.cfg.difficulty, c.cfg.isPartner) }
                    val total = buyInSec + (c.w.rounds ?: 2) * roundSec
                    val limit = c.w.timeCap * 60.0 * 1.15
                    if (total > limit) "RFT est=${total.toInt()}s > ${limit.toInt()}s" else null
                } else null
                else -> null
            }
        },
        "R19 per-WOD VeryHigh cap" to { c ->
            val vh = c.w.exercises.count { it.exercise.intensity == "VeryHigh" }
            val maxAllowed = when {
                c.cfg.difficulty != "Rx" -> 0
                c.cfg.duration <= 10 || c.w.exercises.size <= 3 || c.w.template in setOf("Tabata", "Death By") -> 1
                else -> 2
            }
            if (c.cfg.equipment == full && c.cfg.avoid.isEmpty() && vh > maxAllowed) "VeryHigh=$vh > $maxAllowed" else null
        },
        "R20 no Buy-In on interval clocks" to { c ->
            if (c.w.template in setOf("EMOM", "Tabata", "Death By") && c.w.buyIn != null) "Buy-In on ${c.w.template}" else null
        },
        "R21 Tabata always Max" to { c ->
            if (c.w.template != "Tabata") null
            else c.w.exercises.firstOrNull { it.reps != RepValue.Label("Max") }?.let { "non-Max Tabata: ${format(it)}" }
        },
        "R22 Death By single scalable move" to { c ->
            if (c.w.template != "Death By") null
            else if (c.w.exercises.size != 1) "Death By count=${c.w.exercises.size}"
            else if (c.w.exercises[0].exercise.id in fixedPrescriptionIds) "Death By fixed=${c.w.exercises[0].exercise.id}"
            else null
        }
    )

    private fun randomConfig(rnd: Random) = WorkoutConfig(
        duration = durations[rnd.nextInt(durations.size)],
        difficulty = difficulties[rnd.nextInt(difficulties.size)],
        focus = focuses[rnd.nextInt(focuses.size)],
        templateType = templates[rnd.nextInt(templates.size)],
        numExercises = 2 + rnd.nextInt(11),
        equipment = equipmentProfiles[rnd.nextInt(equipmentProfiles.size)],
        avoid = listOf("Knees", "Back", "Shoulders").filter { rnd.nextInt(4) == 0 },
        isPartner = rnd.nextInt(4) == 0,
        includeStrength = true,
        includeWarmup = true
    )

    private fun format(we: WorkoutExercise) = "${ScalingEngine.formatReps(we.reps, we.exercise)} ${we.exercise.name}"

    private fun describe(cfg: WorkoutConfig, w: Workout): String = buildString {
        append("[${w.template} ${cfg.duration}min ${cfg.difficulty} ${cfg.focus} n=${cfg.numExercises}")
        if (cfg.isPartner) append(" partner")
        if (cfg.avoid.isNotEmpty()) append(" avoid=${cfg.avoid}")
        if (cfg.equipment != full) append(" eq=${cfg.equipment.enabledCount()}/8")
        append("] rounds=${w.rounds}")
        w.ladderScheme?.let { append(" ladder=$it") }
        w.buyIn?.let { append(" | buy-in: ${format(it)}") }
        append(" | ")
        append(w.exercises.joinToString(", ") { format(it) })
        w.strength?.let { append(" | strength: ${it.nameKey} ${it.sets}") }
    }

    @Test
    fun machineCaloriesNeverShrinkAsDurationGrows() {
        val machines = db.filter { it.equipment == "Machine" && it.pattern == "Cardio" && it.id !in setOf("sled_drag", "sled_push") }
        val bad = mutableListOf<String>()
        for (t in templates.dropLast(1)) for (d in difficulties) for (ex in machines) {
            var prev = 0
            for (dur in durations) {
                val r = ScalingEngine.getReps(ex, d, t, dur) as? RepValue.Count ?: continue
                if (r.amount < prev) bad.add("$t $d ${ex.id} ${dur}min=${r.amount} < $prev")
                prev = r.amount
            }
        }
        assertTrue("R9 calories shrink with duration:\n" + bad.take(10).joinToString("\n"), bad.isEmpty())
    }

    @Test
    fun fuzzSwapAndTimerOnGeneratedWorkouts() {
        val rnd = Random(99)
        val exerciseMap = db.associateBy { it.id }
        val violations = mutableListOf<String>()

        repeat(500) {
            val cfg = randomConfig(rnd)
            val w = WorkoutGenerator.generateWorkout(cfg, db, injuries)
            val forbidden = EngineUtils.buildForbiddenTags(cfg.avoid, injuries)

            if (w.template in setOf("EMOM", "Tabata") && w.exercises.isNotEmpty()) {
                val rounds = w.rounds ?: 1
                for (r in 1..rounds) {
                    val idx = TimerEngine.currentExerciseIndex(w, TimerState(status = "work", currentRound = r))
                    if (idx == null || idx !in w.exercises.indices) {
                        violations.add("timer idx=$idx for ${w.template} r=$r/${rounds} size=${w.exercises.size}")
                    }
                }
            }

            if (w.exercises.isNotEmpty()) {
                val slot = rnd.nextInt(w.exercises.size)
                val existingIds = (w.exercises + listOfNotNull(w.buyIn)).map { it.exercise.id }.toSet()
                val effectiveCfg = cfg.copy(difficulty = w.difficulty, focus = w.focus)
                val candidates = db.filter { ex ->
                    val resolved = ScalingEngine.resolveExercise(ex, w.difficulty, exerciseMap, effectiveCfg, forbidden)
                    ex.pattern == w.exercises[slot].exercise.pattern &&
                        ex.id !in existingIds &&
                        resolved.id !in existingIds &&
                        EngineUtils.isExerciseValid(resolved, effectiveCfg, forbidden) &&
                        Pipeline.focusRelevanceFilter(listOf(resolved), effectiveCfg).isNotEmpty()
                }
                if (candidates.isNotEmpty()) {
                    val target = candidates[rnd.nextInt(candidates.size)]
                    val originalIds = w.exercises.map { it.exercise.id }
                    val swapped = WorkoutGenerator.swapExercise(w, slot, target.id, cfg, exerciseMap, injuries)
                    if (w.exercises.map { it.exercise.id } != originalIds) {
                        violations.add("swap mutated original workout")
                    }
                    val ctx = Ctx(cfg, swapped, forbidden)
                    for (ruleName in listOf("R2", "R3", "R5", "R7", "R8", "R14", "R16", "R17")) {
                        val rule = rules.first { it.first.startsWith("$ruleName ") }
                        rule.second(ctx)?.let { violations.add("swap $ruleName: $it ${describe(cfg, swapped)}") }
                    }
                }
            }
        }

        assertTrue(violations.take(10).joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun generatedWorkoutsAreSensibleAcrossConfigSpace() {
        val rnd = Random(42)
        val violations = linkedMapOf<String, MutableList<String>>()
        val samples = mutableListOf<String>()
        val focusHits = mutableMapOf<String, IntArray>()
        val buyIns = mutableMapOf<String, Int>()
        var adjacent = 0
        val runs = 10_000

        repeat(runs) { i ->
            val cfg = randomConfig(rnd)
            val w = WorkoutGenerator.generateWorkout(cfg, db, injuries)
            val ctx = Ctx(cfg, w, EngineUtils.buildForbiddenTags(cfg.avoid, injuries))
            for ((name, check) in rules) {
                check(ctx)?.let { violations.getOrPut(name) { mutableListOf() }.add("$it  ${describe(cfg, w)}") }
            }
            if (i < 40) samples.add(describe(cfg, w))
            if (w.exercises.zipWithNext().any { (a, b) -> a.exercise.pattern == b.exercise.pattern }) adjacent++
            w.buyIn?.let { buyIns.merge(format(it), 1, Int::plus) }
            val fp = mapOf("Cardio" to setOf("Cardio"), "Core" to setOf("Core"), "Strength" to setOf("Squat", "Hinge", "Push", "Pull"))[cfg.focus]
            if (fp != null) {
                val a = focusHits.getOrPut(cfg.focus) { IntArray(2) }
                a[0] += w.exercises.count { it.exercise.pattern in fp }
                a[1] += w.exercises.size
            }
        }

        val summary = buildString {
            appendLine("Workouts: $runs")
            appendLine("Violations per rule:")
            rules.forEach { (name, _) -> appendLine("  $name: ${violations[name]?.size ?: 0}") }
            violations.forEach { (name, list) ->
                appendLine("Examples for $name:")
                list.take(3).forEach { appendLine("  $it") }
            }
        }
        val report = buildString {
            append(summary)
            appendLine("Metrics (informational):")
            appendLine("  adjacent same pattern: $adjacent / $runs workouts")
            focusHits.forEach { (k, v) -> appendLine("  focus $k share: ${v[0]}/${v[1]} = ${"%.0f".format(100.0 * v[0] / v[1])}%") }
            appendLine("  top buy-ins: " + buyIns.entries.sortedByDescending { it.value }.take(15).joinToString { "${it.key} x${it.value}" })
            appendLine("Samples:")
            samples.forEach { appendLine("  $it") }
        }
        File("build/reports/wod-eval").apply { mkdirs() }.resolve("report.txt").writeText(report)

        assertTrue(summary, violations.isEmpty())
    }
}
