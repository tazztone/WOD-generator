package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.BackupPayload
import com.wodgen.ultimate.data.EquipmentConfig
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.screens.computeStreakDays
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.TimeZone

class AuditRegressionTest {
    private val json = Json { ignoreUnknownKeys = true }

    private val sledDrag = Exercise(id = "sled_drag", name = "Sled Drag", pattern = "Cardio", equipment = "Machine", intensity = "Medium")
    private val crossover = Exercise(id = "jumprope_crossover", name = "Jump Rope Crossovers", pattern = "Cardio", equipment = "JumpRope", intensity = "High")
    private val burpee = Exercise(id = "burpee", name = "Burpee", pattern = "Cardio", equipment = "Bodyweight", intensity = "Medium")
    private val row = Exercise(id = "row", name = "Row", pattern = "Cardio", equipment = "Machine", intensity = "Medium")
    private val squat = Exercise(id = "air_squat", name = "Air Squat", pattern = "Squat", equipment = "Bodyweight", intensity = "Low")
    private val lunge = Exercise(id = "lunge", name = "Lunge", pattern = "Squat", equipment = "Bodyweight", intensity = "Low")

    @Test
    fun exercisesCatalogHasCorrectedEquipmentPatternsAndTags() {
        val candidates = listOf(
            File("src/main/assets/exercises.json"),
            File("app/src/main/assets/exercises.json")
        )
        val file = candidates.firstOrNull { it.exists() } ?: error("exercises.json not found")
        val exercises = json.decodeFromString<List<Exercise>>(file.readText())
        val byId = exercises.associateBy { it.id }

        assertEquals("Kettlebell", byId["sdlhp_kb"]?.equipment)
        assertEquals("Box Step-Over", byId["box_step_over"]?.name)
        assertTrue(byId["wall_walk"]?.tags?.contains("skill") == true)
        assertTrue(byId["tgu"]?.tags?.contains("skill") == true)
        assertTrue(byId["l_sit"]?.tags?.containsAll(listOf("shoulders", "grip")) == true)
        assertNull(byId["russian_kettlebell_swing"])
        assertEquals("Hinge", byId["kb_swing"]?.pattern)
        assertEquals("Hinge", byId["back_extension"]?.pattern)
        assertEquals("Hinge", byId["good_morning_bb"]?.pattern)
    }

    @Test
    fun sledDragScalesAsDistanceWithoutCalSuffix() {
        assertEquals(RepValue.Label("20m"), ScalingEngine.calculateBaseReps(sledDrag, "Rx", 8))
        assertEquals(RepValue.Label("40m"), ScalingEngine.calculateBaseReps(sledDrag, "Rx", 15))
        assertEquals(RepValue.Label("60m"), ScalingEngine.calculateBaseReps(sledDrag, "Rx", 50))
        assertEquals(RepValue.Label("100m"), ScalingEngine.calculateBaseReps(sledDrag, "Rx", 90))
        assertEquals("40m", ScalingEngine.formatReps(RepValue.Label("40m"), sledDrag))
        assertEquals("40", ScalingEngine.formatReps(RepValue.Count(40), sledDrag))
        assertFalse(ScalingEngine.formatReps(RepValue.Count(40), sledDrag).contains("Cal"))

        assertEquals(RepValue.Label("20m"), EmomStrategy.scaleReps(RepValue.Label("40m"), sledDrag, "Rx", 15))
        assertEquals(RepValue.Label("15m"), EmomStrategy.scaleReps(RepValue.Label("25m"), sledDrag, "Beginner", 15))
        assertEquals(RepValue.Label("40m"), ChipperStrategy.scaleReps(RepValue.Label("40m"), sledDrag, "Rx", 20))
        assertEquals(RepValue.Label("Max"), TabataStrategy.scaleReps(RepValue.Label("40m"), sledDrag, "Rx", 4))
    }

    @Test
    fun jumpRopeCrossoverAndChipperBeginnerCapsApplied() {
        assertEquals(RepValue.Count(30), ScalingEngine.calculateBaseReps(crossover, "Beginner", 15))
        assertEquals(RepValue.Count(60), ChipperStrategy.scaleReps(RepValue.Count(30), crossover, "Beginner", 20))
        assertEquals(RepValue.Count(100), ChipperStrategy.scaleReps(RepValue.Count(50), crossover, "Rx", 20))
        assertEquals(RepValue.Count(18), ChipperStrategy.scaleReps(RepValue.Count(15), row, "Beginner", 20))
    }

    @Test
    fun buyInAssignsSensibleRepsByMovementType() {
        val db = listOf(sledDrag, crossover, burpee, row, squat)
        val genRow = WorkoutGenerator.generateWorkout(
            WorkoutConfig(duration = 15, numExercises = 2, templateType = "AMRAP"),
            listOf(row, squat),
            emptyMap()
        )
        genRow.buyIn?.let { assertEquals(RepValue.Count(25), it.reps) }

        // Test Buy-In rule indirectly across many generations ensuring no bodyweight Buy-In gets "500m / 40 cal"
        val bodyOnly = listOf(burpee, squat, lunge)
        repeat(15) {
            val w = WorkoutGenerator.generateWorkout(
                WorkoutConfig(duration = 15, numExercises = 2),
                bodyOnly,
                emptyMap()
            )
            w.buyIn?.let { b ->
                assertFalse("Bodyweight buy-in should not get machine cal", b.reps == RepValue.Label("500m / 40 cal"))
            }
        }
        assertNotNull(db)
    }

    @Test
    fun ladderScaleRepsPreservesLabelAndIsDeterministic() {
        val label = RepValue.Label("400m")
        assertEquals(label, LadderStrategy.scaleReps(label, row, "Rx", 15))
        val first = LadderStrategy.scaleReps(RepValue.Count(10), squat, "Rx", 15)
        repeat(10) {
            assertEquals(first, LadderStrategy.scaleReps(RepValue.Count(10), squat, "Rx", 15))
        }
    }

    @Test
    fun flowRulesExcludeAdvancedStrengthForBeginners() {
        val coreEx = Exercise(id = "plank", name = "Plank", pattern = "Core", equipment = "Bodyweight", intensity = "Low")
        val hingeEx = Exercise(id = "kb_swing", name = "KB Swing", pattern = "Hinge", equipment = "Kettlebell", intensity = "Medium")
        val pullEx = Exercise(id = "ring_row", name = "Ring Row", pattern = "Pull", equipment = "Rings", intensity = "Medium")
        val squatAndCore = listOf(WorkoutExercise(squat, RepValue.Count(10)), WorkoutExercise(coreEx, RepValue.Count(30)))
        val hingeAndPull = listOf(WorkoutExercise(hingeEx, RepValue.Count(12)), WorkoutExercise(pullEx, RepValue.Count(10)))

        val begOhs = FlowRules.generateStrengthLogic(squatAndCore, WorkoutConfig(difficulty = "Beginner", includeStrength = true), emptySet())
        val rxOhs = FlowRules.generateStrengthLogic(squatAndCore, WorkoutConfig(difficulty = "Rx", includeStrength = true), emptySet())
        assertEquals("overheadSquat", rxOhs?.nameKey)
        assertFalse(begOhs?.nameKey == "overheadSquat")

        val begClean = FlowRules.generateStrengthLogic(hingeAndPull, WorkoutConfig(difficulty = "Beginner", includeStrength = true), emptySet())
        val rxClean = FlowRules.generateStrengthLogic(hingeAndPull, WorkoutConfig(difficulty = "Rx", includeStrength = true), emptySet())
        assertEquals("powerClean", rxClean?.nameKey)
        assertFalse(begClean?.nameKey == "powerClean")
    }

    @Test
    fun swapExerciseRejectsDuplicateAcrossSlots() {
        val workout = Workout(
            id = "w1",
            template = "AMRAP",
            timeCap = 12,
            difficulty = "Rx",
            exercises = listOf(
                WorkoutExercise(squat, RepValue.Count(10)),
                WorkoutExercise(lunge, RepValue.Count(12))
            )
        )
        val swapped = WorkoutGenerator.swapExercise(
            workout = workout,
            index = 0,
            newExerciseId = lunge.id,
            config = WorkoutConfig(difficulty = "Rx"),
            exerciseMap = mapOf(squat.id to squat, lunge.id to lunge),
            injuryMap = emptyMap()
        )
        assertEquals(squat.id, swapped.exercises[0].exercise.id)
    }

    @Test
    fun timerEngineClampsRoundBoundsForFixedRoundWorkouts() {
        val rft = Workout(id = "rft1", template = "RFT", timeCap = 15, rounds = 5, exercises = listOf(WorkoutExercise(squat, RepValue.Count(10))))
        val engine = TimerEngine(rft)
        engine.setRound(99)
        assertEquals(5, engine.state.currentRound)
        engine.setRound(-3)
        assertEquals(1, engine.state.currentRound)

        val deathBy = Workout(id = "db1", template = "Death By", timeCap = 12, rounds = 12, exercises = listOf(WorkoutExercise(squat, RepValue.Label("1 + 1"))))
        val dbEngine = TimerEngine(deathBy)
        dbEngine.setRound(15)
        assertEquals(15, dbEngine.state.currentRound)
    }

    @Test
    fun calculatorParsesCommaDecimalsAndCapsOverflow() {
        assertEquals(102.5, Calculator.parseDecimal("102,5") ?: 0.0, 0.001)
        assertEquals(60.0, Calculator.parseDecimal(" 60.0 ") ?: 0.0, 0.001)
        assertNull(Calculator.parseDecimal("abc"))
        assertEquals(0, Calculator.calculateOneRepMax(1e30, 5.0))
        assertEquals(0, Calculator.calculateOneRepMax(100.0, 500.0))
    }

    @Test
    fun csvEscapingNeutralizesWhitespacePrefixedFormulas() {
        assertEquals("'=1+1", WodStorage.escapeCsvCellStatic("=1+1"))
        assertEquals("'  =SUM(A1:A2)", WodStorage.escapeCsvCellStatic("  =SUM(A1:A2)"))
        assertEquals("'   +cmd", WodStorage.escapeCsvCellStatic("   +cmd"))
        assertEquals("'@risk", WodStorage.escapeCsvCellStatic("@risk"))
        assertTrue(WodStorage.escapeCsvCellStatic("\n=evil").startsWith("\"'"))
        assertEquals("Normal note", WodStorage.escapeCsvCellStatic("Normal note"))
    }

    @Test
    fun backupValidationSanitizesEnumsDeduplicatesAndRejectsInvalidData() {
        assertNull(WodStorage.parseAndValidateBackup(""))
        assertNull(WodStorage.parseAndValidateBackup("""{"version":99}"""))
        assertNull(WodStorage.parseAndValidateBackup("""{"version":2}"""))

        val negativeRepJson = """
            {
              "version": 2,
              "config": {"difficulty": "INVALID", "focus": "Bogus", "templateType": "Nope", "avoid": ["Shoulders", "Shoulders", "Elbow"], "duration": 999, "volume": -5},
              "history": [
                {"id": "h1", "template": "Bad", "score": "   ", "timeTaken": -10, "exercises": [{"exercise": {"id": "air_squat", "name": "Air Squat", "pattern": "Squat", "equipment": "Bodyweight", "intensity": "Low"}, "reps": -15}]},
                {"id": "h1", "template": "AMRAP", "score": "dup"}
              ],
              "savedWorkouts": [
                {"id": "empty", "template": "AMRAP", "timeCap": 15, "exercises": []},
                {"id": "s1", "template": "RFT", "timeCap": 20, "title": "  Hero  ", "exercises": [{"exercise": {"id": "air_squat", "name": "Air Squat", "pattern": "Squat", "equipment": "Bodyweight", "intensity": "Low"}, "reps": 10}]}
              ],
              "liftPRs": [
                {"id": "p_bad", "lift": "Squat", "weight": 0, "reps": 5, "unit": "kg", "estimated1RM": 100},
                {"id": "p1", "lift": "Back Squat", "weight": 120, "reps": 3, "unit": "stone", "estimated1RM": 132},
                {"id": "p1", "lift": "Dup", "weight": 100, "reps": 1, "unit": "kg", "estimated1RM": 100}
              ]
            }
        """.trimIndent()

        val parsed = WodStorage.parseAndValidateBackup(negativeRepJson)
        assertNotNull(parsed)
        val p = parsed!!
        assertEquals("Rx", p.config!!.difficulty)
        assertEquals("Balanced", p.config!!.focus)
        assertEquals("Random", p.config!!.templateType)
        assertEquals(listOf("Shoulders"), p.config!!.avoid)
        assertEquals(120, p.config!!.duration)
        assertEquals(0f, p.config!!.volume, 0.001f)

        assertEquals(1, p.history.size)
        assertEquals("Completed", p.history[0].score)
        assertEquals(0, p.history[0].timeTaken)
        assertEquals(RepValue.Count(0), p.history[0].exercises[0].reps)

        assertEquals(1, p.savedWorkouts.size)
        assertEquals("Hero", p.savedWorkouts[0].title)

        assertEquals(1, p.liftPRs.size)
        assertEquals("kg", p.liftPRs[0].unit)

        // Round-trip sanity
        val encoded = json.encodeToString(BackupPayload(version = 2, liftPRs = listOf(LiftPR(id = "x", lift = "Deadlift", weight = 140.0, reps = 5, unit = "kg", estimated1RM = 163))))
        assertNotNull(WodStorage.parseAndValidateBackup(encoded))
    }

    @Test
    fun computeStreakDaysUsesLocalTimezone() {
        val la = TimeZone.getTimeZone("America/Los_Angeles")
        // Now: 2026-12-21 19:00 PST (2026-12-22 03:00 UTC)
        val now = Calendar.getInstance(la).apply {
            clear()
            set(2026, Calendar.DECEMBER, 21, 19, 0, 0)
        }.timeInMillis

        val entries = listOf(
            // 2026-12-22 02:00 UTC -> 2026-12-21 18:00 PST (today local)
            HistoryEntry(id = "1", date = "2026-12-22T02:00:00Z", timestamp = "2026-12-22T02:00:00Z"),
            // 2026-12-21 04:00 UTC -> 2026-12-20 20:00 PST (yesterday local)
            HistoryEntry(id = "2", date = "2026-12-21T04:00:00Z", timestamp = "2026-12-21T04:00:00Z")
        )
        assertEquals(2, computeStreakDays(entries, nowMillis = now, timeZone = la))
    }

    @Test
    fun newExercisesRespectSubstitutionsAndSledPushDistanceScaling() {
        val file = listOf(File("src/main/assets/exercises.json"), File("app/src/main/assets/exercises.json")).first { it.exists() }
        val db = json.decodeFromString<List<Exercise>>(file.readText())
        val map = db.associateBy { it.id }

        val gymScaled = WorkoutConfig(difficulty = "Scaled", focus = "Gymnastics", equipment = EquipmentConfig(barbell = false, dumbbell = false, kettlebell = false, pullupBar = false, rings = false, box = false, jumpRope = false, machine = false))
        assertEquals("pike_pushup", ScalingEngine.resolveExercise(map.getValue("hspu"), "Scaled", map, gymScaled).id)

        val kbOnly = WorkoutConfig(difficulty = "Beginner", equipment = EquipmentConfig(barbell = false, dumbbell = false, kettlebell = true, pullupBar = false, rings = false, box = false, jumpRope = false, machine = false))
        assertEquals("kb_goblet", ScalingEngine.resolveExercise(map.getValue("thruster_bb"), "Beginner", map, kbOnly).id)
        assertEquals("kb_row", ScalingEngine.resolveExercise(map.getValue("strict_pullup"), "Beginner", map, kbOnly).id)
        assertEquals("box_step_over", ScalingEngine.resolveExercise(map.getValue("box_jump_over"), "Scaled", map).id)
        assertEquals("box_step_up", ScalingEngine.resolveExercise(map.getValue("box_jump_over"), "Beginner", map).id)
        assertEquals("pushup", ScalingEngine.resolveExercise(map.getValue("ring_pushup"), "Beginner", map).id)

        val sledPush = map.getValue("sled_push")
        assertTrue(ScalingEngine.usesFixedPrescription(sledPush))
        assertEquals(RepValue.Label("20m"), ScalingEngine.getReps(sledPush, "Rx", "EMOM", 20))
        assertEquals(RepValue.Label("15m"), ScalingEngine.getReps(sledPush, "Beginner", "EMOM", 20))
        assertEquals(RepValue.Label("40m"), ScalingEngine.getReps(sledPush, "Rx", "Chipper", 20))
        assertTrue(ScalingEngine.estimateWorkSeconds(sledPush, RepValue.Label("20m"), "Rx") <= 40.0)
        assertEquals("push_jerk_bb", ScalingEngine.resolveExercise(map.getValue("split_jerk_bb"), "Scaled", map).id)
        assertEquals("push_press_bb", ScalingEngine.resolveExercise(map.getValue("split_jerk_bb"), "Beginner", map).id)
    }
}
