package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.WorkoutConfig

object EngineUtils {
    fun getExerciseName(ex: Exercise?, lang: String): String {
        if (ex == null) return ""
        return if (lang == "de" && ex.name_de.isNotEmpty()) ex.name_de else ex.name
    }

    fun buildForbiddenTags(avoid: List<String>, injuryMap: Map<String, List<String>>): Set<String> {
        if (avoid.isEmpty()) return emptySet()
        val set = mutableSetOf<String>()
        for (area in avoid) {
            injuryMap[area]?.let { set.addAll(it) }
        }
        return set
    }

    fun isExerciseValid(
        ex: Exercise?,
        config: WorkoutConfig,
        forbiddenTags: Set<String>,
        requiredMode: String? = null
    ): Boolean {
        if (ex == null) return false
        if (requiredMode != null && requiredMode !in ex.modes) return false
        val eq = config.equipment
        when (ex.equipment) {
            "Barbell" -> if (!eq.barbell) return false
            "Dumbbell" -> if (!eq.dumbbell) return false
            "Kettlebell" -> if (!eq.kettlebell) return false
            "PullupBar" -> if (!eq.pullupBar) return false
            "Rings" -> if (!eq.rings) return false
            "Box" -> if (!eq.box) return false
            "JumpRope" -> if (!eq.jumpRope) return false
            "Machine" -> if (!eq.machine) return false
        }
        if ("bench" in ex.tags && !eq.bench) return false
        if ((config.difficulty == "Beginner" || config.difficulty == "Scaled") && ex.intensity == "VeryHigh") {
            return false
        }
        if (forbiddenTags.isNotEmpty() && ex.tags.any { it in forbiddenTags }) return false
        return true
    }
}
