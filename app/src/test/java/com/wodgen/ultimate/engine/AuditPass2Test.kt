package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.AudioSettings
import com.wodgen.ultimate.data.EquipmentConfig
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TimerCheckpoint
import com.wodgen.ultimate.data.TimerEvent
import com.wodgen.ultimate.data.TimerState
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.storage.WodStorage
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AuditPass2Test {
    private val json = Json { ignoreUnknownKeys = true }
    private val allAudio = AudioSettings(countdowns = true, announcements = true, beeps = true)

    private fun loadExercises(): List<Exercise> {
        val assetsDir = listOf(File("src/main/assets"), File("app/src/main/assets"))
            .first { it.exists() }
        return json.decodeFromString(File(assetsDir, "exercises.json").readText())
    }

    @Test
    fun tabataFinalWorkRoundFinishesWithoutTrailingRest() {
        val workout = Workout(id = "tab-final", template = "Tabata", timeCap = 4, rounds = 8)
        val t0 = 1_000_000L
        val engine = TimerEngine(
            workout = workout,
            audioSettings = allAudio,
            initialState = TimerState(status = "work", timeLeft = 1, currentRound = 8, roundTime = 19, totalTime = 229),
            now = t0
        )

        val result = engine.tick(t0 + 1000L)
        assertEquals("finished", result.state.status)
        assertEquals(0, result.state.timeLeft)
        assertTrue(TimerEvent.SOUND_END in result.events)
        assertTrue(TimerEvent.HAPTIC_END in result.events)
        assertFalse(TimerEvent.SPEAK_REST in result.events)
    }

    @Test
    fun timerEngineSetRoundResetsTabataPhaseTimeAndSkipPreStartsWork() {
        val tabata = Workout(id = "tab-jump", template = "Tabata", timeCap = 4, rounds = 8)
        val engine = TimerEngine(
            workout = tabata,
            audioSettings = allAudio,
            initialState = TimerState(status = "work", timeLeft = 7, currentRound = 2, roundTime = 13),
            now = 1_000L
        )
        val jumped = engine.setRound(5)
        assertEquals(5, jumped.currentRound)
        assertEquals(20, jumped.timeLeft)
        assertEquals(0, jumped.roundTime)

        val preEngine = TimerEngine(tabata, allAudio, TimerState(status = "pre", timeLeft = 9), now = 2_000L)
        val skipped = preEngine.skipPreCountdown(2_500L)
        assertEquals("work", skipped.state.status)
        assertEquals(20, skipped.state.timeLeft)
        assertTrue(TimerEvent.SOUND_START in skipped.events)
        assertTrue(TimerEvent.SPEAK_MOVEMENTS in skipped.events)
    }

    @Test
    fun timerEngineEmomCatchUpUsesRoundsWhenGreaterThanTimeCap() {
        val emom = Workout(id = "emom-long", template = "EMOM", timeCap = 1, rounds = 3)
        val cp = TimerCheckpoint(
            workoutId = "emom-long",
            status = "work",
            timeLeft = 60,
            currentRound = 1,
            savedAt = 1_000L
        )
        val restored = TimerEngine.restore(cp, emom, allAudio, now = 1_000L + 185_000L)
        assertEquals("finished", restored.state.status)
        assertEquals(0, restored.state.timeLeft)
    }

    @Test
    fun timerEngineResetClockPreventsWallClockDrift() {
        val workout = Workout(id = "mono", template = "AMRAP", timeCap = 10)
        val engine = TimerEngine(workout, allAudio, TimerState(status = "work", timeLeft = 600), now = 1_700_000_000_000L)
        engine.resetClock(50_000L)
        val result = engine.tick(53_000L)
        assertEquals(597, result.state.timeLeft)
        assertEquals(3, result.state.totalTime)
    }

    @Test
    fun storageSanitizesConfigStepsCheckpointAndUnicodeCsv() {
        val snapped = WodStorage.sanitizeConfig(WorkoutConfig(duration = 17, warmupDuration = 7))
        assertEquals(15, snapped.duration)
        assertEquals(5, snapped.warmupDuration)

        assertEquals(99.let { 10 }, WodStorage.sanitizeConfig(WorkoutConfig(warmupDuration = 99)).warmupDuration)
        assertEquals(120, WodStorage.sanitizeConfig(WorkoutConfig(duration = 999)).duration)

        assertNull(WodStorage.sanitizeTimerCheckpoint(TimerCheckpoint(workoutId = "w1", status = "pre")))
        assertNull(WodStorage.sanitizeTimerCheckpoint(TimerCheckpoint(workoutId = "w1", status = "bogus")))
        val cleaned = WodStorage.sanitizeTimerCheckpoint(
            TimerCheckpoint(
                workoutId = "w1",
                status = "work",
                timeLeft = -50,
                totalTime = -10,
                currentRound = 0,
                savedAt = -5L,
                workout = Workout(id = "w1", template = "INVALID", timeCap = 9999)
            )
        )
        assertNotNull(cleaned)
        assertEquals(0, cleaned!!.timeLeft)
        assertEquals(0, cleaned.totalTime)
        assertEquals(1, cleaned.currentRound)
        assertEquals(0L, cleaned.savedAt)
        assertEquals("AMRAP", cleaned.workout?.template)
        assertEquals(240, cleaned.workout?.timeCap)

        assertEquals("'\u00A0=1+1", WodStorage.escapeCsvCellStatic("\u00A0=1+1"))
        assertEquals("'\u200B+cmd", WodStorage.escapeCsvCellStatic("\u200B+cmd"))
        assertEquals("'\uFEFF@sum", WodStorage.escapeCsvCellStatic("\uFEFF@sum"))
        assertEquals("kg", WodStorage.sanitizeUnit("stone"))
        assertEquals("lbs", WodStorage.sanitizeUnit("lbs"))
    }

    @Test
    fun calculatorSupportsThousandsSeparatorsWomensBarAndCleanFormatting() {
        assertEquals(1234.5, Calculator.parseDecimal("1,234.5") ?: 0.0, 0.001)
        assertEquals(1234.5, Calculator.parseDecimal("1.234,5") ?: 0.0, 0.001)
        assertEquals(1234.5, Calculator.parseDecimal("1 234,5") ?: 0.0, 0.001)

        val womensKg = Calculator.calculateBarbellPlates(65.0, "kg", customBarWeight = 15.0)
        assertEquals(15.0, womensKg.barWeight, 0.001)
        assertEquals(listOf(25.0 to 1), womensKg.perSide.map { it.weight to it.count })
        assertEquals(65.0, womensKg.totalLoaded, 0.001)
        assertEquals(0.0, womensKg.remainder, 0.001)

        assertEquals("102.3", Calculator.formatPlateWeight(102.30000000000001))
        assertEquals("0", Calculator.formatPlateWeight(-0.0))
    }

    @Test
    fun swapExerciseRejectsBuyInDuplicateAndAmrapPreservesJumpRopeReps() {
        val row = Exercise(id = "row", name = "Row", pattern = "Cardio", equipment = "Machine", intensity = "Medium")
        val squat = Exercise(id = "air_squat", name = "Air Squat", pattern = "Squat", equipment = "Bodyweight", intensity = "Low")
        val du = Exercise(id = "du", name = "Double Unders", pattern = "Cardio", equipment = "JumpRope", intensity = "High")

        val workout = Workout(
            id = "buyin-dup",
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            buyIn = WorkoutExercise(row, RepValue.Label("500m / 40 cal")),
            exercises = listOf(WorkoutExercise(squat, RepValue.Count(15)))
        )
        val swapped = WorkoutGenerator.swapExercise(
            workout = workout,
            index = 0,
            newExerciseId = row.id,
            config = WorkoutConfig(difficulty = "Rx"),
            exerciseMap = mapOf(row.id to row, squat.id to squat),
            injuryMap = emptyMap()
        )
        assertEquals(squat.id, swapped.exercises[0].exercise.id)
        assertEquals(RepValue.Count(40), AmrapStrategy.scaleReps(RepValue.Count(40), du, "Rx", 90))
    }

    @Test
    fun flowRulesAvoidsRingRowsWithoutRigAndSoftensBeginnerStrengthSets() {
        val dbRow = Exercise(id = "db_row", name = "DB Row", pattern = "Pull", equipment = "Dumbbell", intensity = "Medium")
        val noRig = WorkoutConfig(
            includeWarmup = true,
            includeStrength = true,
            difficulty = "Beginner",
            equipment = EquipmentConfig(barbell = true, dumbbell = true, pullupBar = false, rings = false)
        )
        val slots = listOf(WorkoutExercise(dbRow, RepValue.Count(12)))
        val warmup = FlowRules.generateWarmupLogic(slots, noRig, emptySet())
        assertFalse("pullWarmup" in warmup)
        assertTrue("postureWarmup" in warmup)

        val strength = FlowRules.generateStrengthLogic(slots, noRig, emptySet())
        assertNotNull(strength)
        assertEquals("3 x 8", strength!!.sets)
    }

    @Test
    fun exerciseCatalogAndSubstitutionsAreConsistent() {
        val exercises = loadExercises()
        val ids = exercises.map { it.id }
        assertEquals("Duplicate exercise IDs found", ids.size, ids.toSet().size)
        val idSet = ids.toSet()

        exercises.forEach { ex ->
            ex.id_g?.let { ref ->
                assertTrue("Missing id_g reference '$ref' from '${ex.id}'", ref in idSet)
            }
        }
        val byId = exercises.associateBy { it.id }
        WorkoutConfigConstants.SUBSTITUTIONS.forEach { (level, mapping) ->
            mapping.forEach { (from, targets) ->
                assertTrue("[$level] Missing substitution source '$from'", from in idSet)
                assertTrue("[$level] Empty substitution chain for '$from'", targets.isNotEmpty())
                targets.forEach { to ->
                    assertTrue("[$level] Missing substitution target '$to' for '$from'", to in idSet)
                    val targetEx = byId.getValue(to)
                    assertFalse("[$level] Substitution target '$to' should not be VeryHigh", targetEx.intensity == "VeryHigh")
                    if (level == "Beginner") {
                        assertFalse("[$level] Beginner substitution target '$to' should not be skill", "skill" in targetEx.tags)
                    }
                }
            }
        }
    }
}
