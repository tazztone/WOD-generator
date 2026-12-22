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
        const val MAX_SAVED_WORKOUTS = 50
        const val MAX_HISTORY = 200
        const val MAX_PRS = 200
        const val MAX_BACKUP_BYTES = 5 * 1024 * 1024

        private val validationJson = Json { ignoreUnknownKeys = true }

        fun sanitizeConfig(config: WorkoutConfig): WorkoutConfig = config.copy(
            duration = config.duration.coerceIn(5, 120),
            numExercises = config.numExercises.coerceIn(2, 12),
            warmupDuration = config.warmupDuration.coerceIn(3, 10),
            volume = if (config.volume.isFinite()) config.volume.coerceIn(0f, 1f) else 0.7f
        )

        /**
         * Strictly validates a backup JSON string: enforces byte cap, version 1..2,
         * and at least one recognized non-empty data section (rejects empty `{}`).
         */
        fun parseAndValidateBackup(raw: String): BackupPayload? {
            if (raw.isBlank() || raw.length > MAX_BACKUP_BYTES) return null
            if (raw.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) return null
            val payload = runCatching { validationJson.decodeFromString<BackupPayload>(raw) }.getOrNull()
                ?: return null
            if (payload.version !in 1..2) return null
            val validHistory = payload.history.filter { it.id.isNotEmpty() }.take(MAX_HISTORY)
            val validSaved = payload.savedWorkouts.filter { it.id.isNotEmpty() }.take(MAX_SAVED_WORKOUTS)
            val validPrs = payload.liftPRs.filter { it.id.isNotEmpty() && it.estimated1RM > 0 }.take(MAX_PRS)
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
        return runCatching { compactJson.decodeFromString<WorkoutConfig>(raw) }
            .getOrDefault(WorkoutConfig())
    }

    fun saveConfig(config: WorkoutConfig) {
        prefs.edit().putString(KEY_CONFIG, compactJson.encodeToString(config)).apply()
    }

    fun loadLanguage(): String = prefs.getString(KEY_LANG, "en") ?: "en"
    fun saveLanguage(lang: String) {
        prefs.edit().putString(KEY_LANG, lang).apply()
    }

    fun loadUnit(): String = prefs.getString(KEY_UNIT, "kg") ?: "kg"
    fun saveUnit(unit: String) {
        prefs.edit().putString(KEY_UNIT, unit).apply()
    }

    fun loadHistory(): List<HistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { compactJson.decodeFromString<List<HistoryEntry>>(raw) }
            .getOrDefault(emptyList())
    }

    fun saveHistoryList(list: List<HistoryEntry>) {
        prefs.edit().putString(KEY_HISTORY, compactJson.encodeToString(list.take(MAX_HISTORY))).apply()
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
        val updated = loadHistory().map {
            if (it.id == id) it.copy(score = score, notes = notes, isPR = isPR) else it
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
        return runCatching { compactJson.decodeFromString<List<Workout>>(raw) }
            .getOrDefault(emptyList())
    }

    fun saveSavedWorkouts(list: List<Workout>) {
        prefs.edit().putString(KEY_SAVED, compactJson.encodeToString(list.take(MAX_SAVED_WORKOUTS))).apply()
    }

    fun loadLiftPRs(): List<LiftPR> {
        val raw = prefs.getString(KEY_PRS, null) ?: return emptyList()
        return runCatching { compactJson.decodeFromString<List<LiftPR>>(raw) }
            .getOrDefault(emptyList())
    }

    fun saveLiftPRs(list: List<LiftPR>) {
        prefs.edit().putString(KEY_PRS, compactJson.encodeToString(list.take(MAX_PRS))).apply()
    }

    fun loadTimerCheckpoint(): TimerCheckpoint? {
        val raw = prefs.getString(KEY_TIMER, null) ?: return null
        val cp = runCatching { compactJson.decodeFromString<TimerCheckpoint>(raw) }.getOrNull() ?: return null
        if (cp.workoutId.isNullOrEmpty() || cp.status == "finished" || cp.status == "pre") return null
        return cp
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

    fun importBackupJson(raw: String): Boolean {
        val payload = parseAndValidateBackup(raw) ?: return false
        if (payload.config != null) saveConfig(payload.config)
        if (payload.history.isNotEmpty()) saveHistoryList(payload.history)
        if (payload.savedWorkouts.isNotEmpty()) saveSavedWorkouts(payload.savedWorkouts)
        if (payload.liftPRs.isNotEmpty()) saveLiftPRs(payload.liftPRs)
        return true
    }

    fun escapeCsvCell(value: String): String {
        var str = value
        if (str.isNotEmpty() && str[0] in listOf('=', '+', '-', '@', '\t', '\r')) {
            str = "'$str"
        }
        if (str.any { it == '"' || it == ',' || it == '\n' || it == '\r' }) {
            str = "\"${str.replace("\"", "\"\"")}\""
        }
        return str
    }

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
