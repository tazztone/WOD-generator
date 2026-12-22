package com.wodgen.ultimate.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wodgen.ultimate.audio.AudioCoach
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.ExerciseRepository
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesExtras
import com.wodgen.ultimate.data.TimerCheckpoint
import com.wodgen.ultimate.data.TimerEvent
import com.wodgen.ultimate.data.TimerState
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.TimerEngine
import com.wodgen.ultimate.engine.WorkoutGenerator
import com.wodgen.ultimate.storage.WodStorage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed class Screen {
    data object Config : Screen()
    data object Preview : Screen()
    data object ActiveTimer : Screen()
    data object History : Screen()
    data object Calculator : Screen()
}

data class ResumeCandidate(
    val checkpoint: TimerCheckpoint,
    val workout: Workout
)

data class WodUiState(
    val screen: Screen = Screen.Config,
    val lang: String = "en",
    val unit: String = "kg",
    val config: WorkoutConfig = WorkoutConfig(),
    val workout: Workout? = null,
    val history: List<HistoryEntry> = emptyList(),
    val savedWorkouts: List<Workout> = emptyList(),
    val liftPRs: List<LiftPR> = emptyList(),
    val timerState: TimerState = TimerState(),
    val phaseDuration: Int = 10,
    val notice: String? = null,
    val infoDialogText: String? = null,
    val prefsOpen: Boolean = false,
    val resumeCandidate: ResumeCandidate? = null,
    val validExercisesCount: Int = 0
)

class WodViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = WodStorage(application)
    private val audioCoach = AudioCoach(application)
    private val exercises: List<Exercise> = ExerciseRepository.loadExercises(application)
    private val exerciseMap: Map<String, Exercise> = ExerciseRepository.getExerciseMap(application)
    private val injuryMap: Map<String, List<String>> = ExerciseRepository.loadInjuryMap(application)

    private var timerEngine: TimerEngine? = null
    private var timerJob: Job? = null
    private var noticeJob: Job? = null
    private var lastCheckpointRound: Int = 1
    private var lastCheckpointStatus: String = "pre"
    private var lastCheckpointPaused: Boolean = false
    private var lastPeriodicSaveMs: Long = 0L

    private val _uiState = MutableStateFlow(WodUiState())
    val uiState: StateFlow<WodUiState> = _uiState.asStateFlow()

    init {
        val cfg = storage.loadConfig()
        val lang = storage.loadLanguage()
        val unit = storage.loadUnit()
        val history = storage.loadHistory()
        val saved = storage.loadSavedWorkouts()
        val prs = storage.loadLiftPRs()
        audioCoach.volume = cfg.volume

        _uiState.value = WodUiState(
            screen = Screen.Config,
            lang = lang,
            unit = unit,
            config = cfg,
            history = history,
            savedWorkouts = saved,
            liftPRs = prs,
            resumeCandidate = findResumeCandidate(saved),
            validExercisesCount = countValidExercises(cfg)
        )
    }

    private fun countValidExercises(cfg: WorkoutConfig): Int {
        val forbidden = EngineUtils.buildForbiddenTags(cfg.avoid, injuryMap)
        return exercises.count { EngineUtils.isExerciseValid(it, cfg, forbidden) }
    }

    private fun findResumeCandidate(saved: List<Workout>): ResumeCandidate? {
        val cp = storage.loadTimerCheckpoint() ?: return null
        val match = cp.workout ?: saved.find { it.id == cp.workoutId } ?: return null
        return ResumeCandidate(cp, match)
    }

    fun allExercises(): List<Exercise> = exercises

    fun validExercisesForCurrentConfig(difficulty: String = _uiState.value.config.difficulty): List<Exercise> {
        val cfg = _uiState.value.config.copy(difficulty = difficulty)
        val forbidden = EngineUtils.buildForbiddenTags(cfg.avoid, injuryMap)
        return exercises.filter { EngineUtils.isExerciseValid(it, cfg, forbidden) }
    }

    fun resolveExercise(ex: Exercise, difficulty: String): Exercise =
        ScalingEngine.resolveExercise(ex, difficulty, exerciseMap)

    fun isExerciseValidForConfig(ex: Exercise, cfg: WorkoutConfig): Boolean {
        val forbidden = EngineUtils.buildForbiddenTags(cfg.avoid, injuryMap)
        return EngineUtils.isExerciseValid(ex, cfg, forbidden)
    }

    fun navigate(screen: Screen) {
        if (screen != Screen.ActiveTimer) {
            stopTimerLoop()
            audioCoach.clearSpeechQueue()
        }
        _uiState.update {
            it.copy(
                screen = screen,
                resumeCandidate = if (screen == Screen.Config) findResumeCandidate(it.savedWorkouts) else it.resumeCandidate
            )
        }
    }

    fun setPrefsOpen(open: Boolean) {
        _uiState.update { it.copy(prefsOpen = open) }
    }

    fun showInfo(text: String) {
        _uiState.update { it.copy(infoDialogText = text) }
    }

    fun clearInfo() {
        _uiState.update { it.copy(infoDialogText = null) }
    }

    fun showNotice(message: String) {
        _uiState.update { it.copy(notice = message) }
        noticeJob?.cancel()
        noticeJob = viewModelScope.launch {
            delay(3500L)
            _uiState.update { it.copy(notice = null) }
        }
    }

    fun clearNotice() {
        noticeJob?.cancel()
        _uiState.update { it.copy(notice = null) }
    }

    fun setLang(lang: String) {
        storage.saveLanguage(lang)
        _uiState.update { it.copy(lang = lang) }
    }

    fun setUnit(unit: String) {
        storage.saveUnit(unit)
        _uiState.update { it.copy(unit = unit) }
    }

    fun updateConfig(transform: (WorkoutConfig) -> WorkoutConfig) {
        _uiState.update { current ->
            val next = transform(current.config)
            storage.saveConfig(next)
            audioCoach.volume = next.volume
            timerEngine?.audioSettings = next.audioSettings
            current.copy(
                config = next,
                validExercisesCount = countValidExercises(next)
            )
        }
    }

    fun resetConfig() {
        updateConfig { WorkoutConfig() }
    }

    fun generateWorkout() {
        val cfg = _uiState.value.config
        if (countValidExercises(cfg) == 0) return
        val generated = WorkoutGenerator.generateWorkout(cfg, exercises, injuryMap)
        _uiState.update { it.copy(workout = generated, screen = Screen.Preview) }
    }

    fun clearWorkoutToConfig() {
        stopTimerLoop()
        audioCoach.clearSpeechQueue()
        _uiState.update {
            it.copy(
                workout = null,
                screen = Screen.Config,
                resumeCandidate = findResumeCandidate(it.savedWorkouts)
            )
        }
    }

    fun previewWorkout(workout: Workout) {
        _uiState.update { it.copy(workout = workout, screen = Screen.Preview) }
    }

    fun swapExercise(index: Int, newExerciseId: String) {
        val state = _uiState.value
        val current = state.workout ?: return
        val updated = WorkoutGenerator.swapExercise(
            workout = current,
            index = index,
            newExerciseId = newExerciseId,
            config = state.config,
            exerciseMap = exerciseMap,
            injuryMap = injuryMap
        )
        _uiState.update { it.copy(workout = updated) }
    }

    fun startWorkout(workout: Workout) {
        val cfg = _uiState.value.config
        val savedCp = storage.loadTimerCheckpoint()
        val engine = if (savedCp != null && savedCp.workoutId == workout.id) {
            TimerEngine.restore(savedCp, workout, cfg.audioSettings, System.currentTimeMillis())
        } else {
            TimerEngine(workout, cfg.audioSettings, TimerState(), System.currentTimeMillis())
        }
        timerEngine = engine
        lastCheckpointRound = engine.state.currentRound
        lastCheckpointStatus = engine.state.status
        lastCheckpointPaused = engine.state.isPaused
        lastPeriodicSaveMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                workout = workout,
                screen = Screen.ActiveTimer,
                timerState = engine.state,
                phaseDuration = engine.getPhaseDuration(),
                resumeCandidate = null
            )
        }
        startTimerLoop()
    }

    fun dismissResumeCheckpoint() {
        storage.clearTimerCheckpoint()
        _uiState.update { it.copy(resumeCandidate = null) }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val engine = timerEngine ?: break
                if (!engine.state.isPaused && engine.state.status != "finished") {
                    val now = System.currentTimeMillis()
                    val result = engine.tick(now)
                    result.events.forEach { handleTimerEvent(it, engine.workout) }
                    _uiState.update {
                        it.copy(
                            timerState = result.state,
                            phaseDuration = engine.getPhaseDuration()
                        )
                    }
                    maybePersistCheckpoint(engine, now)
                }
            }
        }
    }

    private fun stopTimerLoop() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun maybePersistCheckpoint(engine: TimerEngine, now: Long) {
        val st = engine.state
        if (st.status == "finished") {
            storage.clearTimerCheckpoint()
            return
        }
        if (st.status == "pre") return
        val changed = st.status != lastCheckpointStatus ||
            st.currentRound != lastCheckpointRound ||
            st.isPaused != lastCheckpointPaused
        val periodic = !st.isPaused && (now - lastPeriodicSaveMs >= 5000L)
        if (changed || periodic) {
            storage.saveTimerCheckpoint(engine.getSnapshot(now))
            lastCheckpointStatus = st.status
            lastCheckpointRound = st.currentRound
            lastCheckpointPaused = st.isPaused
            lastPeriodicSaveMs = now
        }
    }

    fun persistTimerOnBackground() {
        val engine = timerEngine ?: return
        if (engine.state.status == "pre" || engine.state.status == "finished") return
        storage.saveTimerCheckpoint(engine.getSnapshot(System.currentTimeMillis()))
    }

    fun setTimerPaused(paused: Boolean) {
        val engine = timerEngine ?: return
        val next = engine.setPaused(paused, System.currentTimeMillis())
        _uiState.update { it.copy(timerState = next, phaseDuration = engine.getPhaseDuration()) }
        maybePersistCheckpoint(engine, System.currentTimeMillis())
    }

    fun setTimerRound(round: Int) {
        val engine = timerEngine ?: return
        val next = engine.setRound(round)
        _uiState.update { it.copy(timerState = next) }
        maybePersistCheckpoint(engine, System.currentTimeMillis())
    }

    fun finishTimerWorkout() {
        audioCoach.clearSpeechQueue()
        val engine = timerEngine ?: return
        val next = engine.finish()
        storage.clearTimerCheckpoint()
        _uiState.update { it.copy(timerState = next, phaseDuration = engine.getPhaseDuration()) }
    }

    fun exitTimerToPreview(discardCheckpoint: Boolean) {
        audioCoach.clearSpeechQueue()
        stopTimerLoop()
        if (discardCheckpoint) {
            storage.clearTimerCheckpoint()
        }
        timerEngine = null
        _uiState.update {
            it.copy(
                screen = if (it.workout != null) Screen.Preview else Screen.Config,
                resumeCandidate = findResumeCandidate(it.savedWorkouts)
            )
        }
    }

    private fun handleTimerEvent(event: TimerEvent, workout: Workout) {
        val lang = _uiState.value.lang
        val t = Locales.get(lang)
        when (event) {
            TimerEvent.SOUND_COUNTDOWN -> audioCoach.playCountdown()
            TimerEvent.HAPTIC_LIGHT -> audioCoach.vibrateLight()
            TimerEvent.SOUND_START -> audioCoach.playStart()
            TimerEvent.HAPTIC_START -> audioCoach.vibrateStart()
            TimerEvent.SOUND_ROUND -> audioCoach.playRound()
            TimerEvent.HAPTIC_MEDIUM -> audioCoach.vibrateMedium()
            TimerEvent.SOUND_HALFWAY -> audioCoach.playHalfway()
            TimerEvent.SOUND_END -> audioCoach.playEnd()
            TimerEvent.HAPTIC_END -> audioCoach.vibrateEnd()
            TimerEvent.SPEAK_REST -> audioCoach.speak(t.rest, lang)
            TimerEvent.SPEAK_WORK -> audioCoach.speak(t.workMode, lang)
            TimerEvent.SPEAK_10_SECONDS -> audioCoach.speak(t.speakTenSeconds, lang)
            TimerEvent.SPEAK_ONE_MINUTE -> audioCoach.speak(t.speakOneMinute, lang)
            TimerEvent.SPEAK_MOVEMENTS -> {
                val list = workout.exercises.joinToString(", ") { EngineUtils.getExerciseName(it.exercise, lang) }
                if (list.isNotEmpty()) {
                    audioCoach.speak("${t.next} $list", lang)
                }
            }
        }
    }

    fun saveWorkoutResult(workout: Workout, score: String, notes: String, isPR: Boolean, timeTaken: Int) {
        val entry = HistoryEntry(
            title = workout.title,
            template = workout.template,
            timeCap = workout.timeCap,
            rounds = workout.rounds,
            ladderScheme = workout.ladderScheme,
            exercises = workout.exercises,
            buyIn = workout.buyIn,
            isPartner = workout.isPartner,
            difficulty = workout.difficulty,
            focus = workout.focus,
            warmup = workout.warmup,
            strength = workout.strength,
            score = score.trim().ifEmpty { "Completed" },
            notes = notes.trim(),
            isPR = isPR,
            timeTaken = timeTaken
        )
        val updated = storage.addHistoryEntry(entry)
        _uiState.update { it.copy(history = updated) }
        exitTimerToPreview(discardCheckpoint = true)
    }

    fun updateHistoryEntry(id: String, score: String, notes: String, isPR: Boolean) {
        val updated = storage.updateHistoryEntry(id, score, notes, isPR)
        _uiState.update { it.copy(history = updated) }
    }

    fun deleteHistoryEntry(id: String) {
        val updated = storage.deleteHistoryEntry(id)
        _uiState.update { it.copy(history = updated) }
    }

    fun clearHistory() {
        storage.clearHistory()
        _uiState.update { it.copy(history = emptyList()) }
    }

    fun toggleSaveWorkout(workout: Workout) {
        val current = _uiState.value.savedWorkouts
        val exists = current.any { it.id == workout.id }
        val updated = if (exists) {
            current.filterNot { it.id == workout.id }
        } else {
            if (current.size >= WodStorage.MAX_SAVED_WORKOUTS) {
                showNotice(Locales.get(_uiState.value.lang).maxSavedMsg)
                return
            }
            listOf(workout.copy(savedAt = WorkoutGenerator.nowIso())) + current
        }
        storage.saveSavedWorkouts(updated)
        _uiState.update { it.copy(savedWorkouts = updated) }
    }

    fun renameSavedWorkout(id: String, title: String) {
        val clean = title.trim()
        val updated = _uiState.value.savedWorkouts.map {
            if (it.id == id) it.copy(title = clean) else it
        }
        storage.saveSavedWorkouts(updated)
        _uiState.update { state ->
            val updatedWorkout = if (state.workout?.id == id) state.workout.copy(title = clean) else state.workout
            state.copy(savedWorkouts = updated, workout = updatedWorkout)
        }
    }

    fun saveLiftPR(lift: String, weight: Double, reps: Int, unit: String, estimated1RM: Int) {
        val record = LiftPR(
            id = "pr-${UUID.randomUUID()}",
            lift = lift.trim().ifEmpty { "Back Squat" },
            weight = weight,
            reps = reps,
            unit = unit,
            estimated1RM = estimated1RM,
            date = WorkoutGenerator.nowIso()
        )
        val updated = (listOf(record) + _uiState.value.liftPRs).take(WodStorage.MAX_PRS)
        storage.saveLiftPRs(updated)
        _uiState.update { it.copy(liftPRs = updated) }
        showNotice("Saved $lift $estimated1RM $unit")
    }

    fun deleteLiftPR(id: String) {
        val updated = _uiState.value.liftPRs.filterNot { it.id == id }
        storage.saveLiftPRs(updated)
        _uiState.update { it.copy(liftPRs = updated) }
    }

    fun exportBackupJson(): String = storage.exportBackupJson()
    fun exportHistoryCsv(): String = storage.exportHistoryCsv(_uiState.value.history, _uiState.value.lang)

    fun importBackupJson(raw: String): Boolean {
        val ok = storage.importBackupJson(raw)
        if (ok) {
            val cfg = storage.loadConfig()
            audioCoach.volume = cfg.volume
            _uiState.update {
                it.copy(
                    config = cfg,
                    history = storage.loadHistory(),
                    savedWorkouts = storage.loadSavedWorkouts(),
                    liftPRs = storage.loadLiftPRs(),
                    validExercisesCount = countValidExercises(cfg)
                )
            }
            showNotice("Backup restored successfully.")
        }
        return ok
    }

    fun formatShareText(workout: Workout): String {
        val lang = _uiState.value.lang
        val sb = StringBuilder()
        sb.appendLine((workout.title?.takeIf { it.isNotBlank() }?.uppercase() ?: "WOD GEN"))
        sb.appendLine()
        workout.strength?.let { s ->
            sb.appendLine("PART A: STRENGTH")
            sb.appendLine(LocalesExtras.strengthName(s, lang))
            sb.appendLine("${s.sets} — ${LocalesExtras.strengthNote(s, lang)}")
            sb.appendLine()
        }
        sb.appendLine("PART B: ${workout.template}")
        if (workout.isPartner) sb.appendLine("Partner Edition")
        if (workout.rounds != null) {
            sb.appendLine("${workout.rounds} Rounds · ${workout.timeCap} Min Cap")
        } else {
            sb.appendLine("${workout.timeCap} Minute Cap")
        }
        sb.appendLine()
        workout.buyIn?.let { b ->
            sb.appendLine("Buy-In: ${ScalingEngine.formatReps(b.reps, b.exercise)} ${EngineUtils.getExerciseName(b.exercise, lang)}")
            sb.appendLine()
        }
        workout.exercises.forEach { we ->
            sb.appendLine("${ScalingEngine.formatReps(we.reps, we.exercise)} ${EngineUtils.getExerciseName(we.exercise, lang)}")
        }
        return sb.toString().trim()
    }

    override fun onCleared() {
        super.onCleared()
        stopTimerLoop()
        audioCoach.release()
    }
}
