package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class WeeklyLoadAnalyzerTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val utc = TimeZone.getTimeZone("UTC")
    private val fixedNowMillis: Long = Calendar.getInstance(utc).apply {
        set(2026, Calendar.MAY, 15, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun loadAssets(): Pair<List<Exercise>, Map<String, List<String>>> {
        val assetsDir = listOf(File("src/main/assets"), File("app/src/main/assets"))
            .first { it.exists() }
        val exercises = json.decodeFromString<List<Exercise>>(
            File(assetsDir, "exercises.json").readText()
        )
        val injuries = json.decodeFromString<Map<String, List<String>>>(
            File(assetsDir, "injuries.json").readText()
        )
        return exercises to injuries
    }

    private fun isoDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance(utc).apply {
            timeInMillis = fixedNowMillis
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = utc
        }
        return fmt.format(cal.time)
    }

    private fun historyEntry(
        id: String,
        daysAgo: Int,
        exercises: List<Exercise>
    ): HistoryEntry = HistoryEntry(
        id = id,
        date = isoDaysAgo(daysAgo),
        mode = TrainingMode.WOD.id,
        template = "AMRAP",
        timeCap = 15,
        difficulty = "Rx",
        score = "5 rounds",
        exercises = exercises.map { WorkoutExercise(exercise = it, reps = RepValue.Count(12)) }
    )

    @Test
    fun excludesEntriesOlderThanSevenDays() {
        val (db, _) = loadAssets()
        val deadlift = db.first { it.id == "dl_bb" }
        val pullup = db.first { it.id == "pullup" }
        val history = listOf(
            historyEntry("recent", daysAgo = 1, exercises = listOf(deadlift)),
            historyEntry("stale", daysAgo = 9, exercises = listOf(pullup))
        )

        val summary = WeeklyLoadAnalyzer.summarize(history, nowMillis = fixedNowMillis, timeZone = utc)
        assertEquals(1, summary.sessionsLast7)
        assertEquals(1, summary.daysTrainedLast7)
        assertTrue((summary.patternVolumeLast7["Hinge"] ?: 0) > 0)
        assertEquals(0, summary.patternVolumeLast7["Pull"] ?: 0)
    }

    @Test
    fun detectsConsecutiveDayHingeStackingAndSuggestsSwapFix() {
        val (db, injuries) = loadAssets()
        val deadlift = db.first { it.id == "dl_bb" }
        val pullup = db.first { it.id == "pullup" }
        val history = listOf(
            historyEntry("yday", daysAgo = 1, exercises = listOf(deadlift))
        )
        val todayWorkout = Workout(
            id = "today_hinge",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            exercises = listOf(
                WorkoutExercise(deadlift, RepValue.Count(10)),
                WorkoutExercise(pullup, RepValue.Count(10))
            )
        )

        val summary = WeeklyLoadAnalyzer.summarize(history, nowMillis = fixedNowMillis, timeZone = utc)
        val findings = WeeklyLoadAnalyzer.evaluateAgainstWorkout(
            workout = todayWorkout,
            summary = summary,
            config = WorkoutConfig(),
            allExercises = db,
            forbiddenTags = emptySet()
        )
        val stack = findings.firstOrNull { it.code == CritiqueFindingCode.WEEKLY_CONSECUTIVE_STACK }
        assertNotNull(stack)
        assertEquals("Hinge", stack!!.textArg)
        assertTrue(stack.fix is CritiqueFix.SwapExercise)

        // Check toggle off via WorkoutAnalyzer
        val unchecked = WorkoutAnalyzer.analyze(
            workout = todayWorkout,
            config = WorkoutConfig(),
            options = CritiqueOptions(checkRecentHistory = false),
            allExercises = db,
            injuryMap = injuries,
            history = history
        )
        assertFalse(unchecked.findings.any { it.code == CritiqueFindingCode.WEEKLY_CONSECUTIVE_STACK })
    }

    @Test
    fun detectsConsecutiveDayShoulderStacking() {
        val (db, _) = loadAssets()
        val thruster = db.first { it.id == "thruster_bb" }
        val hspu = db.firstOrNull { "overhead" in it.tags || "shoulders" in it.tags } ?: thruster
        val airSquat = db.first { it.id == "air_squat" }
        val history = listOf(
            historyEntry("yday_oh", daysAgo = 1, exercises = listOf(hspu))
        )
        val today = Workout(
            id = "today_oh",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            exercises = listOf(
                WorkoutExercise(thruster, RepValue.Count(12)),
                WorkoutExercise(airSquat, RepValue.Count(15))
            )
        )

        val summary = WeeklyLoadAnalyzer.summarize(history, nowMillis = fixedNowMillis, timeZone = utc)
        val findings = WeeklyLoadAnalyzer.evaluateAgainstWorkout(
            workout = today,
            summary = summary,
            config = WorkoutConfig(),
            allExercises = db,
            forbiddenTags = emptySet()
        )
        assertTrue(findings.any { it.code == CritiqueFindingCode.WEEKLY_CONSECUTIVE_STACK })
    }

    @Test
    fun detectsNeglectedSevenDayPullingAndSuggestsPullSwap() {
        val (db, _) = loadAssets()
        val pushup = db.first { it.id == "pushup" }
        val dbBench = db.first { it.pattern == "Push" && it.id != pushup.id }
        val airSquat = db.first { it.id == "air_squat" }
        val history = listOf(
            historyEntry("d2", daysAgo = 2, exercises = listOf(pushup, dbBench)),
            historyEntry("d4", daysAgo = 4, exercises = listOf(pushup, dbBench))
        )
        val today = Workout(
            id = "today_push_only",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            exercises = listOf(
                WorkoutExercise(airSquat, RepValue.Count(15)),
                WorkoutExercise(pushup, RepValue.Count(15))
            )
        )

        val summary = WeeklyLoadAnalyzer.summarize(history, nowMillis = fixedNowMillis, timeZone = utc)
        val findings = WeeklyLoadAnalyzer.evaluateAgainstWorkout(
            workout = today,
            summary = summary,
            config = WorkoutConfig(),
            allExercises = db,
            forbiddenTags = emptySet()
        )
        val pullFinding = findings.firstOrNull { it.code == CritiqueFindingCode.WEEKLY_PULL_NEGLECTED }
        assertNotNull(pullFinding)
        val swap = pullFinding!!.fix as? CritiqueFix.SwapExercise
        assertNotNull(swap)
        val replacement = db.first { it.id == swap!!.replacementId }
        assertEquals("Pull", replacement.pattern)
    }

    @Test
    fun detectsHighFrequencyFatigueOverFiveDays() {
        val (db, _) = loadAssets()
        val pullup = db.first { it.id == "pullup" }
        val airSquat = db.first { it.id == "air_squat" }
        val burpee = db.first { it.id == "burpee" }
        val history = (1..5).map { day ->
            historyEntry("d_$day", daysAgo = day, exercises = listOf(pullup))
        }
        val demandingToday = Workout(
            id = "hard_day_6",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 25,
            difficulty = "Rx",
            exercises = listOf(
                WorkoutExercise(airSquat, RepValue.Count(20)),
                WorkoutExercise(burpee, RepValue.Count(15))
            )
        )

        val summary = WeeklyLoadAnalyzer.summarize(history, nowMillis = fixedNowMillis, timeZone = utc)
        assertEquals(5, summary.daysTrainedLast7)
        val findings = WeeklyLoadAnalyzer.evaluateAgainstWorkout(
            workout = demandingToday,
            summary = summary,
            config = WorkoutConfig(),
            allExercises = db,
            forbiddenTags = emptySet()
        )
        assertTrue(findings.any { it.code == CritiqueFindingCode.WEEKLY_HIGH_FREQUENCY_FATIGUE })
    }

    @Test
    fun balancedWeekAwardsPassWeeklyBalanceInWorkoutAnalyzer() {
        val (db, injuries) = loadAssets()
        val pullup = db.first { it.id == "pullup" }
        val airSquat = db.first { it.id == "air_squat" }
        val pushup = db.first { it.id == "pushup" }
        val twoDaysAgo = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = utc
        }.format(Calendar.getInstance(utc).apply { add(Calendar.DAY_OF_YEAR, -2) }.time)
        val fourDaysAgo = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = utc
        }.format(Calendar.getInstance(utc).apply { add(Calendar.DAY_OF_YEAR, -4) }.time)
        val history = listOf(
            HistoryEntry(
                id = "bal_1",
                date = twoDaysAgo,
                mode = TrainingMode.WOD.id,
                template = "AMRAP",
                timeCap = 12,
                difficulty = "Rx",
                score = "4 rounds",
                exercises = listOf(
                    WorkoutExercise(pullup, RepValue.Count(10)),
                    WorkoutExercise(pushup, RepValue.Count(12))
                )
            ),
            HistoryEntry(
                id = "bal_2",
                date = fourDaysAgo,
                mode = TrainingMode.WOD.id,
                template = "AMRAP",
                timeCap = 12,
                difficulty = "Rx",
                score = "5 rounds",
                exercises = listOf(
                    WorkoutExercise(airSquat, RepValue.Count(15)),
                    WorkoutExercise(pullup, RepValue.Count(10))
                )
            )
        )
        val today = Workout(
            id = "bal_today",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            exercises = listOf(
                WorkoutExercise(airSquat, RepValue.Count(15)),
                WorkoutExercise(pullup, RepValue.Count(10))
            )
        )

        val critique = WorkoutAnalyzer.analyze(
            workout = today,
            config = WorkoutConfig(),
            options = CritiqueOptions(checkRecentHistory = true),
            allExercises = db,
            injuryMap = injuries,
            history = history
        )
        assertTrue(critique.findings.any { it.code == CritiqueFindingCode.PASS_WEEKLY_BALANCE })
    }
}
