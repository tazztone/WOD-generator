package com.wodgen.ultimate.ui

import android.app.Application
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wodgen.ultimate.audio.AudioCoach
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.ExerciseGuideEntry
import com.wodgen.ultimate.data.ExerciseRepository
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesExtras
import com.wodgen.ultimate.data.LocalesUi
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
import com.wodgen.ultimate.timer.TimerBus
import com.wodgen.ultimate.timer.TimerNotice
import com.wodgen.ultimate.timer.TimerService
import com.wodgen.ultimate.ui.screens.GuideTab
import kotlinx.coroutines.Dispatchers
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
    data object Guide : Screen()
    data object History : Screen()
    data object Calculator : Screen()
}

data class ResumeCandidate(
    val checkpoint: TimerCheckpoint,
    val workout: Workout
)

data class WodUiState(
    val screen: Screen = Screen.Config,
    val guideTab: GuideTab = GuideTab.EXERCISES,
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
    val selectedExerciseInfo: Exercise? = null,
    val selectedStyleInfoId: String? = null,
    val exerciseGuides: Map<String, ExerciseGuideEntry> = emptyMap(),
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
    private var configSaveJob: Job? = null
    private var historySaveJob: Job? = null
    private val historyLock = Any()
    private var historyGeneration: Long = 0L
    @Volatile
    private var historyDirty: Boolean = false
    private var lastCheckpointRound: Int = 1
    private var lastCheckpointStatus: String = "pre"
    private var lastCheckpointPaused: Boolean = false
    private var lastPeriodicSaveMs: Long = 0L
    private var lastNoticeKey: String? = null
    private var resultSavedForActiveRun: Boolean = false
    private var timerReturnScreen: Screen = Screen.Preview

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
            exerciseGuides = ExerciseRepository.loadExerciseGuides(application, lang),
            resumeCandidate = findResumeCandidate(saved),
            validExercisesCount = countValidExercises(cfg)
        )
        if (storage.lastLoadError) {
            showNotice(LocalesUi.get(lang).storageWarning)
        }
        viewModelScope.launch {
            TimerBus.commands.collect { cmd ->
                if (cmd == TimerBus.CMD_TOGGLE_PAUSE) {
                    val engine = timerEngine ?: return@collect
                    if (engine.state.status != "finished") {
                        setTimerPaused(!engine.state.isPaused)
                    }
                }
            }
        }
    }

    fun hasAskedNotifications(): Boolean = storage.hasAskedNotifications()
    fun markNotificationsAsked() = storage.markNotificationsAsked()

    // Held in ViewModel so rotating while the POST_NOTIFICATIONS dialog is open doesn't cancel start.
    private var pendingStart: Pair<Workout, Screen>? = null

    fun setPendingStart(workout: Workout, returnScreen: Screen) {
        pendingStart = workout to returnScreen
    }

    fun consumePendingStart() {
        val pending = pendingStart ?: return
        pendingStart = null
        startWorkout(pending.first, pending.second)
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

    fun resolveExercise(ex: Exercise, difficulty: String): Exercise {
        val state = _uiState.value
        val effectiveCfg = state.config.copy(
            difficulty = difficulty,
            focus = state.workout?.focus ?: state.config.focus
        )
        val forbidden = EngineUtils.buildForbiddenTags(effectiveCfg.avoid, injuryMap)
        return ScalingEngine.resolveExercise(ex, difficulty, exerciseMap, effectiveCfg, forbidden)
    }

    fun isExerciseValidForConfig(ex: Exercise, cfg: WorkoutConfig): Boolean {
        val forbidden = EngineUtils.buildForbiddenTags(cfg.avoid, injuryMap)
        return EngineUtils.isExerciseValid(ex, cfg, forbidden)
    }

    fun navigate(screen: Screen) {
        if (screen != Screen.ActiveTimer) {
            stopTimerLoop()
            stopTimerService()
            audioCoach.clearSpeechQueue()
        }
        _uiState.update {
            it.copy(
                screen = screen,
                resumeCandidate = if (screen == Screen.Config) findResumeCandidate(it.savedWorkouts) else it.resumeCandidate
            )
        }
    }

    fun openGuide(tab: GuideTab = _uiState.value.guideTab) {
        stopTimerLoop()
        stopTimerService()
        audioCoach.clearSpeechQueue()
        _uiState.update { it.copy(screen = Screen.Guide, guideTab = tab) }
    }

    fun setGuideTab(tab: GuideTab) {
        _uiState.update { it.copy(guideTab = tab) }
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

    fun showExerciseInfo(exercise: Exercise) {
        _uiState.update { it.copy(selectedExerciseInfo = exercise) }
    }

    fun clearExerciseInfo() {
        _uiState.update { it.copy(selectedExerciseInfo = null) }
    }

    fun showStyleInfo(styleId: String) {
        _uiState.update { it.copy(selectedStyleInfoId = styleId) }
    }

    fun clearStyleInfo() {
        _uiState.update { it.copy(selectedStyleInfoId = null) }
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
        val guides = ExerciseRepository.loadExerciseGuides(getApplication(), lang)
        _uiState.update { it.copy(lang = lang, exerciseGuides = guides) }
    }

    fun setUnit(unit: String) {
        storage.saveUnit(unit)
        _uiState.update { it.copy(unit = unit) }
    }

    fun updateConfig(transform: (WorkoutConfig) -> WorkoutConfig) {
        val next = WodStorage.sanitizeConfig(transform(_uiState.value.config))
        audioCoach.volume = next.volume
        timerEngine?.audioSettings = next.audioSettings
        val count = countValidExercises(next)
        _uiState.update { current ->
            current.copy(
                config = next,
                validExercisesCount = count
            )
        }
        configSaveJob?.cancel()
        configSaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(180L)
            storage.saveConfig(next)
        }
    }

    fun resetConfig() {
        updateConfig { WorkoutConfig() }
    }

    fun generateWorkout() {
        val state = _uiState.value
        val cfg = state.config
        if (countValidExercises(cfg) == 0) return
        val recent = state.history.take(3).map { h ->
            h.exercises.map { it.exercise.id } + listOfNotNull(h.buyIn?.exercise?.id)
        }
        val generated = WorkoutGenerator.generateWorkout(cfg, exercises, injuryMap, recent)
        _uiState.update { it.copy(workout = generated, screen = Screen.Preview) }
    }

    fun clearWorkoutToConfig() {
        stopTimerLoop()
        stopTimerService()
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
        if (updated == current) return
        val isSaved = state.savedWorkouts.any { it.id == updated.id }
        val updatedSaved = if (isSaved) {
            state.savedWorkouts.map { if (it.id == updated.id) updated else it }
        } else {
            state.savedWorkouts
        }
        if (isSaved) {
            storage.saveSavedWorkouts(updatedSaved)
        }
        _uiState.update { it.copy(workout = updated, savedWorkouts = updatedSaved) }
    }

    fun startWorkout(workout: Workout, returnScreen: Screen = Screen.Preview) {
        val cfg = _uiState.value.config
        val savedCp = storage.loadTimerCheckpoint()
        val elapsedNow = SystemClock.elapsedRealtime()
        val epochNow = System.currentTimeMillis()
        val engine = if (savedCp != null && savedCp.workoutId == workout.id) {
            TimerEngine.restore(savedCp, workout, cfg.audioSettings, epochNow).also {
                it.resetClock(elapsedNow)
            }
        } else {
            if (savedCp != null) storage.clearTimerCheckpoint()
            TimerEngine(workout, cfg.audioSettings, TimerState(), elapsedNow)
        }
        val autoFinishedWhileAway = savedCp != null && savedCp.workoutId == workout.id && engine.state.status == "finished"
        if (engine.state.status == "finished") {
            storage.clearTimerCheckpoint()
        }
        resultSavedForActiveRun = false
        timerReturnScreen = returnScreen
        timerEngine = engine
        lastCheckpointRound = engine.state.currentRound
        lastCheckpointStatus = engine.state.status
        lastCheckpointPaused = engine.state.isPaused
        lastPeriodicSaveMs = elapsedNow
        _uiState.update {
            it.copy(
                workout = workout,
                screen = Screen.ActiveTimer,
                timerState = engine.state,
                phaseDuration = engine.getPhaseDuration(),
                resumeCandidate = null
            )
        }
        if (autoFinishedWhileAway) {
            showNotice(Locales.get(_uiState.value.lang).greatJob)
        } else {
            startTimerLoop()
        }
    }

    fun dismissResumeCheckpoint() {
        storage.clearTimerCheckpoint()
        _uiState.update { it.copy(resumeCandidate = null) }
    }

    private fun formatNotificationClock(totalSeconds: Int): String {
        val safe = maxOf(0, totalSeconds)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    private fun buildTimerNotice(engine: TimerEngine): TimerNotice {
        val st = engine.state
        val w = engine.workout
        val lang = _uiState.value.lang
        val t = Locales.get(lang)
        val ui = LocalesUi.get(lang)
        val phase = when {
            st.isPaused -> ui.paused
            st.status == "pre" -> ui.getReady
            st.status == "rest" -> t.rest
            else -> t.workMode
        }
        val roundPart = if (w.rounds != null) {
            " · ${ui.roundWord} ${st.currentRound}/${w.rounds}"
        } else if (w.template == "AMRAP" || w.template == "Death By") {
            " · ${ui.roundWord} ${st.currentRound}"
        } else {
            ""
        }
        val title = w.title?.takeIf { it.isNotBlank() } ?: w.template
        val text = "$phase · ${formatNotificationClock(st.timeLeft)}$roundPart"
        return TimerNotice(
            title = title,
            text = text,
            isPaused = st.isPaused,
            pauseLabel = ui.pause,
            resumeLabel = ui.resume
        )
    }

    private fun publishTimerNotice(engine: TimerEngine) {
        val st = engine.state
        if (st.status == "finished") {
            stopTimerService()
            return
        }
        val notice = buildTimerNotice(engine)
        val key = "${notice.title}|${notice.text}|${notice.isPaused}|${notice.pauseLabel}"
        if (key != lastNoticeKey) {
            lastNoticeKey = key
            TimerBus.notice.value = notice
        }
    }

    private fun startTimerService(engine: TimerEngine) {
        publishTimerNotice(engine)
        val app = getApplication<Application>()
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, TimerService::class.java))
        }
    }

    private fun stopTimerService() {
        lastNoticeKey = null
        TimerBus.notice.value = null
        val app = getApplication<Application>()
        runCatching {
            app.stopService(Intent(app, TimerService::class.java))
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerEngine?.let { startTimerService(it) }
        timerJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val engine = timerEngine ?: break
                if (!engine.state.isPaused && engine.state.status != "finished") {
                    val elapsedNow = SystemClock.elapsedRealtime()
                    val result = engine.tick(elapsedNow)
                    result.events.forEach { handleTimerEvent(it, engine.workout) }
                    _uiState.update {
                        it.copy(
                            timerState = result.state,
                            phaseDuration = engine.getPhaseDuration()
                        )
                    }
                    publishTimerNotice(engine)
                    maybePersistCheckpoint(engine, elapsedNow)
                }
            }
        }
    }

    private fun stopTimerLoop() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun maybePersistCheckpoint(engine: TimerEngine, elapsedNow: Long) {
        val st = engine.state
        if (st.status == "finished") {
            storage.clearTimerCheckpoint()
            return
        }
        if (st.status == "pre") return
        val changed = st.status != lastCheckpointStatus ||
            st.currentRound != lastCheckpointRound ||
            st.isPaused != lastCheckpointPaused
        val periodic = !st.isPaused && (elapsedNow - lastPeriodicSaveMs >= 5000L)
        if (changed || periodic) {
            val snapshot = engine.getSnapshot(System.currentTimeMillis())
            viewModelScope.launch(Dispatchers.IO) {
                storage.saveTimerCheckpoint(snapshot)
            }
            lastCheckpointStatus = st.status
            lastCheckpointRound = st.currentRound
            lastCheckpointPaused = st.isPaused
            lastPeriodicSaveMs = elapsedNow
        }
    }

    fun persistTimerOnBackground() {
        val engine = timerEngine ?: return
        if (engine.state.status == "pre" || engine.state.status == "finished") return
        storage.saveTimerCheckpoint(engine.getSnapshot(System.currentTimeMillis()))
    }

    fun skipPreCountdown() {
        val engine = timerEngine ?: return
        val result = engine.skipPreCountdown(SystemClock.elapsedRealtime())
        result.events.forEach { handleTimerEvent(it, engine.workout) }
        _uiState.update { it.copy(timerState = result.state, phaseDuration = engine.getPhaseDuration()) }
        publishTimerNotice(engine)
        maybePersistCheckpoint(engine, SystemClock.elapsedRealtime())
    }

    fun setTimerPaused(paused: Boolean) {
        val engine = timerEngine ?: return
        val elapsedNow = SystemClock.elapsedRealtime()
        val next = engine.setPaused(paused, elapsedNow)
        _uiState.update { it.copy(timerState = next, phaseDuration = engine.getPhaseDuration()) }
        publishTimerNotice(engine)
        maybePersistCheckpoint(engine, elapsedNow)
    }

    fun setTimerRound(round: Int) {
        val engine = timerEngine ?: return
        val next = engine.setRound(round)
        _uiState.update { it.copy(timerState = next) }
        publishTimerNotice(engine)
        maybePersistCheckpoint(engine, SystemClock.elapsedRealtime())
    }

    fun finishTimerWorkout() {
        audioCoach.clearSpeechQueue()
        val engine = timerEngine ?: return
        val next = engine.finish()
        storage.clearTimerCheckpoint()
        stopTimerService()
        _uiState.update { it.copy(timerState = next, phaseDuration = engine.getPhaseDuration()) }
    }

    fun exitTimerToPreview(discardCheckpoint: Boolean) {
        audioCoach.clearSpeechQueue()
        stopTimerLoop()
        stopTimerService()
        if (discardCheckpoint) {
            storage.clearTimerCheckpoint()
        }
        timerEngine = null
        val target = when {
            timerReturnScreen == Screen.History -> Screen.History
            _uiState.value.workout != null -> Screen.Preview
            else -> Screen.Config
        }
        _uiState.update {
            it.copy(
                screen = target,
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
            TimerEvent.SPEAK_CURRENT_MOVEMENT -> {
                val idx = timerEngine?.let { TimerEngine.currentExerciseIndex(workout, it.state) }
                val we = idx?.let { workout.exercises.getOrNull(it) }
                if (we != null) {
                    val cue = "${ScalingEngine.formatReps(we.reps, we.exercise)} ${EngineUtils.getExerciseName(we.exercise, lang)}"
                    audioCoach.speak(cue, lang)
                }
            }
        }
    }

    fun saveWorkoutResult(workout: Workout, score: String, notes: String, isPR: Boolean, timeTaken: Int) {
        if (resultSavedForActiveRun) return
        resultSavedForActiveRun = true
        val ui = LocalesUi.get(_uiState.value.lang)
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
            score = score.trim().take(WodStorage.MAX_SCORE_LEN).ifEmpty { ui.completedDefault },
            notes = notes.trim().take(WodStorage.MAX_NOTES_LEN),
            isPR = isPR,
            timeTaken = maxOf(0, timeTaken)
        )
        val now = WorkoutGenerator.nowIso()
        val stamped = entry.copy(
            id = "log-${UUID.randomUUID()}",
            date = now,
            timestamp = now
        )
        val updated = (listOf(stamped) + _uiState.value.history).take(WodStorage.MAX_HISTORY)
        persistHistory(updated)
        exitTimerToPreview(discardCheckpoint = true)
        if (updated.size >= WodStorage.HISTORY_WARN_AT) {
            showNotice(String.format(ui.logbookNearlyFullFmt, updated.size, WodStorage.MAX_HISTORY))
        }
    }

    private fun persistHistory(updated: List<HistoryEntry>) {
        val gen = synchronized(historyLock) {
            historyDirty = true
            ++historyGeneration
        }
        _uiState.update { it.copy(history = updated) }
        historySaveJob?.cancel()
        historySaveJob = viewModelScope.launch(Dispatchers.IO) {
            synchronized(historyLock) {
                if (gen != historyGeneration) return@synchronized
                storage.saveHistoryList(updated)
                historyDirty = false
            }
        }
    }

    fun updateHistoryEntry(id: String, score: String, notes: String, isPR: Boolean) {
        val safeScore = score.trim().take(WodStorage.MAX_SCORE_LEN).ifEmpty { "Completed" }
        val safeNotes = notes.trim().take(WodStorage.MAX_NOTES_LEN)
        val updated = _uiState.value.history.map {
            if (it.id == id) it.copy(score = safeScore, notes = safeNotes, isPR = isPR) else it
        }
        persistHistory(updated)
    }

    fun deleteHistoryEntry(id: String) {
        val updated = _uiState.value.history.filterNot { it.id == id }
        persistHistory(updated)
    }

    fun clearHistory() {
        val gen = synchronized(historyLock) {
            historyDirty = true
            ++historyGeneration
        }
        _uiState.update { it.copy(history = emptyList()) }
        historySaveJob?.cancel()
        historySaveJob = viewModelScope.launch(Dispatchers.IO) {
            synchronized(historyLock) {
                if (gen != historyGeneration) return@synchronized
                storage.clearHistory()
                historyDirty = false
            }
        }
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
        val clean = title.trim().take(WodStorage.MAX_TITLE_LEN).ifEmpty { null }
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
        val safeWeight = if (weight.isFinite()) weight.coerceIn(0.1, 5000.0) else return
        val safeReps = reps.coerceIn(1, 100)
        val safeEst = estimated1RM.coerceIn(1, 15000)
        val safeUnit = WodStorage.sanitizeUnit(unit)
        val record = LiftPR(
            id = "pr-${UUID.randomUUID()}",
            lift = lift.trim().take(WodStorage.MAX_LIFT_NAME_LEN).ifEmpty { "Back Squat" },
            weight = safeWeight,
            reps = safeReps,
            unit = safeUnit,
            estimated1RM = safeEst,
            date = WorkoutGenerator.nowIso()
        )
        val updated = (listOf(record) + _uiState.value.liftPRs).take(WodStorage.MAX_PRS)
        storage.saveLiftPRs(updated)
        _uiState.update { it.copy(liftPRs = updated) }
        val ui = LocalesUi.get(_uiState.value.lang)
        val displayLift = ui.liftNames[record.lift] ?: record.lift
        showNotice(String.format(ui.prSavedFmt, displayLift, safeEst.toString(), safeUnit))
    }

    fun deleteLiftPR(id: String) {
        val updated = _uiState.value.liftPRs.filterNot { it.id == id }
        storage.saveLiftPRs(updated)
        _uiState.update { it.copy(liftPRs = updated) }
    }

    fun exportBackupJson(): String {
        val s = _uiState.value
        return storage.exportBackupJson(
            config = s.config,
            history = s.history,
            savedWorkouts = s.savedWorkouts,
            liftPRs = s.liftPRs
        )
    }
    fun exportHistoryCsv(): String = storage.exportHistoryCsv(_uiState.value.history, _uiState.value.lang)

    fun importBackupJson(raw: String): Boolean {
        configSaveJob?.cancel()
        configSaveJob = null
        historySaveJob?.cancel()
        historySaveJob = null
        val ok = synchronized(historyLock) {
            ++historyGeneration
            val imported = storage.importBackupJson(raw)
            if (imported) historyDirty = false
            imported
        }
        if (ok) {
            val cfg = storage.loadConfig()
            val saved = storage.loadSavedWorkouts()
            audioCoach.volume = cfg.volume
            timerEngine?.audioSettings = cfg.audioSettings
            _uiState.update {
                it.copy(
                    config = cfg,
                    history = storage.loadHistory(),
                    savedWorkouts = saved,
                    liftPRs = storage.loadLiftPRs(),
                    resumeCandidate = findResumeCandidate(saved),
                    validExercisesCount = countValidExercises(cfg)
                )
            }
            showNotice(LocalesUi.get(_uiState.value.lang).backupRestored)
        }
        return ok
    }

    fun formatShareText(workout: Workout): String {
        val lang = _uiState.value.lang
        val ui = LocalesUi.get(lang)
        val t = Locales.get(lang)
        val sb = StringBuilder()
        sb.appendLine((workout.title?.takeIf { it.isNotBlank() }?.uppercase() ?: "WOD GEN"))
        sb.appendLine()
        if (workout.warmup.isNotEmpty()) {
            sb.appendLine(t.warmup)
            workout.warmup.forEach { raw ->
                sb.appendLine("• ${LocalesExtras.warmupLine(raw, lang, t)}")
            }
            sb.appendLine()
        }
        workout.strength?.let { s ->
            sb.appendLine(ui.sharePartA)
            sb.appendLine(LocalesExtras.strengthName(s, lang))
            sb.appendLine("${s.sets} — ${LocalesExtras.strengthNote(s, lang)}")
            sb.appendLine()
        }
        sb.appendLine("${ui.sharePartB}: ${workout.template} (${workout.difficulty})")
        if (workout.isPartner) sb.appendLine(t.partnerMode)
        if (workout.rounds != null) {
            sb.appendLine(String.format(ui.shareRoundsCap, workout.rounds.toString(), workout.timeCap.toString()))
        } else {
            sb.appendLine(String.format(ui.shareMinCap, workout.timeCap.toString()))
        }
        sb.appendLine()
        workout.buyIn?.let { b ->
            sb.appendLine("${ui.buyIn}: ${ScalingEngine.formatReps(b.reps, b.exercise)} ${EngineUtils.getExerciseName(b.exercise, lang)}")
            sb.appendLine()
        }
        workout.exercises.forEach { we ->
            sb.appendLine("${ScalingEngine.formatReps(we.reps, we.exercise)} ${EngineUtils.getExerciseName(we.exercise, lang)}")
        }
        return sb.toString().trim()
    }

    override fun onCleared() {
        super.onCleared()
        configSaveJob?.cancel()
        storage.saveConfig(_uiState.value.config)
        historySaveJob?.cancel()
        synchronized(historyLock) {
            if (historyDirty) {
                storage.saveHistoryList(_uiState.value.history)
                historyDirty = false
            }
        }
        stopTimerLoop()
        stopTimerService()
        audioCoach.release()
    }
}
