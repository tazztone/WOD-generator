package com.wodgen.ultimate.storage

import android.content.Context
import com.wodgen.ultimate.data.BackupPayload
import com.wodgen.ultimate.data.EquipmentProfile
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.StrengthConfig
import com.wodgen.ultimate.data.StrengthSessionCheckpoint
import com.wodgen.ultimate.data.TimerCheckpoint
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.StrengthGenerator
import com.wodgen.ultimate.engine.WorkoutGenerator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class WodStorage(context: Context) {
    private val prefs = context.getSharedPreferences("wod_gen_storage", Context.MODE_PRIVATE)
    var lastLoadError: Boolean = false
        private set
    private val compactJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    companion object {
        private const val KEY_CONFIG = "wod_config_v1"
        private const val KEY_HISTORY = "wod_history_v7"
        private const val KEY_SAVED = "wod_saved_v1"
        private const val KEY_PRS = "wod_lift_prs_v1"
        private const val KEY_TIMER = "wod_timer_v1"
        private const val KEY_STRENGTH_SESSION = "wod_strength_session_v1"
        private const val KEY_CUSTOM_WOD_DRAFT = "wod_custom_wod_draft_v1"
        private const val KEY_CUSTOM_STRENGTH_DRAFT = "wod_custom_strength_draft_v1"
        private const val KEY_GYM_PROFILES = "wod_gym_profiles_v1"
        private const val KEY_CUSTOM_EXERCISES = "wod_custom_exercises_v1"
        private const val KEY_LANG = "wod_lang"
        private const val KEY_UNIT = "wod_unit"
        private const val KEY_NOTIF_ASKED = "wod_notif_asked"
        const val MAX_SAVED_WORKOUTS = 50
        const val MAX_HISTORY = 2000
        const val HISTORY_WARN_AT = 1900
        const val MAX_PRS = 200
        const val MAX_GYM_PROFILES = 20
        const val MAX_CUSTOM_EXERCISES = 100
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024

        const val MAX_SCORE_LEN = 120
        const val MAX_NOTES_LEN = 1000
        const val MAX_TITLE_LEN = 60
        const val MAX_LIFT_NAME_LEN = 60
        const val MAX_PROFILE_NAME_LEN = 40
        const val MAX_EXERCISE_NAME_LEN = 60

        private val ALLOWED_MODES = setOf("WOD", "STRENGTH")
        private val ALLOWED_SPLITS = StrengthGenerator.SPLITS.toSet()
        private val ALLOWED_HISTORY_SPLITS = StrengthGenerator.SPLITS.toSet() + StrengthGenerator.LEGACY_SPLITS
        private val ALLOWED_GOALS = StrengthGenerator.GOALS.toSet()
        private val ALLOWED_STRENGTH_FOCUS = StrengthGenerator.FOCUS_AREAS.toSet()
        private val ALLOWED_DIFFICULTIES = setOf("Rx", "Scaled", "Beginner")
        private val ALLOWED_FOCUS = setOf("Balanced", "Cardio", "Strength", "Gymnastics", "Core")
        private val ALLOWED_TEMPLATES = setOf("Random", "AMRAP", "RFT", "EMOM", "Chipper", "Tabata", "Ladder", "Death By")
        private val ALLOWED_WARMUP_INTENSITY = setOf("Easy", "Moderate", "Hard")
        private val ALLOWED_INJURIES = setOf("Shoulders", "Knees", "Back")
        private val ALLOWED_PATTERNS = setOf("Squat", "Hinge", "Push", "Pull", "Core", "Cardio")
        private val ALLOWED_EQUIPMENT = setOf("Bodyweight", "Barbell", "Dumbbell", "Kettlebell", "PullupBar", "Rings", "Box", "JumpRope", "Machine")
        private val ALLOWED_INTENSITIES = setOf("Low", "Medium", "High", "VeryHigh")
        private val ALLOWED_ROLES = setOf("primary", "compound", "accessory", "isolation")
        private val ALLOWED_EX_MODES = setOf("wod", "strength")
        private val ALLOWED_LANGS = setOf("en", "de", "es", "fr", "pt")
        private val ALLOWED_UNITS = setOf("kg", "lbs")
        private val FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t', '\r', '\n')

        private val validationJson = Json { ignoreUnknownKeys = true }

        private val ALLOWED_WARMUP_DURATIONS = listOf(3, 5, 10)
        private val ALLOWED_CHECKPOINT_STATUS = setOf("work", "rest")

        fun sanitizeUnit(unit: String): String = unit.takeIf { it in ALLOWED_UNITS } ?: "kg"

        private fun snapToAllowed(value: Int, allowed: List<Int>): Int =
            allowed.minByOrNull { kotlin.math.abs(it - value) } ?: allowed.first()

        private fun snapDuration(minutes: Int): Int {
            val clamped = minutes.coerceIn(5, 120)
            return ((clamped + 2) / 5) * 5
        }

        private fun snapStrengthDuration(minutes: Int): Int {
            val clamped = minutes.coerceIn(20, 90)
            return ((clamped + 2) / 5) * 5
        }

        fun sanitizeStrengthConfig(sc: StrengthConfig): StrengthConfig {
            val (safeSplit, safeFocus) = StrengthGenerator.normalizeSplitAndFocus(sc.split, sc.focusArea)
            return sc.copy(
                split = safeSplit,
                goal = sc.goal.takeIf { it in ALLOWED_GOALS } ?: "Hypertrophy",
                focusArea = safeFocus,
                duration = snapStrengthDuration(sc.duration),
                numExercises = sc.numExercises.coerceIn(3, 8)
            )
        }

        fun sanitizeConfig(config: WorkoutConfig): WorkoutConfig = config.copy(
            mode = config.mode.takeIf { it in ALLOWED_MODES } ?: TrainingMode.WOD.id,
            duration = snapDuration(config.duration),
            numExercises = config.numExercises.coerceIn(2, 12),
            warmupDuration = snapToAllowed(config.warmupDuration, ALLOWED_WARMUP_DURATIONS),
            warmupIntensity = config.warmupIntensity.takeIf { it in ALLOWED_WARMUP_INTENSITY } ?: "Easy",
            difficulty = config.difficulty.takeIf { it in ALLOWED_DIFFICULTIES } ?: "Rx",
            focus = config.focus.takeIf { it in ALLOWED_FOCUS } ?: "Balanced",
            templateType = config.templateType.takeIf { it in ALLOWED_TEMPLATES } ?: "Random",
            avoid = config.avoid.filter { it in ALLOWED_INJURIES }.distinct(),
            volume = if (config.volume.isFinite()) config.volume.coerceIn(0f, 1f) else 0.7f,
            strengthConfig = sanitizeStrengthConfig(config.strengthConfig)
        )

        fun sanitizeTimerCheckpoint(cp: TimerCheckpoint): TimerCheckpoint? {
            if (cp.workoutId.isNullOrBlank() || cp.status !in ALLOWED_CHECKPOINT_STATUS) return null
            val safeWorkout = cp.workout?.let(::sanitizeWorkout)
            return cp.copy(
                workoutId = cp.workoutId.trim().take(80),
                timeLeft = cp.timeLeft.coerceIn(0, 86400),
                totalTime = cp.totalTime.coerceIn(0, 86400),
                currentRound = cp.currentRound.coerceIn(1, 500),
                roundTime = cp.roundTime.coerceIn(0, 86400),
                savedAt = maxOf(0L, cp.savedAt),
                workout = safeWorkout
            )
        }

        fun sanitizeStrengthCheckpoint(cp: StrengthSessionCheckpoint): StrengthSessionCheckpoint? {
            if (cp.state.isFinished || cp.state.exercises.isEmpty()) return null
            val safeWorkout = sanitizeWorkout(cp.workout)
            val safeSplit = cp.state.split.takeIf { it in ALLOWED_HISTORY_SPLITS } ?: "Full Body"
            val safeState = cp.state.copy(
                workoutId = cp.state.workoutId.trim().take(80),
                split = safeSplit,
                goal = cp.state.goal.takeIf { it in ALLOWED_GOALS } ?: "Hypertrophy",
                focusArea = cp.state.focusArea?.takeIf { it in ALLOWED_STRENGTH_FOCUS },
                unit = sanitizeUnit(cp.state.unit),
                elapsedSeconds = cp.state.elapsedSeconds.coerceIn(0, 86400),
                restSecondsLeft = cp.state.restSecondsLeft.coerceIn(0, 600),
                restTotalSeconds = cp.state.restTotalSeconds.coerceIn(0, 600),
                activeExerciseIndex = cp.state.activeExerciseIndex.coerceIn(0, (cp.state.exercises.size - 1).coerceAtLeast(0))
            )
            return cp.copy(
                workout = safeWorkout,
                state = safeState,
                savedAt = maxOf(0L, cp.savedAt)
            )
        }

        fun sanitizeHistoryEntry(entry: HistoryEntry): HistoryEntry {
            val safeMode = entry.mode.takeIf { it in ALLOWED_MODES } ?: TrainingMode.WOD.id
            val isStrength = safeMode == TrainingMode.STRENGTH.id
            val safeTemplate = if (isStrength) {
                entry.template.takeIf { it in ALLOWED_HISTORY_SPLITS } ?: entry.strengthSplit?.takeIf { it in ALLOWED_HISTORY_SPLITS } ?: "Full Body"
            } else {
                entry.template.takeIf { it in ALLOWED_TEMPLATES && it != "Random" } ?: "AMRAP"
            }
            val safeFocus = if (isStrength) {
                entry.focus.takeIf { it in ALLOWED_GOALS } ?: entry.strengthGoal?.takeIf { it in ALLOWED_GOALS } ?: "Hypertrophy"
            } else {
                entry.focus.takeIf { it in ALLOWED_FOCUS } ?: "Balanced"
            }
            return entry.copy(
                id = entry.id.trim().take(80),
                title = entry.title?.trim()?.take(MAX_TITLE_LEN)?.ifEmpty { null },
                mode = safeMode,
                template = safeTemplate,
                timeCap = entry.timeCap.coerceIn(1, 240),
                rounds = entry.rounds?.coerceIn(1, 500),
                difficulty = entry.difficulty.takeIf { it in ALLOWED_DIFFICULTIES } ?: "Rx",
                focus = safeFocus,
                strengthSplit = if (isStrength) (entry.strengthSplit?.takeIf { it in ALLOWED_HISTORY_SPLITS } ?: safeTemplate) else null,
                strengthGoal = if (isStrength) (entry.strengthGoal?.takeIf { it in ALLOWED_GOALS } ?: safeFocus) else null,
                strengthFocus = if (isStrength) entry.strengthFocus?.takeIf { it in ALLOWED_STRENGTH_FOCUS } else null,
                score = entry.score.trim().take(MAX_SCORE_LEN).ifEmpty { "Completed" },
                notes = entry.notes.trim().take(MAX_NOTES_LEN),
                timeTaken = entry.timeTaken.coerceIn(0, 86400),
                totalVolume = if (entry.totalVolume.isFinite()) entry.totalVolume.coerceIn(0.0, 10_000_000.0) else 0.0,
                unit = sanitizeUnit(entry.unit)
            )
        }

        fun sanitizeWorkout(workout: Workout): Workout {
            val safeMode = workout.mode.takeIf { it in ALLOWED_MODES } ?: TrainingMode.WOD.id
            val isStrength = safeMode == TrainingMode.STRENGTH.id
            val safeTemplate = if (isStrength) {
                workout.template.takeIf { it in ALLOWED_HISTORY_SPLITS } ?: workout.strengthSplit?.takeIf { it in ALLOWED_HISTORY_SPLITS } ?: "Full Body"
            } else {
                workout.template.takeIf { it in ALLOWED_TEMPLATES && it != "Random" } ?: "AMRAP"
            }
            val safeFocus = if (isStrength) {
                workout.focus.takeIf { it in ALLOWED_GOALS } ?: workout.strengthGoal?.takeIf { it in ALLOWED_GOALS } ?: "Hypertrophy"
            } else {
                workout.focus.takeIf { it in ALLOWED_FOCUS } ?: "Balanced"
            }
            return workout.copy(
                id = workout.id.trim().take(80),
                title = workout.title?.trim()?.take(MAX_TITLE_LEN)?.ifEmpty { null },
                mode = safeMode,
                template = safeTemplate,
                timeCap = workout.timeCap.coerceIn(1, 240),
                rounds = workout.rounds?.coerceIn(1, 500),
                difficulty = workout.difficulty.takeIf { it in ALLOWED_DIFFICULTIES } ?: "Rx",
                focus = safeFocus,
                strengthSplit = if (isStrength) (workout.strengthSplit?.takeIf { it in ALLOWED_HISTORY_SPLITS } ?: safeTemplate) else null,
                strengthGoal = if (isStrength) (workout.strengthGoal?.takeIf { it in ALLOWED_GOALS } ?: safeFocus) else null,
                strengthFocus = if (isStrength) workout.strengthFocus?.takeIf { it in ALLOWED_STRENGTH_FOCUS } else null
            )
        }

        fun sanitizeLiftPR(pr: LiftPR): LiftPR = pr.copy(
            id = pr.id.trim().take(80),
            lift = pr.lift.trim().take(MAX_LIFT_NAME_LEN).ifEmpty { "Back Squat" },
            weight = if (pr.weight.isFinite()) pr.weight.coerceIn(0.0, 5000.0) else 0.0,
            reps = pr.reps.coerceIn(1, 100),
            unit = pr.unit.takeIf { it in ALLOWED_UNITS } ?: "kg",
            estimated1RM = pr.estimated1RM.coerceIn(1, 15000)
        )

        fun sanitizeEquipmentProfile(profile: EquipmentProfile): EquipmentProfile {
            val safeId = profile.id.trim().take(60).ifEmpty { "gym-${UUID.randomUUID()}" }
            val safeName = profile.name.trim().take(MAX_PROFILE_NAME_LEN).ifEmpty { "My Gym" }
            return profile.copy(
                id = safeId,
                name = safeName,
                isBuiltIn = false
            )
        }

        fun sanitizeCustomExercise(ex: Exercise): Exercise {
            val rawId = ex.id.trim().take(60)
            val safeId = if (rawId.startsWith("custom_") && rawId.length > 7) {
                rawId
            } else {
                "custom_${UUID.randomUUID().toString().take(8)}"
            }
            val safeName = ex.name.trim().take(MAX_EXERCISE_NAME_LEN).ifEmpty { "Custom Movement" }
            val safePattern = ex.pattern.takeIf { it in ALLOWED_PATTERNS } ?: "Push"
            val safeEquip = ex.equipment.takeIf { it in ALLOWED_EQUIPMENT } ?: "Bodyweight"
            val safeIntensity = ex.intensity.takeIf { it in ALLOWED_INTENSITIES } ?: "Medium"
            val safeRole = ex.role.takeIf { it in ALLOWED_ROLES } ?: "compound"
            val safeModes = ex.modes.map { it.lowercase() }.filter { it in ALLOWED_EX_MODES }.distinct()
                .ifEmpty { listOf("wod", "strength") }
            val safeTags = ex.tags.map { it.trim().lowercase().take(24) }.filter { it.isNotEmpty() }.distinct().take(12)
            val safeMuscles = ex.muscles.map { it.trim().lowercase().take(24) }.filter { it.isNotEmpty() }.distinct().take(6)
                .ifEmpty { defaultMusclesForPattern(safePattern) }
            return ex.copy(
                id = safeId,
                name = safeName,
                name_de = ex.name_de.trim().take(MAX_EXERCISE_NAME_LEN),
                pattern = safePattern,
                equipment = safeEquip,
                intensity = safeIntensity,
                tags = safeTags,
                modes = safeModes,
                role = safeRole,
                muscles = safeMuscles,
                isCustom = true
            )
        }

        fun defaultMusclesForPattern(pattern: String): List<String> = when (pattern) {
            "Squat" -> listOf("quads", "glutes")
            "Hinge" -> listOf("hamstrings", "glutes", "lower_back")
            "Push" -> listOf("chest", "shoulders", "triceps")
            "Pull" -> listOf("lats", "upper_back", "biceps")
            "Core" -> listOf("core")
            else -> listOf("conditioning")
        }

        /**
         * Pure CSV cell escaping with formula-injection protection including leading whitespace/newlines.
         */
        fun escapeCsvCellStatic(value: String): String {
            var str = value
            val firstVisible = str.firstOrNull { !it.isWhitespace() && it != '\u200B' && it != '\uFEFF' }
            if (str.isNotEmpty() && (
                    str[0] in FORMULA_PREFIXES ||
                        str[0] == '\u200B' ||
                        str[0] == '\uFEFF' ||
                        (firstVisible != null && firstVisible in FORMULA_PREFIXES)
                    )
            ) {
                str = "'$str"
            }
            if (str.any { it == '"' || it == ',' || it == '\n' || it == '\r' }) {
                str = "\"${str.replace("\"", "\"\"")}\""
            }
            return str
        }

        /** Zero-allocation UTF-8 byte cap check; lone surrogates count as 1 byte to match JDK Charsets.UTF_8. */
        internal fun exceedsUtf8ByteLimit(s: String, maxBytes: Int): Boolean {
            var bytes = 0
            var i = 0
            while (i < s.length) {
                val c = s[i]
                bytes += when {
                    c.code < 0x80 -> 1
                    c.code < 0x800 -> 2
                    Character.isHighSurrogate(c) && i + 1 < s.length && Character.isLowSurrogate(s[i + 1]) -> {
                        i++
                        4
                    }
                    Character.isSurrogate(c) -> 1
                    else -> 3
                }
                if (bytes > maxBytes) return true
                i++
            }
            return false
        }

        /**
         * Strictly validates a backup JSON string: enforces byte cap, version 1..3,
         * field-level sanitization, ID deduplication, and at least one recognized non-empty section.
         */
        fun parseAndValidateBackup(raw: String): BackupPayload? {
            if (raw.isBlank() || raw.length > MAX_BACKUP_BYTES) return null
            if (exceedsUtf8ByteLimit(raw, MAX_BACKUP_BYTES)) return null
            val payload = runCatching { validationJson.decodeFromString<BackupPayload>(raw) }.getOrNull()
                ?: return null
            if (payload.version !in 1..3) return null
            val validHistory = payload.history
                .map(::sanitizeHistoryEntry)
                .filter { it.id.isNotEmpty() }
                .distinctBy { it.id }
                .take(MAX_HISTORY)
            val validSaved = payload.savedWorkouts
                .map(::sanitizeWorkout)
                .filter { it.id.isNotEmpty() && it.exercises.isNotEmpty() }
                .distinctBy { it.id }
                .take(MAX_SAVED_WORKOUTS)
            val validPrs = payload.liftPRs
                .filter { it.id.isNotBlank() && it.weight.isFinite() && it.weight > 0.0 && it.reps in 1..100 && it.estimated1RM > 0 }
                .map(::sanitizeLiftPR)
                .distinctBy { it.id }
                .take(MAX_PRS)
            val builtInIds = EquipmentProfile.builtInDefaults().map { it.id }.toSet()
            val validProfiles = payload.gymProfiles
                .filter { !it.isBuiltIn && it.id !in builtInIds && it.name.isNotBlank() }
                .map(::sanitizeEquipmentProfile)
                .distinctBy { it.id }
                .take(MAX_GYM_PROFILES)
            val validCustomExercises = payload.customExercises
                .filter { it.name.isNotBlank() }
                .map(::sanitizeCustomExercise)
                .distinctBy { it.id }
                .take(MAX_CUSTOM_EXERCISES)
            val hasData = payload.config != null ||
                validHistory.isNotEmpty() ||
                validSaved.isNotEmpty() ||
                validPrs.isNotEmpty() ||
                validProfiles.isNotEmpty() ||
                validCustomExercises.isNotEmpty()
            if (!hasData) return null
            return payload.copy(
                config = payload.config?.let(::sanitizeConfig),
                history = validHistory,
                savedWorkouts = validSaved,
                liftPRs = validPrs,
                gymProfiles = validProfiles,
                customExercises = validCustomExercises
            )
        }
    }

    fun loadConfig(): WorkoutConfig {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return WorkoutConfig()
        return runCatching { sanitizeConfig(compactJson.decodeFromString<WorkoutConfig>(raw)) }
            .onFailure { lastLoadError = true }
            .getOrDefault(WorkoutConfig())
    }

    fun saveConfig(config: WorkoutConfig) {
        prefs.edit().putString(KEY_CONFIG, compactJson.encodeToString(sanitizeConfig(config))).apply()
    }

    fun loadLanguage(): String = prefs.getString(KEY_LANG, "en")?.takeIf { it in ALLOWED_LANGS } ?: "en"
    fun saveLanguage(lang: String) {
        val safe = lang.takeIf { it in ALLOWED_LANGS } ?: "en"
        prefs.edit().putString(KEY_LANG, safe).apply()
    }

    fun loadUnit(): String = prefs.getString(KEY_UNIT, "kg")?.takeIf { it in ALLOWED_UNITS } ?: "kg"
    fun saveUnit(unit: String) {
        val safe = unit.takeIf { it in ALLOWED_UNITS } ?: "kg"
        prefs.edit().putString(KEY_UNIT, safe).apply()
    }

    fun hasAskedNotifications(): Boolean = prefs.getBoolean(KEY_NOTIF_ASKED, false)
    fun markNotificationsAsked() {
        prefs.edit().putBoolean(KEY_NOTIF_ASKED, true).apply()
    }

    fun loadHistory(): List<HistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { compactJson.decodeFromString<List<HistoryEntry>>(raw).map(::sanitizeHistoryEntry) }
            .onFailure { lastLoadError = true }
            .getOrDefault(emptyList())
    }

    fun saveHistoryList(list: List<HistoryEntry>) {
        prefs.edit().putString(KEY_HISTORY, compactJson.encodeToString(list.map(::sanitizeHistoryEntry).take(MAX_HISTORY))).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    fun loadSavedWorkouts(): List<Workout> {
        val raw = prefs.getString(KEY_SAVED, null) ?: return emptyList()
        return runCatching { compactJson.decodeFromString<List<Workout>>(raw).map(::sanitizeWorkout) }
            .onFailure { lastLoadError = true }
            .getOrDefault(emptyList())
    }

    fun saveSavedWorkouts(list: List<Workout>) {
        prefs.edit().putString(KEY_SAVED, compactJson.encodeToString(list.map(::sanitizeWorkout).take(MAX_SAVED_WORKOUTS))).apply()
    }

    fun loadLiftPRs(): List<LiftPR> {
        val raw = prefs.getString(KEY_PRS, null) ?: return emptyList()
        return runCatching { compactJson.decodeFromString<List<LiftPR>>(raw).map(::sanitizeLiftPR) }
            .onFailure { lastLoadError = true }
            .getOrDefault(emptyList())
    }

    fun saveLiftPRs(list: List<LiftPR>) {
        prefs.edit().putString(KEY_PRS, compactJson.encodeToString(list.map(::sanitizeLiftPR).take(MAX_PRS))).apply()
    }

    fun loadTimerCheckpoint(): TimerCheckpoint? {
        val raw = prefs.getString(KEY_TIMER, null) ?: return null
        val cp = runCatching { compactJson.decodeFromString<TimerCheckpoint>(raw) }.getOrNull() ?: return null
        return sanitizeTimerCheckpoint(cp)
    }

    fun saveTimerCheckpoint(cp: TimerCheckpoint) {
        prefs.edit().putString(KEY_TIMER, compactJson.encodeToString(cp)).apply()
    }

    fun clearTimerCheckpoint() {
        prefs.edit().remove(KEY_TIMER).apply()
    }

    fun loadStrengthSessionCheckpoint(): StrengthSessionCheckpoint? {
        val raw = prefs.getString(KEY_STRENGTH_SESSION, null) ?: return null
        val cp = runCatching { compactJson.decodeFromString<StrengthSessionCheckpoint>(raw) }.getOrNull() ?: return null
        return sanitizeStrengthCheckpoint(cp)
    }

    fun saveStrengthSessionCheckpoint(cp: StrengthSessionCheckpoint) {
        prefs.edit().putString(KEY_STRENGTH_SESSION, compactJson.encodeToString(cp)).apply()
    }

    fun clearStrengthSessionCheckpoint() {
        prefs.edit().remove(KEY_STRENGTH_SESSION).apply()
    }

    fun loadCustomDraft(mode: TrainingMode): Workout? {
        val key = if (mode == TrainingMode.STRENGTH) KEY_CUSTOM_STRENGTH_DRAFT else KEY_CUSTOM_WOD_DRAFT
        val raw = prefs.getString(key, null) ?: return null
        return runCatching { sanitizeWorkout(compactJson.decodeFromString<Workout>(raw)) }.getOrNull()
    }

    fun saveCustomDraft(mode: TrainingMode, workout: Workout) {
        val key = if (mode == TrainingMode.STRENGTH) KEY_CUSTOM_STRENGTH_DRAFT else KEY_CUSTOM_WOD_DRAFT
        prefs.edit().putString(key, compactJson.encodeToString(sanitizeWorkout(workout))).apply()
    }

    fun clearCustomDraft(mode: TrainingMode) {
        val key = if (mode == TrainingMode.STRENGTH) KEY_CUSTOM_STRENGTH_DRAFT else KEY_CUSTOM_WOD_DRAFT
        prefs.edit().remove(key).apply()
    }

    fun loadCustomGymProfiles(): List<EquipmentProfile> {
        val raw = prefs.getString(KEY_GYM_PROFILES, null) ?: return emptyList()
        val builtInIds = EquipmentProfile.builtInDefaults().map { it.id }.toSet()
        return runCatching {
            compactJson.decodeFromString<List<EquipmentProfile>>(raw)
                .filter { !it.isBuiltIn && it.id !in builtInIds }
                .map(::sanitizeEquipmentProfile)
                .distinctBy { it.id }
                .take(MAX_GYM_PROFILES)
        }.onFailure { lastLoadError = true }.getOrDefault(emptyList())
    }

    fun loadAllGymProfiles(): List<EquipmentProfile> =
        EquipmentProfile.builtInDefaults() + loadCustomGymProfiles()

    fun saveCustomGymProfiles(list: List<EquipmentProfile>) {
        val builtInIds = EquipmentProfile.builtInDefaults().map { it.id }.toSet()
        val cleaned = list
            .filter { !it.isBuiltIn && it.id !in builtInIds }
            .map(::sanitizeEquipmentProfile)
            .distinctBy { it.id }
            .take(MAX_GYM_PROFILES)
        prefs.edit().putString(KEY_GYM_PROFILES, compactJson.encodeToString(cleaned)).apply()
    }

    fun loadCustomExercises(): List<Exercise> {
        val raw = prefs.getString(KEY_CUSTOM_EXERCISES, null) ?: return emptyList()
        return runCatching {
            compactJson.decodeFromString<List<Exercise>>(raw)
                .map(::sanitizeCustomExercise)
                .distinctBy { it.id }
                .take(MAX_CUSTOM_EXERCISES)
        }.onFailure { lastLoadError = true }.getOrDefault(emptyList())
    }

    fun saveCustomExercises(list: List<Exercise>) {
        val cleaned = list
            .map(::sanitizeCustomExercise)
            .distinctBy { it.id }
            .take(MAX_CUSTOM_EXERCISES)
        prefs.edit().putString(KEY_CUSTOM_EXERCISES, compactJson.encodeToString(cleaned)).apply()
    }

    fun exportBackupJson(
        config: WorkoutConfig = loadConfig(),
        history: List<HistoryEntry> = loadHistory(),
        savedWorkouts: List<Workout> = loadSavedWorkouts(),
        liftPRs: List<LiftPR> = loadLiftPRs(),
        gymProfiles: List<EquipmentProfile> = loadCustomGymProfiles(),
        customExercises: List<Exercise> = loadCustomExercises()
    ): String {
        val builtInIds = EquipmentProfile.builtInDefaults().map { it.id }.toSet()
        val payload = BackupPayload(
            version = 3,
            timestamp = WorkoutGenerator.nowIso(),
            config = config,
            history = history,
            savedWorkouts = savedWorkouts,
            liftPRs = liftPRs,
            gymProfiles = gymProfiles.filter { !it.isBuiltIn && it.id !in builtInIds },
            customExercises = customExercises.map(::sanitizeCustomExercise)
        )
        return compactJson.encodeToString(payload)
    }

    fun importBackupJson(raw: String, replaceExisting: Boolean = false): Boolean {
        val payload = parseAndValidateBackup(raw) ?: return false
        val editor = prefs.edit()
        if (payload.config != null) {
            editor.putString(KEY_CONFIG, compactJson.encodeToString(sanitizeConfig(payload.config)))
        }
        if (replaceExisting || payload.history.isNotEmpty()) {
            editor.putString(KEY_HISTORY, compactJson.encodeToString(payload.history.map(::sanitizeHistoryEntry).take(MAX_HISTORY)))
        }
        if (replaceExisting || payload.savedWorkouts.isNotEmpty()) {
            editor.putString(KEY_SAVED, compactJson.encodeToString(payload.savedWorkouts.map(::sanitizeWorkout).take(MAX_SAVED_WORKOUTS)))
        }
        if (replaceExisting || payload.liftPRs.isNotEmpty()) {
            editor.putString(KEY_PRS, compactJson.encodeToString(payload.liftPRs.map(::sanitizeLiftPR).take(MAX_PRS)))
        }
        if (replaceExisting || payload.gymProfiles.isNotEmpty()) {
            editor.putString(KEY_GYM_PROFILES, compactJson.encodeToString(payload.gymProfiles.take(MAX_GYM_PROFILES)))
        }
        if (replaceExisting || payload.customExercises.isNotEmpty()) {
            editor.putString(KEY_CUSTOM_EXERCISES, compactJson.encodeToString(payload.customExercises.take(MAX_CUSTOM_EXERCISES)))
        }
        editor.apply()
        return true
    }

    fun escapeCsvCell(value: String): String = escapeCsvCellStatic(value)

    fun exportHistoryCsv(history: List<HistoryEntry>, lang: String): String {
        val header = "Date,Mode,Template,Score,PR,TimeTakenSec,TimeCapMin,Rounds,Partner,Volume,Exercises,Notes"
        val rows = history.map { entry ->
            val exercises = entry.exercises.joinToString(" | ") { we ->
                "${ScalingEngine.formatReps(we.reps, we.exercise)} ${EngineUtils.getExerciseName(we.exercise, lang)}"
            }
            val volumeCell = if (entry.totalVolume > 0.0) {
                "${entry.totalVolume.toInt()} ${entry.unit}"
            } else {
                ""
            }
            listOf(
                entry.date.ifEmpty { entry.timestamp },
                entry.mode,
                entry.template,
                entry.score,
                if (entry.isPR) "Yes" else "No",
                entry.timeTaken.toString(),
                entry.timeCap.toString(),
                entry.rounds?.toString().orEmpty(),
                if (entry.isPartner) "Yes" else "No",
                volumeCell,
                exercises,
                entry.notes
            ).joinToString(",") { escapeCsvCell(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }
}
