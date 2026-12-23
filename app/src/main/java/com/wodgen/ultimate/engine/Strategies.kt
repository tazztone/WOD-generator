package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.WorkoutConfig
import java.security.SecureRandom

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
        if (exercise?.id in com.wodgen.ultimate.data.WorkoutConfigConstants.JUMP_ROPE_IDS) {
            return baseReps
        }
        // Machine calories already scale up with duration in calculateBaseReps; capping would invert that.
        if (exercise?.equipment == "Machine" && exercise.pattern == "Cardio") return baseReps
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
        var rounds = Math.round(duration / estimatedRoundMinutes).toInt()
        rounds = when {
            duration <= 12 -> minOf(rounds, if (numExercises >= 4) 3 else 4)
            duration <= 20 -> minOf(rounds, when { numExercises >= 5 -> 3; numExercises >= 4 -> 4; else -> 5 })
            duration < 30 -> minOf(rounds, if (numExercises >= 5) 4 else 5)
            duration < 45 -> minOf(rounds, if (numExercises >= 5) 5 else 6)
            else -> minOf(rounds, if (numExercises >= 6) 6 else 8)
        }
        rounds = maxOf(2, rounds)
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
        if (baseReps is RepValue.Label) {
            if (exercise?.id == "run" || exercise?.id == "shuttle_run") {
                val dist = leadingDigits.find(baseReps.text)?.groupValues?.get(1)?.toIntOrNull() ?: 200
                if (dist > 200) return RepValue.Label("200m")
            }
            if (exercise?.id == "hswalk") return RepValue.Label("25ft")
            return baseReps
        }
        val reps = (baseReps as RepValue.Count).amount
        if (exercise?.equipment == "Machine" && exercise.pattern == "Cardio" &&
            exercise.id !in com.wodgen.ultimate.data.WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS
        ) {
            return RepValue.Count(minOf(reps, 12))
        }
        if (exercise?.id in com.wodgen.ultimate.data.WorkoutConfigConstants.JUMP_ROPE_IDS) {
            return RepValue.Count(minOf(reps, if (exercise?.id == "su") 60 else 40))
        }
        if (reps > 10) return RepValue.Count(10)
        return baseReps
    }
}

object ChipperStrategy : WorkoutStrategy {
    override val name = "Chipper"
    private val leadingDigits = Regex("^(\\d+)")

    override fun calculateParams(config: WorkoutConfig): StrategyParams {
        val rounds = when {
            config.duration >= 45 -> 3
            config.duration >= 30 -> 2
            else -> 1
        }
        return StrategyParams(template = "Chipper", rounds = rounds, timeCap = config.duration)
    }

    override fun scaleReps(
        baseReps: RepValue,
        exercise: Exercise?,
        difficulty: String,
        duration: Int
    ): RepValue {
        if (baseReps is RepValue.Label) {
            if (baseReps.text.endsWith("m") || baseReps.text.endsWith("ft")) {
                val dist = leadingDigits.find(baseReps.text)?.groupValues?.get(1)?.toIntOrNull()
                val unit = if (baseReps.text.endsWith("m")) "m" else "ft"
                if (dist != null) return RepValue.Label("${dist * 2}$unit")
            }
            return baseReps
        }
        val count = (baseReps as RepValue.Count).amount
        if (exercise == null) return baseReps
        if (exercise.equipment == "Machine" && exercise.pattern == "Cardio" &&
            exercise.id !in com.wodgen.ultimate.data.WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS
        ) {
            val cal = when {
                difficulty == "Beginner" -> minOf(count * 2, 24)
                duration > 30 -> 40
                else -> 30
            }
            return RepValue.Count(cal)
        }
        val multiplier = when {
            exercise.intensity == "VeryHigh" ||
                exercise.id == "bmu" ||
                exercise.id == "rmu" ||
                exercise.id == "tgu" ||
                exercise.id.contains("muscle_up") -> 2
            exercise.intensity == "High" ||
                exercise.id.contains("pullup") ||
                exercise.id.contains("hspu") -> 3
            else -> 4
        }
        var reps = count * multiplier
        if (exercise.intensity == "VeryHigh" && reps > 8) {
            reps = 8
        } else if (reps > 60 && exercise.id !in com.wodgen.ultimate.data.WorkoutConfigConstants.JUMP_ROPE_IDS) {
            reps = 60
        }
        if (exercise.id == "du" || exercise.id == "jumprope_crossover") {
            val base = if (difficulty == "Beginner") com.wodgen.ultimate.data.WorkoutConfigConstants.SPECIAL_BEGINNER_JUMP_REPS * 2 else 100
            reps = if (duration < 15) base / 2 else base
        }
        if (exercise.id == "su") {
            val base = if (difficulty == "Beginner") com.wodgen.ultimate.data.WorkoutConfigConstants.SPECIAL_BEGINNER_JUMP_REPS * 3 else 150
            reps = if (duration < 15) base / 2 else base
        }
        if (exercise.id !in com.wodgen.ultimate.data.WorkoutConfigConstants.JUMP_ROPE_IDS) {
            reps = when {
                duration < 15 -> maxOf(1, reps / 2)
                duration >= 45 -> minOf(reps, 30)
                duration >= 30 -> minOf(reps, 40)
                else -> reps
            }
        }
        return RepValue.Count(reps)
    }
}

object TabataStrategy : WorkoutStrategy {
    override val name = "Tabata"

    override fun calculateParams(config: WorkoutConfig): StrategyParams {
        val duration = config.duration.coerceIn(4, 20)
        return StrategyParams(template = "Tabata", rounds = duration * 2, timeCap = duration)
    }

    override fun scaleReps(
        baseReps: RepValue,
        exercise: Exercise?,
        difficulty: String,
        duration: Int
    ): RepValue {
        if (baseReps is RepValue.Label) {
            return if (baseReps.text.endsWith("m") || baseReps.text.endsWith("ft") || baseReps.text.endsWith("s")) {
                RepValue.Label("Max")
            } else {
                baseReps
            }
        }
        if (exercise?.equipment == "Machine" && exercise.pattern == "Cardio" &&
            exercise.id !in com.wodgen.ultimate.data.WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS
        ) return RepValue.Label("Max")
        if (exercise?.id in com.wodgen.ultimate.data.WorkoutConfigConstants.JUMP_ROPE_IDS) return RepValue.Label("Max")
        return RepValue.Count(minOf((baseReps as RepValue.Count).amount, 8))
    }
}

object LadderStrategy : WorkoutStrategy {
    override val name = "Ladder"

    private data class LadderOption(val scheme: String, val rounds: Int)

    private val shortSchemes = listOf(
        LadderOption("1-2-3-4-5", 5),
        LadderOption("5-4-3-2-1", 5),
        LadderOption("9-6-3", 3)
    )
    private val mediumSchemes = listOf(
        LadderOption("21-15-9", 3),
        LadderOption("1-2-3...8", 8),
        LadderOption("10-8-6-4-2", 5)
    )
    private val standardSchemes = listOf(
        LadderOption("10-9-8...1", 10),
        LadderOption("2-4-6-8-10", 5),
        LadderOption("15-12-9-6-3", 5)
    )
    private val longSchemes = listOf(
        LadderOption("2-4-6...14", 7),
        LadderOption("21-18-15-12-9-6-3", 7),
        LadderOption("10-9-8...1-2...10", 19)
    )

    private fun pickScheme(duration: Int): LadderOption {
        val bucket = when {
            duration <= 10 -> shortSchemes
            duration <= 18 -> mediumSchemes
            duration > 30 -> longSchemes
            else -> standardSchemes
        }
        return bucket[SecureRandom().nextInt(bucket.size)]
    }

    override fun calculateParams(config: WorkoutConfig): StrategyParams {
        val duration = if (config.duration > 0) config.duration else 15
        val picked = pickScheme(duration)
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
        val bucket = when {
            d <= 10 -> shortSchemes
            d <= 18 -> mediumSchemes
            d > 30 -> longSchemes
            else -> standardSchemes
        }
        return RepValue.Label(bucket.first().scheme)
    }
}

object DeathByStrategy : WorkoutStrategy {
    override val name = "Death By"

    override fun calculateParams(config: WorkoutConfig): StrategyParams {
        val capped = config.duration.coerceAtMost(20)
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
