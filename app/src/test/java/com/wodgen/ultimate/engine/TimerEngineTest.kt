package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.AudioSettings
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TimerCheckpoint
import com.wodgen.ultimate.data.TimerEvent
import com.wodgen.ultimate.data.TimerState
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutExercise
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerEngineTest {
    private val allAudio = AudioSettings(countdowns = true, announcements = true, beeps = true)

    @Test
    fun preCountdownTransitionsToWorkAndEmitsStartEvents() {
        val workout = Workout(id = "w1", template = "AMRAP", timeCap = 10)
        val t0 = 1_000_000L
        val engine = TimerEngine(
            workout = workout,
            audioSettings = allAudio,
            initialState = TimerState(status = "pre", timeLeft = 1),
            now = t0
        )

        val result = engine.tick(t0 + 1000L)
        assertEquals("work", result.state.status)
        assertEquals(600, result.state.timeLeft)
        assertTrue(TimerEvent.SOUND_START in result.events)
        assertTrue(TimerEvent.HAPTIC_START in result.events)
        assertTrue(TimerEvent.SPEAK_MOVEMENTS in result.events)
    }

    @Test
    fun deathByUsesEmomMinuteIntervals() {
        val workout = Workout(id = "db1", template = "Death By", timeCap = 5, rounds = 5)
        val t0 = 1_000_000L
        val engine = TimerEngine(
            workout = workout,
            audioSettings = allAudio,
            initialState = TimerState(status = "pre", timeLeft = 1),
            now = t0
        )

        val result = engine.tick(t0 + 1000L)
        assertEquals("work", result.state.status)
        assertEquals(60, result.state.timeLeft)
    }

    @Test
    fun tabataCyclesWorkToRestAndBack() {
        val workout = Workout(id = "t1", template = "Tabata", timeCap = 4, rounds = 8)
        val t0 = 1_000_000L
        val engine = TimerEngine(
            workout = workout,
            audioSettings = allAudio,
            initialState = TimerState(status = "work", timeLeft = 1, currentRound = 1),
            now = t0
        )

        val toRest = engine.tick(t0 + 1000L)
        assertEquals("rest", toRest.state.status)
        assertEquals(10, toRest.state.timeLeft)
        assertTrue(TimerEvent.SOUND_ROUND in toRest.events)

        val toNextWork = engine.tick(t0 + 11_000L)
        assertEquals("work", toNextWork.state.status)
        assertEquals(20, toNextWork.state.timeLeft)
        assertEquals(2, toNextWork.state.currentRound)
    }

    @Test
    fun restoreFastForwardsRunningStateAcrossSavedAtDelta() {
        val workout = Workout(id = "r1", template = "AMRAP", timeCap = 10)
        val now = 2_000_000L
        val cp = TimerCheckpoint(
            workoutId = "r1",
            status = "pre",
            timeLeft = 10,
            totalTime = 0,
            currentRound = 1,
            roundTime = 0,
            isPaused = false,
            savedAt = now - 15_000L
        )
        val engine = TimerEngine.restore(cp, workout, allAudio, now)
        // 10 ticks clear pre (10..1 -> work 600), 5 remaining ticks run work
        assertEquals("work", engine.state.status)
        assertEquals(595, engine.state.timeLeft)
        assertEquals(5, engine.state.totalTime)
    }

    @Test
    fun restoreFinishesShortWorkoutWhenDeltaExceedsTimeCapPlusPre() {
        val workout = Workout(id = "r2", template = "AMRAP", timeCap = 1)
        val now = 2_000_000L
        val cp = TimerCheckpoint(
            workoutId = "r2",
            status = "pre",
            timeLeft = 10,
            isPaused = false,
            savedAt = now - 120_000L
        )
        val engine = TimerEngine.restore(cp, workout, allAudio, now)
        assertEquals("finished", engine.state.status)
        assertEquals(0, engine.state.timeLeft)
    }

    @Test
    fun restoreDoesNotAdvancePausedOrFutureSavedAt() {
        val workout = Workout(id = "r3", template = "AMRAP", timeCap = 10)
        val now = 2_000_000L

        val paused = TimerEngine.restore(
            TimerCheckpoint(
                workoutId = "r3",
                status = "work",
                timeLeft = 300,
                totalTime = 300,
                isPaused = true,
                savedAt = now - 60_000L
            ),
            workout,
            allAudio,
            now
        )
        assertEquals(300, paused.state.timeLeft)
        assertTrue(paused.state.isPaused)

        val future = TimerEngine.restore(
            TimerCheckpoint(
                workoutId = "r3",
                status = "work",
                timeLeft = 300,
                totalTime = 300,
                isPaused = false,
                savedAt = now + 60_000L
            ),
            workout,
            allAudio,
            now
        )
        assertEquals(300, future.state.timeLeft)
        assertFalse(future.state.isPaused)
    }

    @Test
    fun snapshotEmbedsWorkoutAndSurvivesJsonRoundTrip() {
        val runEx = Exercise(id = "run", name = "Run", pattern = "Cardio", equipment = "None", intensity = "Medium")
        val squatEx = Exercise(id = "air_squat", name = "Air Squat", pattern = "Squat", equipment = "None", intensity = "Low")
        val workout = Workout(
            id = "unsaved-1",
            template = "AMRAP",
            timeCap = 12,
            exercises = listOf(
                WorkoutExercise(runEx, RepValue.Label("400m")),
                WorkoutExercise(squatEx, RepValue.Count(20))
            )
        )
        val t0 = 5_000_000L
        val engine = TimerEngine(
            workout = workout,
            audioSettings = allAudio,
            initialState = TimerState(status = "work", timeLeft = 600, totalTime = 120, currentRound = 2),
            now = t0
        )

        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val encoded = json.encodeToString(engine.getSnapshot(t0))
        val decoded = json.decodeFromString<TimerCheckpoint>(encoded)

        assertNotNull(decoded.workout)
        assertEquals("unsaved-1", decoded.workout?.id)
        assertEquals(RepValue.Label("400m"), decoded.workout?.exercises?.get(0)?.reps)
        assertEquals(RepValue.Count(20), decoded.workout?.exercises?.get(1)?.reps)
        assertEquals(600, decoded.timeLeft)
        assertEquals(t0, decoded.savedAt)
    }

    private fun sampleExercises(count: Int): List<WorkoutExercise> = (1..count).map { i ->
        WorkoutExercise(
            Exercise(id = "ex_$i", name = "Ex $i", pattern = "Push", equipment = "None", intensity = "Low"),
            RepValue.Count(10)
        )
    }

    @Test
    fun currentExerciseIndexRotatesForEmomAndTabataAndIsNullOtherwise() {
        val ex3 = sampleExercises(3)
        val emom = Workout(id = "e1", template = "EMOM", timeCap = 6, rounds = 6, exercises = ex3)
        assertNull(TimerEngine.currentExerciseIndex(emom, TimerState(status = "pre", currentRound = 1)))
        assertNull(TimerEngine.currentExerciseIndex(emom, TimerState(status = "finished", currentRound = 6)))
        assertEquals(0, TimerEngine.currentExerciseIndex(emom, TimerState(status = "work", currentRound = 1)))
        assertEquals(1, TimerEngine.currentExerciseIndex(emom, TimerState(status = "work", currentRound = 2)))
        assertEquals(2, TimerEngine.currentExerciseIndex(emom, TimerState(status = "work", currentRound = 3)))
        assertEquals(0, TimerEngine.currentExerciseIndex(emom, TimerState(status = "work", currentRound = 4)))

        val tabata = Workout(id = "t2", template = "Tabata", timeCap = 4, rounds = 8, exercises = ex3)
        assertEquals(1, TimerEngine.currentExerciseIndex(tabata, TimerState(status = "work", currentRound = 2)))
        assertEquals(2, TimerEngine.currentExerciseIndex(tabata, TimerState(status = "rest", currentRound = 3)))

        val amrap = Workout(id = "a1", template = "AMRAP", timeCap = 10, exercises = ex3)
        val deathBy = Workout(id = "d1", template = "Death By", timeCap = 10, rounds = 10, exercises = sampleExercises(2))
        assertNull(TimerEngine.currentExerciseIndex(amrap, TimerState(status = "work", currentRound = 2)))
        assertNull(TimerEngine.currentExerciseIndex(deathBy, TimerState(status = "work", currentRound = 2)))
        assertNull(TimerEngine.currentExerciseIndex(emom.copy(exercises = emptyList()), TimerState(status = "work", currentRound = 1)))
    }

    @Test
    fun emomAndTabataEmitSpeakCurrentMovementOnRolloverAndRespectGuards() {
        val ex3 = sampleExercises(3)
        val t0 = 1_000_000L

        val emom = Workout(id = "e2", template = "EMOM", timeCap = 6, rounds = 6, exercises = ex3)
        val emomPre = TimerEngine(emom, allAudio, TimerState(status = "pre", timeLeft = 1), t0)
        val emomStart = emomPre.tick(t0 + 1000L)
        assertTrue(TimerEvent.SPEAK_CURRENT_MOVEMENT in emomStart.events)
        assertFalse(TimerEvent.SPEAK_MOVEMENTS in emomStart.events)

        val emomRoll = TimerEngine(emom, allAudio, TimerState(status = "work", timeLeft = 1, currentRound = 1), t0)
        val emomNext = emomRoll.tick(t0 + 1000L)
        assertEquals(2, emomNext.state.currentRound)
        assertTrue(TimerEvent.SPEAK_CURRENT_MOVEMENT in emomNext.events)

        // Catch-up suppresses speech
        val emomCatchup = TimerEngine(emom, allAudio, TimerState(status = "work", timeLeft = 5, currentRound = 1), t0)
        assertFalse(TimerEvent.SPEAK_CURRENT_MOVEMENT in emomCatchup.tick(t0 + 10_000L).events)

        // Announcements off suppresses speech
        val muted = allAudio.copy(announcements = false)
        val emomMuted = TimerEngine(emom, muted, TimerState(status = "work", timeLeft = 1, currentRound = 1), t0)
        assertFalse(TimerEvent.SPEAK_CURRENT_MOVEMENT in emomMuted.tick(t0 + 1000L).events)

        // Tabata rest -> work speaks current movement instead of generic SPEAK_WORK
        val tabata = Workout(id = "t3", template = "Tabata", timeCap = 4, rounds = 8, exercises = ex3)
        val tabataRest = TimerEngine(tabata, allAudio, TimerState(status = "rest", timeLeft = 1, currentRound = 1), t0)
        val tabataWork = tabataRest.tick(t0 + 1000L)
        assertEquals("work", tabataWork.state.status)
        assertEquals(2, tabataWork.state.currentRound)
        assertTrue(TimerEvent.SPEAK_CURRENT_MOVEMENT in tabataWork.events)
        assertFalse(TimerEvent.SPEAK_WORK in tabataWork.events)

        // skipPreCountdown also speaks current movement for EMOM
        val emomSkip = TimerEngine(emom, allAudio, TimerState(status = "pre", timeLeft = 8), t0)
        val skipped = emomSkip.skipPreCountdown(t0 + 100L)
        assertTrue(TimerEvent.SPEAK_CURRENT_MOVEMENT in skipped.events)
        assertFalse(TimerEvent.SPEAK_MOVEMENTS in skipped.events)
    }
}
