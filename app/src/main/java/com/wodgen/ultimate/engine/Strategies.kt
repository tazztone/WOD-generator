package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import java.security.SecureRandom
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

data class StrategyParams(
    val template: String,
    val rounds: Int?,
    val timeCap: Int,
    val ladderScheme: String? = null
)

interface WorkoutStrategy {
    val name: String
    fun calculateParams(config: WorkoutConfig): StrategyParams
    fun scaleReps(baseReps: RepValue, exercise: Exercise?, difficulty: String, duration: Int): RepValue
}

object AmrapStrategy : WorkoutStrategy {
    override val name = "AMRAP"

    override fun calculateParams(config: WorkoutConfig): StrategyParams = StrategyParams(
        template = "AMRAP",
        rounds = null,
        timeCap = config.duration
    )

    override fun scaleReps(
        baseReps: RepValue,
        exercise: Exercise?,
        difficulty: String,
        duration: Int
    ): RepValue {
        if (baseReps !is RepValue.Count) return baseReps
        if (exercise?.id in WorkoutConfigConstants.JUMP_ROPE_IDS) {
            return baseReps
        }
        // Machine calories already scale up with duration in calculateBaseReps; capping would invert that.
        if (ScalingEngine.isCalorieMachine(exercise)) return baseReps
        val isLong = duration > 25
        val isExtraLong = duration > 45
        val isExtreme = duration > 80
        var reps = baseReps.amount
        if (isExtreme && reps > 6) reps = 6
        else if (isExtraLong && reps > 8) reps = 8
        else if (isLong && reps > 10) reps = 10
        return RepValue.Count(reps)
    }
}

object RftStrategy : WorkoutStrategy {
    override val name = "RFT"

    override fun calculateParams(config: WorkoutConfig): StrategyParams {
        val duration = if (config.duration > 0) config.duration else 15
        val numExercises = if (config.numExercises > 0) config.numExercises else 3
        val estimatedRoundMinutes = maxOf(2.0, numExercises * 0.9)
        val rounds = (duration / estimatedRoundMinutes).roundToInt().coerceIn(2, 8)
        return StrategyParams(template = "RFT", rounds = rounds, timeCap = duration)
    }

    override fun scaleReps(
        baseReps: RepValue,
        exercise: Exercise?,
        difficulty: String,
        duration: Int
    ): RepValue = baseReps
}

object EmomStrategy : WorkoutStrategy {
    override val name = "EMOM"
    private val leadingDigits = Regex("^(\\d+)")

    override fun calculateParams(config: WorkoutConfig): StrategyParams = StrategyParams(
        template = "EMOM",
        rounds = config.duration,
        timeCap = config.duration
    )

    override fun scaleReps(
        baseReps: RepValue,
        exercise: Exercise?,
        difficulty: String,
        duration: Int
    ): RepValue {
        val targetSec = if (difficulty == "Beginner") 35.0 else 40.0
        if (baseReps is RepValue.Label) {
            return when (exercise?.id) {
                "run", "shuttle_run" -> {
                    val maxDist = when (difficulty) {
                        "Beginner" -> 100
                        "Scaled" -> 120
                        else -> 150
                    }
                    val dist = leadingDigits.find(baseReps.text)?.groupValues?.get(1)?.toIntOrNull() ?: maxDist
                    RepValue.Label("${minOf(dist, maxDist)}m")
                }
                "sled_drag", "sled_push" -> RepValue.Label(if (difficulty == "Beginner") "15m" else "20m")
                "farmers_walk" -> RepValue.Label(if (difficulty == "Beginner") "20m" else "30m")
                "bear_crawl" -> RepValue.Label(if (difficulty == "Beginner") "10m" else "15m")
                "hswalk" -> RepValue.Label("25ft")
                "l_sit" -> RepValue.Label(if (difficulty == "Rx") "20s" else "15s")
                else -> {
                    if (baseReps.text.endsWith("s")) {
                        val maxHold = when (difficulty) {
                            "Beginner" -> 25
                            "Scaled" -> 30
                            else -> 35
                        }
                        val secs = leadingDigits.find(baseReps.text)?.groupValues?.get(1)?.toIntOrNull() ?: maxHold
                        RepValue.Label("${minOf(secs, maxHold)}s")
                    } else {
                        baseReps
                    }
                }
            }
        }
        val reps = (baseReps as RepValue.Count).amount
        if (ScalingEngine.isCalorieMachine(exercise)) {
            val maxCal = when (difficulty) {
                "Beginner" -> 8
                "Scaled" -> 10
                else -> 12
            }
            return RepValue.Count(minOf(reps, maxCal))
        }
        if (exercise?.id in WorkoutConfigConstants.JUMP_ROPE_IDS) {
            val maxJump = if (exercise?.id == "su") {
                when (difficulty) {
                    "Beginner" -> 30
                    "Scaled" -> 40
                    else -> 50
                }
            } else {
                when (difficulty) {
                    "Beginner" -> 25
                    "Scaled" -> 30
                    else -> 35
                }
            }
            return RepValue.Count(minOf(reps, maxJump))
        }
        if (exercise?.id == "tgu") {
            return RepValue.Count(if (difficulty == "Beginner") 1 else 2)
        }
        if (exercise?.id == "rope_climb" || exercise?.id == "wall_walk") {
            return RepValue.Count(if (difficulty == "Rx") 2 else 1)
        }
        if (exercise != null) {
            val pace = ScalingEngine.difficultyPaceFactor(difficulty)
            val maxByPace = floor(targetSec / (ScalingEngine.secondsPerUnit(exercise) * pace))
                .toInt()
                .coerceIn(1, 12)
            return RepValue.Count(minOf(reps, maxByPace))
        }
        return RepValue.Count(minOf(reps, 10))
    }
}

object ChipperStrategy : WorkoutStrategy {
    override val name = "Chipper"

    // Authentic Chipper is always 1 sequential pass through the list.
    override fun calculateParams(config: WorkoutConfig): StrategyParams =
        StrategyParams(template = "Chipper", rounds = 1, timeCap = config.duration)

    override fun scaleReps(
        baseReps: RepValue,
        exercise: Exercise?,
        difficulty: String,
        duration: Int
    ): RepValue {
        val isBeginner = difficulty == "Beginner"
        if (baseReps is RepValue.Label) {
            return when (exercise?.id) {
                "run", "shuttle_run" -> RepValue.Label(
                    when {
                        isBeginner -> when {
                            duration < 15 -> "200m"
                            duration < 30 -> "400m"
                            duration < 45 -> "600m"
                            else -> "800m"
                        }
                        duration < 15 -> "400m"
                        duration < 30 -> "600m"
                        duration < 45 -> "800m"
                        else -> "1000m"
                    }
                )
                "sled_drag", "sled_push" -> RepValue.Label(
                    when {
                        isBeginner -> when {
                            duration < 15 -> "20m"
                            duration < 30 -> "30m"
                            else -> "40m"
                        }
                        duration < 15 -> "30m"
                        duration < 30 -> "40m"
                        else -> "60m"
                    }
                )
                "farmers_walk" -> RepValue.Label(
                    when {
                        isBeginner -> when {
                            duration < 15 -> "30m"
                            duration < 30 -> "40m"
                            else -> "60m"
                        }
                        duration < 15 -> "40m"
                        duration < 30 -> "60m"
                        else -> "80m"
                    }
                )
                "bear_crawl" -> RepValue.Label(
                    when {
                        isBeginner -> if (duration < 15) "15m" else "20m"
                        duration < 15 -> "20m"
                        else -> "30m"
                    }
                )
                "hswalk" -> RepValue.Label(if (duration < 15) "25ft" else "50ft")
                else -> baseReps
            }
        }
        val count = (baseReps as RepValue.Count).amount
        if (exercise == null) return baseReps
        if (ScalingEngine.isCalorieMachine(exercise)) {
            val baseCal = when {
                duration < 15 -> 20
                duration < 30 -> 30
                duration < 45 -> 40
                else -> 50
            }
            val scaledCal = when (difficulty) {
                "Beginner" -> ceil(baseCal * WorkoutConfigConstants.BEGINNER_MULTIPLIER).toInt()
                "Scaled" -> ceil(baseCal * WorkoutConfigConstants.SCALED_MULTIPLIER).toInt()
                else -> baseCal
            }
            return RepValue.Count(scaledCal)
        }
        if (exercise.id == "rope_climb" || exercise.id == "wall_walk") {
            val base = when (difficulty) {
                "Beginner" -> 2
                "Scaled" -> 3
                else -> 4
            }
            return RepValue.Count(if (duration < 15) maxOf(1, base / 2) else base)
        }
        if (exercise.id == "tgu") {
            val base = when (difficulty) {
                "Beginner" -> 4
                "Scaled" -> 6
                else -> 8
            }
            return RepValue.Count(if (duration < 15) maxOf(2, base / 2) else base)
        }
        if (exercise.id == "du" || exercise.id == "jumprope_crossover") {
            val base = when (difficulty) {
                "Beginner" -> 60
                "Scaled" -> 80
                else -> 100
            }
            return RepValue.Count(if (duration < 15) base / 2 else base)
        }
        if (exercise.id == "su") {
            val base = when (difficulty) {
                "Beginner" -> 90
                "Scaled" -> 120
                else -> 150
            }
            return RepValue.Count(if (duration < 15) base / 2 else base)
        }
        val (multiplier, cap) = when (exercise.intensity) {
            "VeryHigh" -> 2.0 to 12
            "High" -> 2.5 to 30
            "Medium" -> 3.0 to 45
            else -> 4.0 to 60
        }
        var reps = minOf((count * multiplier).roundToInt(), cap)
        if (duration < 15) {
            reps = maxOf(1, reps / 2)
        }
        return RepValue.Count(maxOf(1, reps))
    }
}

object TabataStrategy : WorkoutStrategy {
    override val name = "Tabata"

    override fun calculateParams(config: WorkoutConfig): StrategyParams {
        val duration = config.duration.coerceIn(4, 20)
        return StrategyParams(template = "Tabata", rounds = duration * 2, timeCap = duration)
    }

    // Authentic Tabata is 20s max reps / 10s rest for every station.
    override fun scaleReps(
        baseReps: RepValue,
        exercise: Exercise?,
        difficulty: String,
        duration: Int
    ): RepValue = RepValue.Label("Max")
}

object LadderStrategy : WorkoutStrategy {
    override val name = "Ladder"
    private val random = SecureRandom()

    data class LadderOption(val scheme: String, val rounds: Int, val totalReps: Int)

    val catalog: List<LadderOption> get() = allOptions

    private val allOptions = listOf(
        LadderOption("1-2-3-4-5", 5, 15),
        LadderOption("5-4-3-2-1", 5, 15),
        LadderOption("9-6-3", 3, 18),
        LadderOption("10-8-6-4-2", 5, 30),
        LadderOption("2-4-6-8-10", 5, 30),
        LadderOption("1-2-3...8", 8, 36),
        LadderOption("21-15-9", 3, 45),
        LadderOption("15-12-9-6-3", 5, 45),
        LadderOption("10-9-8...1", 10, 55),
        LadderOption("2-4-6...14", 7, 56),
        LadderOption("21-18-15-12-9-6-3", 7, 84)
    )

    private fun fallbackOptionsForDuration(duration: Int): List<LadderOption> = when {
        duration <= 10 -> allOptions.filter { it.totalReps <= 18 }
        duration <= 18 -> allOptions.filter { it.totalReps in 30..45 }
        duration > 30 -> allOptions.filter { it.totalReps >= 55 }
        else -> allOptions.filter { it.totalReps in 30..55 }
    }

    fun capFixedForRounds(slot: WorkoutExercise, rounds: Int, config: WorkoutConfig): WorkoutExercise {
        val ex = slot.exercise
        if (!ScalingEngine.usesFixedPrescription(ex) || rounds < 5) return slot
        val isBeginner = config.difficulty == "Beginner"
        val isManyRounds = rounds >= 8
        val cappedReps: RepValue = when {
            ex.id == "run" || ex.id == "shuttle_run" -> RepValue.Label(
                when {
                    isManyRounds && isBeginner -> "100m"
                    isManyRounds || isBeginner -> "150m"
                    else -> "200m"
                }
            )
            ex.id == "sled_drag" || ex.id == "sled_push" -> RepValue.Label(if (isBeginner || isManyRounds) "15m" else "20m")
            ex.id == "farmers_walk" -> RepValue.Label(if (isBeginner || isManyRounds) "20m" else "30m")
            ex.id == "bear_crawl" -> RepValue.Label(if (isBeginner || isManyRounds) "10m" else "15m")
            ex.id == "hswalk" -> RepValue.Label("25ft")
            ex.id == "l_sit" -> RepValue.Label("15s")
            slot.reps is RepValue.Label && slot.reps.text.endsWith("s") -> RepValue.Label(
                if (isBeginner || isManyRounds) "20s" else "30s"
            )
            ScalingEngine.isCalorieMachine(ex) && slot.reps is RepValue.Count -> {
                val perRoundMax = when {
                    isManyRounds -> if (isBeginner) 6 else 8
                    rounds >= 6 -> if (isBeginner) 8 else 10
                    else -> if (isBeginner) 9 else 12
                }
                val cap = if (config.isPartner) perRoundMax * 2 else perRoundMax
                RepValue.Count(minOf(slot.reps.amount, cap))
            }
            ex.id == "tgu" && slot.reps is RepValue.Count -> {
                val cap = if (config.isPartner) 4 else 2
                RepValue.Count(minOf(slot.reps.amount, cap))
            }
            (ex.id == "rope_climb" || ex.id == "wall_walk") && slot.reps is RepValue.Count -> {
                val cap = if (config.isPartner) 2 else 1
                RepValue.Count(minOf(slot.reps.amount, cap))
            }
            else -> slot.reps
        }
        return slot.copy(reps = cappedReps)
    }

    fun estimateLadderSeconds(
        option: LadderOption,
        exercises: List<WorkoutExercise>,
        config: WorkoutConfig
    ): Double {
        val pace = ScalingEngine.difficultyPaceFactor(config.difficulty)
        val partnerDiv = if (config.isPartner) 1.85 else 1.0
        var total = 0.0
        for (slot in exercises) {
            if (ScalingEngine.usesFixedPrescription(slot.exercise)) {
                val capped = capFixedForRounds(slot, option.rounds, config)
                total += option.rounds * ScalingEngine.estimateSlotSeconds(capped, config.difficulty, config.isPartner)
            } else {
                val repWork = option.totalReps * ScalingEngine.secondsPerUnit(slot.exercise) * pace / partnerDiv
                total += repWork + option.rounds * 5.0
            }
        }
        return total
    }

    fun pickFittingScheme(
        exercises: List<WorkoutExercise>,
        buyIn: WorkoutExercise?,
        config: WorkoutConfig,
        timeCapMinutes: Int
    ): LadderOption {
        val budgetSec = timeCapMinutes * 60.0 * 0.85
        val buyInSec = buyIn?.let { ScalingEngine.estimateSlotSeconds(it, config.difficulty, config.isPartner) } ?: 0.0
        val availSec = maxOf(60.0, budgetSec - buyInSec)
        val hasVeryHigh = exercises.any { it.exercise.intensity == "VeryHigh" }

        val allowed = allOptions.filter { opt ->
            when {
                config.difficulty == "Beginner" -> opt.totalReps <= 45
                hasVeryHigh && !config.isPartner -> opt.totalReps <= 45
                else -> true
            }
        }.ifEmpty { allOptions }

        val scored = allowed.map { opt -> opt to estimateLadderSeconds(opt, exercises, config) }
        val fitting = scored.filter { it.second <= availSec }.sortedByDescending { it.second }
        if (fitting.isNotEmpty()) {
            val topChoices = fitting.take(3)
            return topChoices[random.nextInt(topChoices.size)].first
        }
        return scored.minByOrNull { it.second }?.first ?: allOptions.first()
    }

    override fun calculateParams(config: WorkoutConfig): StrategyParams {
        val duration = if (config.duration > 0) config.duration else 15
        val bucket = fallbackOptionsForDuration(duration)
        val picked = bucket[random.nextInt(bucket.size)]
        return StrategyParams(
            template = "Ladder",
            rounds = picked.rounds,
            timeCap = duration,
            ladderScheme = picked.scheme
        )
    }

    override fun scaleReps(
        baseReps: RepValue,
        exercise: Exercise?,
        difficulty: String,
        duration: Int
    ): RepValue {
        if (exercise != null && ScalingEngine.usesFixedPrescription(exercise)) return baseReps
        if (baseReps is RepValue.Label && baseReps.text.isNotBlank()) return baseReps
        val d = if (duration > 0) duration else 15
        return RepValue.Label(fallbackOptionsForDuration(d).first().scheme)
    }
}

object DeathByStrategy : WorkoutStrategy {
    override val name = "Death By"

    override fun calculateParams(config: WorkoutConfig): StrategyParams {
        val maxCap = if (config.isPartner) 20 else 15
        val capped = config.duration.coerceAtMost(maxCap)
        return StrategyParams(
            template = "Death By",
            rounds = capped,
            timeCap = capped
        )
    }

    override fun scaleReps(
        baseReps: RepValue,
        exercise: Exercise?,
        difficulty: String,
        duration: Int
    ): RepValue = RepValue.Label("1 + 1 every min")
}

object StrategyFactory {
    private val random = SecureRandom()

    private val strategies: Map<String, WorkoutStrategy> = linkedMapOf(
        "AMRAP" to AmrapStrategy,
        "RFT" to RftStrategy,
        "EMOM" to EmomStrategy,
        "Chipper" to ChipperStrategy,
        "Tabata" to TabataStrategy,
        "Ladder" to LadderStrategy,
        "Death By" to DeathByStrategy
    )

    fun getStrategy(templateName: String): WorkoutStrategy =
        strategies[templateName] ?: AmrapStrategy

    fun getRandomTemplate(): String {
        val keys = strategies.keys.toList()
        return keys[random.nextInt(keys.size)]
    }
}
