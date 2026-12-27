package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.EquipmentConfig
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.StrengthConfig
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorkoutAnalyzerTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun loadAssets(): Pair<List<Exercise>, Map<String, List<String>>> {
        val assetsDir = listOf(File("src/main/assets"), File("app/src/main/assets"))
            .first { it.exists() }
        val exercises = json.decodeFromString<List<Exercise>>(
            File(assetsDir, "exercises.json").readText()
        )
        val injuries = json.decodeFromString<Map<String, List<String>>>(
            File(assetsDir, "injuries.json").readText()
        )
        return exercises to injuries
    }

    private fun List<Exercise>.byId(id: String): Exercise =
        first { it.id == id }

    private fun slot(ex: Exercise, reps: RepValue = RepValue.Count(12)): WorkoutExercise =
        WorkoutExercise(exercise = ex, reps = reps)

    @Test
    fun emptyWorkoutReturnsZeroScoreAndEmptyFinding() {
        val (db, injuries) = loadAssets()
        val empty = Workout(
            id = "empty",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            exercises = emptyList()
        )
        val critique = WorkoutAnalyzer.analyze(
            workout = empty,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertEquals(0, critique.score)
        assertEquals(CritiqueGrade.HIGH_RISK, critique.grade)
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.EMPTY_WORKOUT })
    }

    @Test
    fun profileChecksFlagInjuriesEquipmentAndBenchAndRespectToggle() {
        val (db, injuries) = loadAssets()
        val deadlift = db.byId("dl_bb")
        val dbBench = db.byId("db_bench_press")
        val workout = Workout(
            id = "prof",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            exercises = listOf(slot(deadlift, RepValue.Count(10)), slot(dbBench, RepValue.Count(10)))
        )
        val cfg = WorkoutConfig(
            avoid = listOf("Back"),
            equipment = EquipmentConfig(barbell = false, dumbbell = true, bench = false)
        )

        val checked = WorkoutAnalyzer.analyze(
            workout = workout,
            config = cfg,
            options = CritiqueOptions(checkEquipmentAndInjuries = true),
            allExercises = db,
            injuryMap = injuries
        )
        assertTrue(checked.findings.any { it.code == CritiqueFindingCode.INJURY_CONFLICT })
        assertTrue(checked.findings.any { it.code == CritiqueFindingCode.MISSING_EQUIPMENT })
        assertTrue(checked.findings.any { it.code == CritiqueFindingCode.MISSING_BENCH })

        val unchecked = WorkoutAnalyzer.analyze(
            workout = workout,
            config = cfg,
            options = CritiqueOptions(checkEquipmentAndInjuries = false),
            allExercises = db,
            injuryMap = injuries
        )
        assertFalse(unchecked.findings.any { it.code == CritiqueFindingCode.INJURY_CONFLICT })
        assertFalse(unchecked.findings.any { it.code == CritiqueFindingCode.MISSING_EQUIPMENT })
        assertFalse(unchecked.findings.any { it.code == CritiqueFindingCode.MISSING_BENCH })
    }

    @Test
    fun emomDetectsOverBudgetStationAndUnreachedStationsAndFixesBoth() {
        val (db, injuries) = loadAssets()
        val thruster = db.byId("thruster_bb")
        val pullup = db.byId("pullup")
        val pushup = db.byId("pushup")
        val airSquat = db.byId("air_squat")
        val workout = Workout(
            id = "emom_bad",
            mode = TrainingMode.WOD.id,
            template = "EMOM",
            timeCap = 3, // fewer minutes than 4 stations
            difficulty = "Rx",
            exercises = listOf(
                slot(thruster, RepValue.Count(35)), // way over 60s
                slot(pullup, RepValue.Count(10)),
                slot(pushup, RepValue.Count(12)),
                slot(airSquat, RepValue.Count(15))
            )
        )

        val critique = WorkoutAnalyzer.analyze(
            workout = workout,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.EMOM_STATION_OVER_BUDGET })
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.INTERVAL_UNREACHED_STATIONS })

        val fixed = WorkoutAnalyzer.applyAllFixes(
            workout = workout,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        val recheck = WorkoutAnalyzer.analyze(
            workout = fixed,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertFalse(recheck.findings.any { it.code == CritiqueFindingCode.EMOM_STATION_OVER_BUDGET })
        assertFalse(recheck.findings.any { it.code == CritiqueFindingCode.INTERVAL_UNREACHED_STATIONS })
        assertTrue(fixed.timeCap >= fixed.exercises.size)
        assertTrue(recheck.score >= critique.score)
    }

    @Test
    fun deathByDetectsMultipleMovesFixedPrescriptionsAndLongCap() {
        val (db, injuries) = loadAssets()
        val run = db.byId("run")
        val burpee = db.byId("burpee")
        val workout = Workout(
            id = "db_bad",
            mode = TrainingMode.WOD.id,
            template = "Death By",
            timeCap = 30,
            difficulty = "Rx",
            exercises = listOf(
                slot(run, RepValue.Label("400m")),
                slot(burpee, RepValue.Count(10))
            )
        )

        val critique = WorkoutAnalyzer.analyze(
            workout = workout,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.DEATH_BY_MULTI_MOVE })
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.DEATH_BY_FIXED_MOVE })
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.DEATH_BY_LONG_CAP })

        val fixed = WorkoutAnalyzer.applyAllFixes(
            workout = workout,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertEquals(1, fixed.exercises.size)
        assertTrue(fixed.timeCap <= 20)
        assertFalse(ScalingEngine.usesFixedPrescription(fixed.exercises.first().exercise))
    }

    @Test
    fun tabataDetectsSlowLiftAndInvalidCapAndBuyInOnIntervalFormat() {
        val (db, injuries) = loadAssets()
        val deadlift = db.byId("dl_bb")
        val burpee = db.byId("burpee")
        val run = db.byId("run")
        val workout = Workout(
            id = "tab_bad",
            mode = TrainingMode.WOD.id,
            template = "Tabata",
            timeCap = 24,
            difficulty = "Rx",
            buyIn = slot(run, RepValue.Label("400m")),
            exercises = listOf(slot(deadlift, RepValue.Count(10)), slot(burpee, RepValue.Count(10)))
        )

        val critique = WorkoutAnalyzer.analyze(
            workout = workout,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.TABATA_SLOW_MOVE })
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.TABATA_CAP_OUT_OF_RANGE })
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.INVALID_BUY_IN_FORMAT })

        val fixed = WorkoutAnalyzer.applyAllFixes(
            workout = workout,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertNull(fixed.buyIn)
        assertTrue(fixed.timeCap in 4..20)
        assertTrue(fixed.exercises.none { it.exercise.id in WorkoutConfigConstants.TABATA_EXCLUDED_IDS })
    }

    @Test
    fun ladderParsesCatalogAndCustomSequencesAccurately() {
        assertEquals(3 to 45, WorkoutAnalyzer.parseLadderScheme("21-15-9"))
        assertEquals(3 to 36, WorkoutAnalyzer.parseLadderScheme("15-12-9"))
        assertEquals(10 to 55, WorkoutAnalyzer.parseLadderScheme("10-9-8...1"))
        assertNull(WorkoutAnalyzer.parseLadderScheme("not-a-ladder"))

        val (db, injuries) = loadAssets()
        val thruster = db.byId("thruster_bb")
        val pullup = db.byId("pullup")
        val franCustom = Workout(
            id = "fran_custom",
            mode = TrainingMode.WOD.id,
            template = "Ladder",
            ladderScheme = "15-12-9",
            timeCap = 12,
            difficulty = "Rx",
            exercises = listOf(slot(thruster, RepValue.Count(12)), slot(pullup, RepValue.Count(12)))
        )
        val critique = WorkoutAnalyzer.analyze(
            workout = franCustom,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertEquals(36, critique.metrics.parsedLadderTotalReps)
        assertEquals(3, critique.metrics.parsedLadderRounds)
        assertTrue(critique.metrics.estimatedWorkSeconds > 0)
    }

    @Test
    fun flowDetectsAdjacentPatternAndClashTagsAndReorderFixMinimizesClashes() {
        val (db, injuries) = loadAssets()
        val pullup = db.byId("pullup")       // grip + Pull
        val kbSwing = db.byId("kb_swing")    // grip + posterior_chain + Hinge
        val pushup = db.byId("pushup")       // pressing + Push
        val airSquat = db.byId("air_squat")  // Squat
        val clashing = Workout(
            id = "clash",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            exercises = listOf(
                slot(pullup, RepValue.Count(10)),
                slot(kbSwing, RepValue.Count(15)),
                slot(pushup, RepValue.Count(15)),
                slot(airSquat, RepValue.Count(20))
            )
        )
        val before = WorkoutAnalyzer.analyze(
            workout = clashing,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertTrue(before.metrics.clashTransitions.isNotEmpty())
        assertTrue(before.findings.any { it.code == CritiqueFindingCode.ADJACENT_CLASH_TAGS })

        val reordered = WorkoutAnalyzer.applyFix(
            workout = clashing,
            fix = CritiqueFix.ReorderForFlow,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        val after = WorkoutAnalyzer.analyze(
            workout = reordered,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries
        )
        assertTrue(
            "Reordered transitions (${after.metrics.clashTransitions.size}) should be <= before (${before.metrics.clashTransitions.size})",
            after.metrics.clashTransitions.size <= before.metrics.clashTransitions.size
        )
        assertEquals(0, after.metrics.clashTransitions.size)
    }

    @Test
    fun beginnerDifficultyFlagsSkillMovementsAndAutoSubstitutes() {
        val (db, injuries) = loadAssets()
        val muscleUp = db.byId("bmu")
        val hspu = db.byId("hspu")
        val airSquat = db.byId("air_squat")
        val workout = Workout(
            id = "beg_skill",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 12,
            difficulty = "Beginner",
            exercises = listOf(
                slot(muscleUp, RepValue.Count(5)),
                slot(hspu, RepValue.Count(8)),
                slot(airSquat, RepValue.Count(15))
            )
        )
        val cfg = WorkoutConfig(difficulty = "Beginner")
        val critique = WorkoutAnalyzer.analyze(
            workout = workout,
            config = cfg,
            allExercises = db,
            injuryMap = injuries
        )
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.DIFFICULTY_SKILL_MISMATCH })

        val fixed = WorkoutAnalyzer.applyFix(
            workout = workout,
            fix = CritiqueFix.ApplyDifficultySubstitutions,
            config = cfg,
            allExercises = db,
            injuryMap = injuries
        )
        assertFalse(fixed.exercises.any { it.exercise.id == "bmu" })
        assertFalse(fixed.exercises.any { it.exercise.id == "hspu" })
    }

    @Test
    fun strengthCritiqueDetectsOrderingInversionMetconLeakAgonistSupersetAndGoalMismatch() {
        val (db, injuries) = loadAssets()
        val bicepCurl = db.byId("db_bicep_curl") // Isolation
        val backSquat = db.byId("bs_bb")         // Primary compound
        val burpee = db.byId("burpee")           // Metcon drill
        val benchPress = db.byId("bench_press")
        val pushup = db.byId("pushup")           // Same Push pattern -> agonist clash in A1/A2

        val badStrength = Workout(
            id = "str_bad",
            mode = TrainingMode.STRENGTH.id,
            template = "Full Body",
            strengthSplit = "Full Body",
            strengthGoal = "Strength",
            focus = "Strength",
            timeCap = 45,
            difficulty = "Rx",
            exercises = listOf(
                WorkoutExercise(bicepCurl, RepValue.Label("3 × 15-20"), sets = 3, repRange = "15-20", restSeconds = 45, role = "isolation"),
                WorkoutExercise(backSquat, RepValue.Label("4 × 15-20"), sets = 4, repRange = "15-20", restSeconds = 60, role = "primary"),
                WorkoutExercise(burpee, RepValue.Label("3 × 12-15"), sets = 3, repRange = "12-15", restSeconds = 60, role = "compound"),
                WorkoutExercise(benchPress, RepValue.Label("4 × 5-8"), sets = 4, repRange = "5-8", restSeconds = 120, supersetGroup = "A1", role = "primary"),
                WorkoutExercise(pushup, RepValue.Label("3 × 12-15"), sets = 3, repRange = "12-15", restSeconds = 60, supersetGroup = "A2", role = "compound")
            )
        )
        val cfg = WorkoutConfig(mode = TrainingMode.STRENGTH.id, strengthConfig = StrengthConfig(goal = "Strength"))
        val critique = WorkoutAnalyzer.analyze(
            workout = badStrength,
            config = cfg,
            allExercises = db,
            injuryMap = injuries
        )

        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.STRENGTH_ORDER_INVERTED })
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.STRENGTH_METCON_LEAK })
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.STRENGTH_SUPERSET_CLASH })
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.STRENGTH_GOAL_MISMATCH })

        val fixed = WorkoutAnalyzer.applyAllFixes(
            workout = badStrength,
            config = cfg,
            allExercises = db,
            injuryMap = injuries
        )
        val after = WorkoutAnalyzer.analyze(
            workout = fixed,
            config = cfg,
            allExercises = db,
            injuryMap = injuries
        )
        assertFalse(after.findings.any { it.code == CritiqueFindingCode.STRENGTH_ORDER_INVERTED })
        assertFalse(after.findings.any { it.code == CritiqueFindingCode.STRENGTH_METCON_LEAK })
        assertFalse(after.findings.any { it.code == CritiqueFindingCode.STRENGTH_SUPERSET_CLASH })
        assertTrue(after.score > critique.score)
    }

    @Test
    fun recentHistoryOverlapFlagsRepeatedExercises() {
        val (db, injuries) = loadAssets()
        val thruster = db.byId("thruster_bb")
        val pullup = db.byId("pullup")
        val airSquat = db.byId("air_squat")

        val workout = Workout(
            id = "today",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            exercises = listOf(slot(thruster), slot(pullup), slot(airSquat))
        )
        val critique = WorkoutAnalyzer.analyze(
            workout = workout,
            config = WorkoutConfig(),
            allExercises = db,
            injuryMap = injuries,
            recentExerciseIds = listOf(listOf("thruster_bb", "pullup"))
        )
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.RECENT_HISTORY_OVERLAP })
    }

    @Test
    fun applyAllFixesIsIdempotentAndNeverRegressesScore() {
        val (db, injuries) = loadAssets()
        val deadlift = db.byId("dl_bb")
        val kbSwing = db.byId("kb_swing")
        val muscleUp = db.byId("bmu")
        val messy = Workout(
            id = "messy",
            mode = TrainingMode.WOD.id,
            template = "RFT",
            rounds = 25,
            timeCap = 10,
            difficulty = "Beginner",
            exercises = listOf(
                slot(deadlift, RepValue.Count(20)),
                slot(deadlift, RepValue.Count(20)), // duplicate
                slot(kbSwing, RepValue.Count(25)),
                slot(muscleUp, RepValue.Count(10))
            )
        )
        val cfg = WorkoutConfig(difficulty = "Beginner", avoid = listOf("Back"))

        val before = WorkoutAnalyzer.analyze(messy, cfg, allExercises = db, injuryMap = injuries)
        val once = WorkoutAnalyzer.applyAllFixes(messy, cfg, allExercises = db, injuryMap = injuries)
        val onceCrit = WorkoutAnalyzer.analyze(once, cfg, allExercises = db, injuryMap = injuries)
        val twice = WorkoutAnalyzer.applyAllFixes(once, cfg, allExercises = db, injuryMap = injuries)
        val twiceCrit = WorkoutAnalyzer.analyze(twice, cfg, allExercises = db, injuryMap = injuries)

        assertTrue("Score should not regress: ${before.score} -> ${onceCrit.score}", onceCrit.score >= before.score)
        assertTrue("Second pass should not regress: ${onceCrit.score} -> ${twiceCrit.score}", twiceCrit.score >= onceCrit.score)
        assertEquals("No duplicates should remain", once.exercises.size, once.exercises.map { it.exercise.id }.toSet().size)
        assertEquals("Idempotent exercise IDs", once.exercises.map { it.exercise.id }, twice.exercises.map { it.exercise.id })
    }

    @Test
    fun generatedWodAndStrengthWorkoutsProduceZeroFalsePositiveCriticals() {
        val (db, injuries) = loadAssets()
        val templates = listOf("AMRAP", "RFT", "EMOM", "Chipper", "Tabata", "Ladder", "Death By")

        templates.forEach { tpl ->
            val cfg = WorkoutConfig(
                duration = if (tpl == "Tabata") 8 else 16,
                difficulty = "Rx",
                focus = "Balanced",
                templateType = tpl,
                numExercises = if (tpl == "Death By") 1 else 3
            )
            repeat(5) {
                val generated = WorkoutGenerator.generateWorkout(cfg, db, injuries)
                val critique = WorkoutAnalyzer.analyze(
                    workout = generated,
                    config = cfg,
                    allExercises = db,
                    injuryMap = injuries
                )
                val criticals = critique.findings.filter { it.severity == CritiqueSeverity.CRITICAL }
                assertTrue(
                    "Generated $tpl workout had unexpected CRITICALs: ${criticals.map { it.code }}",
                    criticals.isEmpty()
                )
            }
        }

        StrengthGenerator.SPLITS.forEach { split ->
            val cfg = WorkoutConfig(
                mode = TrainingMode.STRENGTH.id,
                strengthConfig = StrengthConfig(split = split, goal = "Hypertrophy", duration = 45)
            )
            repeat(3) {
                val generated = WorkoutGenerator.generateWorkout(cfg, db, injuries)
                val critique = WorkoutAnalyzer.analyze(
                    workout = generated,
                    config = cfg,
                    allExercises = db,
                    injuryMap = injuries
                )
                val criticals = critique.findings.filter { it.severity == CritiqueSeverity.CRITICAL }
                assertTrue(
                    "Generated Strength ($split) had unexpected CRITICALs: ${criticals.map { it.code }}",
                    criticals.isEmpty()
                )
            }
        }
    }
}
