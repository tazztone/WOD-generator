package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.AudioSettings
import com.wodgen.ultimate.data.EquipmentConfig
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.StrengthConfig
import com.wodgen.ultimate.data.TimerEvent
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.storage.WodStorage
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random

class StrengthEngineTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val assetsDir = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.exists() }
    private val db = json.decodeFromString<List<Exercise>>(File(assetsDir, "exercises.json").readText())
    private val exerciseMap = db.associateBy { it.id }
    private val injuries = json.decodeFromString<Map<String, List<String>>>(File(assetsDir, "injuries.json").readText())

    @Test
    fun `strength generator satisfies hard invariants across 1000 randomized configs`() {
        val rng = Random(42L)
        val splits = StrengthGenerator.SPLITS
        val goals = StrengthGenerator.GOALS
        val difficulties = listOf("Rx", "Scaled", "Beginner")
        val durations = listOf(20, 30, 45, 60, 75, 90)
        val equipProfiles = listOf(
            EquipmentConfig(),
            EquipmentConfig(bench = false),
            EquipmentConfig(barbell = false, pullupBar = false, rings = false, box = false, jumpRope = false, machine = false, bench = true),
            EquipmentConfig(barbell = false, dumbbell = false, kettlebell = false, pullupBar = false, rings = false, box = false, jumpRope = false, machine = false, bench = false)
        )
        val avoidCombos = listOf(emptyList(), listOf("Shoulders"), listOf("Knees"), listOf("Back"), listOf("Shoulders", "Knees"))

        repeat(1000) { runIdx ->
            val split = splits[rng.nextInt(splits.size)]
            val compatibleFocuses = StrengthGenerator.compatibleFocusAreas(split).toList()
            val focusArea = if (rng.nextBoolean() && compatibleFocuses.isNotEmpty()) {
                compatibleFocuses[rng.nextInt(compatibleFocuses.size)]
            } else {
                null
            }
            val goal = goals[rng.nextInt(goals.size)]
            val diff = difficulties[rng.nextInt(difficulties.size)]
            val dur = durations[rng.nextInt(durations.size)]
            val eq = equipProfiles[rng.nextInt(equipProfiles.size)]
            val avoid = avoidCombos[rng.nextInt(avoidCombos.size)]
            val supersets = rng.nextBoolean()
            val warmup = rng.nextBoolean()

            val cfg = WorkoutConfig(
                mode = TrainingMode.STRENGTH.id,
                difficulty = diff,
                avoid = avoid,
                equipment = eq,
                strengthConfig = StrengthConfig(
                    split = split,
                    goal = goal,
                    focusArea = focusArea,
                    duration = dur,
                    autoExerciseCount = rng.nextBoolean(),
                    numExercises = 3 + rng.nextInt(6),
                    includeWarmup = warmup,
                    supersetAccessories = supersets
                )
            )
            val forbidden = EngineUtils.buildForbiddenTags(avoid, injuries)
            val workout = StrengthGenerator.generateWorkout(cfg, db, injuries)

            assertEquals("Run $runIdx mode", TrainingMode.STRENGTH.id, workout.mode)
            assertEquals("Run $runIdx split", split, workout.strengthSplit)
            assertEquals("Run $runIdx goal", goal, workout.strengthGoal)
            assertEquals("Run $runIdx focus", focusArea, workout.strengthFocus)
            assertTrue("Run $runIdx has exercises", workout.exercises.isNotEmpty())

            // No duplicate exercise IDs
            val ids = workout.exercises.map { it.exercise.id }
            assertEquals("Run $runIdx duplicate exercise", ids.size, ids.toSet().size)

            // Every exercise respects equipment (including bench), injuries, and strength eligibility
            workout.exercises.forEach { we ->
                val ex = we.exercise
                assertTrue("Run $runIdx ${ex.id} must be strength-eligible", StrengthGenerator.isStrengthEligible(ex, cfg, forbidden))
                if (!eq.bench) {
                    assertFalse("Run $runIdx bench=false must exclude bench exercise ${ex.id}", "bench" in ex.tags)
                }
                assertTrue("Run $runIdx ${ex.id} sets >= 2", (we.sets ?: 0) >= 2)
                assertTrue("Run $runIdx ${ex.id} restSeconds >= 30", (we.restSeconds ?: 0) >= 30)
                assertNotNull("Run $runIdx ${ex.id} repRange present", we.repRange)
            }

            // Superset groups always come in matching pairs (e.g. A1+A2)
            val grouped = workout.exercises.mapNotNull { it.supersetGroup }.groupBy { it.first() }
            grouped.forEach { (letter, members) ->
                assertEquals("Run $runIdx superset $letter must have 2 members", 2, members.size)
                assertTrue("Run $runIdx superset $letter has 1 & 2", members.contains("${letter}1") && members.contains("${letter}2"))
            }

            // Warmup presence matches toggle
            if (!warmup) {
                assertTrue("Run $runIdx warmup=false produces empty warmup", workout.warmup.isEmpty())
            }
        }
    }

    @Test
    fun `wod generator never selects strength-only exercises`() {
        val strengthOnlyIds = db.filter { "wod" !in it.modes }.map { it.id }.toSet()
        assertEquals(22, strengthOnlyIds.size)
        val cfg = WorkoutConfig(mode = TrainingMode.WOD.id, duration = 20, numExercises = 6)
        repeat(200) {
            val w = WorkoutGenerator.generateWorkout(cfg, db, injuries)
            val used = w.exercises.map { it.exercise.id } + listOfNotNull(w.buyIn?.exercise?.id)
            used.forEach { id ->
                assertFalse("WOD selected strength-only exercise $id", id in strengthOnlyIds)
            }
        }
    }

    @Test
    fun `strength swap is immutable and preserves slot role and superset group`() {
        val cfg = WorkoutConfig(
            mode = TrainingMode.STRENGTH.id,
            strengthConfig = StrengthConfig(split = "Upper", goal = "Hypertrophy", duration = 60, supersetAccessories = true)
        )
        val original = StrengthGenerator.generateWorkout(cfg, db, injuries)
        val swapIdx = original.exercises.indexOfFirst { it.supersetGroup != null }.takeIf { it >= 0 } ?: 0
        val candidates = StrengthGenerator.swapCandidates(original, swapIdx, cfg, db, injuries)
        assertTrue("Expected at least one swap candidate", candidates.isNotEmpty())

        val replacement = candidates.first()
        val swapped = StrengthGenerator.swapExercise(original, swapIdx, replacement.id, cfg, exerciseMap, injuries)

        assertNotEquals(original.exercises[swapIdx].exercise.id, swapped.exercises[swapIdx].exercise.id)
        assertEquals(replacement.id, swapped.exercises[swapIdx].exercise.id)
        assertEquals(original.exercises[swapIdx].role, swapped.exercises[swapIdx].role)
        assertEquals(original.exercises[swapIdx].supersetGroup, swapped.exercises[swapIdx].supersetGroup)
        assertEquals(original.exercises[swapIdx].sets, swapped.exercises[swapIdx].sets)
    }

    @Test
    fun `strength session engine handles superset rest deferral weight cascade ticking volume and PRs`() {
        val cfg = WorkoutConfig(
            mode = TrainingMode.STRENGTH.id,
            strengthConfig = StrengthConfig(split = "Upper", goal = "Hypertrophy", duration = 60, supersetAccessories = true)
        )
        val workout = StrengthGenerator.generateWorkout(cfg, db, injuries)
        val existingPrs = listOf(
            LiftPR(id = "pr-1", lift = workout.exercises.first().exercise.name, weight = 60.0, reps = 5, unit = "kg", estimated1RM = 70)
        )
        val initial = StrengthSessionEngine.createInitialState(workout, "kg", "en", emptyList(), existingPrs)
        // First exercise should prefill ~75% of 70kg rounded to 2.5 -> 52.5 kg
        assertEquals(52.5, initial.exercises.first().sets.first().weight ?: 0.0, 0.01)

        val engine = StrengthSessionEngine(workout, AudioSettings(), initial, now = 1000L)

        // Update weight on set 0 -> cascades to uncompleted subsequent sets
        engine.updateSetWeight(0, 0, 100.0)
        assertTrue(engine.state.exercises[0].sets.all { it.weight == 100.0 })

        // Complete set 0 on primary straight-set exercise -> auto-starts rest
        engine.updateSetReps(0, 0, 8)
        engine.toggleSetComplete(0, 0)
        assertTrue(engine.state.isResting)
        assertEquals(engine.state.exercises[0].restSeconds, engine.state.restSecondsLeft)

        // Tick forward by 5s -> elapsed advances and rest decrements
        val tickRes = engine.tick(now = 6000L)
        assertEquals(5, tickRes.state.elapsedSeconds)
        assertEquals(engine.state.exercises[0].restSeconds - 5, tickRes.state.restSecondsLeft)

        // Start a 10s rest (minimum clamp), advance 6s, then verify countdown + start event on last 4 seconds
        engine.startRest(10)
        engine.tick(now = 12_000L) // 10 -> 4
        val t1 = engine.tick(now = 13_000L) // 4 -> 3
        assertTrue(TimerEvent.SOUND_COUNTDOWN in t1.events)
        engine.tick(now = 14_000L) // 3 -> 2
        engine.tick(now = 15_000L) // 2 -> 1
        val tEnd = engine.tick(now = 16_000L) // 1 -> 0
        assertFalse(tEnd.state.isResting)
        assertTrue(TimerEvent.SOUND_START in tEnd.events)

        // Superset rest deferral: completing A1 set 0 does NOT start rest until A2 set 0 completes
        val a1Idx = engine.state.exercises.indexOfFirst { it.supersetGroup == "A1" }
        val a2Idx = engine.state.exercises.indexOfFirst { it.supersetGroup == "A2" }
        if (a1Idx >= 0 && a2Idx >= 0) {
            engine.skipRest()
            engine.toggleSetComplete(a1Idx, 0)
            assertFalse("A1 completion should defer rest until A2 finishes", engine.state.isResting)
            engine.toggleSetComplete(a2Idx, 0)
            assertTrue("A2 completion should start rest", engine.state.isResting)
        }

        // Volume & PR detection: 100kg x 8 = 800 volume, Epley 1RM = round(100 * (1 + 8/30)) = 127 > 70
        val vol = StrengthSessionEngine.computeTotalVolume(engine.state.exercises)
        assertTrue("Expected volume >= 800, got $vol", vol >= 800.0)
        val newPrs = StrengthSessionEngine.detectNewPrs(engine.state, existingPrs)
        val firstPr = newPrs.firstOrNull { it.exerciseId == workout.exercises[0].exercise.id }
        assertNotNull("Expected new PR for primary lift", firstPr)
        assertEquals(127, firstPr!!.estimated1RM)
        assertEquals(70, firstPr.previousBest1RM)

        // Checkpoint restore advances elapsed time accurately
        val checkpoint = engine.getSnapshot(now = 10_000L)
        val restored = StrengthSessionEngine.restore(checkpoint, AudioSettings(), now = 25_000L)
        assertEquals(engine.state.elapsedSeconds + 15, restored.state.elapsedSeconds)
    }

    @Test
    fun `storage sanitization preserves strength workout and history fields`() {
        val cfg = WorkoutConfig(
            mode = TrainingMode.STRENGTH.id,
            strengthConfig = StrengthConfig(split = "Push", goal = "Powerbuilding", duration = 55, supersetAccessories = true)
        )
        val cleanCfg = WodStorage.sanitizeConfig(cfg)
        assertEquals(TrainingMode.STRENGTH.id, cleanCfg.mode)
        assertEquals("Push", cleanCfg.strengthConfig.split)
        assertEquals("Powerbuilding", cleanCfg.strengthConfig.goal)
        assertEquals(55, cleanCfg.strengthConfig.duration)

        val workout = StrengthGenerator.generateWorkout(cleanCfg, db, injuries)
        val cleanWorkout = WodStorage.sanitizeWorkout(workout)
        assertNotNull(cleanWorkout)
        assertEquals(TrainingMode.STRENGTH.id, cleanWorkout!!.mode)
        assertEquals("Push", cleanWorkout.strengthSplit)
        assertEquals("Powerbuilding", cleanWorkout.strengthGoal)

        val session = StrengthSessionEngine.createInitialState(cleanWorkout, "lbs", "en")
        val entry = HistoryEntry(
            id = "log-str-1",
            mode = TrainingMode.STRENGTH.id,
            template = "Push",
            strengthSplit = "Push",
            strengthGoal = "Powerbuilding",
            exercises = cleanWorkout.exercises,
            loggedExercises = session.exercises,
            totalVolume = 12450.0,
            unit = "lbs",
            score = "16/16 sets · 12450 lbs"
        )
        val cleanEntry = WodStorage.sanitizeHistoryEntry(entry)
        assertNotNull(cleanEntry)
        assertEquals(TrainingMode.STRENGTH.id, cleanEntry!!.mode)
        assertEquals("Push", cleanEntry.strengthSplit)
        assertEquals(12450.0, cleanEntry.totalVolume, 0.01)
        assertEquals("lbs", cleanEntry.unit)
        assertEquals(TrainingMode.STRENGTH.id, cleanEntry.toWorkout().mode)
    }

    @Test
    fun `legacy glutes split normalizes to Lower plus Glutes emphasis and respects bench and injuries`() {
        val migrated = WodStorage.sanitizeConfig(
            WorkoutConfig(
                mode = TrainingMode.STRENGTH.id,
                strengthConfig = StrengthConfig(split = "Glutes", goal = "Hypertrophy")
            )
        )
        assertEquals("Lower", migrated.strengthConfig.split)
        assertEquals("Glutes", migrated.strengthConfig.focusArea)

        val profiles = listOf(
            EquipmentConfig(),
            EquipmentConfig(barbell = false, pullupBar = false, rings = false, box = false, jumpRope = false, machine = false, bench = true),
            EquipmentConfig(barbell = false, dumbbell = false, kettlebell = false, pullupBar = false, rings = false, box = false, jumpRope = false, machine = false, bench = false)
        )
        profiles.forEachIndexed { idx, eq ->
            val cfg = WorkoutConfig(
                mode = TrainingMode.STRENGTH.id,
                equipment = eq,
                strengthConfig = StrengthConfig(split = "Glutes", goal = "Hypertrophy", duration = 45, autoExerciseCount = false, numExercises = 5)
            )
            repeat(20) {
                val w = StrengthGenerator.generateWorkout(cfg, db, injuries)
                assertEquals("Lower", w.strengthSplit)
                assertEquals("Glutes", w.strengthFocus)
                val gluteCount = w.exercises.count { StrengthGenerator.matchesFocus(it.exercise, "Glutes") }
                assertTrue("Profile $idx Glutes emphasis should have >= 3 glute lifts (got $gluteCount)", gluteCount >= 3)
            }
        }

        // Respects bench=false and Knees injury filter
        val noBenchKnee = WorkoutConfig(
            mode = TrainingMode.STRENGTH.id,
            avoid = listOf("Knees"),
            equipment = EquipmentConfig(bench = false),
            strengthConfig = StrengthConfig(split = "Glutes", goal = "Hypertrophy", duration = 45)
        )
        val forbidden = EngineUtils.buildForbiddenTags(noBenchKnee.avoid, injuries)
        repeat(20) {
            val w = StrengthGenerator.generateWorkout(noBenchKnee, db, injuries)
            assertTrue(w.exercises.isNotEmpty())
            w.exercises.forEach { we ->
                assertFalse("bench=false must exclude ${we.exercise.id}", "bench" in we.exercise.tags)
                assertTrue("${we.exercise.id} must respect injury tags", we.exercise.tags.none { it in forbidden })
            }
        }
    }

    @Test
    fun `split program grouping and history-based next day suggestion cycle cleanly`() {
        assertEquals(SplitProgram.FULL_BODY, StrengthGenerator.programForSplit("Full Body"))
        assertEquals(SplitProgram.UPPER_LOWER, StrengthGenerator.programForSplit("Upper"))
        assertEquals(SplitProgram.UPPER_LOWER, StrengthGenerator.programForSplit("Lower"))
        assertEquals(SplitProgram.UPPER_LOWER, StrengthGenerator.programForSplit("Glutes"))
        assertEquals(SplitProgram.PUSH_PULL_LEGS, StrengthGenerator.programForSplit("Push"))
        assertEquals(SplitProgram.PUSH_PULL_LEGS, StrengthGenerator.programForSplit("Pull"))
        assertEquals(SplitProgram.PUSH_PULL_LEGS, StrengthGenerator.programForSplit("Legs"))

        assertEquals(null, StrengthGenerator.suggestedNextDay(SplitProgram.FULL_BODY, emptyList()))
        assertEquals(null, StrengthGenerator.suggestedNextDay(SplitProgram.UPPER_LOWER, emptyList()))

        val wodEntry = HistoryEntry(id = "w1", mode = TrainingMode.WOD.id, template = "AMRAP")
        val upperEntry = HistoryEntry(id = "s1", mode = TrainingMode.STRENGTH.id, template = "Upper", strengthSplit = "Upper")
        val lowerEntry = HistoryEntry(id = "s2", mode = TrainingMode.STRENGTH.id, template = "Lower", strengthSplit = "Lower")
        val legacyGlutesEntry = HistoryEntry(id = "s3", mode = TrainingMode.STRENGTH.id, template = "Glutes", strengthSplit = "Glutes")
        val pushEntry = HistoryEntry(id = "s4", mode = TrainingMode.STRENGTH.id, template = "Push", strengthSplit = "Push")
        val pullEntry = HistoryEntry(id = "s5", mode = TrainingMode.STRENGTH.id, template = "Pull", strengthSplit = "Pull")
        val legsEntry = HistoryEntry(id = "s6", mode = TrainingMode.STRENGTH.id, template = "Legs", strengthSplit = "Legs")

        // Newest-first history order: ignores WOD and unrelated program splits
        assertEquals("Lower", StrengthGenerator.suggestedNextDay(SplitProgram.UPPER_LOWER, listOf(wodEntry, pushEntry, upperEntry)))
        assertEquals("Upper", StrengthGenerator.suggestedNextDay(SplitProgram.UPPER_LOWER, listOf(lowerEntry, upperEntry)))
        assertEquals("Upper", StrengthGenerator.suggestedNextDay(SplitProgram.UPPER_LOWER, listOf(legacyGlutesEntry)))

        assertEquals("Pull", StrengthGenerator.suggestedNextDay(SplitProgram.PUSH_PULL_LEGS, listOf(wodEntry, pushEntry)))
        assertEquals("Legs", StrengthGenerator.suggestedNextDay(SplitProgram.PUSH_PULL_LEGS, listOf(pullEntry, pushEntry)))
        assertEquals("Push", StrengthGenerator.suggestedNextDay(SplitProgram.PUSH_PULL_LEGS, listOf(legsEntry, pullEntry)))
    }

    @Test
    fun `layered focus area delivers strong bias quota while keeping split balanced`() {
        val cases = listOf(
            Triple("Full Body", "Glutes", 5),
            Triple("Lower", "Glutes", 5),
            Triple("Upper", "Arms", 5),
            Triple("Full Body", "Core", 4),
            Triple("Upper", "Back", 5),
            Triple("Push", "Chest", 4)
        )
        for ((split, focus, count) in cases) {
            val expectedMin = StrengthGenerator.focusQuotaForCount(count)
            val cfg = WorkoutConfig(
                mode = TrainingMode.STRENGTH.id,
                strengthConfig = StrengthConfig(
                    split = split,
                    goal = "Hypertrophy",
                    focusArea = focus,
                    autoExerciseCount = false,
                    numExercises = count
                )
            )
            var totalMatches = 0
            val runs = 30
            repeat(runs) {
                val w = StrengthGenerator.generateWorkout(cfg, db, injuries)
                assertEquals(focus, w.strengthFocus)
                val matches = w.exercises.count { StrengthGenerator.matchesFocus(it.exercise, focus) }
                assertTrue("$split + $focus ($count moves) should have >= ${expectedMin - 1} matching lifts (got $matches)", matches >= expectedMin - 1)
                totalMatches += matches
            }
            val avg = totalMatches.toDouble() / runs
            assertTrue("$split + $focus avg targeted lifts ($avg) should be >= $expectedMin", avg >= expectedMin - 0.15)
        }
    }

    @Test
    fun `swap candidates prioritize focus-matching exercises and storage sanitizes focus fields`() {
        val cfg = WorkoutConfig(
            mode = TrainingMode.STRENGTH.id,
            strengthConfig = StrengthConfig(split = "Full Body", goal = "Hypertrophy", focusArea = "Glutes", duration = 45)
        )
        val workout = StrengthGenerator.generateWorkout(cfg, db, injuries)
        val candidates = StrengthGenerator.swapCandidates(workout, 0, cfg, db, injuries)
        assertTrue(candidates.isNotEmpty())
        assertTrue(
            "Top swap candidate for Glutes focus should match Glutes (got ${candidates.first().id}: ${candidates.first().muscles})",
            StrengthGenerator.matchesFocus(candidates.first(), "Glutes")
        )

        // Storage sanitization preserves compatible focus and clears invalid or incompatible focus
        val validCfg = WodStorage.sanitizeConfig(cfg)
        assertEquals("Glutes", validCfg.strengthConfig.focusArea)

        val incompatibleCfg = WodStorage.sanitizeConfig(
            cfg.copy(strengthConfig = StrengthConfig(split = "Push", focusArea = "Glutes"))
        )
        assertEquals(null, incompatibleCfg.strengthConfig.focusArea)

        val invalidCfg = WodStorage.sanitizeConfig(
            cfg.copy(strengthConfig = StrengthConfig(split = "Full Body", focusArea = "Calves"))
        )
        assertEquals(null, invalidCfg.strengthConfig.focusArea)

        val cleanWorkout = WodStorage.sanitizeWorkout(workout)
        assertEquals("Glutes", cleanWorkout?.strengthFocus)

        val session = StrengthSessionEngine.createInitialState(workout, "kg", "en")
        assertEquals("Glutes", session.focusArea)
        val entry = HistoryEntry(
            id = "log-glutes-1",
            mode = TrainingMode.STRENGTH.id,
            template = "Full Body",
            strengthSplit = "Full Body",
            strengthGoal = "Hypertrophy",
            strengthFocus = "Glutes",
            exercises = workout.exercises,
            loggedExercises = session.exercises,
            score = "12/12 sets · 4500 kg"
        )
        val cleanEntry = WodStorage.sanitizeHistoryEntry(entry)
        assertEquals("Glutes", cleanEntry?.strengthFocus)
        assertEquals("Glutes", cleanEntry?.toWorkout()?.strengthFocus)
    }

    @Test
    fun `every exercise in catalog has non-empty muscle tags`() {
        assertEquals(150, db.size)
        db.forEach { ex ->
            assertTrue("Exercise ${ex.id} is missing muscles metadata", ex.muscles.isNotEmpty())
        }
    }
}
