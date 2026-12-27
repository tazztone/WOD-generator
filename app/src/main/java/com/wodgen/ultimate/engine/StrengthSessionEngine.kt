package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.AudioSettings
import com.wodgen.ultimate.data.DetectedPr
import com.wodgen.ultimate.data.ExerciseSessionLog
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.LoggedSet
import com.wodgen.ultimate.data.StrengthSessionCheckpoint
import com.wodgen.ultimate.data.StrengthSessionState
import com.wodgen.ultimate.data.StrengthTickResult
import com.wodgen.ultimate.data.TimerEvent
import com.wodgen.ultimate.data.Workout
import kotlin.math.roundToLong

/**
 * Pure Kotlin epoch-diff Strength session & rest-timer engine.
 * Side-effect free: returns immutable StrengthSessionState snapshots + TimerEvents for ViewModel/AudioCoach.
 */
class StrengthSessionEngine(
    val workout: Workout,
    var audioSettings: AudioSettings = AudioSettings(),
    initialState: StrengthSessionState,
    now: Long = System.currentTimeMillis()
) {
    var state: StrengthSessionState = initialState
        private set

    private var lastTickTime: Long = now

    companion object {
        private const val MAX_REST_SECONDS = 600
        private const val MAX_SETS_PER_EXERCISE = 12
        private const val MAX_CATCHUP_SECONDS = 4 * 3600

        fun createInitialState(
            workout: Workout,
            unit: String,
            lang: String,
            history: List<HistoryEntry> = emptyList(),
            liftPRs: List<LiftPR> = emptyList()
        ): StrengthSessionState {
            val logs = workout.exercises.map { slot ->
                val ex = slot.exercise
                val displayName = EngineUtils.getExerciseName(ex, lang)
                val setCount = (slot.sets ?: 3).coerceIn(1, MAX_SETS_PER_EXERCISE)
                val targetRepRange = slot.repRange ?: slot.reps.asDisplay()
                val defaultReps = parseDefaultReps(targetRepRange)
                val prefillWeight = findSuggestedWeight(ex.id, displayName, ex.name, unit, history, liftPRs)

                val sets = (1..setCount).map { num ->
                    LoggedSet(
                        setNumber = num,
                        targetReps = targetRepRange,
                        weight = prefillWeight,
                        reps = defaultReps,
                        completed = false
                    )
                }
                ExerciseSessionLog(
                    exerciseId = ex.id,
                    exerciseName = displayName,
                    pattern = ex.pattern,
                    equipment = ex.equipment,
                    role = slot.role ?: StrengthGenerator.effectiveRole(ex),
                    supersetGroup = slot.supersetGroup,
                    restSeconds = (slot.restSeconds ?: 90).coerceIn(15, MAX_REST_SECONDS),
                    rpeTarget = slot.rpeTarget,
                    sets = sets
                )
            }
            return StrengthSessionState(
                workoutId = workout.id,
                split = workout.strengthSplit ?: workout.template,
                goal = workout.strengthGoal ?: workout.focus,
                focusArea = workout.strengthFocus,
                unit = unit,
                exercises = logs,
                elapsedSeconds = 0,
                restSecondsLeft = 0,
                restTotalSeconds = 0,
                restPaused = false,
                activeExerciseIndex = 0,
                isFinished = false
            )
        }

        fun restore(
            checkpoint: StrengthSessionCheckpoint,
            audioSettings: AudioSettings,
            now: Long = System.currentTimeMillis()
        ): StrengthSessionEngine {
            val engine = StrengthSessionEngine(
                workout = checkpoint.workout,
                audioSettings = audioSettings,
                initialState = checkpoint.state,
                now = now
            )
            if (checkpoint.savedAt > 0L && !engine.state.isFinished) {
                engine.lastTickTime = minOf(checkpoint.savedAt, now)
                if (now > engine.lastTickTime) {
                    engine.tick(now)
                }
            } else {
                engine.lastTickTime = now
            }
            return engine
        }

        fun parseDefaultReps(repRange: String): Int {
            val match = Regex("\\d+").find(repRange)
            return match?.value?.toIntOrNull()?.coerceIn(1, 50) ?: 10
        }

        fun computeTotalVolume(exercises: List<ExerciseSessionLog>): Double {
            var sum = 0.0
            for (ex in exercises) {
                for (set in ex.sets) {
                    if (set.completed) {
                        val w = set.weight ?: 0.0
                        val r = set.reps ?: 0
                        if (w > 0.0 && r > 0) {
                            sum += w * r
                        }
                    }
                }
            }
            return (sum * 10.0).roundToLong() / 10.0
        }

        fun detectNewPrs(
            state: StrengthSessionState,
            existingPrs: List<LiftPR>
        ): List<DetectedPr> {
            val detected = mutableListOf<DetectedPr>()
            for (ex in state.exercises) {
                var bestEst = 0
                var bestWeight = 0.0
                var bestReps = 0
                for (set in ex.sets) {
                    if (!set.completed) continue
                    val w = set.weight ?: continue
                    val r = set.reps ?: continue
                    if (w <= 0.0 || r <= 0) continue
                    val est = Calculator.calculateOneRepMax(w, r.toDouble())
                    if (est > bestEst) {
                        bestEst = est
                        bestWeight = w
                        bestReps = r
                    }
                }
                if (bestEst <= 0) continue

                val matchingPrs = existingPrs.filter { pr ->
                    pr.lift.equals(ex.exerciseName, ignoreCase = true)
                }
                val prevBestInUnit = matchingPrs.maxOfOrNull { pr ->
                    if (pr.unit == state.unit) {
                        pr.estimated1RM
                    } else {
                        Calculator.convertWeight(pr.estimated1RM.toDouble(), pr.unit, state.unit).toInt()
                    }
                }
                if (prevBestInUnit == null || bestEst > prevBestInUnit) {
                    detected.add(
                        DetectedPr(
                            exerciseId = ex.exerciseId,
                            liftName = ex.exerciseName,
                            weight = bestWeight,
                            reps = bestReps,
                            unit = state.unit,
                            estimated1RM = bestEst,
                            previousBest1RM = prevBestInUnit
                        )
                    )
                }
            }
            return detected
        }

        private fun findSuggestedWeight(
            exerciseId: String,
            displayName: String,
            englishName: String,
            targetUnit: String,
            history: List<HistoryEntry>,
            liftPRs: List<LiftPR>
        ): Double? {
            // 1. Most recent completed logged set for the exact exercise ID
            for (entry in history) {
                val matched = entry.loggedExercises.firstOrNull { it.exerciseId == exerciseId }
                val lastWeight = matched?.sets?.lastOrNull { it.completed && (it.weight ?: 0.0) > 0.0 }?.weight
                if (lastWeight != null) {
                    return if (entry.unit == targetUnit) {
                        lastWeight
                    } else {
                        Calculator.convertWeight(lastWeight, entry.unit, targetUnit)
                    }
                }
            }
            // 2. Fallback to ~75% of recorded LiftPR matching this lift name
            val pr = liftPRs.firstOrNull {
                it.lift.equals(displayName, ignoreCase = true) || it.lift.equals(englishName, ignoreCase = true)
            }
            if (pr != null && pr.estimated1RM > 0) {
                val base1rm = if (pr.unit == targetUnit) {
                    pr.estimated1RM.toDouble()
                } else {
                    Calculator.convertWeight(pr.estimated1RM.toDouble(), pr.unit, targetUnit)
                }
                val step = if (targetUnit == "lbs") 5.0 else 2.5
                val working = ((base1rm * 0.75) / step).roundToLong() * step
                return working.takeIf { it > 0.0 }
            }
            return null
        }
    }

    fun resetClock(now: Long) {
        lastTickTime = now
    }

    fun getSnapshot(now: Long = System.currentTimeMillis()): StrengthSessionCheckpoint =
        StrengthSessionCheckpoint(
            workout = workout,
            state = state,
            savedAt = now
        )

    fun tick(now: Long = System.currentTimeMillis()): StrengthTickResult {
        val events = mutableListOf<TimerEvent>()
        if (state.isFinished) {
            lastTickTime = now
            return StrengthTickResult(state, events)
        }
        val deltaMs = now - lastTickTime
        if (deltaMs >= 1000L) {
            val secondsPassed = (deltaMs / 1000L).toInt()
            lastTickTime += secondsPassed * 1000L
            var passed = minOf(secondsPassed, MAX_CATCHUP_SECONDS)
            while (passed > 0 && !state.isFinished) {
                val isCatchup = passed > 1
                processOneSecond(isCatchup, events)
                passed--
            }
        }
        return StrengthTickResult(state, events)
    }

    private fun processOneSecond(isCatchup: Boolean, events: MutableList<TimerEvent>) {
        var s = state.copy(elapsedSeconds = state.elapsedSeconds + 1)
        if (s.restSecondsLeft > 0 && !s.restPaused) {
            if (s.restSecondsLeft in 2..4 && audioSettings.countdowns && !isCatchup) {
                events.add(TimerEvent.SOUND_COUNTDOWN)
                events.add(TimerEvent.HAPTIC_LIGHT)
            }
            if (s.restSecondsLeft <= 1) {
                s = s.copy(restSecondsLeft = 0, restTotalSeconds = 0, restPaused = false)
                if (!isCatchup) {
                    if (audioSettings.beeps) events.add(TimerEvent.SOUND_START)
                    events.add(TimerEvent.HAPTIC_START)
                }
            } else {
                s = s.copy(restSecondsLeft = s.restSecondsLeft - 1)
            }
        }
        state = s
    }

    fun toggleSetComplete(exerciseIndex: Int, setIndex: Int): StrengthSessionState {
        if (exerciseIndex !in state.exercises.indices) return state
        val targetEx = state.exercises[exerciseIndex]
        if (setIndex !in targetEx.sets.indices) return state
        val oldSet = targetEx.sets[setIndex]
        val nowCompleted = !oldSet.completed

        val updatedSets = targetEx.sets.toMutableList().apply {
            this[setIndex] = oldSet.copy(completed = nowCompleted)
        }.toList()
        val updatedEx = targetEx.copy(sets = updatedSets)
        val updatedExercises = state.exercises.toMutableList().apply {
            this[exerciseIndex] = updatedEx
        }.toList()

        val shouldStartRest = nowCompleted && shouldTriggerRestAfterSet(updatedExercises, exerciseIndex, setIndex)
        val restDur = targetEx.restSeconds.coerceIn(15, MAX_REST_SECONDS)

        state = if (shouldStartRest) {
            state.copy(
                exercises = updatedExercises,
                activeExerciseIndex = exerciseIndex,
                restSecondsLeft = restDur,
                restTotalSeconds = restDur,
                restPaused = false
            )
        } else {
            state.copy(
                exercises = updatedExercises,
                activeExerciseIndex = exerciseIndex
            )
        }
        return state
    }

    /**
     * For straight sets, rest begins immediately on every completed set (unless every set in the workout is done).
     * For superset pairs (e.g. "A1" + "A2"), rest defers until the partner exercise's matching set is also completed.
     */
    private fun shouldTriggerRestAfterSet(
        exercises: List<ExerciseSessionLog>,
        exerciseIndex: Int,
        setIndex: Int
    ): Boolean {
        val allSetsDone = exercises.all { ex -> ex.sets.all { it.completed } }
        if (allSetsDone) return false
        val group = exercises[exerciseIndex].supersetGroup
        if (group.isNullOrBlank() || group.length < 2) return true
        val prefix = group.first()
        val partners = exercises.withIndex().filter { (idx, ex) ->
            idx != exerciseIndex && ex.supersetGroup?.startsWith(prefix) == true
        }
        if (partners.isEmpty()) return true
        return partners.all { (_, partner) ->
            val matchingSet = partner.sets.getOrNull(setIndex)
            matchingSet == null || matchingSet.completed
        }
    }

    fun updateSetWeight(exerciseIndex: Int, setIndex: Int, weight: Double?): StrengthSessionState {
        if (exerciseIndex !in state.exercises.indices) return state
        val targetEx = state.exercises[exerciseIndex]
        if (setIndex !in targetEx.sets.indices) return state
        val clean = weight?.takeIf { it.isFinite() && it >= 0.0 && it <= Calculator.MAX_WEIGHT_INPUT }
        val updatedSets = targetEx.sets.toMutableList().apply {
            this[setIndex] = this[setIndex].copy(weight = clean)
            // Cascade entered weight forward to subsequent uncompleted sets that have no weight yet or matched old weight.
            val prevWeight = targetEx.sets[setIndex].weight
            for (next in (setIndex + 1) until size) {
                if (!this[next].completed && (this[next].weight == null || this[next].weight == prevWeight)) {
                    this[next] = this[next].copy(weight = clean)
                }
            }
        }.toList()
        val updatedExercises = state.exercises.toMutableList().apply {
            this[exerciseIndex] = targetEx.copy(sets = updatedSets)
        }.toList()
        state = state.copy(exercises = updatedExercises, activeExerciseIndex = exerciseIndex)
        return state
    }

    fun updateSetReps(exerciseIndex: Int, setIndex: Int, reps: Int?): StrengthSessionState {
        if (exerciseIndex !in state.exercises.indices) return state
        val targetEx = state.exercises[exerciseIndex]
        if (setIndex !in targetEx.sets.indices) return state
        val clean = reps?.coerceIn(0, 100)
        val updatedSets = targetEx.sets.toMutableList().apply {
            this[setIndex] = this[setIndex].copy(reps = clean)
        }.toList()
        val updatedExercises = state.exercises.toMutableList().apply {
            this[exerciseIndex] = targetEx.copy(sets = updatedSets)
        }.toList()
        state = state.copy(exercises = updatedExercises, activeExerciseIndex = exerciseIndex)
        return state
    }

    fun addSet(exerciseIndex: Int): StrengthSessionState {
        if (exerciseIndex !in state.exercises.indices) return state
        val targetEx = state.exercises[exerciseIndex]
        if (targetEx.sets.size >= MAX_SETS_PER_EXERCISE) return state
        val last = targetEx.sets.lastOrNull()
        val newSet = LoggedSet(
            setNumber = targetEx.sets.size + 1,
            targetReps = last?.targetReps ?: "10",
            weight = last?.weight,
            reps = last?.reps ?: 10,
            completed = false
        )
        val updatedExercises = state.exercises.toMutableList().apply {
            this[exerciseIndex] = targetEx.copy(sets = targetEx.sets + newSet)
        }.toList()
        state = state.copy(exercises = updatedExercises, activeExerciseIndex = exerciseIndex)
        return state
    }

    fun removeSet(exerciseIndex: Int, setIndex: Int): StrengthSessionState {
        if (exerciseIndex !in state.exercises.indices) return state
        val targetEx = state.exercises[exerciseIndex]
        if (targetEx.sets.size <= 1 || setIndex !in targetEx.sets.indices) return state
        val updatedSets = targetEx.sets
            .filterIndexed { i, _ -> i != setIndex }
            .mapIndexed { i, s -> s.copy(setNumber = i + 1) }
        val updatedExercises = state.exercises.toMutableList().apply {
            this[exerciseIndex] = targetEx.copy(sets = updatedSets)
        }.toList()
        state = state.copy(exercises = updatedExercises)
        return state
    }

    fun adjustRest(deltaSeconds: Int): StrengthSessionState {
        if (state.restSecondsLeft <= 0 && deltaSeconds <= 0) return state
        val nextLeft = (state.restSecondsLeft + deltaSeconds).coerceIn(0, MAX_REST_SECONDS)
        val nextTotal = if (nextLeft == 0) 0 else maxOf(state.restTotalSeconds, nextLeft)
        state = state.copy(
            restSecondsLeft = nextLeft,
            restTotalSeconds = nextTotal,
            restPaused = if (nextLeft == 0) false else state.restPaused
        )
        return state
    }

    fun startRest(seconds: Int): StrengthSessionState {
        val clamped = seconds.coerceIn(10, MAX_REST_SECONDS)
        state = state.copy(
            restSecondsLeft = clamped,
            restTotalSeconds = clamped,
            restPaused = false
        )
        return state
    }

    fun skipRest(): StrengthSessionState {
        state = state.copy(restSecondsLeft = 0, restTotalSeconds = 0, restPaused = false)
        return state
    }

    fun toggleRestPause(): StrengthSessionState {
        if (state.restSecondsLeft <= 0) return state
        state = state.copy(restPaused = !state.restPaused)
        return state
    }

    fun finish(): StrengthSessionState {
        state = state.copy(isFinished = true, restSecondsLeft = 0, restTotalSeconds = 0, restPaused = false)
        return state
    }
}
