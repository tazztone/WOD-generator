package com.wodgen.ultimate.storage

import android.content.Context
import com.wodgen.ultimate.data.BackupPayload
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.TimerCheckpoint
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.WorkoutGenerator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class WodStorage(context: Context) {
    private val prefs = context.getSharedPreferences("wod_gen_storage", Context.MODE_PRIVATE)
    var lastLoadError: Boolean = false
        private set
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }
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
        private const val KEY_LANG = "wod_lang"
        private const val KEY_UNIT = "wod_unit"
        private const val KEY_NOTIF_ASKED = "wod_notif_asked"
        const val MAX_SAVED_WORKOUTS = 50
        const val MAX_HISTORY = 2000
        const val HISTORY_WARN_AT = 1900
        const val MAX_PRS = 200
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024

        const val MAX_SCORE_LEN = 120
        const val MAX_NOTES_LEN = 1000
        const val MAX_TITLE_LEN = 60
        const val MAX_LIFT_NAME_LEN = 60

        private val ALLOWED_DIFFICULTIES = setOf("Rx", "Scaled", "Beginner")
        private val ALLOWED_FOCUS = setOf("Balanced", "Cardio", "Strength", "Gymnastics", "Core")
        private val ALLOWED_TEMPLATES = setOf("Random", "AMRAP", "RFT", "EMOM", "Chipper", "Tabata", "Ladder", "Death By")
        private val ALLOWED_WARMUP_INTENSITY = setOf("Easy", "Moderate", "Hard")
        private val ALLOWED_INJURIES = setOf("Shoulders", "Knees", "Back")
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

        fun sanitizeConfig(config: WorkoutConfig): WorkoutConfig = config.copy(
            duration = snapDuration(config.duration),
            numExercises = config.numExercises.coerceIn(2, 12),
            warmupDuration = snapToAllowed(config.warmupDuration, ALLOWED_WARMUP_DURATIONS),
            warmupIntensity = config.warmupIntensity.takeIf { it in ALLOWED_WARMUP_INTENSITY } ?: "Easy",
            difficulty = config.difficulty.takeIf { it in ALLOWED_DIFFICULTIES } ?: "Rx",
            focus = config.focus.takeIf { it in ALLOWED_FOCUS } ?: "Balanced",
            templateType = config.templateType.takeIf { it in ALLOWED_TEMPLATES } ?: "Random",
            avoid = config.avoid.filter { it in ALLOWED_INJURIES }.distinct(),
            volume = if (config.volume.isFinite()) config.volume.coerceIn(0f, 1f) else 0.7f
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

        fun sanitizeHistoryEntry(entry: HistoryEntry): HistoryEntry = entry.copy(
            id = entry.id.trim().take(80),
            title = entry.title?.trim()?.take(MAX_TITLE_LEN)?.ifEmpty { null },
            template = entry.template.takeIf { it in ALLOWED_TEMPLATES && it != "Random" } ?: "AMRAP",
            timeCap = entry.timeCap.coerceIn(1, 240),
            rounds = entry.rounds?.coerceIn(1, 500),
            difficulty = entry.difficulty.takeIf { it in ALLOWED_DIFFICULTIES } ?: "Rx",
            focus = entry.focus.takeIf { it in ALLOWED_FOCUS } ?: "Balanced",
            score = entry.score.trim().take(MAX_SCORE_LEN).ifEmpty { "Completed" },
            notes = entry.notes.trim().take(MAX_NOTES_LEN),
            timeTaken = entry.timeTaken.coerceIn(0, 86400)
        )

        fun sanitizeWorkout(workout: Workout): Workout = workout.copy(
            id = workout.id.trim().take(80),
            title = workout.title?.trim()?.take(MAX_TITLE_LEN)?.ifEmpty { null },
            template = workout.template.takeIf { it in ALLOWED_TEMPLATES && it != "Random" } ?: "AMRAP",
            timeCap = workout.timeCap.coerceIn(1, 240),
            rounds = workout.rounds?.coerceIn(1, 500),
            difficulty = workout.difficulty.takeIf { it in ALLOWED_DIFFICULTIES } ?: "Rx",
            focus = workout.focus.takeIf { it in ALLOWED_FOCUS } ?: "Balanced"
        )

        fun sanitizeLiftPR(pr: LiftPR): LiftPR = pr.copy(
            id = pr.id.trim().take(80),
            lift = pr.lift.trim().take(MAX_LIFT_NAME_LEN).ifEmpty { "Back Squat" },
            weight = if (pr.weight.isFinite()) pr.weight.coerceIn(0.0, 5000.0) else 0.0,
            reps = pr.reps.coerceIn(1, 100),
            unit = pr.unit.takeIf { it in ALLOWED_UNITS } ?: "kg",
            estimated1RM = pr.estimated1RM.coerceIn(1, 15000)
        )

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

        /**
         * Strictly validates a backup JSON string: enforces byte cap, version 1..2,
         * field-level sanitization, ID deduplication, and at least one recognized non-empty section.
         */
        fun parseAndValidateBackup(raw: String): BackupPayload? {
            if (raw.isBlank() || raw.length > MAX_BACKUP_BYTES) return null
            if (raw.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) return null
            val payload = runCatching { validationJson.decodeFromString<BackupPayload>(raw) }.getOrNull()
                ?: return null
            if (payload.version !in 1..2) return null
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
            val hasData = payload.config != null ||
                validHistory.isNotEmpty() ||
                validSaved.isNotEmpty() ||
                validPrs.isNotEmpty()
            if (!hasData) return null
            return payload.copy(
                config = payload.config?.let(::sanitizeConfig),
                history = validHistory,
                savedWorkouts = validSaved,
                liftPRs = validPrs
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

    fun addHistoryEntry(entry: HistoryEntry): List<HistoryEntry> {
        val now = WorkoutGenerator.nowIso()
        val stamped = entry.copy(
            id = "log-${UUID.randomUUID()}",
            date = now,
            timestamp = now
        )
        val updated = (listOf(stamped) + loadHistory()).take(MAX_HISTORY)
        saveHistoryList(updated)
        return updated
    }

    fun updateHistoryEntry(id: String, score: String, notes: String, isPR: Boolean): List<HistoryEntry> {
        val safeScore = score.trim().take(MAX_SCORE_LEN).ifEmpty { "Completed" }
        val safeNotes = notes.trim().take(MAX_NOTES_LEN)
        val updated = loadHistory().map {
            if (it.id == id) it.copy(score = safeScore, notes = safeNotes, isPR = isPR) else it
        }
        saveHistoryList(updated)
        return updated
    }

    fun deleteHistoryEntry(id: String): List<HistoryEntry> {
        val updated = loadHistory().filterNot { it.id == id }
        saveHistoryList(updated)
        return updated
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

    fun exportBackupJson(): String {
        val payload = BackupPayload(
            version = 2,
            timestamp = WorkoutGenerator.nowIso(),
            config = loadConfig(),
            history = loadHistory(),
            savedWorkouts = loadSavedWorkouts(),
            liftPRs = loadLiftPRs()
        )
        return json.encodeToString(payload)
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
        editor.apply()
        return true
    }

    fun escapeCsvCell(value: String): String = escapeCsvCellStatic(value)

    fun exportHistoryCsv(history: List<HistoryEntry>, lang: String): String {
        val header = "Date,Template,Score,PR,TimeTakenSec,TimeCapMin,Rounds,Partner,Exercises,Notes"
        val rows = history.map { entry ->
            val exercises = entry.exercises.joinToString(" | ") { we ->
                "${ScalingEngine.formatReps(we.reps, we.exercise)} ${EngineUtils.getExerciseName(we.exercise, lang)}"
            }
            listOf(
                entry.date.ifEmpty { entry.timestamp },
                entry.template,
                entry.score,
                if (entry.isPR) "Yes" else "No",
                entry.timeTaken.toString(),
                entry.timeCap.toString(),
                entry.rounds?.toString().orEmpty(),
                if (entry.isPartner) "Yes" else "No",
                exercises,
                entry.notes
            ).joinToString(",") { escapeCsvCell(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }
}
