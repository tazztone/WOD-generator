package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.WorkoutConfig
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorkoutGeneratorTest {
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

    @Test
    fun gymnasticsBeginnerNeverLeaksHeavyImplementSubstitutions() {
        val (db, injuries) = loadAssets()
        val config = WorkoutConfig(
            duration = 20,
            difficulty = "Beginner",
            focus = "Gymnastics",
            templateType = "AMRAP",
            numExercises = 5
        )
        val heavy = setOf("Barbell", "Dumbbell", "Kettlebell", "Machine")

        repeat(25) {
            val workout = WorkoutGenerator.generateWorkout(config, db, injuries)
            for (item in workout.exercises) {
                assertFalse("Leaked ${item.exercise.id}", item.exercise.equipment in heavy)
                assertNotEquals("push_press_db", item.exercise.id)
            }
            workout.buyIn?.let {
                assertFalse("Buy-in leaked ${it.exercise.id}", it.exercise.equipment in heavy)
            }
        }
    }

    @Test
    fun generatedWorkoutHasUniqueIdsAndExcludesBuyIn() {
        val (db, injuries) = loadAssets()
        val config = WorkoutConfig(
            duration = 20,
            difficulty = "Beginner",
            focus = "Balanced",
            templateType = "AMRAP",
            numExercises = 5
        )

        repeat(25) {
            val workout = WorkoutGenerator.generateWorkout(config, db, injuries)
            val ids = workout.exercises.map { it.exercise.id }
            assertEquals(ids.size, ids.toSet().size)
            workout.buyIn?.let { buyIn ->
                assertFalse(buyIn.exercise.id in ids)
            }
        }
    }

    @Test
    fun scoreCandidatesNormalizesOversizedPoolsAndBalancesPushPull() {
        val pool = (0 until 20).map {
            Exercise(id = "c$it", name = "Core $it", pattern = "Core", equipment = "Bodyweight", intensity = "Low")
        } + listOf(
            Exercise(id = "push1", name = "Push", pattern = "Push", equipment = "Bodyweight", intensity = "Low"),
            Exercise(id = "pull1", name = "Pull", pattern = "Pull", equipment = "PullupBar", intensity = "Medium")
        )

        val balanced = Pipeline.scoreCandidates(pool, WorkoutConfig(focus = "Balanced"), emptyMap())
        val coreW = balanced.first { it.exercise.id == "c0" }.weight
        val pullW = balanced.first { it.exercise.id == "pull1" }.weight
        assertTrue(pullW > coreW)

        val pushHeavy = Pipeline.scoreCandidates(
            pool,
            WorkoutConfig(focus = "Balanced"),
            mapOf("Push" to 1, "Pull" to 0)
        )
        val pushAfter = pushHeavy.first { it.exercise.id == "push1" }.weight
        val pullAfter = pushHeavy.first { it.exercise.id == "pull1" }.weight
        assertTrue(pullAfter > pushAfter)
    }

    @Test
    fun swapExerciseReturnsImmutableCopy() {
        val (db, injuries) = loadAssets()
        val config = WorkoutConfig(duration = 15, difficulty = "Rx", templateType = "AMRAP", numExercises = 3)
        val original = WorkoutGenerator.generateWorkout(config, db, injuries)
        val exerciseMap = db.associateBy { it.id }
        val replacement = db.first { ex -> original.exercises.none { it.exercise.id == ex.id } }

        val swapped = WorkoutGenerator.swapExercise(original, 0, replacement.id, config, exerciseMap, injuries)
        assertNotEquals(original.exercises[0].exercise.id, swapped.exercises[0].exercise.id)
        assertEquals(replacement.id, swapped.exercises[0].exercise.id)
    }

    @Test
    fun warmupSwapsConflictingCuesForInjuryFilters() {
        val (db, injuries) = loadAssets()
        val slots = listOf("Squat", "Hinge", "Push", "Pull").map { pattern ->
            val ex = db.first { it.pattern == pattern }
            com.wodgen.ultimate.data.WorkoutExercise(ex, com.wodgen.ultimate.data.RepValue.Count(10))
        }
        val cfg = WorkoutConfig(includeWarmup = true)

        val defaultWarmup = FlowRules.generateWarmupLogic(slots, cfg, emptySet())
        assertTrue("airSquats" in defaultWarmup)
        assertTrue("hingeWarmup" in defaultWarmup)
        assertTrue("pushWarmup" in defaultWarmup)
        assertTrue("pullWarmup" in defaultWarmup)

        val allForbidden = EngineUtils.buildForbiddenTags(listOf("Knees", "Back", "Shoulders"), injuries)
        val safeWarmup = FlowRules.generateWarmupLogic(slots, cfg, allForbidden)
        assertFalse("airSquats" in safeWarmup)
        assertFalse("hingeWarmup" in safeWarmup)
        assertFalse("pushWarmup" in safeWarmup)
        assertFalse("pullWarmup" in safeWarmup)
        assertTrue("gluteBridgesWarmup" in safeWarmup)
        assertTrue("hipActivationWarmup" in safeWarmup)
        assertTrue("thoracicMobilityWarmup" in safeWarmup)
        assertTrue("postureWarmup" in safeWarmup)
    }

    @Test
    fun swapExercisePreservesWorkoutDifficultyPartnerAndTimeCap() {
        val (db, injuries) = loadAssets()
        val exerciseMap = db.associateBy { it.id }
        val squat = exerciseMap.getValue("air_squat")
        val savedWorkout = com.wodgen.ultimate.data.Workout(
            id = "saved-beginner-partner",
            template = "AMRAP",
            timeCap = 50,
            difficulty = "Beginner",
            isPartner = true,
            exercises = listOf(
                com.wodgen.ultimate.data.WorkoutExercise(squat, com.wodgen.ultimate.data.RepValue.Count(16))
            )
        )
        // Builder config differs completely: Rx, solo, 10 min
        val currentConfig = WorkoutConfig(duration = 10, difficulty = "Rx", isPartner = false)
        val swapped = WorkoutGenerator.swapExercise(savedWorkout, 0, "du", currentConfig, exerciseMap, injuries)

        // Beginner maps du -> su (30), AMRAP preserves jump rope reps on long sessions, Partner doubles to 60.
        // (Builder's Rx/solo/10m config would have yielded du with 40.)
        assertEquals("su", swapped.exercises[0].exercise.id)
        assertEquals(com.wodgen.ultimate.data.RepValue.Count(60), swapped.exercises[0].reps)
    }

    @Test
    fun ladderSwapUsesUnitRepsForFixedMovesAndRestoresScheme() {
        val (db, injuries) = loadAssets()
        val exerciseMap = db.associateBy { it.id }
        val scheme = com.wodgen.ultimate.data.RepValue.Label("21-15-9")
        val ladder = com.wodgen.ultimate.data.Workout(
            template = "Ladder", timeCap = 15, rounds = 3, ladderScheme = "21-15-9",
            exercises = listOf(
                com.wodgen.ultimate.data.WorkoutExercise(exerciseMap.getValue("air_squat"), scheme),
                com.wodgen.ultimate.data.WorkoutExercise(exerciseMap.getValue("pushup"), scheme)
            )
        )
        val cfg = WorkoutConfig(duration = 15)
        val withRun = WorkoutGenerator.swapExercise(ladder, 0, "run", cfg, exerciseMap, injuries)
        assertEquals(com.wodgen.ultimate.data.RepValue.Label("400m"), withRun.exercises[0].reps)
        val withRow = WorkoutGenerator.swapExercise(ladder, 1, "row", cfg, exerciseMap, injuries)
        assertEquals(com.wodgen.ultimate.data.RepValue.Count(15), withRow.exercises[1].reps)
        val back = WorkoutGenerator.swapExercise(withRun, 0, "burpee", cfg, exerciseMap, injuries)
        assertEquals(scheme, back.exercises[0].reps)

        val deathBy = ladder.copy(template = "Death By", ladderScheme = null)
        assertEquals(deathBy, WorkoutGenerator.swapExercise(deathBy, 0, "plank", cfg, exerciseMap, injuries))
    }

    @Test
    fun recentPenaltiesPickStrongestAndIgnoreOlderSessions() {
        val penalties = Pipeline.recentPenalties(
            listOf(
                listOf("a", "b"),
                listOf("b", "c"),
                listOf("c", "d"),
                listOf("e")
            )
        )
        assertEquals(0.3, penalties.getValue("a"), 1e-9)
        assertEquals(0.3, penalties.getValue("b"), 1e-9)
        assertEquals(0.5, penalties.getValue("c"), 1e-9)
        assertEquals(0.7, penalties.getValue("d"), 1e-9)
        assertFalse("e" in penalties)
    }

    @Test
    fun scoreCandidatesAppliesRecentPenaltyMultiplier() {
        val pool = listOf(
            Exercise(id = "x1", name = "X1", pattern = "Squat", equipment = "Bodyweight", intensity = "Low"),
            Exercise(id = "x2", name = "X2", pattern = "Squat", equipment = "Bodyweight", intensity = "Low")
        )
        val cfg = WorkoutConfig(focus = "Balanced")
        val base = Pipeline.scoreCandidates(pool, cfg, emptyMap()).associate { it.exercise.id to it.weight }
        val penalized = Pipeline.scoreCandidates(pool, cfg, emptyMap(), mapOf("x1" to 0.3))
            .associate { it.exercise.id to it.weight }
        assertEquals(base.getValue("x1") * 0.3, penalized.getValue("x1"), 1e-9)
        assertEquals(base.getValue("x2"), penalized.getValue("x2"), 1e-9)
    }

    @Test
    fun recentSessionDecayReducesRepeatPickRate() {
        val (db, injuries) = loadAssets()
        // Restrict to bodyweight so baseline picks are high enough to avoid random flakes.
        val bodyweightOnly = com.wodgen.ultimate.data.EquipmentConfig(
            barbell = false, dumbbell = false, kettlebell = false,
            pullupBar = false, rings = false, box = false,
            jumpRope = false, machine = false
        )
        val cfg = WorkoutConfig(
            duration = 15, difficulty = "Rx", focus = "Balanced",
            templateType = "AMRAP", numExercises = 4, equipment = bodyweightOnly
        )
        val targetId = "air_squat"
        val trials = 400

        val baselinePicks = (1..trials).count {
            WorkoutGenerator.generateWorkout(cfg, db, injuries).exercises.any { it.exercise.id == targetId }
        }
        val penalizedPicks = (1..trials).count {
            WorkoutGenerator.generateWorkout(cfg, db, injuries, listOf(listOf(targetId)))
                .exercises.any { it.exercise.id == targetId }
        }
        assertTrue("Expected baseline > 0 to validate decay test", baselinePicks > 0)
        assertTrue(
            "Expected penalized picks ($penalizedPicks) < 60% of baseline ($baselinePicks)",
            penalizedPicks < baselinePicks * 0.6
        )
    }
}
