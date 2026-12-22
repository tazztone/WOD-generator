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
}
