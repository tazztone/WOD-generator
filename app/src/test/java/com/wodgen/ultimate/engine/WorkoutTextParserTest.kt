package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.WorkoutConfig
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorkoutTextParserTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun loadExercises(): List<Exercise> {
        val assetsDir = listOf(File("src/main/assets"), File("app/src/main/assets"))
            .first { it.exists() }
        return json.decodeFromString(File(assetsDir, "exercises.json").readText())
    }

    @Test
    fun parsesClassicLadderFranNotation() {
        val db = loadExercises()
        val parsed = WorkoutTextParser.parse("21-15-9 Thrusters, Pull-ups", db)

        assertEquals(TrainingMode.WOD, parsed.mode)
        assertEquals("Ladder", parsed.template)
        assertEquals("21-15-9", parsed.ladderScheme)
        assertEquals(2, parsed.lines.size)
        assertEquals(2, parsed.matchedActiveCount)
        assertTrue(parsed.lines[0].matchedExercise!!.name.contains("Thruster", ignoreCase = true))
        assertTrue(parsed.lines[1].matchedExercise!!.name.contains("Pull", ignoreCase = true))

        val workout = WorkoutTextParser.toWorkout(parsed, WorkoutConfig())
        assertEquals("Ladder", workout.template)
        assertEquals("21-15-9", workout.ladderScheme)
        assertEquals(2, workout.exercises.size)
        assertEquals(RepValue.Label("21-15-9"), workout.exercises[0].reps)
    }

    @Test
    fun parsesEmomWithSlashSeparatedStations() {
        val db = loadExercises()
        val parsed = WorkoutTextParser.parse("EMOM 12: 15 KB Swings / 10 Burpees", db)

        assertEquals(TrainingMode.WOD, parsed.mode)
        assertEquals("EMOM", parsed.template)
        assertEquals(12, parsed.timeCap)
        assertEquals(2, parsed.lines.size)
        assertEquals(2, parsed.matchedActiveCount)
        assertEquals(RepValue.Count(15), parsed.lines[0].reps)
        assertEquals(RepValue.Count(10), parsed.lines[1].reps)
        assertTrue(parsed.lines[0].matchedExercise!!.name.contains("Swing", ignoreCase = true))
        assertTrue(parsed.lines[1].matchedExercise!!.name.contains("Burpee", ignoreCase = true))
    }

    @Test
    fun parsesAmrapAndBuyInAndWhiteboardAliases() {
        val db = loadExercises()
        val text = """
            AMRAP 18
            Buy-In: 500m Row
            12 T2B
            15 WB
            30 DU
        """.trimIndent()
        val parsed = WorkoutTextParser.parse(text, db)

        assertEquals(TrainingMode.WOD, parsed.mode)
        assertEquals("AMRAP", parsed.template)
        assertEquals(18, parsed.timeCap)
        assertEquals(4, parsed.lines.size)
        assertTrue(parsed.lines[0].isBuyIn)
        assertNotNull(parsed.lines[0].matchedExercise)
        assertEquals(RepValue.Label("500m"), parsed.lines[0].reps)
        assertTrue(parsed.lines.drop(1).all { !it.isBuyIn && it.matchedExercise != null })

        val workout = WorkoutTextParser.toWorkout(parsed, WorkoutConfig())
        assertNotNull(workout.buyIn)
        assertEquals(3, workout.exercises.size)
    }

    @Test
    fun parsesStrengthSetsRepsAndSupersets() {
        val db = loadExercises()
        val text = """
            Upper Strength
            4x8 Back Squat
            A1: 3x10-12 Dumbbell Row
            A2: 3x12 Push-ups
        """.trimIndent()
        val parsed = WorkoutTextParser.parse(text, db)

        assertEquals(TrainingMode.STRENGTH, parsed.mode)
        assertEquals(3, parsed.matchedActiveCount)
        assertEquals(4, parsed.lines[0].sets)
        assertEquals("8", parsed.lines[0].repRange)
        assertEquals("A1", parsed.lines[1].supersetGroup)
        assertEquals("A2", parsed.lines[2].supersetGroup)
        assertEquals("10-12", parsed.lines[1].repRange)

        val workout = WorkoutTextParser.toWorkout(parsed, WorkoutConfig())
        assertEquals(TrainingMode.STRENGTH.id, workout.mode)
        assertEquals(3, workout.exercises.size)
        assertEquals(4, workout.exercises[0].sets)
        assertEquals("A1", workout.exercises[1].supersetGroup)
    }

    @Test
    fun matchesGermanNamesAndProvidesSuggestionsForUnmatchedInput() {
        val db = loadExercises()
        val text = """
            5 RFT (20 min cap)
            10 Klimmzüge
            15 Liegestütze
            12 Zyxq Totally Unknown Move
        """.trimIndent()
        val parsed = WorkoutTextParser.parse(text, db)

        assertEquals("RFT", parsed.template)
        assertEquals(5, parsed.rounds)
        assertEquals(20, parsed.timeCap)
        assertEquals(3, parsed.lines.size)
        assertNotNull(parsed.lines[0].matchedExercise)
        assertNotNull(parsed.lines[1].matchedExercise)
        assertNull(parsed.lines[2].matchedExercise)
        assertEquals(ParseConfidence.UNMATCHED, parsed.lines[2].confidence)
        assertTrue(parsed.lines[2].suggestions.size <= 3)
    }

    @Test
    fun appendToExistingPreservesExistingMovements() {
        val db = loadExercises()
        val first = WorkoutTextParser.toWorkout(
            WorkoutTextParser.parse("AMRAP 15\n10 Thrusters", db),
            WorkoutConfig()
        )
        val appended = WorkoutTextParser.toWorkout(
            parsed = WorkoutTextParser.parse("15 Pull-ups\n20 Air Squats", db),
            config = WorkoutConfig(),
            existingDraft = first,
            appendToExisting = true
        )

        assertEquals(first.id, appended.id)
        assertEquals(3, appended.exercises.size)
    }
}
