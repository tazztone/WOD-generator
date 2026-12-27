package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin offline Paste-to-Parse workout text engine.
 * Maps whiteboard / benchmark WOD text ("21-15-9 Thrusters, Pull-ups",
 * "EMOM 12: 15 KB Swings / 10 Burpees") and Strength notation ("4x8 Back Squat")
 * into structured builder drafts. Zero Android or Compose imports.
 */
enum class ParseConfidence {
    EXACT,
    FUZZY,
    UNMATCHED
}

data class ParsedMovementLine(
    val id: String,
    val rawText: String,
    val normalizedQuery: String,
    val isBuyIn: Boolean = false,
    val reps: RepValue? = null,
    val sets: Int? = null,
    val repRange: String? = null,
    val restSeconds: Int? = null,
    val supersetGroup: String? = null,
    val matchedExercise: Exercise? = null,
    val confidence: ParseConfidence = ParseConfidence.UNMATCHED,
    val suggestions: List<Exercise> = emptyList(),
    val skipped: Boolean = false
)

data class ParsedWorkoutDraft(
    val mode: TrainingMode = TrainingMode.WOD,
    val template: String = "AMRAP",
    val timeCap: Int = 15,
    val rounds: Int? = null,
    val ladderScheme: String? = null,
    val difficulty: String = "Rx",
    val isPartner: Boolean = false,
    val title: String? = null,
    val lines: List<ParsedMovementLine> = emptyList()
) {
    val activeLines: List<ParsedMovementLine> get() = lines.filter { !it.skipped }
    val matchedActiveCount: Int get() = activeLines.count { it.matchedExercise != null }
    val unmatchedActiveCount: Int get() = activeLines.count { it.matchedExercise == null }
}

object WorkoutTextParser {
    private const val MAX_INPUT_CHARS = 4000
    private const val MAX_PARSED_LINES = 24

    // Common CrossFit / gym whiteboard abbreviations -> canonical English tokens
    private val ALIAS_PHRASES = listOf(
        "t2b" to "toes to bar",
        "ttb" to "toes to bar",
        "c2b" to "chest to bar pull ups",
        "ctb" to "chest to bar pull ups",
        "hspu" to "handstand push ups",
        "hs push up" to "handstand push ups",
        "hs push-up" to "handstand push ups",
        "hs walk" to "handstand walk",
        "hswalk" to "handstand walk",
        "hrpu" to "hand release push ups",
        "ohs" to "overhead squat",
        "rdl" to "romanian deadlift",
        "sdhp" to "sumo deadlift high pull",
        "tgu" to "turkish get up",
        "s2oh" to "shoulder to overhead",
        "bmu" to "bar muscle ups",
        "rmu" to "ring muscle ups",
        "mu" to "muscle ups",
        "c&j" to "clean and jerk",
        "hpc" to "hang power clean",
        "pc" to "power clean",
        "ps" to "power snatch",
        "ghd" to "ghd sit ups",
        "kbs" to "kettlebell swings",
        "kb swing" to "kettlebell swings",
        "kb swings" to "kettlebell swings",
        "wb" to "wall balls",
        "wbs" to "wall balls",
        "bjo" to "box jump overs",
        "bj" to "box jumps",
        "du" to "double unders",
        "dus" to "double unders",
        "su" to "single unders",
        "sus" to "single unders",
        "fs" to "front squat",
        "bs" to "back squat",
        "dl" to "deadlift",
        "pu" to "pull ups",
        "k2e" to "knees to elbows",
        "abmat" to "sit ups",
        "assault bike" to "assault bike",
        "echo bike" to "assault bike",
        "air bike" to "assault bike",
        "airbike" to "assault bike",
        "bike erg" to "assault bike",
        "rower" to "rowing",
        "row" to "rowing",
        "skierg" to "ski erg",
        "ski" to "ski erg"
    )

    private val TOKEN_EXPANSIONS = mapOf(
        "kb" to "kettlebell",
        "db" to "dumbbell",
        "bb" to "barbell",
        "bw" to "bodyweight",
        "alt" to "alternating",
        "sa" to "single arm",
        "sl" to "single leg",
        "inc" to "incline",
        "dec" to "decline",
        "oh" to "overhead",
        "sq" to "squat",
        "sqt" to "squat",
        "swings" to "swing",
        "thrusters" to "thruster",
        "burpees" to "burpee",
        "pullups" to "pull up",
        "pushups" to "push up",
        "situps" to "sit up",
        "squats" to "squat",
        "lunges" to "lunge",
        "deadlifts" to "deadlift",
        "cleans" to "clean",
        "snatches" to "snatch",
        "jerks" to "jerk",
        "presses" to "press",
        "rows" to "row",
        "curls" to "curl",
        "jumps" to "jump",
        "swings" to "swing",
        "cals" to "cal",
        "calories" to "cal"
    )

    private val LADDER_REGEX = Regex("\\b(\\d{1,2}(?:-\\d{1,2}){2,}|\\d{1,2}-\\d{1,2}-\\d{1,2}\\.{3}\\d{1,2})\\b")
    private val STRENGTH_RX_REGEX = Regex(
        pattern = "^(?:([A-Da-d][1-3])\\s*[:.)-]\\s*)?(\\d{1,2})\\s*[x×X]\\s*(\\d{1,2}(?:\\s*-\\s*\\d{1,2})?|\\d{1,3}s)\\b\\s*(.*)$"
    )
    private val REST_REGEX = Regex("\\b(\\d{2,3})\\s*(?:s|sec|secs|seconds?)\\s*(?:rest)?\\b", RegexOption.IGNORE_CASE)
    private val WEIGHT_STRIP_REGEX = Regex(
        pattern = "(?:@|\\bat\\b)?\\s*\\d+(?:\\.\\d+)?(?:\\s*/\\s*\\d+(?:\\.\\d+)?)?\\s*(?:lbs?|kg|kgs?|#|pood)\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val PAREN_META_REGEX = Regex("\\(([^)]*)\\)")

    fun parse(
        rawInput: String,
        allExercises: List<Exercise>,
        defaultMode: TrainingMode = TrainingMode.WOD,
        defaultConfig: WorkoutConfig = WorkoutConfig()
    ): ParsedWorkoutDraft {
        val bounded = rawInput.take(MAX_INPUT_CHARS).trim()
        if (bounded.isEmpty()) {
            return ParsedWorkoutDraft(
                mode = defaultMode,
                template = if (defaultMode == TrainingMode.STRENGTH) defaultConfig.strengthConfig.split else "AMRAP",
                timeCap = if (defaultMode == TrainingMode.STRENGTH) defaultConfig.strengthConfig.duration else defaultConfig.duration,
                difficulty = defaultConfig.difficulty
            )
        }

        val rawLines = bounded
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        var detectedMode: TrainingMode? = null
        var detectedTemplate: String? = null
        var detectedTimeCap: Int? = null
        var detectedRounds: Int? = null
        var detectedLadder: String? = null
        var detectedDifficulty: String = defaultConfig.difficulty
        var detectedPartner = false
        var detectedTitle: String? = null

        val movementChunks = mutableListOf<Pair<String, Boolean>>() // text to isBuyIn

        rawLines.forEachIndexed { lineIdx, line ->
            val lower = line.lowercase()

            // Difficulty / Partner hints anywhere in header or line
            if (Regex("\\b(partner|team of 2|teams of 2|ygig|you go i go)\\b").containsMatchIn(lower)) {
                detectedPartner = true
            }
            when {
                Regex("\\bbeginner\\b").containsMatchIn(lower) -> detectedDifficulty = "Beginner"
                Regex("\\bscaled\\b").containsMatchIn(lower) -> detectedDifficulty = "Scaled"
                Regex("\\brx\\b").containsMatchIn(lower) -> detectedDifficulty = "Rx"
            }

            // Buy-in prefix
            val buyInMatch = Regex("^buy[-\\s]?in\\s*[:\\-–]?\\s*(.+)$", RegexOption.IGNORE_CASE).find(line)
            if (buyInMatch != null) {
                val payload = buyInMatch.groupValues[1].trim()
                if (payload.isNotEmpty()) {
                    movementChunks.add(payload to true)
                }
                return@forEachIndexed
            }

            // Strip inline format headers and collect remaining movement text on the same line
            var remainder = line
            var matchedHeader = false

            // 1. EMOM / E2MOM
            val emomMatch = Regex("\\b(?:emom|e\\d+mom)\\s*(?:for\\s*)?(\\d{1,3})?(?:\\s*(?:min|mins|minutes|m))?\\b|\\b(\\d{1,3})\\s*(?:min|mins|minutes)\\s*emom\\b", RegexOption.IGNORE_CASE)
                .find(remainder)
            if (emomMatch != null) {
                detectedTemplate = "EMOM"
                detectedMode = TrainingMode.WOD
                val mins = (emomMatch.groupValues[1].ifEmpty { emomMatch.groupValues[2] }).toIntOrNull()
                if (mins != null) {
                    detectedTimeCap = mins.coerceIn(4, 90)
                    detectedRounds = detectedTimeCap
                }
                remainder = stripHeaderMatch(remainder, emomMatch.range)
                matchedHeader = true
            }

            // 2. AMRAP
            val amrapMatch = Regex("\\bamrap\\s*(\\d{1,3})?(?:\\s*(?:min|mins|minutes|m))?\\b|\\b(\\d{1,3})\\s*(?:min|mins|minutes)\\s*amrap\\b", RegexOption.IGNORE_CASE)
                .find(remainder)
            if (!matchedHeader && amrapMatch != null) {
                detectedTemplate = "AMRAP"
                detectedMode = TrainingMode.WOD
                val mins = (amrapMatch.groupValues[1].ifEmpty { amrapMatch.groupValues[2] }).toIntOrNull()
                if (mins != null) detectedTimeCap = mins.coerceIn(4, 120)
                remainder = stripHeaderMatch(remainder, amrapMatch.range)
                matchedHeader = true
            }

            // 3. Tabata
            val tabataMatch = Regex("\\btabata\\s*(\\d{1,2})?(?:\\s*(?:min|mins|minutes|m))?\\b", RegexOption.IGNORE_CASE)
                .find(remainder)
            if (!matchedHeader && tabataMatch != null) {
                detectedTemplate = "Tabata"
                detectedMode = TrainingMode.WOD
                val mins = tabataMatch.groupValues[1].toIntOrNull()?.coerceIn(4, 20) ?: 4
                detectedTimeCap = mins
                detectedRounds = mins * 2
                remainder = stripHeaderMatch(remainder, tabataMatch.range)
                matchedHeader = true
            }

            // 4. Death By
            val deathByMatch = Regex("\\bdeath\\s+by\\s*(\\d{1,2})?(?:\\s*(?:min|mins|m))?\\b", RegexOption.IGNORE_CASE)
                .find(remainder)
            if (!matchedHeader && deathByMatch != null) {
                detectedTemplate = "Death By"
                detectedMode = TrainingMode.WOD
                val mins = deathByMatch.groupValues[1].toIntOrNull()?.coerceIn(5, 20) ?: 10
                detectedTimeCap = mins
                detectedRounds = mins
                remainder = stripHeaderMatch(remainder, deathByMatch.range)
                matchedHeader = true
            }

            // 5. Ladder scheme (e.g. "21-15-9 Thrusters, Pull-ups")
            val ladderMatch = LADDER_REGEX.find(remainder)
            if (!matchedHeader && ladderMatch != null) {
                val scheme = ladderMatch.groupValues[1]
                val parsedLadder = WorkoutAnalyzer.parseLadderScheme(scheme)
                if (parsedLadder != null) {
                    detectedTemplate = "Ladder"
                    detectedMode = TrainingMode.WOD
                    detectedLadder = scheme
                    detectedRounds = parsedLadder.first
                    remainder = stripHeaderMatch(remainder, ladderMatch.range)
                    matchedHeader = true
                }
            }

            // 6. RFT / Rounds For Time
            val rftMatch = Regex("\\b(\\d{1,2})\\s*(?:rft|rounds?\\s+for\\s+time|rounds?\\s*[:\\-])\\b|\\brft\\s*(\\d{1,2})\\b", RegexOption.IGNORE_CASE)
                .find(remainder)
            if (!matchedHeader && rftMatch != null) {
                detectedTemplate = "RFT"
                detectedMode = TrainingMode.WOD
                val r = (rftMatch.groupValues[1].ifEmpty { rftMatch.groupValues[2] }).toIntOrNull()
                if (r != null) detectedRounds = r.coerceIn(1, 20)
                remainder = stripHeaderMatch(remainder, rftMatch.range)
                matchedHeader = true
            }

            // 7. Chipper / For Time
            val chipperMatch = Regex("\\b(?:chipper|for\\s+time)\\b", RegexOption.IGNORE_CASE).find(remainder)
            if (!matchedHeader && chipperMatch != null) {
                if (detectedTemplate == null) {
                    detectedTemplate = "Chipper"
                    detectedRounds = 1
                }
                detectedMode = TrainingMode.WOD
                remainder = stripHeaderMatch(remainder, chipperMatch.range)
                matchedHeader = true
            }

            // Explicit time cap notation like "(20 min cap)" or "15 min cap"
            val capMatch = Regex("\\b(\\d{1,3})\\s*(?:min|mins|minutes)\\s*(?:cap|tc|time\\s*cap)?\\b|\\b(?:cap|tc)\\s*[:\\s]?\\s*(\\d{1,3})\\b", RegexOption.IGNORE_CASE)
                .find(remainder)
            if (capMatch != null && (lower.contains("cap") || lower.contains("tc") || matchedHeader)) {
                val mins = (capMatch.groupValues[1].ifEmpty { capMatch.groupValues[2] }).toIntOrNull()
                if (mins != null) {
                    detectedTimeCap = mins.coerceIn(4, 120)
                    if (detectedTemplate == "EMOM" || detectedTemplate == "Death By") {
                        detectedRounds = detectedTimeCap
                    } else if (detectedTemplate == "Tabata") {
                        detectedRounds = detectedTimeCap!! * 2
                    }
                }
                remainder = stripHeaderMatch(remainder, capMatch.range)
            }

            // Check if a pure title line (line 0 with quoted/labeled name or short title without numbers & not matching any exercise)
            val cleanedRemainder = remainder.trim(' ', ':', '-', '–', '—', '•', '*', '(', ')')
            if (cleanedRemainder.isEmpty()) return@forEachIndexed

            if (lineIdx == 0 && !matchedHeader && rawLines.size >= 2 &&
                !Regex("\\d").containsMatchIn(cleanedRemainder) &&
                !cleanedRemainder.contains(",") && !cleanedRemainder.contains("/")
            ) {
                val maybeEx = matchExercise(cleanedRemainder, allExercises)
                if (maybeEx.confidence == ParseConfidence.UNMATCHED) {
                    // Treat as optional workout title (e.g. "Fran", "Friday Grinder", "Upper Push/Pull")
                    detectedTitle = cleanedRemainder.take(60)
                    if (Regex("\\b(upper|lower|full\\s*body|push|pull|legs|strength|hypertrophy)\\b", RegexOption.IGNORE_CASE).containsMatchIn(cleanedRemainder)) {
                        detectedMode = TrainingMode.STRENGTH
                    }
                    return@forEachIndexed
                }
            }

            // Split single-line lists separated by /, comma, semicolon, pipe, or '+'
            val parts = splitMovementSegments(cleanedRemainder)
            parts.forEach { part ->
                val trimmed = part.trim(' ', '-', '–', '•', '*', ':')
                if (trimmed.isNotEmpty() && !isPureMetaSegment(trimmed)) {
                    movementChunks.add(trimmed to false)
                }
            }
        }

        // Parse each movement chunk
        val parsedLines = movementChunks.take(MAX_PARSED_LINES).mapIndexed { idx, (chunk, isBuyIn) ->
            parseMovementLine(
                id = "pl_$idx",
                rawChunk = chunk,
                isBuyIn = isBuyIn,
                allExercises = allExercises
            )
        }

        // Determine final mode
        val strengthLineCount = parsedLines.count { it.sets != null && !it.isBuyIn }
        val finalMode = when {
            detectedMode == TrainingMode.STRENGTH -> TrainingMode.STRENGTH
            detectedTemplate != null -> TrainingMode.WOD
            strengthLineCount > 0 && strengthLineCount >= (parsedLines.size + 1) / 2 -> TrainingMode.STRENGTH
            else -> TrainingMode.WOD
        }

        // Finalize template, rounds, and timeCap
        val finalTemplate = if (finalMode == TrainingMode.STRENGTH) {
            inferStrengthSplit(parsedLines, detectedTitle, defaultConfig.strengthConfig.split)
        } else {
            detectedTemplate ?: if (parsedLines.size >= 4 && parsedLines.any { (it.reps as? RepValue.Count)?.amount ?: 0 >= 30 }) {
                "Chipper"
            } else {
                "AMRAP"
            }
        }

        val finalTimeCap = detectedTimeCap ?: when {
            finalMode == TrainingMode.STRENGTH -> max(25, min(75, parsedLines.size * 10 + 10))
            finalTemplate == "Tabata" -> 4
            finalTemplate == "Death By" -> 10
            finalTemplate == "EMOM" -> max(6, parsedLines.size * 4)
            finalTemplate == "Ladder" -> 15
            else -> defaultConfig.duration.coerceIn(5, 60)
        }

        val finalRounds = if (finalMode == TrainingMode.STRENGTH) {
            null
        } else {
            when (finalTemplate) {
                "RFT" -> detectedRounds ?: 4
                "EMOM", "Death By" -> detectedRounds ?: finalTimeCap
                "Tabata" -> finalTimeCap * 2
                "Chipper" -> 1
                "Ladder" -> detectedRounds ?: WorkoutAnalyzer.parseLadderScheme(detectedLadder)?.first ?: 3
                else -> null
            }
        }

        // Normalize ladder / tabata / death by reps onto lines when appropriate
        val normalizedLines = parsedLines.map { line ->
            if (finalMode == TrainingMode.WOD && !line.isBuyIn) {
                when (finalTemplate) {
                    "Tabata" -> line.copy(reps = RepValue.Label("Max"))
                    "Death By" -> line.copy(reps = RepValue.Label("1 + 1 every min"))
                    "Ladder" -> {
                        val ex = line.matchedExercise
                        if (line.reps == null && (ex == null || !ScalingEngine.usesFixedPrescription(ex))) {
                            line.copy(reps = RepValue.Label(detectedLadder ?: "21-15-9"))
                        } else {
                            line
                        }
                    }
                    else -> line
                }
            } else {
                line
            }
        }

        return ParsedWorkoutDraft(
            mode = finalMode,
            template = finalTemplate,
            timeCap = finalTimeCap,
            rounds = finalRounds,
            ladderScheme = if (finalTemplate == "Ladder") (detectedLadder ?: "21-15-9") else null,
            difficulty = detectedDifficulty,
            isPartner = detectedPartner,
            title = detectedTitle,
            lines = normalizedLines
        )
    }

    fun toWorkout(
        parsed: ParsedWorkoutDraft,
        config: WorkoutConfig,
        existingDraft: Workout? = null,
        appendToExisting: Boolean = false
    ): Workout {
        val active = parsed.activeLines.filter { it.matchedExercise != null }
        val buyInLine = if (parsed.mode == TrainingMode.WOD) active.firstOrNull { it.isBuyIn } else null
        val mainLines = active.filter { !it.isBuyIn || parsed.mode == TrainingMode.STRENGTH }

        val mappedSlots = mainLines.mapIndexed { idx, line ->
            val ex = line.matchedExercise!!
            if (parsed.mode == TrainingMode.STRENGTH) {
                val base = WorkoutAnalyzer.makeCustomWorkoutExercise(
                    exercise = ex,
                    mode = TrainingMode.STRENGTH,
                    template = parsed.template,
                    difficulty = parsed.difficulty,
                    duration = parsed.timeCap,
                    isPartner = false,
                    strengthGoal = config.strengthConfig.goal,
                    index = idx
                )
                val sets = line.sets ?: base.sets ?: 3
                val repRange = line.repRange ?: base.repRange ?: "8-12"
                val rest = line.restSeconds ?: base.restSeconds ?: 90
                base.copy(
                    sets = sets,
                    repRange = repRange,
                    reps = RepValue.Label("$sets × $repRange"),
                    restSeconds = rest,
                    supersetGroup = line.supersetGroup ?: base.supersetGroup
                )
            } else {
                val fallback = WorkoutAnalyzer.makeCustomWorkoutExercise(
                    exercise = ex,
                    mode = TrainingMode.WOD,
                    template = parsed.template,
                    difficulty = parsed.difficulty,
                    duration = parsed.timeCap,
                    isPartner = parsed.isPartner,
                    ladderScheme = parsed.ladderScheme,
                    index = idx
                )
                val reps = when (parsed.template) {
                    "Tabata" -> RepValue.Label("Max")
                    "Death By" -> RepValue.Label("1 + 1 every min")
                    "Ladder" -> if (ScalingEngine.usesFixedPrescription(ex)) {
                        line.reps ?: fallback.reps
                    } else {
                        RepValue.Label(parsed.ladderScheme ?: "21-15-9")
                    }
                    else -> line.reps ?: fallback.reps
                }
                WorkoutExercise(exercise = ex, reps = reps)
            }
        }

        val mappedBuyIn = buyInLine?.let { line ->
            val ex = line.matchedExercise!!
            val reps = line.reps ?: WorkoutFixer.defaultBuyInReps(ex, parsed.difficulty, parsed.timeCap, parsed.isPartner)
            WorkoutExercise(exercise = ex, reps = reps)
        }

        if (appendToExisting && existingDraft != null && TrainingMode.fromId(existingDraft.mode) == parsed.mode) {
            return existingDraft.copy(
                exercises = existingDraft.exercises + mappedSlots,
                buyIn = existingDraft.buyIn ?: mappedBuyIn
            )
        }

        val idPrefix = if (parsed.mode == TrainingMode.STRENGTH) "custom-str" else "custom-wod"
        return Workout(
            id = "$idPrefix-${UUID.randomUUID()}",
            title = parsed.title,
            mode = parsed.mode.id,
            template = parsed.template,
            timeCap = parsed.timeCap,
            rounds = parsed.rounds,
            ladderScheme = parsed.ladderScheme,
            exercises = mappedSlots,
            buyIn = mappedBuyIn,
            isPartner = parsed.isPartner,
            difficulty = parsed.difficulty,
            focus = if (parsed.mode == TrainingMode.STRENGTH) config.strengthConfig.goal else config.focus,
            strengthSplit = if (parsed.mode == TrainingMode.STRENGTH) parsed.template else null,
            strengthGoal = if (parsed.mode == TrainingMode.STRENGTH) config.strengthConfig.goal else null,
            strengthFocus = if (parsed.mode == TrainingMode.STRENGTH) config.strengthConfig.focusArea else null
        )
    }

    private fun stripHeaderMatch(line: String, range: IntRange): String {
        val before = line.substring(0, range.first).trim()
        val after = line.substring(min(line.length, range.last + 1)).trim()
        val combined = listOf(before, after).filter { it.isNotEmpty() }.joinToString(" ")
        return combined.trimStart(':', '-', '–', '—', ',', ' ')
    }

    private fun splitMovementSegments(text: String): List<String> {
        // Protect Rx M/F slashes like "20/15 cal" or "95/65" from being treated as movement separators
        val protected = text.replace(Regex("(\\d)\\s*/\\s*(\\d)"), "$1__SLASH__$2")
        return protected
            .split(Regex("\\s*(?:/|,|;|\\||\\s+\\+\\s+|\\band\\b)\\s*", RegexOption.IGNORE_CASE))
            .map { it.replace("__SLASH__", "/").trim() }
            .filter { it.isNotEmpty() }
    }

    private fun isPureMetaSegment(segment: String): Boolean {
        val lower = segment.lowercase().trim()
        if (lower in setOf("rx", "scaled", "beginner", "for time", "partner", "ygig", "cap")) return true
        if (Regex("^\\d+\\s*(?:min|mins|minutes|rounds?|cap)$").matches(lower)) return true
        return false
    }

    private fun parseMovementLine(
        id: String,
        rawChunk: String,
        isBuyIn: Boolean,
        allExercises: List<Exercise>
    ): ParsedMovementLine {
        // Strip leading numbering like "1. " or "Min 1: " or "M1: "
        var work = rawChunk
            .replace(Regex("^(?:min(?:ute)?\\s*\\d+|m\\d+|station\\s*\\d+|\\d+[.)])\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE), "")
            .trim()

        // Extract rest seconds before stripping parens
        var restSeconds: Int? = null
        REST_REGEX.find(work)?.let { m ->
            val sec = m.groupValues[1].toIntOrNull()
            if (sec != null && sec in 15..300) {
                restSeconds = sec
            }
        }

        // Remove weight specifications like "@ 95/65 lb" or "(43/30kg)"
        work = WEIGHT_STRIP_REGEX.replace(work, " ")
        work = PAREN_META_REGEX.replace(work) { match ->
            val inner = match.groupValues[1].lowercase()
            if (inner.contains("rest") || inner.contains("lb") || inner.contains("kg") || inner.contains("rx") || inner.contains("cap")) {
                " "
            } else {
                " ${match.groupValues[1]} "
            }
        }.replace(Regex("\\s+"), " ").trim()

        // Check Strength notation: "A1: 4x8 Back Squat" or "3x10-12 Dumbbell Row"
        val strengthMatch = STRENGTH_RX_REGEX.find(work)
        if (strengthMatch != null && !isBuyIn) {
            val superset = strengthMatch.groupValues[1].uppercase().ifEmpty { null }
            val sets = strengthMatch.groupValues[2].toIntOrNull()?.coerceIn(1, 12)
            val repRange = strengthMatch.groupValues[3].replace(" ", "")
            val exPart = strengthMatch.groupValues[4].trim(' ', '-', '–', ':', '@')
            val match = matchExercise(exPart, allExercises)
            return ParsedMovementLine(
                id = id,
                rawText = rawChunk,
                normalizedQuery = exPart,
                isBuyIn = false,
                reps = RepValue.Label("${sets ?: 3} × $repRange"),
                sets = sets,
                repRange = repRange,
                restSeconds = restSeconds,
                supersetGroup = superset,
                matchedExercise = match.exercise,
                confidence = match.confidence,
                suggestions = match.suggestions
            )
        }

        // Extract WOD reps/distance/calories/time from prefix or suffix
        var parsedReps: RepValue? = null
        var exQuery = work

        // Distance prefix: "400m Run", "50ft HS Walk"
        val distPrefix = Regex("^(\\d{1,4})\\s*(m|meter|meters|ft|feet|km)\\b\\s*(.+)$", RegexOption.IGNORE_CASE).find(exQuery)
        val timePrefix = Regex("^(\\d{1,3})\\s*(s|sec|secs|seconds?|min)\\b\\s*(.+)$", RegexOption.IGNORE_CASE).find(exQuery)
        val calPrefix = Regex("^(\\d{1,3})(?:\\s*/\\s*\\d{1,3})?\\s*(?:cal|cals|calories?)\\b\\s*(.+)$", RegexOption.IGNORE_CASE).find(exQuery)
        val countPrefix = Regex("^(\\d{1,3})(?:\\s*/\\s*\\d{1,3})?\\s*(?:reps?\\b|x\\b)?\\s*(.+)$", RegexOption.IGNORE_CASE).find(exQuery)

        when {
            distPrefix != null -> {
                val n = distPrefix.groupValues[1].toIntOrNull() ?: 200
                val unit = distPrefix.groupValues[2].lowercase()
                val label = when {
                    unit == "km" -> "${n * 1000}m"
                    unit.startsWith("ft") || unit.startsWith("feet") -> "${n}ft"
                    else -> "${n}m"
                }
                parsedReps = RepValue.Label(label)
                exQuery = distPrefix.groupValues[3].trim()
            }
            timePrefix != null -> {
                val n = timePrefix.groupValues[1].toIntOrNull() ?: 30
                val unit = timePrefix.groupValues[2].lowercase()
                val sec = if (unit.startsWith("min")) n * 60 else n
                parsedReps = RepValue.Label("${sec}s")
                exQuery = timePrefix.groupValues[3].trim()
            }
            calPrefix != null -> {
                val n = calPrefix.groupValues[1].toIntOrNull()?.coerceIn(1, 300) ?: 15
                parsedReps = RepValue.Count(n)
                exQuery = calPrefix.groupValues[2].trim()
            }
            countPrefix != null -> {
                val n = countPrefix.groupValues[1].toIntOrNull()?.coerceIn(1, 500) ?: 15
                parsedReps = RepValue.Count(n)
                exQuery = countPrefix.groupValues[2].trim()
            }
            else -> {
                // Check suffix reps: "Thrusters x 15" or "Row 20 cal" or "Run 400m"
                val suffixDist = Regex("^(.+?)\\s+(\\d{1,4})\\s*(m|ft)$", RegexOption.IGNORE_CASE).find(exQuery)
                val suffixCount = Regex("^(.+?)\\s*(?:x|\\-|–|:)?\\s*(\\d{1,3})\\s*(?:cal|cals|reps?)?$", RegexOption.IGNORE_CASE).find(exQuery)
                if (suffixDist != null) {
                    parsedReps = RepValue.Label("${suffixDist.groupValues[2]}${suffixDist.groupValues[3].lowercase()}")
                    exQuery = suffixDist.groupValues[1].trim()
                } else if (suffixCount != null) {
                    val n = suffixCount.groupValues[2].toIntOrNull()?.coerceIn(1, 500)
                    if (n != null) {
                        parsedReps = RepValue.Count(n)
                        exQuery = suffixCount.groupValues[1].trim()
                    }
                }
            }
        }

        // Handle trailing "cal" left on query e.g. "Row 15 cal"
        exQuery = exQuery
            .replace(Regex("^(?:of\\s+)", RegexOption.IGNORE_CASE), "")
            .trim(' ', '-', '–', ':', '@')

        val match = matchExercise(exQuery, allExercises)
        return ParsedMovementLine(
            id = id,
            rawText = rawChunk,
            normalizedQuery = exQuery,
            isBuyIn = isBuyIn,
            reps = parsedReps,
            matchedExercise = match.exercise,
            confidence = match.confidence,
            suggestions = match.suggestions
        )
    }

    internal data class MatchResult(
        val exercise: Exercise?,
        val confidence: ParseConfidence,
        val suggestions: List<Exercise>
    )

    internal fun matchExercise(query: String, allExercises: List<Exercise>): MatchResult {
        val cleaned = normalizeQuery(query)
        if (cleaned.isEmpty() || allExercises.isEmpty()) {
            return MatchResult(null, ParseConfidence.UNMATCHED, emptyList())
        }
        val queryTokens = cleaned.split(" ").filter { it.isNotEmpty() }.map { TOKEN_EXPANSIONS[it] ?: it }
        val expandedQuery = queryTokens.joinToString(" ")

        val scored = allExercises.map { ex ->
            val enNorm = normalizePlain(ex.name)
            val deNorm = normalizePlain(ex.name_de)
            val idNorm = ex.id.replace('_', ' ').lowercase()
            val bestScore = maxOf(
                scoreCandidate(expandedQuery, queryTokens, enNorm),
                if (deNorm.isNotEmpty()) scoreCandidate(expandedQuery, queryTokens, deNorm) else 0.0,
                scoreCandidate(expandedQuery, queryTokens, idNorm) * 0.96
            )
            ex to bestScore
        }.sortedWith(compareByDescending<Pair<Exercise, Double>> { it.second }.thenBy { it.first.name.length })

        val top = scored.firstOrNull()
        val suggestions = scored.filter { it.second >= 0.25 }.take(3).map { it.first }

        return when {
            top == null || top.second < 0.52 -> MatchResult(null, ParseConfidence.UNMATCHED, suggestions)
            top.second >= 0.84 -> MatchResult(top.first, ParseConfidence.EXACT, suggestions)
            else -> MatchResult(top.first, ParseConfidence.FUZZY, suggestions)
        }
    }

    private fun normalizeQuery(raw: String): String {
        var s = normalizePlain(raw)
        if (s.isEmpty()) return ""
        // Apply multi-word and exact alias expansions first
        for ((alias, canonical) in ALIAS_PHRASES) {
            if (s == alias) return canonical
            s = Regex("\\b${Regex.escape(alias)}\\b").replace(s, canonical)
        }
        return s.replace(Regex("\\s+"), " ").trim()
    }

    private fun normalizePlain(raw: String): String = raw
        .lowercase()
        .replace('ä', 'a')
        .replace('ö', 'o')
        .replace('ü', 'u')
        .replace('ß', 's')
        .replace('-', ' ')
        .replace('_', ' ')
        .replace(Regex("[^a-z0-9& ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun scoreCandidate(query: String, queryTokens: List<String>, target: String): Double {
        if (target.isEmpty() || query.isEmpty()) return 0.0
        if (query == target) return 1.0
        val targetTokens = target.split(" ").filter { it.isNotEmpty() }.map { TOKEN_EXPANSIONS[it] ?: it }
        val expandedTarget = targetTokens.joinToString(" ")
        if (query == expandedTarget) return 0.98

        // Exact token-set equality (order-insensitive, e.g., "barbell thruster" vs "thruster barbell")
        val qSet = queryTokens.toSet()
        val tSet = targetTokens.toSet()
        if (qSet == tSet) return 0.96

        // Containment boost (e.g., "thruster" in "barbell thruster", "pull up" in "strict pull up")
        val overlap = qSet.count { qt -> tSet.any { tt -> tt == qt || (qt.length >= 4 && (tt.startsWith(qt) || qt.startsWith(tt))) } }
        val recall = overlap.toDouble() / qSet.size.toDouble()
        val precision = overlap.toDouble() / tSet.size.toDouble()
        val f1 = if (recall + precision > 0.0) 2.0 * recall * precision / (recall + precision) else 0.0

        // Penalize equipment mismatch when query explicitly names an implement
        val explicitEquipTokens = setOf("barbell", "dumbbell", "kettlebell", "ring", "rings", "box", "band")
        val qEquip = qSet.intersect(explicitEquipTokens)
        val tEquip = tSet.intersect(explicitEquipTokens)
        val equipPenalty = if (qEquip.isNotEmpty() && tEquip.isNotEmpty() && qEquip.intersect(tEquip).isEmpty()) 0.28 else 0.0

        val substringBonus = when {
            expandedTarget.startsWith(query) -> 0.14
            expandedTarget.contains(query) -> 0.10
            query.contains(expandedTarget) && expandedTarget.length >= 4 -> 0.08
            else -> 0.0
        }

        val levSim = normalizedLevenshtein(query, expandedTarget)
        val blended = max(f1 * 0.88 + substringBonus, levSim * 0.82)
        return (blended - equipPenalty).coerceIn(0.0, 0.99)
    }

    private fun normalizedLevenshtein(a: String, b: String): Double {
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            for (j in prev.indices) prev[j] = curr[j]
        }
        return 1.0 - (prev[b.length].toDouble() / maxLen.toDouble())
    }

    private fun inferStrengthSplit(
        lines: List<ParsedMovementLine>,
        title: String?,
        defaultSplit: String
    ): String {
        val titleLower = title.orEmpty().lowercase()
        when {
            "upper" in titleLower -> return "Upper"
            "lower" in titleLower || "legs" in titleLower -> return "Lower"
            "push" in titleLower -> return "Push"
            "pull" in titleLower -> return "Pull"
            "full" in titleLower -> return "Full Body"
        }
        val patterns = lines.mapNotNull { it.matchedExercise?.pattern }.toSet()
        if (patterns.isEmpty()) return defaultSplit
        val hasLower = "Squat" in patterns || "Hinge" in patterns
        val hasUpper = "Push" in patterns || "Pull" in patterns
        return when {
            hasLower && hasUpper -> "Full Body"
            hasLower && !hasUpper -> "Lower"
            "Push" in patterns && "Pull" !in patterns -> "Push"
            "Pull" in patterns && "Push" !in patterns -> "Pull"
            hasUpper -> "Upper"
            else -> defaultSplit
        }
    }
}
