package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.AudioSettings
import com.wodgen.ultimate.data.TickResult
import com.wodgen.ultimate.data.TimerCheckpoint
import com.wodgen.ultimate.data.TimerEvent
import com.wodgen.ultimate.data.TimerState
import com.wodgen.ultimate.data.Workout

/**
 * Pure Kotlin epoch-diff timing engine. Side-effect free: returns events to be handled by the ViewModel/UI.
 */
class TimerEngine(
    val workout: Workout,
    var audioSettings: AudioSettings = AudioSettings(),
    initialState: TimerState = TimerState(),
    now: Long = System.currentTimeMillis()
) {
    var state: TimerState = initialState
        private set

    private var lastTickTime: Long = now

    companion object {
        fun restore(
            saved: TimerCheckpoint,
            workout: Workout,
            audioSettings: AudioSettings,
            now: Long = System.currentTimeMillis()
        ): TimerEngine {
            val initial = TimerState(
                status = saved.status.ifEmpty { "pre" },
                timeLeft = saved.timeLeft,
                totalTime = saved.totalTime,
                currentRound = maxOf(1, saved.currentRound),
                roundTime = saved.roundTime,
                isPaused = saved.isPaused
            )
            val engine = TimerEngine(workout, audioSettings, initial, now)
            if (saved.savedAt > 0L && !engine.state.isPaused && engine.state.status != "finished") {
                engine.lastTickTime = minOf(saved.savedAt, now)
                if (now > engine.lastTickTime) {
                    engine.tick(now)
                }
            } else {
                engine.lastTickTime = now
            }
            return engine
        }

        /** Index of the movement for the current interval, or null for non-rotating formats. */
        fun currentExerciseIndex(workout: Workout, state: TimerState): Int? {
            val n = workout.exercises.size
            if (n == 0 || state.status == "pre" || state.status == "finished") return null
            return when (workout.template) {
                "EMOM", "Tabata" -> (state.currentRound - 1).mod(n)
                else -> null
            }
        }
    }

    fun getPhaseDuration(): Int {
        if (state.status == "pre") return 10
        if (workout.template == "Tabata") {
            return if (state.status == "rest") 10 else 20
        }
        if (workout.template == "EMOM" || workout.template == "Death By") {
            return 60
        }
        return (if (workout.timeCap > 0) workout.timeCap else 10) * 60
    }

    fun getSnapshot(now: Long = System.currentTimeMillis()): TimerCheckpoint = TimerCheckpoint(
        workoutId = workout.id,
        status = state.status,
        timeLeft = state.timeLeft,
        totalTime = state.totalTime,
        currentRound = state.currentRound,
        roundTime = state.roundTime,
        isPaused = state.isPaused,
        savedAt = now,
        workout = workout
    )

    /**
     * Re-anchors the live tick reference clock (e.g. from epoch ms after restore to monotonic elapsed ms).
     */
    fun resetClock(now: Long) {
        lastTickTime = now
    }

    fun setPaused(paused: Boolean, now: Long = System.currentTimeMillis()): TimerState {
        state = state.copy(isPaused = paused)
        if (!paused) lastTickTime = now
        return state
    }

    fun setRound(round: Int): TimerState {
        val maxRound = if (workout.template == "Death By") 500 else workout.rounds?.takeIf { it > 0 }
        val bounded = if (maxRound != null) round.coerceIn(1, maxRound) else maxOf(1, round)
        state = if (workout.template == "Tabata" && bounded != state.currentRound && state.status != "pre" && state.status != "finished") {
            val resetTimeLeft = if (state.status == "rest") 10 else 20
            state.copy(currentRound = bounded, timeLeft = resetTimeLeft, roundTime = 0)
        } else {
            state.copy(currentRound = bounded)
        }
        return state
    }

    fun skipPreCountdown(now: Long = System.currentTimeMillis()): TickResult {
        val events = mutableListOf<TimerEvent>()
        if (state.status != "pre") return TickResult(state, events)
        if (audioSettings.beeps) {
            events.add(TimerEvent.SOUND_START)
            events.add(TimerEvent.HAPTIC_START)
        }
        val nextDuration = when {
            workout.template == "Tabata" -> 20
            workout.template == "EMOM" || workout.template == "Death By" -> 60
            else -> (if (workout.timeCap > 0) workout.timeCap else 10) * 60
        }
        state = state.copy(status = "work", timeLeft = nextDuration, roundTime = 0, isPaused = false)
        lastTickTime = now
        if (audioSettings.announcements) {
            events.add(
                if (currentExerciseIndex(workout, state) != null) {
                    TimerEvent.SPEAK_CURRENT_MOVEMENT
                } else {
                    TimerEvent.SPEAK_MOVEMENTS
                }
            )
        }
        return TickResult(state, events)
    }

    fun finish(): TimerState {
        state = state.copy(status = "finished", timeLeft = 0, isPaused = false)
        return state
    }

    fun tick(now: Long = System.currentTimeMillis()): TickResult {
        val events = mutableListOf<TimerEvent>()
        if (state.isPaused || state.status == "finished") {
            lastTickTime = now
            return TickResult(state, events)
        }

        val deltaMs = now - lastTickTime
        if (deltaMs >= 1000L) {
            val secondsPassed = (deltaMs / 1000L).toInt()
            lastTickTime += secondsPassed * 1000L
            val effectiveMinutes = maxOf(
                if (workout.timeCap > 0) workout.timeCap else 60,
                if (workout.template == "EMOM" || workout.template == "Death By") (workout.rounds ?: 0) else 0
            )
            val maxPassed = effectiveMinutes * 60 + 15
            var passed = minOf(secondsPassed, maxPassed)
            while (passed > 0 && state.status != "finished" && !state.isPaused) {
                val isCatchup = passed > 1
                processOneSecond(isCatchup, events)
                passed--
            }
        }
        return TickResult(state, events)
    }

    private fun processOneSecond(isCatchup: Boolean, events: MutableList<TimerEvent>) {
        val (countdowns, announcements, beeps) = audioSettings
        val isEmom = workout.template == "EMOM" || workout.template == "Death By"
        val isTabata = workout.template == "Tabata"
        var s = state

        if (s.status == "pre") {
            if (s.timeLeft in 2..4 && countdowns && !isCatchup) {
                events.add(TimerEvent.SOUND_COUNTDOWN)
                events.add(TimerEvent.HAPTIC_LIGHT)
            }
            if (s.timeLeft <= 1) {
                if (beeps && !isCatchup) {
                    events.add(TimerEvent.SOUND_START)
                    events.add(TimerEvent.HAPTIC_START)
                }
                val nextDuration = when {
                    isTabata -> 20
                    isEmom -> 60
                    else -> (if (workout.timeCap > 0) workout.timeCap else 10) * 60
                }
                s = s.copy(status = "work", timeLeft = nextDuration)
                if (announcements && !isCatchup) {
                    events.add(
                        if (currentExerciseIndex(workout, s) != null) {
                            TimerEvent.SPEAK_CURRENT_MOVEMENT
                        } else {
                            TimerEvent.SPEAK_MOVEMENTS
                        }
                    )
                }
            } else {
                s = s.copy(timeLeft = s.timeLeft - 1)
            }
        } else {
            s = s.copy(totalTime = s.totalTime + 1, roundTime = s.roundTime + 1)
            when {
                isEmom -> {
                    val totalRounds = workout.rounds ?: workout.timeCap.takeIf { it > 0 } ?: 1
                    if (s.timeLeft == 31 && beeps && !isCatchup) events.add(TimerEvent.SOUND_HALFWAY)
                    if (s.timeLeft == 11 && announcements && !isCatchup) events.add(TimerEvent.SPEAK_10_SECONDS)
                    if (s.timeLeft in 2..4 && countdowns && !isCatchup) {
                        events.add(TimerEvent.SOUND_COUNTDOWN)
                        events.add(TimerEvent.HAPTIC_LIGHT)
                    }
                    if (s.timeLeft <= 1) {
                        if (s.currentRound >= totalRounds) {
                            s = s.copy(status = "finished", timeLeft = 0)
                            if (!isCatchup) {
                                if (beeps) events.add(TimerEvent.SOUND_END)
                                events.add(TimerEvent.HAPTIC_END)
                            }
                        } else {
                            if (beeps && !isCatchup) {
                                events.add(TimerEvent.SOUND_ROUND)
                                events.add(TimerEvent.HAPTIC_MEDIUM)
                            }
                            s = s.copy(currentRound = s.currentRound + 1, timeLeft = 60, roundTime = 0)
                            if (announcements && !isCatchup && currentExerciseIndex(workout, s) != null) {
                                events.add(TimerEvent.SPEAK_CURRENT_MOVEMENT)
                            }
                        }
                    } else {
                        s = s.copy(timeLeft = s.timeLeft - 1)
                    }
                }
                isTabata -> {
                    val totalRounds = workout.rounds ?: (if (workout.timeCap > 0) workout.timeCap * 2 else 8)
                    if (s.timeLeft in 2..4 && countdowns && !isCatchup) {
                        events.add(TimerEvent.SOUND_COUNTDOWN)
                        events.add(TimerEvent.HAPTIC_LIGHT)
                    }
                    if (s.timeLeft <= 1) {
                        if (s.status == "work") {
                            if (s.currentRound >= totalRounds) {
                                s = s.copy(status = "finished", timeLeft = 0)
                                if (!isCatchup) {
                                    if (beeps) events.add(TimerEvent.SOUND_END)
                                    events.add(TimerEvent.HAPTIC_END)
                                }
                            } else {
                                s = s.copy(status = "rest", timeLeft = 10, roundTime = 0)
                                if (beeps && !isCatchup) {
                                    events.add(TimerEvent.SOUND_ROUND)
                                    events.add(TimerEvent.HAPTIC_MEDIUM)
                                }
                                if (announcements && !isCatchup) events.add(TimerEvent.SPEAK_REST)
                            }
                        } else {
                            if (s.currentRound >= totalRounds) {
                                s = s.copy(status = "finished", timeLeft = 0)
                                if (!isCatchup) {
                                    if (beeps) events.add(TimerEvent.SOUND_END)
                                    events.add(TimerEvent.HAPTIC_END)
                                }
                            } else {
                                s = s.copy(
                                    status = "work",
                                    timeLeft = 20,
                                    roundTime = 0,
                                    currentRound = s.currentRound + 1
                                )
                                if (beeps && !isCatchup) {
                                    events.add(TimerEvent.SOUND_START)
                                    events.add(TimerEvent.HAPTIC_START)
                                }
                                if (announcements && !isCatchup) {
                                    events.add(
                                        if (currentExerciseIndex(workout, s) != null) {
                                            TimerEvent.SPEAK_CURRENT_MOVEMENT
                                        } else {
                                            TimerEvent.SPEAK_WORK
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        s = s.copy(timeLeft = s.timeLeft - 1)
                    }
                }
                else -> {
                    val totalDuration = (if (workout.timeCap > 0) workout.timeCap else 10) * 60
                    if (s.timeLeft == (totalDuration / 2) + 1 && beeps && !isCatchup) {
                        events.add(TimerEvent.SOUND_HALFWAY)
                    }
                    if (s.timeLeft == 61 && announcements && !isCatchup) {
                        events.add(TimerEvent.SPEAK_ONE_MINUTE)
                    }
                    if (s.timeLeft in 2..4 && countdowns && !isCatchup) {
                        events.add(TimerEvent.SOUND_COUNTDOWN)
                        events.add(TimerEvent.HAPTIC_LIGHT)
                    }
                    if (s.timeLeft <= 1) {
                        s = s.copy(status = "finished", timeLeft = 0)
                        if (!isCatchup) {
                            if (beeps) events.add(TimerEvent.SOUND_END)
                            events.add(TimerEvent.HAPTIC_END)
                        }
                    } else {
                        s = s.copy(timeLeft = s.timeLeft - 1)
                    }
                }
            }
        }
        state = s
    }
}
