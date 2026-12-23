package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.BackupPayload
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineCoreTest {
    private val run = Exercise(id = "run", name = "Run", pattern = "Cardio", equipment = "None", intensity = "Medium")
    private val row = Exercise(id = "row", name = "Row", pattern = "Cardio", equipment = "Machine", intensity = "Medium")
    private val du = Exercise(id = "du", name = "Double Unders", pattern = "Cardio", equipment = "JumpRope", intensity = "High")
    private val squat = Exercise(id = "air_squat", name = "Air Squat", pattern = "Squat", equipment = "None", intensity = "Low")
    private val bmu = Exercise(id = "bmu", name = "Bar Muscle-Up", pattern = "Pull", equipment = "PullupBar", intensity = "VeryHigh")

    @Test
    fun scalingEngineHandlesDurationTiersMachineBeginnerAndPartner() {
        assertEquals(RepValue.Label("200m"), ScalingEngine.calculateBaseReps(run, "Rx", 8))
        assertEquals(RepValue.Label("400m"), ScalingEngine.calculateBaseReps(run, "Rx", 15))
        assertEquals(RepValue.Label("800m"), ScalingEngine.calculateBaseReps(run, "Rx", 50))
        assertEquals(RepValue.Label("1000m"), ScalingEngine.calculateBaseReps(run, "Rx", 90))

        val rowReps = ScalingEngine.calculateBaseReps(row, "Rx", 15)
        assertEquals("15 Cal", ScalingEngine.formatReps(rowReps, row))

        // Beginner jump-rope cap + multiplier
        assertEquals(RepValue.Count(30), ScalingEngine.calculateBaseReps(du, "Beginner", 15))

        // Partner doubles numeric reps only, keeps labels intact
        val partnerCfg = WorkoutConfig(difficulty = "Rx", duration = 15, isPartner = true)
        assertEquals(RepValue.Count(30), ScalingEngine.scale(squat, partnerCfg, "RFT"))
        assertEquals(RepValue.Label("400m"), ScalingEngine.scale(run, partnerCfg, "RFT"))
    }

    @Test
    fun strategiesApplyFormatCapsAndRoundBounds() {
        // AMRAP long-duration caps
        assertEquals(RepValue.Count(10), AmrapStrategy.scaleReps(RepValue.Count(15), squat, "Rx", 30))
        assertEquals(RepValue.Count(8), AmrapStrategy.scaleReps(RepValue.Count(15), squat, "Rx", 50))
        assertEquals(RepValue.Count(6), AmrapStrategy.scaleReps(RepValue.Count(15), squat, "Rx", 90))

        // RFT round bounds
        val rftShort = RftStrategy.calculateParams(WorkoutConfig(duration = 10, numExercises = 4))
        assertTrue(rftShort.rounds in 2..3)

        // EMOM caps: run <= 200m, machine <= 12, standard <= 10
        assertEquals(RepValue.Label("200m"), EmomStrategy.scaleReps(RepValue.Label("400m"), run, "Rx", 15))
        assertEquals(RepValue.Count(12), EmomStrategy.scaleReps(RepValue.Count(20), row, "Rx", 15))
        assertEquals(RepValue.Count(10), EmomStrategy.scaleReps(RepValue.Count(15), squat, "Rx", 15))

        // Chipper caps VeryHigh at 8 and machine cardio to numeric 30 cal (40 for >30m)
        assertEquals(RepValue.Count(8), ChipperStrategy.scaleReps(RepValue.Count(6), bmu, "Rx", 20))
        assertEquals(RepValue.Count(30), ChipperStrategy.scaleReps(RepValue.Count(15), row, "Rx", 20))
        assertEquals(RepValue.Count(40), ChipperStrategy.scaleReps(RepValue.Count(15), row, "Rx", 40))

        // Tabata, Death By, Ladder params
        val tabata = TabataStrategy.calculateParams(WorkoutConfig(duration = 2))
        assertEquals(4, tabata.timeCap)
        assertEquals(8, tabata.rounds)
        assertEquals(RepValue.Label("Max"), TabataStrategy.scaleReps(RepValue.Count(15), row, "Rx", 4))

        val deathBy = DeathByStrategy.calculateParams(WorkoutConfig(duration = 12))
        assertEquals(12, deathBy.rounds)
        assertEquals(RepValue.Label("1 + 1 every min"), DeathByStrategy.scaleReps(RepValue.Count(10), squat, "Rx", 12))

        val ladder = LadderStrategy.calculateParams(WorkoutConfig(duration = 15))
        assertNotNull(ladder.ladderScheme)
        assertTrue((ladder.rounds ?: 0) >= 3)
    }

    @Test
    fun calculatorComputesOneRepMaxPercentagesConversionsAndPlates() {
        assertEquals(100, Calculator.calculateOneRepMax(100.0, 1.0))
        assertEquals(117, Calculator.calculateOneRepMax(100.0, 5.0))
        assertEquals(0, Calculator.calculateOneRepMax(-10.0, 5.0))
        assertEquals(0, Calculator.calculateOneRepMax(100.0, 0.0))

        val pcts = Calculator.calculatePercentages(100)
        assertEquals(11, pcts.size)
        assertEquals(100, pcts.first().value)
        assertEquals(50, pcts.last().value)

        assertEquals(220.5, Calculator.convertWeight(100.0, "kg", "lbs"), 0.01)
        assertEquals(102.1, Calculator.convertWeight(225.0, "lbs", "kg"), 0.01)

        // 100 kg on 20 kg bar -> 40 kg/side -> 25 + 15
        val kgPlates = Calculator.calculateBarbellPlates(100.0, "kg")
        assertEquals(20.0, kgPlates.barWeight, 0.01)
        assertEquals(100.0, kgPlates.totalLoaded, 0.01)
        assertEquals(0.0, kgPlates.remainder, 0.01)
        assertEquals(listOf(25.0 to 1, 15.0 to 1), kgPlates.perSide.map { it.weight to it.count })

        // 137 lbs on 45 lbs bar -> 46/side -> 45/side loaded (135 total), 2 lbs remainder
        val lbPlates = Calculator.calculateBarbellPlates(137.0, "lbs")
        assertEquals(135.0, lbPlates.totalLoaded, 0.01)
        assertEquals(2.0, lbPlates.remainder, 0.01)
    }

    @Test
    fun backupPayloadRoundTripsNumericAndLabelReps() {
        val workout = Workout(
            id = "w-backup",
            template = "RFT",
            timeCap = 15,
            rounds = 4,
            exercises = listOf(
                WorkoutExercise(run, RepValue.Label("400m")),
                WorkoutExercise(squat, RepValue.Count(20))
            )
        )
        val payload = BackupPayload(
            version = 2,
            timestamp = "2026-12-22T12:00:00Z",
            config = WorkoutConfig(duration = 20, difficulty = "Scaled"),
            history = listOf(HistoryEntry(id = "log-1", template = "RFT", exercises = workout.exercises, score = "11:45", isPR = true)),
            savedWorkouts = listOf(workout),
            liftPRs = listOf(LiftPR(id = "pr-1", lift = "Back Squat", weight = 140.0, reps = 3, unit = "kg", estimated1RM = 154))
        )

        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<BackupPayload>(encoded)

        assertEquals(2, decoded.version)
        assertEquals("Scaled", decoded.config?.difficulty)
        assertEquals(RepValue.Label("400m"), decoded.savedWorkouts.first().exercises[0].reps)
        assertEquals(RepValue.Count(20), decoded.savedWorkouts.first().exercises[1].reps)
        assertEquals(154, decoded.liftPRs.first().estimated1RM)
        assertTrue(decoded.history.first().isPR)
    }

    @Test
    fun backupValidationRejectsInvalidAndEmptyPayloadsAndClampsConfig() {
        val parse = com.wodgen.ultimate.storage.WodStorage.Companion::parseAndValidateBackup
        org.junit.Assert.assertNull(parse(""))
        org.junit.Assert.assertNull(parse("{}"))
        org.junit.Assert.assertNull(parse("""{"foo":"bar"}"""))
        org.junit.Assert.assertNull(parse("""{"version":99,"config":{"duration":20}}"""))
        org.junit.Assert.assertNull(parse("""{"version":2,"history":[],"savedWorkouts":[],"liftPRs":[]}"""))
        org.junit.Assert.assertNull(parse("x".repeat(com.wodgen.ultimate.storage.WodStorage.MAX_BACKUP_BYTES + 1)))

        val rawValid = """{"version":2,"config":{"duration":999,"numExercises":1,"warmupDuration":99,"volume":5.0}}"""
        val validated = parse(rawValid)
        assertNotNull(validated)
        assertEquals(120, validated?.config?.duration)
        assertEquals(2, validated?.config?.numExercises)
        assertEquals(10, validated?.config?.warmupDuration)
        assertEquals(1.0f, validated?.config?.volume)
    }

    @Test
    fun backupValidationKeeps2000HistoryEntriesAndTruncates2001() {
        val entries = (1..2001).map { i ->
            HistoryEntry(id = "log-$i", template = "AMRAP", score = "$i")
        }
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val raw = json.encodeToString(BackupPayload(version = 2, history = entries))
        val validated = com.wodgen.ultimate.storage.WodStorage.parseAndValidateBackup(raw)
        assertNotNull(validated)
        assertEquals(2000, validated?.history?.size)
        assertEquals("log-1", validated?.history?.first()?.id)
        assertEquals("log-2000", validated?.history?.last()?.id)
    }

    @Test
    fun exceedsUtf8ByteLimitMatchesJdkUtf8Encoding() {
        val check = com.wodgen.ultimate.storage.WodStorage.Companion::exceedsUtf8ByteLimit
        for (sample in listOf("", "abc", "äöü", "€€", "😀", "aä€😀\uD800z")) {
            val exact = sample.toByteArray(Charsets.UTF_8).size
            org.junit.Assert.assertFalse("Failed at exact for '$sample'", check(sample, exact))
            if (exact > 0) {
                assertTrue("Failed at exact-1 for '$sample'", check(sample, exact - 1))
            }
        }
    }
}
