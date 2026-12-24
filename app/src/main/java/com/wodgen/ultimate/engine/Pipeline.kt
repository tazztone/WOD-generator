package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import java.security.SecureRandom
import kotlin.math.pow

data class ScoredCandidate(val exercise: Exercise, val weight: Double)

object Pipeline {
    private val GYMNASTICS_EQUIPMENT_EXCLUDES = setOf("Barbell", "Dumbbell", "Kettlebell", "Machine")
    private val RECENT_SESSION_PENALTIES = doubleArrayOf(0.3, 0.5, 0.7)
    private val random = SecureRandom()

    /** Most-recent session first. Session 0 -> 0.3x, 1 -> 0.5x, 2 -> 0.7x; strongest penalty wins. */
    fun recentPenalties(recentSessions: List<List<String>>): Map<String, Double> {
        if (recentSessions.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, Double>()
        recentSessions.take(RECENT_SESSION_PENALTIES.size).forEachIndexed { idx, ids ->
            val mult = RECENT_SESSION_PENALTIES[idx]
            for (id in ids) {
                val prev = result[id]
                if (prev == null || mult < prev) {
                    result[id] = mult
                }
            }
        }
        return result
    }

    fun skillFilter(pool: List<Exercise>, config: WorkoutConfig): List<Exercise> {
        if (config.difficulty != "Beginner") return pool
        return pool.filter { ex ->
            if (!ex.tags.contains("skill")) true
            else ScalingEngine.getSubstitution(ex.id, config.difficulty) != null
        }
    }

    fun focusRelevanceFilter(pool: List<Exercise>, config: WorkoutConfig): List<Exercise> {
        if (config.focus == "Gymnastics") {
            return pool.filter { it.equipment !in GYMNASTICS_EQUIPMENT_EXCLUDES }
        }
        return pool
    }

    fun formatPoolFilter(pool: List<Exercise>, template: String): List<Exercise> = when (template) {
        "Death By" -> {
            // Death By needs scalable, non-skill, non-VeryHigh countable movements.
            pool.filterNot {
                ScalingEngine.usesFixedPrescription(it) || "skill" in it.tags || it.intensity == "VeryHigh"
            }.ifEmpty {
                pool.filterNot { ScalingEngine.usesFixedPrescription(it) }.ifEmpty { pool }
            }
        }
        "Tabata" -> {
            // Tabata uses 20s max-effort sprints; exclude slow setup / heavy barbell lifts when alternatives exist.
            pool.filterNot { it.id in WorkoutConfigConstants.TABATA_EXCLUDED_IDS }.ifEmpty { pool }
        }
        else -> pool
    }

    fun alreadySelectedFilter(pool: List<Exercise>, selectedIds: Set<String>): List<Exercise> =
        pool.filter { it.id !in selectedIds }

    fun overlapFilter(
        pool: List<Exercise>,
        selectedExercises: List<WorkoutExercise>,
        buyInForContext: Exercise?,
        enforceClashTags: Boolean = true
    ): List<Exercise> {
        val lastEx = selectedExercises.lastOrNull()?.exercise ?: buyInForContext ?: return pool
        val lastClashTags = if (enforceClashTags) {
            lastEx.tags.filter { it in WorkoutConfigConstants.CLASH_TAGS }.toSet()
        } else {
            emptySet()
        }

        return pool.filter { ex ->
            if (ex.pattern == lastEx.pattern) return@filter false
            if (ex.id == lastEx.id) return@filter false
            if (lastClashTags.isNotEmpty() && ex.tags.any { it in lastClashTags }) return@filter false
            true
        }
    }

    fun scoreCandidates(
        uniquePool: List<Exercise>,
        config: WorkoutConfig,
        balance: Map<String, Int>,
        recentPenalty: Map<String, Double> = emptyMap()
    ): List<ScoredCandidate> {
        val focus = config.focus.ifEmpty { "Balanced" }
        val focusPatterns = if (focus != "Balanced") WorkoutConfigConstants.FOCUS_PATTERNS[focus] else null
        val push = balance["Push"] ?: 0
        val pull = balance["Pull"] ?: 0

        val patternCounts = mutableMapOf<String, Int>()
        for (ex in uniquePool) {
            val p = ex.pattern.ifEmpty { "Other" }
            patternCounts[p] = (patternCounts[p] ?: 0) + 1
        }

        return uniquePool.map { exercise ->
            val pattern = exercise.pattern.ifEmpty { "Other" }
            val poolCount = patternCounts[pattern] ?: 1
            var weight = 10.0 / maxOf(1.0, poolCount.toDouble().pow(0.65))

            if (focusPatterns != null && pattern in focusPatterns) {
                weight *= 2.8
            }

            if (push > pull) {
                if (pattern == "Pull") weight *= 4.5
                else if (pattern == "Push") weight *= 0.25
            } else if (pull > push) {
                if (pattern == "Push") weight *= 4.5
                else if (pattern == "Pull") weight *= 0.25
            } else if (pattern == "Pull") {
                weight *= 1.3
            }

            val usedCount = balance[pattern] ?: 0
            if (usedCount > 0) {
                weight *= 0.45.pow(usedCount)
            }

            weight *= recentPenalty[exercise.id] ?: 1.0

            ScoredCandidate(exercise, maxOf(0.05, weight))
        }
    }

    fun weightedPick(scored: List<ScoredCandidate>): Exercise? {
        if (scored.isEmpty()) return null
        val totalWeight = scored.sumOf { it.weight }
        if (totalWeight <= 0.0) return scored.first().exercise

        var threshold = random.nextDouble() * totalWeight
        for (candidate in scored) {
            threshold -= candidate.weight
            if (threshold <= 0.0) return candidate.exercise
        }
        return scored.last().exercise
    }
}
