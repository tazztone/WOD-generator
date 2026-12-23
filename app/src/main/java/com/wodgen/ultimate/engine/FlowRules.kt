package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.EquipmentConfig
import com.wodgen.ultimate.data.StrengthBlock
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise

object FlowRules {
    private val CALF_RAISE_REGEX = Regex("run|jump|^du$")

    private data class StrengthCandidate(
        val nameKey: String,
        val sets: String,
        val noteKey: String,
        val equipment: String,
        val tags: List<String>
    )

    private val STRENGTH_CANDIDATES = mapOf(
        "benchPress" to StrengthCandidate("benchPress", "5 x 5", "heavyForm", "Barbell", listOf("shoulders", "push")),
        "floorPress" to StrengthCandidate("floorPress", "4 x 8", "building", "Dumbbell", listOf("shoulders", "push")),
        "overheadSquat" to StrengthCandidate("overheadSquat", "5 x 3", "tightCore", "Barbell", listOf("shoulders", "overhead", "knees", "back", "heavy")),
        "gobletSquat" to StrengthCandidate("gobletSquat", "4 x 8", "uprightTorso", "DumbbellOrKB", listOf("knees", "legs")),
        "powerClean" to StrengthCandidate("powerClean", "5 x 3", "explosiveHips", "Barbell", listOf("shoulders", "back", "heavy", "impact", "knees")),
        "sumoDeadlift" to StrengthCandidate("sumoDeadlift", "4 x 8", "heavyForm", "DumbbellOrKB", listOf("back", "heavy", "hinge")),
        "deadlift" to StrengthCandidate("deadlift", "5 x 3", "heavyForm", "Barbell", listOf("back", "heavy", "hinge")),
        "backSquat" to StrengthCandidate("backSquat", "5 x 5", "building", "Barbell", listOf("knees", "back", "heavy", "legs")),
        "frontSquat" to StrengthCandidate("frontSquat", "5 x 3", "uprightTorso", "Barbell", listOf("knees", "shoulders", "heavy", "legs")),
        "pushPress" to StrengthCandidate("pushPress", "4 x 6", "explosiveHips", "Barbell", listOf("shoulders", "overhead", "heavy")),
        "romanianDeadlift" to StrengthCandidate("romanianDeadlift", "4 x 8", "controlledDescent", "Barbell", listOf("back", "heavy", "hinge")),
        "strictPress" to StrengthCandidate("strictPress", "4 x 8", "tightCore", "Barbell", listOf("shoulders", "overhead")),
        "gluteBridge" to StrengthCandidate("gluteBridge", "4 x 12", "controlledDescent", "None", listOf("glutes", "core")),
        "tempoPushup" to StrengthCandidate("tempoPushup", "4 x 10", "controlledDescent", "None", listOf("shoulders", "push")),
        "splitSquat" to StrengthCandidate("splitSquat", "4 x 8 / side", "uprightTorso", "None", listOf("knees", "legs")),
        "invertedRow" to StrengthCandidate("invertedRow", "4 x 10", "tightCore", "PullupOrRings", listOf("pull", "core")),
        "deadBugHold" to StrengthCandidate("deadBugHold", "3 x 45s", "tightCore", "None", listOf("core"))
    )

    private val SAFE_FALLBACK_ORDER = listOf(
        "gluteBridge", "deadBugHold", "gobletSquat", "splitSquat",
        "invertedRow", "tempoPushup", "floorPress", "benchPress"
    )

    private fun hasEquipmentForStrength(candidate: StrengthCandidate, eq: EquipmentConfig): Boolean =
        when (candidate.equipment) {
            "None" -> true
            "Barbell" -> eq.barbell
            "Dumbbell" -> eq.dumbbell
            "DumbbellOrKB" -> eq.dumbbell || eq.kettlebell
            "PullupOrRings" -> eq.pullupBar || eq.rings
            else -> true
        }

    private val BEGINNER_EXCLUDED_STRENGTH = setOf("overheadSquat", "powerClean")

    private fun isCandidateValid(
        candidate: StrengthCandidate?,
        eq: EquipmentConfig,
        forbiddenTags: Set<String>,
        difficulty: String
    ): Boolean {
        if (candidate == null) return false
        if (difficulty == "Beginner" && candidate.nameKey in BEGINNER_EXCLUDED_STRENGTH) return false
        if (difficulty == "Scaled" && candidate.nameKey == "overheadSquat") return false
        if (!hasEquipmentForStrength(candidate, eq)) return false
        if (forbiddenTags.isNotEmpty() && candidate.tags.any { it in forbiddenTags }) return false
        return true
    }

    private fun toStrengthBlock(candidate: StrengthCandidate, difficulty: String): StrengthBlock {
        val scaledSets = if (difficulty == "Beginner") {
            when (candidate.sets) {
                "5 x 3", "5 x 5", "4 x 6" -> "3 x 8"
                else -> candidate.sets
            }
        } else {
            candidate.sets
        }
        return StrengthBlock(
            nameKey = candidate.nameKey,
            sets = scaledSets,
            noteKey = candidate.noteKey,
            equipment = candidate.equipment
        )
    }

    fun generateWarmupLogic(
        exercises: List<WorkoutExercise>,
        config: WorkoutConfig,
        forbiddenTags: Set<String> = emptySet()
    ): List<String> {
        if (!config.includeWarmup) return emptyList()
        val moves = linkedSetOf<String>()
        val duration = if (config.warmupDuration > 0) config.warmupDuration else 3
        val intensity = config.warmupIntensity.ifEmpty { "Easy" }

        if (duration == 3 && intensity == "Easy") {
            moves.add("cardioEasy")
        } else {
            moves.add("dynamicCardio|$duration|$intensity")
        }

        val avoidKnees = "knees" in forbiddenTags || "impact" in forbiddenTags
        val avoidBack = "back" in forbiddenTags || "heavy" in forbiddenTags
        val avoidShoulders = "shoulders" in forbiddenTags || "overhead" in forbiddenTags

        for (slot in exercises) {
            val pattern = slot.exercise.pattern
            val id = slot.exercise.id
            if (pattern == "Squat") {
                moves.add(if (avoidKnees) "gluteBridgesWarmup" else "airSquats")
            }
            if (pattern == "Hinge") {
                moves.add(if (avoidBack) "hipActivationWarmup" else "hingeWarmup")
            }
            if (pattern == "Push") {
                moves.add(if (avoidShoulders) "thoracicMobilityWarmup" else "pushWarmup")
            }
            if (pattern == "Pull") {
                val hasPullRig = config.equipment.pullupBar || config.equipment.rings
                moves.add(if (avoidShoulders || !hasPullRig) "postureWarmup" else "pullWarmup")
            }
            if ("calfRaises" !in moves && CALF_RAISE_REGEX.containsMatchIn(id)) {
                moves.add("calfRaises")
            }
        }
        return moves.toList()
    }

    fun generateStrengthLogic(
        exercises: List<WorkoutExercise>,
        config: WorkoutConfig,
        forbiddenTags: Set<String>
    ): StrengthBlock? {
        if (!config.includeStrength) return null
        val patterns = exercises.map { it.exercise.pattern }

        val preferredKeys = when {
            "Push" in patterns && "Pull" in patterns ->
                listOf("benchPress", "floorPress", "invertedRow", "tempoPushup")
            "Squat" in patterns && "Core" in patterns ->
                listOf("overheadSquat", "gobletSquat", "splitSquat", "gluteBridge")
            "Hinge" in patterns && "Pull" in patterns ->
                listOf("powerClean", "sumoDeadlift", "invertedRow", "gluteBridge")
            "Squat" in patterns && "Hinge" !in patterns ->
                listOf("deadlift", "sumoDeadlift", "gluteBridge", "deadBugHold")
            "Push" in patterns ->
                listOf("backSquat", "gobletSquat", "splitSquat", "gluteBridge")
            "Pull" in patterns ->
                listOf("frontSquat", "gobletSquat", "splitSquat", "gluteBridge")
            "Hinge" in patterns ->
                listOf("pushPress", "floorPress", "tempoPushup", "deadBugHold")
            "Core" in patterns ->
                listOf("romanianDeadlift", "sumoDeadlift", "gluteBridge", "deadBugHold")
            else ->
                listOf("strictPress", "floorPress")
        }

        for (key in preferredKeys) {
            val c = STRENGTH_CANDIDATES[key]
            if (isCandidateValid(c, config.equipment, forbiddenTags, config.difficulty)) {
                return toStrengthBlock(c!!, config.difficulty)
            }
        }
        for (key in SAFE_FALLBACK_ORDER) {
            val c = STRENGTH_CANDIDATES[key]
            if (isCandidateValid(c, config.equipment, forbiddenTags, config.difficulty)) {
                return toStrengthBlock(c!!, config.difficulty)
            }
        }
        return toStrengthBlock(STRENGTH_CANDIDATES.getValue("deadBugHold"), config.difficulty)
    }
}
