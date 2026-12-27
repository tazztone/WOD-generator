package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

/**
 * Pure Kotlin 7-day rolling Weekly Load & Recovery analyzer across the athlete's Logbook.
 * Evaluates movement pattern volume, muscle/clash-tag load, consecutive-day heavy stacking,
 * and 7-day push/pull balance. Zero Android or Compose imports.
 */
data class WeeklyHotspot(
    val key: String,
    val isPattern: Boolean,
    val consecutiveDays: Int,
    val exposuresLast7: Int
)

data class WeeklyLoadSummary(
    val daysTrainedLast7: Int = 0,
    val sessionsLast7: Int = 0,
    val consecutiveTrainingDays: Int = 0,
    val patternVolumeLast7: Map<String, Int> = emptyMap(),
    val muscleVolumeLast7: Map<String, Int> = emptyMap(),
    val clashTagVolumeLast7: Map<String, Int> = emptyMap(),
    val weeklyPushCount: Int = 0,
    val weeklyPullCount: Int = 0,
    val recentDayPatterns: Map<Int, Set<String>> = emptyMap(),
    val recentDayClashTags: Map<Int, Set<String>> = emptyMap(),
    val hotspots: List<WeeklyHotspot> = emptyList()
)

object WeeklyLoadAnalyzer {
    private val HIGH_STRESS_PATTERNS = setOf("Hinge", "Squat", "Push")
    private val HIGH_STRESS_CLASH_TAGS = setOf("shoulders", "overhead", "legs", "grip", "back")

    fun summarize(
        history: List<HistoryEntry>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): WeeklyLoadSummary {
        if (history.isEmpty()) return WeeklyLoadSummary()

        val utcParser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            this.timeZone = TimeZone.getTimeZone("UTC")
        }
        val localDayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }

        // Build map of dayKey -> dayOffset (0 = today, 1 = yesterday, ..., 6 = 6 days ago)
        val dayKeyToOffset = HashMap<String, Int>(7)
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        for (offset in 0..6) {
            dayKeyToOffset[localDayFmt.format(cal.time)] = offset
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        val trainedOffsets = mutableSetOf<Int>()
        val patternVolume = linkedMapOf<String, Int>()
        val muscleVolume = linkedMapOf<String, Int>()
        val clashTagVolume = linkedMapOf<String, Int>()
        val dayPatterns = mutableMapOf<Int, MutableSet<String>>()
        val dayClashTags = mutableMapOf<Int, MutableSet<String>>()
        var sessionsLast7 = 0

        history.forEach { entry ->
            val dayKey = extractLocalDayKey(entry, utcParser, localDayFmt) ?: return@forEach
            val offset = dayKeyToOffset[dayKey] ?: return@forEach

            trainedOffsets.add(offset)
            sessionsLast7++

            val isStrength = TrainingMode.fromId(entry.mode) == TrainingMode.STRENGTH
            val slots = buildList {
                entry.buyIn?.let { add(it) }
                addAll(entry.exercises)
            }

            slots.forEach { slot ->
                val ex = slot.exercise
                val weight = if (isStrength) {
                    max(1, ((slot.sets ?: 3) + 1) / 2)
                } else {
                    if (ex.intensity in setOf("High", "VeryHigh")) 2 else 1
                }
                val pat = ex.pattern.ifEmpty { "Other" }
                patternVolume[pat] = (patternVolume[pat] ?: 0) + weight

                // Record heavy patterns/tags on dayOffset 0..3 for consecutive-day stacking
                val isHeavySlot = isStrength || ex.intensity in setOf("Medium", "High", "VeryHigh")
                if (offset <= 3 && isHeavySlot) {
                    dayPatterns.getOrPut(offset) { mutableSetOf() }.add(pat)
                }

                ex.muscles.forEachIndexed { idx, muscle ->
                    val mWeight = if (idx == 0) weight else max(1, weight / 2)
                    muscleVolume[muscle] = (muscleVolume[muscle] ?: 0) + mWeight
                }

                ex.tags.forEach { tag ->
                    if (tag in WorkoutConfigConstants.CLASH_TAGS || tag == "back") {
                        clashTagVolume[tag] = (clashTagVolume[tag] ?: 0) + weight
                        if (offset <= 3 && isHeavySlot) {
                            dayClashTags.getOrPut(offset) { mutableSetOf() }.add(tag)
                        }
                    }
                }
            }
        }

        if (sessionsLast7 == 0) return WeeklyLoadSummary()

        // Compute consecutive training days ending today (0) or yesterday (1)
        var streak = 0
        var cursor = if (0 in trainedOffsets) 0 else if (1 in trainedOffsets) 1 else -1
        while (cursor >= 0 && cursor in trainedOffsets) {
            streak++
            cursor++
        }

        // Identify hotspots already active on consecutive recent days (or high 7-day volume)
        val hotspots = mutableListOf<WeeklyHotspot>()
        HIGH_STRESS_PATTERNS.forEach { pat ->
            val streakDays = consecutivePriorDays(dayPatterns, pat)
            val vol = patternVolume[pat] ?: 0
            if (streakDays >= 2) {
                hotspots.add(WeeklyHotspot(key = pat, isPattern = true, consecutiveDays = streakDays, exposuresLast7 = vol))
            }
        }
        HIGH_STRESS_CLASH_TAGS.forEach { tag ->
            val streakDays = consecutivePriorDays(dayClashTags, tag)
            val vol = clashTagVolume[tag] ?: 0
            if (streakDays >= 2) {
                hotspots.add(WeeklyHotspot(key = tag, isPattern = false, consecutiveDays = streakDays, exposuresLast7 = vol))
            }
        }

        return WeeklyLoadSummary(
            daysTrainedLast7 = trainedOffsets.size,
            sessionsLast7 = sessionsLast7,
            consecutiveTrainingDays = streak,
            patternVolumeLast7 = patternVolume,
            muscleVolumeLast7 = muscleVolume,
            clashTagVolumeLast7 = clashTagVolume,
            weeklyPushCount = patternVolume["Push"] ?: 0,
            weeklyPullCount = patternVolume["Pull"] ?: 0,
            recentDayPatterns = dayPatterns.mapValues { it.value.toSet() },
            recentDayClashTags = dayClashTags.mapValues { it.value.toSet() },
            hotspots = hotspots.sortedByDescending { it.consecutiveDays * 10 + it.exposuresLast7 }.take(4)
        )
    }

    fun evaluateAgainstWorkout(
        workout: Workout,
        summary: WeeklyLoadSummary,
        config: WorkoutConfig,
        allExercises: List<Exercise>,
        forbiddenTags: Set<String>
    ): List<CritiqueFinding> {
        if (summary.sessionsLast7 == 0 || workout.exercises.isEmpty()) return emptyList()

        val findings = mutableListOf<CritiqueFinding>()
        val existingIds = (workout.exercises.map { it.exercise.id } + listOfNotNull(workout.buyIn?.exercise?.id)).toSet()
        val effectiveCfg = config.copy(
            duration = workout.timeCap,
            difficulty = workout.difficulty,
            focus = workout.focus,
            isPartner = workout.isPartner
        )

        // 1. Consecutive-day heavy Hinge / Shoulder / Squat stacking
        val yesterdayPatterns = summary.recentDayPatterns[1].orEmpty()
        val twoDaysAgoPatterns = summary.recentDayPatterns[2].orEmpty()
        val yesterdayTags = summary.recentDayClashTags[1].orEmpty()
        val twoDaysAgoTags = summary.recentDayClashTags[2].orEmpty()

        val workoutHeavySlots = workout.exercises.withIndex().filter { (_, slot) ->
            TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH ||
                slot.exercise.intensity in setOf("Medium", "High", "VeryHigh")
        }

        // Check Hinge / Squat consecutive-day pattern stacking
        var stackedFindingAdded = false
        for (pat in listOf("Hinge", "Squat")) {
            if (pat !in yesterdayPatterns) continue
            val matchingSlots = workoutHeavySlots.filter { it.value.exercise.pattern == pat }
            if (matchingSlots.isNotEmpty()) {
                val streakIncludingToday = if (pat in twoDaysAgoPatterns) 3 else 2
                val targetSlot = matchingSlots.maxByOrNull { intensityRank(it.value.exercise.intensity) }!!
                val rep = findRecoveryReplacement(
                    current = targetSlot.value.exercise,
                    avoidPatterns = setOf(pat),
                    avoidTags = yesterdayTags,
                    existingIds = existingIds,
                    workout = workout,
                    config = effectiveCfg,
                    allExercises = allExercises,
                    forbiddenTags = forbiddenTags
                )
                findings.add(
                    CritiqueFinding(
                        id = "weekly_stack_${pat.lowercase()}",
                        code = CritiqueFindingCode.WEEKLY_CONSECUTIVE_STACK,
                        severity = CritiqueSeverity.WARNING,
                        category = CritiqueCategory.RECOVERY_AND_VARIETY,
                        deduction = if (streakIncludingToday >= 3) 9 else 6,
                        affectedIndices = matchingSlots.map { it.index },
                        exerciseIds = listOf(targetSlot.value.exercise.id),
                        primaryValue = streakIncludingToday,
                        secondaryValue = summary.patternVolumeLast7[pat] ?: 0,
                        textArg = pat,
                        fix = rep?.let { CritiqueFix.SwapExercise(targetSlot.index, it.id) }
                    )
                )
                stackedFindingAdded = true
                break
            }
        }

        // Check Shoulders / Overhead consecutive-day clash-tag stacking
        if (!stackedFindingAdded) {
            val shoulderHitYesterday = "shoulders" in yesterdayTags || "overhead" in yesterdayTags
            if (shoulderHitYesterday) {
                val matchingSlots = workoutHeavySlots.filter { (_, slot) ->
                    "shoulders" in slot.exercise.tags || "overhead" in slot.exercise.tags
                }
                if (matchingSlots.isNotEmpty()) {
                    val streakIncludingToday = if ("shoulders" in twoDaysAgoTags || "overhead" in twoDaysAgoTags) 3 else 2
                    val targetSlot = matchingSlots.maxByOrNull { intensityRank(it.value.exercise.intensity) }!!
                    val rep = findRecoveryReplacement(
                        current = targetSlot.value.exercise,
                        avoidPatterns = emptySet(),
                        avoidTags = setOf("shoulders", "overhead"),
                        existingIds = existingIds,
                        workout = workout,
                        config = effectiveCfg,
                        allExercises = allExercises,
                        forbiddenTags = forbiddenTags
                    )
                    findings.add(
                        CritiqueFinding(
                            id = "weekly_stack_shoulders",
                            code = CritiqueFindingCode.WEEKLY_CONSECUTIVE_STACK,
                            severity = CritiqueSeverity.WARNING,
                            category = CritiqueCategory.RECOVERY_AND_VARIETY,
                            deduction = if (streakIncludingToday >= 3) 9 else 6,
                            affectedIndices = matchingSlots.map { it.index },
                            exerciseIds = listOf(targetSlot.value.exercise.id),
                            tags = listOf("shoulders"),
                            primaryValue = streakIncludingToday,
                            secondaryValue = summary.clashTagVolumeLast7["shoulders"] ?: 0,
                            textArg = "shoulders",
                            fix = rep?.let { CritiqueFix.SwapExercise(targetSlot.index, it.id) }
                        )
                    )
                }
            }
        }

        // 2. Neglected 7-day pulling volume
        val workoutPush = workout.exercises.count { it.exercise.pattern == "Push" }
        val workoutPull = workout.exercises.count { it.exercise.pattern == "Pull" }
        val combinedPush = summary.weeklyPushCount + workoutPush
        val combinedPull = summary.weeklyPullCount + workoutPull
        if (combinedPush >= 4 && combinedPush >= max(2, combinedPull * 2) && workoutPush > 0 && workoutPull == 0) {
            val swapIdx = workout.exercises.indexOfLast { it.exercise.pattern == "Push" }
            val pullRep = if (swapIdx >= 0) {
                findPullReplacement(
                    existingIds = existingIds,
                    workout = workout,
                    config = effectiveCfg,
                    allExercises = allExercises,
                    forbiddenTags = forbiddenTags
                )
            } else null
            findings.add(
                CritiqueFinding(
                    id = "weekly_pull_neglect",
                    code = CritiqueFindingCode.WEEKLY_PULL_NEGLECTED,
                    severity = CritiqueSeverity.SUGGESTION,
                    category = CritiqueCategory.RECOVERY_AND_VARIETY,
                    deduction = 5,
                    affectedIndices = if (swapIdx >= 0) listOf(swapIdx) else emptyList(),
                    primaryValue = combinedPush,
                    secondaryValue = combinedPull,
                    fix = if (swapIdx >= 0 && pullRep != null) CritiqueFix.SwapExercise(swapIdx, pullRep.id) else null
                )
            )
        }

        // 3. High-frequency weekly fatigue (5+ days trained in 7 days + demanding session)
        val isDemanding = workout.exercises.any { it.exercise.intensity in setOf("High", "VeryHigh") } || workout.timeCap >= 25
        if ((summary.daysTrainedLast7 >= 5 || summary.consecutiveTrainingDays >= 4) && isDemanding) {
            findings.add(
                CritiqueFinding(
                    id = "weekly_high_freq",
                    code = CritiqueFindingCode.WEEKLY_HIGH_FREQUENCY_FATIGUE,
                    severity = CritiqueSeverity.SUGGESTION,
                    category = CritiqueCategory.RECOVERY_AND_VARIETY,
                    deduction = 4,
                    primaryValue = summary.daysTrainedLast7,
                    secondaryValue = summary.consecutiveTrainingDays
                )
            )
        }

        return findings
    }

    private fun consecutivePriorDays(dayMap: Map<Int, Set<String>>, key: String): Int {
        var count = 0
        val start = if (key in dayMap[0].orEmpty()) 0 else 1
        var cursor = start
        while (cursor <= 3 && key in dayMap[cursor].orEmpty()) {
            count++
            cursor++
        }
        return count
    }

    private fun extractLocalDayKey(
        entry: HistoryEntry,
        utcParser: SimpleDateFormat,
        localDayFmt: SimpleDateFormat
    ): String? {
        val raw = entry.date.ifEmpty { entry.timestamp }.trim()
        return if (raw.length >= 19 && raw[10] == 'T') {
            runCatching { utcParser.parse(raw.take(19))?.let { localDayFmt.format(it) } }.getOrNull()
        } else if (raw.length >= 10) {
            raw.take(10)
        } else {
            null
        }
    }

    private fun intensityRank(intensity: String): Int = when (intensity) {
        "VeryHigh" -> 3
        "High" -> 2
        "Medium" -> 1
        else -> 0
    }

    private fun findRecoveryReplacement(
        current: Exercise,
        avoidPatterns: Set<String>,
        avoidTags: Set<String>,
        existingIds: Set<String>,
        workout: Workout,
        config: WorkoutConfig,
        allExercises: List<Exercise>,
        forbiddenTags: Set<String>
    ): Exercise? {
        val isStrength = TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH
        val candidates = allExercises.filter { ex ->
            if (ex.id == current.id || ex.id in existingIds) return@filter false
            if (ex.pattern in avoidPatterns) return@filter false
            if (ex.tags.any { it in avoidTags }) return@filter false
            if (isStrength) {
                StrengthGenerator.isStrengthEligible(ex, config, forbiddenTags)
            } else {
                EngineUtils.isExerciseValid(ex, config, forbiddenTags, requiredMode = "wod") &&
                    (workout.template != "Tabata" || ex.id !in WorkoutConfigConstants.TABATA_EXCLUDED_IDS) &&
                    (workout.template != "Death By" || (!ScalingEngine.usesFixedPrescription(ex) && "skill" !in ex.tags && ex.intensity != "VeryHigh"))
            }
        }
        return candidates.sortedWith(
            compareByDescending<Exercise> { it.pattern == "Pull" || it.pattern == "Core" }
                .thenBy { intensityRank(it.intensity) }
                .thenBy { it.name }
        ).firstOrNull()
    }

    private fun findPullReplacement(
        existingIds: Set<String>,
        workout: Workout,
        config: WorkoutConfig,
        allExercises: List<Exercise>,
        forbiddenTags: Set<String>
    ): Exercise? {
        val isStrength = TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH
        return allExercises.filter { ex ->
            ex.pattern == "Pull" && ex.id !in existingIds &&
                if (isStrength) {
                    StrengthGenerator.isStrengthEligible(ex, config, forbiddenTags)
                } else {
                    EngineUtils.isExerciseValid(ex, config, forbiddenTags, requiredMode = "wod") &&
                        (workout.template != "Tabata" || ex.id !in WorkoutConfigConstants.TABATA_EXCLUDED_IDS) &&
                        (workout.template != "Death By" || (!ScalingEngine.usesFixedPrescription(ex) && "skill" !in ex.tags && ex.intensity != "VeryHigh"))
                }
        }.sortedWith(
            compareBy<Exercise> { if (it.intensity == "VeryHigh") 1 else 0 }
                .thenBy { it.name }
        ).firstOrNull()
    }
}
