package com.wodgen.ultimate.ui

import android.app.Application
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wodgen.ultimate.audio.AudioCoach
import com.wodgen.ultimate.data.DetectedPr
import com.wodgen.ultimate.data.EquipmentProfile
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.ExerciseGuideEntry
import com.wodgen.ultimate.data.ExerciseRepository
import com.wodgen.ultimate.data.GlossaryCatalog
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesExtras
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.StrengthConfig
import com.wodgen.ultimate.data.StrengthSessionCheckpoint
import com.wodgen.ultimate.data.StrengthSessionState
import com.wodgen.ultimate.data.TimerCheckpoint
import com.wodgen.ultimate.data.TimerEvent
import com.wodgen.ultimate.data.TimerState
import com.wodgen.ultimate.data.TooltipSheetData
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.engine.Calculator
import com.wodgen.ultimate.engine.CritiqueFix
import com.wodgen.ultimate.engine.CritiqueOptions
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.FlowRules
import com.wodgen.ultimate.engine.ParsedWorkoutDraft
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.SplitProgram
import com.wodgen.ultimate.engine.StrengthGenerator
import com.wodgen.ultimate.engine.StrengthSessionEngine
import com.wodgen.ultimate.engine.TimerEngine
import com.wodgen.ultimate.engine.WeeklyLoadAnalyzer
import com.wodgen.ultimate.engine.WeeklyLoadSummary
import com.wodgen.ultimate.engine.WorkoutAnalyzer
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.engine.WorkoutGenerator
import com.wodgen.ultimate.engine.WorkoutTextParser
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

enum class BuildSubMode { AUTO, CUSTOM }

sealed class Screen {
    data object Config : Screen()
    data object Preview : Screen()
    data object Critique : Screen()
    data object ActiveTimer : Screen()
    data object ActiveStrength : Screen()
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
    val buildSubMode: BuildSubMode = BuildSubMode.AUTO,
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
    val strengthSession: StrengthSessionState? = null,
    val notice: String? = null,
    val activeTooltip: TooltipSheetData? = null,
    val selectedExerciseInfo: Exercise? = null,
    val selectedStyleInfoId: String? = null,
    val exerciseGuides: Map<String, ExerciseGuideEntry> = emptyMap(),
    val prefsOpen: Boolean = false,
    val resumeCandidate: ResumeCandidate? = null,
    val strengthResumeCandidate: StrengthSessionCheckpoint? = null,
    val validExercisesCount: Int = 0,
    val customWodDraft: Workout = Workout(
        id = "custom-wod-draft",
        mode = TrainingMode.WOD.id,
        template = "AMRAP",
        timeCap = 15,
        difficulty = "Rx",
        focus = "Balanced"
    ),
    val customStrengthDraft: Workout = Workout(
        id = "custom-str-draft",
        mode = TrainingMode.STRENGTH.id,
        template = "Full Body",
        timeCap = 45,
        difficulty = "Rx",
        focus = "Hypertrophy",
        strengthSplit = "Full Body",
        strengthGoal = "Hypertrophy"
    ),
    val liveCustomCritique: WorkoutCritique? = null,
    val critiqueTarget: Workout? = null,
    val critiqueResult: WorkoutCritique? = null,
    val critiqueOptions: CritiqueOptions = CritiqueOptions(),
    val critiqueCanUndo: Boolean = false,
    val critiqueOriginIsCustom: Boolean = false,
    val allExercises: List<Exercise> = emptyList(),
    val customExercises: List<Exercise> = emptyList(),
    val gymProfiles: List<EquipmentProfile> = EquipmentProfile.builtInDefaults(),
    val editingBlueprintId: String? = null,
    val weeklyLoadSummary: WeeklyLoadSummary = WeeklyLoadSummary(),
    val suggestedNextSplitDays: Map<String, String> = emptyMap()
)

class WodViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = WodStorage(application)
    private val audioCoach = AudioCoach(application)
    private val builtInExercises: List<Exercise> = ExerciseRepository.loadExercises(application)
    private var customExercisesList: List<Exercise> = emptyList()
    private var exercises: List<Exercise> = builtInExercises
    private var exerciseMap: Map<String, Exercise> = builtInExercises.associateBy { it.id }
    private val injuryMap: Map<String, List<String>> = ExerciseRepository.loadInjuryMap(application)

    private var timerEngine: TimerEngine? = null
    private var timerJob: Job? = null
    private var strengthEngine: StrengthSessionEngine? = null
    private var strengthJob: Job? = null
    private var noticeJob: Job? = null
    private var configSaveJob: Job? = null
    private var draftSaveJob: Job? = null
    private var historySaveJob: Job? = null
    private val historyLock = Any()
    private var historyGeneration: Long = 0L
    @Volatile
    private var historyDirty: Boolean = false
    private var lastCheckpointRound: Int = 1
    private var lastCheckpointStatus: String = "pre"
    private var lastCheckpointPaused: Boolean = false
    private var lastPeriodicSaveMs: Long = 0L
    private var lastStrengthSaveMs: Long = 0L
    private var lastNoticeKey: String? = null
    private var resultSavedForActiveRun: Boolean = false
    private var timerReturnScreen: Screen = Screen.Preview
    private var strengthReturnScreen: Screen = Screen.Preview
    private var critiqueReturnScreen: Screen = Screen.Config
    private val critiqueUndoStack = ArrayDeque<Workout>()

    private val _uiState = MutableStateFlow(WodUiState())
    val uiState: StateFlow<WodUiState> = _uiState.asStateFlow()

    init {
        val cfg = storage.loadConfig()
        val lang = storage.loadLanguage()
        val unit = storage.loadUnit()
        val history = storage.loadHistory()
        val saved = storage.loadSavedWorkouts()
        val prs = storage.loadLiftPRs()
        val loadedCustomExercises = storage.loadCustomExercises()
        rebuildExerciseCatalog(loadedCustomExercises)
        val profiles = storage.loadAllGymProfiles()
        val wodDraft = storage.loadCustomDraft(TrainingMode.WOD) ?: defaultCustomDraft(TrainingMode.WOD, cfg)
        val strDraft = storage.loadCustomDraft(TrainingMode.STRENGTH) ?: defaultCustomDraft(TrainingMode.STRENGTH, cfg)
        audioCoach.volume = cfg.volume

        val activeDraft = if (TrainingMode.fromId(cfg.mode) == TrainingMode.STRENGTH) strDraft else wodDraft
        val initialCritique = evaluateWorkout(activeDraft, cfg, CritiqueOptions(), history)
        val weeklySummary = WeeklyLoadAnalyzer.summarize(history)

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
            strengthResumeCandidate = storage.loadStrengthSessionCheckpoint(),
            validExercisesCount = countValidExercises(cfg),
            customWodDraft = wodDraft,
            customStrengthDraft = strDraft,
            liveCustomCritique = initialCritique,
            allExercises = exercises,
            customExercises = customExercisesList,
            gymProfiles = profiles,
            weeklyLoadSummary = weeklySummary,
            suggestedNextSplitDays = computeSuggestedNextDays(history)
        )
        if (storage.lastLoadError) {
            showNotice(LocalesUi.get(lang).storageWarning)
        }
        viewModelScope.launch {
            TimerBus.commands.collect { cmd ->
                if (cmd == TimerBus.CMD_TOGGLE_PAUSE) {
                    val se = strengthEngine
                    if (se != null && !se.state.isFinished) {
                        if (se.state.isResting) toggleStrengthRestPause()
                        return@collect
                    }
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
        if (TrainingMode.fromId(cfg.mode) == TrainingMode.STRENGTH) {
            return StrengthGenerator.countValidExercises(cfg, exercises, injuryMap)
        }
        val forbidden = EngineUtils.buildForbiddenTags(cfg.avoid, injuryMap)
        return exercises.count { EngineUtils.isExerciseValid(it, cfg, forbidden, requiredMode = "wod") }
    }

    private fun findResumeCandidate(saved: List<Workout>): ResumeCandidate? {
        val cp = storage.loadTimerCheckpoint() ?: return null
        val match = cp.workout ?: saved.find { it.id == cp.workoutId } ?: return null
        return ResumeCandidate(cp, match)
    }

    private fun rebuildExerciseCatalog(customs: List<Exercise>) {
        val builtInIds = builtInExercises.map { it.id }.toSet()
        val dedupedCustoms = customs
            .filter { it.id !in builtInIds }
            .distinctBy { it.id }
            .take(WodStorage.MAX_CUSTOM_EXERCISES)
        customExercisesList = dedupedCustoms
        exercises = dedupedCustoms + builtInExercises
        exerciseMap = exercises.associateBy { it.id }
    }

    fun allExercises(): List<Exercise> = exercises

    fun validExercisesForCurrentConfig(difficulty: String = _uiState.value.config.difficulty): List<Exercise> {
        val cfg = _uiState.value.config.copy(difficulty = difficulty)
        val forbidden = EngineUtils.buildForbiddenTags(cfg.avoid, injuryMap)
        return exercises.filter { EngineUtils.isExerciseValid(it, cfg, forbidden, requiredMode = "wod") }
    }

    fun strengthSwapCandidates(index: Int): List<Exercise> {
        val state = _uiState.value
        val current = state.workout ?: return emptyList()
        return StrengthGenerator.swapCandidates(current, index, state.config, exercises, injuryMap)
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
        return EngineUtils.isExerciseValid(ex, cfg, forbidden, requiredMode = "wod")
    }

    fun navigate(screen: Screen) {
        if (screen != Screen.ActiveTimer && screen != Screen.ActiveStrength) {
            stopTimerLoop()
            stopStrengthLoop()
            stopTimerService()
            audioCoach.clearSpeechQueue()
        }
        _uiState.update {
            it.copy(
                screen = screen,
                resumeCandidate = if (screen == Screen.Config) findResumeCandidate(it.savedWorkouts) else it.resumeCandidate,
                strengthResumeCandidate = if (screen == Screen.Config) storage.loadStrengthSessionCheckpoint() else it.strengthResumeCandidate
            )
        }
    }

    fun openGuide(tab: GuideTab = _uiState.value.guideTab) {
        stopTimerLoop()
        stopStrengthLoop()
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
        val ui = LocalesUi.get(_uiState.value.lang)
        _uiState.update {
            it.copy(
                activeTooltip = GlossaryCatalog.fromPlainText(
                    title = ui.infoTitle,
                    badge = "",
                    body = text
                )
            )
        }
    }

    fun showTerm(termId: String) {
        val tooltip = GlossaryCatalog.get(termId, _uiState.value.lang) ?: return
        _uiState.update { it.copy(activeTooltip = tooltip) }
    }

    fun clearInfo() {
        _uiState.update { it.copy(activeTooltip = null) }
    }

    fun showExerciseInfo(exercise: Exercise) {
        _uiState.update { it.copy(selectedExerciseInfo = exercise) }
    }

    fun showExerciseInfoById(exerciseId: String) {
        exerciseMap[exerciseId]?.let { showExerciseInfo(it) }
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

    fun setTrainingMode(mode: TrainingMode) {
        updateConfig { it.copy(mode = mode.id) }
    }

    fun updateStrengthConfig(transform: (StrengthConfig) -> StrengthConfig) {
        updateConfig { it.copy(strengthConfig = transform(it.strengthConfig)) }
    }

    fun selectStrengthProgram(program: SplitProgram) {
        val currentSplit = _uiState.value.config.strengthConfig.split
        if (StrengthGenerator.programForSplit(currentSplit) == program) return
        val nextDay = _uiState.value.suggestedNextSplitDays[program.id] ?: program.days.first()
        selectStrengthSplit(nextDay)
    }

    fun selectStrengthSplit(split: String) {
        updateStrengthConfig { sc ->
            val (safeSplit, safeFocus) = StrengthGenerator.normalizeSplitAndFocus(split, sc.focusArea)
            sc.copy(split = safeSplit, focusArea = safeFocus)
        }
    }

    fun selectStrengthFocusArea(area: String?) {
        val current = _uiState.value.config.strengthConfig
        if (area == null || current.focusArea == area) {
            updateStrengthConfig { it.copy(focusArea = null) }
            return
        }
        val compatible = StrengthGenerator.compatibleFocusAreas(current.split)
        if (area in compatible) {
            updateStrengthConfig { it.copy(focusArea = area) }
        } else {
            val targetSplit = StrengthGenerator.naturalSplitForFocus(area)
            updateStrengthConfig { it.copy(split = targetSplit, focusArea = area) }
        }
    }

    private fun computeSuggestedNextDays(history: List<HistoryEntry>): Map<String, String> =
        SplitProgram.entries.mapNotNull { program ->
            StrengthGenerator.suggestedNextDay(program, history)?.let { next -> program.id to next }
        }.toMap()

    fun updateConfig(transform: (WorkoutConfig) -> WorkoutConfig) {
        val next = WodStorage.sanitizeConfig(transform(_uiState.value.config))
        audioCoach.volume = next.volume
        timerEngine?.audioSettings = next.audioSettings
        strengthEngine?.audioSettings = next.audioSettings
        val count = countValidExercises(next)
        _uiState.update { current ->
            val draft = if (TrainingMode.fromId(next.mode) == TrainingMode.STRENGTH) {
                current.customStrengthDraft
            } else {
                current.customWodDraft
            }
            val refreshedLive = evaluateWorkout(draft, next, current.critiqueOptions, current.history)
            val refreshedCritique = current.critiqueTarget?.let {
                evaluateWorkout(it, next, current.critiqueOptions, current.history)
            }
            current.copy(
                config = next,
                validExercisesCount = count,
                liveCustomCritique = refreshedLive,
                critiqueResult = refreshedCritique
            )
        }
        configSaveJob?.cancel()
        configSaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(180L)
            storage.saveConfig(next)
        }
    }

    fun resetConfig() {
        val currentMode = _uiState.value.config.mode
        updateConfig { WorkoutConfig(mode = currentMode) }
    }

    fun generateWorkout() {
        val state = _uiState.value
        val cfg = state.config
        if (countValidExercises(cfg) == 0) return
        val mode = TrainingMode.fromId(cfg.mode)
        val generated = if (mode == TrainingMode.STRENGTH) {
            val recent = state.history
                .filter { TrainingMode.fromId(it.mode) == TrainingMode.STRENGTH }
                .take(3)
                .map { h -> h.exercises.map { it.exercise.id } }
            StrengthGenerator.generateWorkout(cfg, exercises, injuryMap, recent)
        } else {
            val recent = state.history
                .filter { TrainingMode.fromId(it.mode) == TrainingMode.WOD }
                .take(3)
                .map { h ->
                    h.exercises.map { it.exercise.id } + listOfNotNull(h.buyIn?.exercise?.id)
                }
            WorkoutGenerator.generateWorkout(cfg, exercises, injuryMap, recent)
        }
        _uiState.update { it.copy(workout = generated, screen = Screen.Preview) }
    }

    fun clearWorkoutToConfig() {
        stopTimerLoop()
        stopStrengthLoop()
        stopTimerService()
        audioCoach.clearSpeechQueue()
        _uiState.update {
            it.copy(
                workout = null,
                screen = Screen.Config,
                resumeCandidate = findResumeCandidate(it.savedWorkouts),
                strengthResumeCandidate = storage.loadStrengthSessionCheckpoint()
            )
        }
    }

    fun previewWorkout(workout: Workout) {
        _uiState.update { it.copy(workout = workout, screen = Screen.Preview) }
    }

    fun swapExercise(index: Int, newExerciseId: String) {
        val state = _uiState.value
        val current = state.workout ?: return
        val updated = if (TrainingMode.fromId(current.mode) == TrainingMode.STRENGTH) {
            StrengthGenerator.swapExercise(
                workout = current,
                index = index,
                newExerciseId = newExerciseId,
                config = state.config,
                exerciseMap = exerciseMap,
                injuryMap = injuryMap
            )
        } else {
            WorkoutGenerator.swapExercise(
                workout = current,
                index = index,
                newExerciseId = newExerciseId,
                config = state.config,
                exerciseMap = exerciseMap,
                injuryMap = injuryMap
            )
        }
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
        if (TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH) {
            startStrengthSession(workout, returnScreen)
            return
        }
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

    // ---- Strength Session Tracker Lifecycle ----

    fun startStrengthSession(workout: Workout, returnScreen: Screen = Screen.Preview) {
        val state = _uiState.value
        val savedCp = storage.loadStrengthSessionCheckpoint()
        val elapsedNow = SystemClock.elapsedRealtime()
        val epochNow = System.currentTimeMillis()
        val engine = if (savedCp != null && savedCp.workout.id == workout.id && !savedCp.state.isFinished) {
            StrengthSessionEngine.restore(savedCp, state.config.audioSettings, epochNow).also {
                it.resetClock(elapsedNow)
            }
        } else {
            if (savedCp != null) storage.clearStrengthSessionCheckpoint()
            val initial = StrengthSessionEngine.createInitialState(
                workout = workout,
                unit = state.unit,
                lang = state.lang,
                history = state.history,
                liftPRs = state.liftPRs
            )
            StrengthSessionEngine(workout, state.config.audioSettings, initial, elapsedNow)
        }
        resultSavedForActiveRun = false
        strengthReturnScreen = returnScreen
        strengthEngine = engine
        lastStrengthSaveMs = elapsedNow
        _uiState.update {
            it.copy(
                workout = workout,
                screen = Screen.ActiveStrength,
                strengthSession = engine.state,
                strengthResumeCandidate = null
            )
        }
        persistStrengthCheckpointAsync(engine)
        startStrengthLoop()
    }

    fun resumeSavedStrengthSession() {
        val cp = storage.loadStrengthSessionCheckpoint() ?: return
        startStrengthSession(cp.workout, Screen.Config)
    }

    fun dismissStrengthResumeCheckpoint() {
        storage.clearStrengthSessionCheckpoint()
        _uiState.update { it.copy(strengthResumeCandidate = null) }
    }

    private fun startStrengthLoop() {
        strengthJob?.cancel()
        strengthEngine?.let { startStrengthService(it) }
        strengthJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val engine = strengthEngine ?: break
                if (!engine.state.isFinished) {
                    val elapsedNow = SystemClock.elapsedRealtime()
                    val result = engine.tick(elapsedNow)
                    result.events.forEach { handleTimerEvent(it, engine.workout) }
                    _uiState.update { it.copy(strengthSession = result.state) }
                    publishStrengthNotice(engine)
                    if (elapsedNow - lastStrengthSaveMs >= 8000L) {
                        lastStrengthSaveMs = elapsedNow
                        persistStrengthCheckpointAsync(engine)
                    }
                }
            }
        }
    }

    private fun stopStrengthLoop() {
        strengthJob?.cancel()
        strengthJob = null
    }

    private fun persistStrengthCheckpointAsync(engine: StrengthSessionEngine) {
        if (engine.state.isFinished) return
        val snapshot = engine.getSnapshot(System.currentTimeMillis())
        viewModelScope.launch(Dispatchers.IO) {
            storage.saveStrengthSessionCheckpoint(snapshot)
        }
    }

    private fun buildStrengthNotice(engine: StrengthSessionEngine): TimerNotice {
        val st = engine.state
        val ui = LocalesUi.get(_uiState.value.lang)
        val splitLabel = ui.splitNames[st.split] ?: st.split
        val title = engine.workout.title?.takeIf { it.isNotBlank() } ?: "$splitLabel · ${ui.modeStrength}"
        val text = if (st.isResting) {
            val prefix = if (st.restPaused) ui.paused else ui.restTimerLabel
            "$prefix · ${formatNotificationClock(st.restSecondsLeft)} · ${String.format(ui.setsProgressFmt, st.completedSets, st.totalSets)}"
        } else {
            "${String.format(ui.setsProgressFmt, st.completedSets, st.totalSets)} · ${formatNotificationClock(st.elapsedSeconds)}"
        }
        return TimerNotice(
            title = title,
            text = text,
            isPaused = st.restPaused,
            pauseLabel = ui.pause,
            resumeLabel = ui.resume
        )
    }

    private fun publishStrengthNotice(engine: StrengthSessionEngine) {
        if (engine.state.isFinished) {
            stopTimerService()
            return
        }
        val notice = buildStrengthNotice(engine)
        val key = "${notice.title}|${notice.text}|${notice.isPaused}|${notice.pauseLabel}"
        if (key != lastNoticeKey) {
            lastNoticeKey = key
            TimerBus.notice.value = notice
        }
    }

    private fun startStrengthService(engine: StrengthSessionEngine) {
        publishStrengthNotice(engine)
        val app = getApplication<Application>()
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, TimerService::class.java))
        }
    }

    fun toggleStrengthSet(exerciseIndex: Int, setIndex: Int) {
        val engine = strengthEngine ?: return
        val next = engine.toggleSetComplete(exerciseIndex, setIndex)
        audioCoach.vibrateLight()
        _uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
        persistStrengthCheckpointAsync(engine)
    }

    fun updateStrengthWeight(exerciseIndex: Int, setIndex: Int, weight: Double?) {
        val engine = strengthEngine ?: return
        val next = engine.updateSetWeight(exerciseIndex, setIndex, weight)
        _uiState.update { it.copy(strengthSession = next) }
    }

    fun updateStrengthReps(exerciseIndex: Int, setIndex: Int, reps: Int?) {
        val engine = strengthEngine ?: return
        val next = engine.updateSetReps(exerciseIndex, setIndex, reps)
        _uiState.update { it.copy(strengthSession = next) }
    }

    fun addStrengthSet(exerciseIndex: Int) {
        val engine = strengthEngine ?: return
        val next = engine.addSet(exerciseIndex)
        _uiState.update { it.copy(strengthSession = next) }
        persistStrengthCheckpointAsync(engine)
    }

    fun removeStrengthSet(exerciseIndex: Int, setIndex: Int) {
        val engine = strengthEngine ?: return
        val next = engine.removeSet(exerciseIndex, setIndex)
        _uiState.update { it.copy(strengthSession = next) }
        persistStrengthCheckpointAsync(engine)
    }

    fun startStrengthRest(seconds: Int) {
        val engine = strengthEngine ?: return
        val next = engine.startRest(seconds)
        _uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
        persistStrengthCheckpointAsync(engine)
    }

    fun adjustStrengthRest(deltaSeconds: Int) {
        val engine = strengthEngine ?: return
        val next = engine.adjustRest(deltaSeconds)
        _uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
    }

    fun skipStrengthRest() {
        val engine = strengthEngine ?: return
        val next = engine.skipRest()
        _uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
        persistStrengthCheckpointAsync(engine)
    }

    fun toggleStrengthRestPause() {
        val engine = strengthEngine ?: return
        val next = engine.toggleRestPause()
        _uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
    }

    fun finishStrengthSession() {
        audioCoach.clearSpeechQueue()
        val engine = strengthEngine ?: return
        val next = engine.finish()
        storage.clearStrengthSessionCheckpoint()
        stopStrengthLoop()
        stopTimerService()
        _uiState.update { it.copy(strengthSession = next) }
    }

    fun saveStrengthSession(notes: String, selectedPrs: List<DetectedPr>) {
        if (resultSavedForActiveRun) return
        val engine = strengthEngine ?: return
        resultSavedForActiveRun = true
        val session = engine.state
        val workout = engine.workout
        val ui = LocalesUi.get(_uiState.value.lang)
        val volume = StrengthSessionEngine.computeTotalVolume(session.exercises)
        val now = WorkoutGenerator.nowIso()

        if (selectedPrs.isNotEmpty()) {
            val newRecords = selectedPrs.map { pr ->
                LiftPR(
                    id = "pr-${UUID.randomUUID()}",
                    lift = pr.liftName.trim().take(WodStorage.MAX_LIFT_NAME_LEN),
                    weight = pr.weight,
                    reps = pr.reps.coerceIn(1, 100),
                    unit = WodStorage.sanitizeUnit(pr.unit),
                    estimated1RM = pr.estimated1RM.coerceIn(1, 15000),
                    date = now
                )
            }
            val updatedPrs = (newRecords + _uiState.value.liftPRs).take(WodStorage.MAX_PRS)
            storage.saveLiftPRs(updatedPrs)
            _uiState.update { it.copy(liftPRs = updatedPrs) }
        }

        val scoreSummary = buildString {
            append(String.format(ui.setsProgressFmt, session.completedSets, session.totalSets))
            if (volume > 0.0) {
                append(" · ${Calculator.formatPlateWeight(volume)} ${session.unit}")
            }
        }
        val entry = HistoryEntry(
            id = "log-${UUID.randomUUID()}",
            date = now,
            timestamp = now,
            mode = TrainingMode.STRENGTH.id,
            title = workout.title,
            template = workout.strengthSplit ?: workout.template,
            timeCap = workout.timeCap,
            rounds = null,
            ladderScheme = null,
            exercises = workout.exercises,
            buyIn = null,
            isPartner = false,
            difficulty = workout.difficulty,
            focus = workout.strengthGoal ?: workout.focus,
            strengthSplit = workout.strengthSplit ?: workout.template,
            strengthGoal = workout.strengthGoal ?: workout.focus,
            strengthFocus = workout.strengthFocus,
            loggedExercises = session.exercises,
            totalVolume = volume,
            unit = session.unit,
            warmup = workout.warmup,
            strength = null,
            score = scoreSummary.take(WodStorage.MAX_SCORE_LEN),
            notes = notes.trim().take(WodStorage.MAX_NOTES_LEN),
            isPR = selectedPrs.isNotEmpty(),
            timeTaken = maxOf(0, session.elapsedSeconds)
        )
        val updated = (listOf(entry) + _uiState.value.history).take(WodStorage.MAX_HISTORY)
        persistHistory(updated)
        discardStrengthSession()
        if (updated.size >= WodStorage.HISTORY_WARN_AT) {
            showNotice(String.format(ui.logbookNearlyFullFmt, updated.size, WodStorage.MAX_HISTORY))
        }
    }

    fun discardStrengthSession() {
        audioCoach.clearSpeechQueue()
        stopStrengthLoop()
        stopTimerService()
        storage.clearStrengthSessionCheckpoint()
        strengthEngine = null
        val target = when {
            strengthReturnScreen == Screen.History -> Screen.History
            _uiState.value.workout != null -> Screen.Preview
            else -> Screen.Config
        }
        _uiState.update {
            it.copy(
                screen = target,
                strengthSession = null,
                strengthResumeCandidate = null
            )
        }
    }

    // ---- WOD Timer Lifecycle ----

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
        val se = strengthEngine
        if (se != null && !se.state.isFinished) {
            storage.saveStrengthSessionCheckpoint(se.getSnapshot(System.currentTimeMillis()))
        }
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
            mode = workout.mode,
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
        val weekly = WeeklyLoadAnalyzer.summarize(updated)
        _uiState.update { state ->
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                history = updated,
                weeklyLoadSummary = weekly,
                suggestedNextSplitDays = computeSuggestedNextDays(updated),
                liveCustomCritique = evaluateWorkout(draft, state.config, state.critiqueOptions, updated),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, state.critiqueOptions, updated) }
            )
        }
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
        _uiState.update { state ->
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                history = emptyList(),
                weeklyLoadSummary = WeeklyLoadSummary(),
                suggestedNextSplitDays = emptyMap(),
                liveCustomCritique = evaluateWorkout(draft, state.config, state.critiqueOptions, emptyList()),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, state.critiqueOptions, emptyList()) }
            )
        }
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
        _uiState.update { state ->
            val nextEditId = if (exists && state.editingBlueprintId == workout.id) null else state.editingBlueprintId
            state.copy(savedWorkouts = updated, editingBlueprintId = nextEditId)
        }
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
            liftPRs = s.liftPRs,
            gymProfiles = s.gymProfiles.filter { !it.isBuiltIn },
            customExercises = s.customExercises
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
            val loadedHistory = storage.loadHistory()
            val loadedCustomExercises = storage.loadCustomExercises()
            rebuildExerciseCatalog(loadedCustomExercises)
            val profiles = storage.loadAllGymProfiles()
            val weekly = WeeklyLoadAnalyzer.summarize(loadedHistory)
            audioCoach.volume = cfg.volume
            timerEngine?.audioSettings = cfg.audioSettings
            strengthEngine?.audioSettings = cfg.audioSettings
            _uiState.update { current ->
                val draft = if (TrainingMode.fromId(cfg.mode) == TrainingMode.STRENGTH) {
                    current.customStrengthDraft
                } else {
                    current.customWodDraft
                }
                current.copy(
                    config = cfg,
                    history = loadedHistory,
                    savedWorkouts = saved,
                    liftPRs = storage.loadLiftPRs(),
                    allExercises = exercises,
                    customExercises = customExercisesList,
                    gymProfiles = profiles,
                    weeklyLoadSummary = weekly,
                    suggestedNextSplitDays = computeSuggestedNextDays(loadedHistory),
                    resumeCandidate = findResumeCandidate(saved),
                    strengthResumeCandidate = storage.loadStrengthSessionCheckpoint(),
                    validExercisesCount = countValidExercises(cfg),
                    liveCustomCritique = evaluateWorkout(draft, cfg, current.critiqueOptions, loadedHistory),
                    critiqueResult = current.critiqueTarget?.let { evaluateWorkout(it, cfg, current.critiqueOptions, loadedHistory) }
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
        if (TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH) {
            val splitKey = workout.strengthSplit ?: workout.template
            val goalKey = workout.strengthGoal ?: workout.focus
            val splitLabel = ui.splitNames[splitKey] ?: splitKey
            val goalLabel = ui.goalNames[goalKey] ?: goalKey
            val focusSuffix = workout.strengthFocus?.let { f ->
                " · ${String.format(ui.focusBadgeFmt, ui.focusAreaNames[f] ?: f)}"
            }.orEmpty()
            sb.appendLine((workout.title?.takeIf { it.isNotBlank() }?.uppercase() ?: "WOD GEN · ${ui.modeStrength.uppercase()}"))
            sb.appendLine("$splitLabel$focusSuffix · $goalLabel · ${workout.timeCap} ${t.min} (${workout.difficulty})")
            sb.appendLine()
            if (workout.warmup.isNotEmpty()) {
                sb.appendLine(t.warmup)
                workout.warmup.forEach { raw ->
                    sb.appendLine("• ${LocalesExtras.warmupLine(raw, lang, t)}")
                }
                sb.appendLine()
            }
            workout.exercises.forEach { we ->
                val ss = we.supersetGroup?.let { "[${String.format(ui.supersetBadgeFmt, it)}] " }.orEmpty()
                val rx = "${we.sets ?: 3} × ${we.repRange ?: we.reps.asDisplay()}"
                val rest = we.restSeconds?.let { " · ${String.format(ui.restShortFmt, it)}" }.orEmpty()
                sb.appendLine("$ss${EngineUtils.getExerciseName(we.exercise, lang)} — $rx$rest")
            }
            return sb.toString().trim()
        }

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

    // ---- Custom Workout Builder & Offline Critique ----

    fun exerciseMap(): Map<String, Exercise> = exerciseMap

    private fun defaultCustomDraft(mode: TrainingMode, cfg: WorkoutConfig): Workout =
        if (mode == TrainingMode.STRENGTH) {
            Workout(
                id = "custom-str-${UUID.randomUUID()}",
                mode = TrainingMode.STRENGTH.id,
                template = cfg.strengthConfig.split,
                timeCap = cfg.strengthConfig.duration,
                difficulty = cfg.difficulty,
                focus = cfg.strengthConfig.goal,
                strengthSplit = cfg.strengthConfig.split,
                strengthGoal = cfg.strengthConfig.goal,
                strengthFocus = cfg.strengthConfig.focusArea
            )
        } else {
            val tpl = cfg.templateType.takeIf { it != "Random" } ?: "AMRAP"
            Workout(
                id = "custom-wod-${UUID.randomUUID()}",
                mode = TrainingMode.WOD.id,
                template = tpl,
                timeCap = cfg.duration,
                rounds = when (tpl) {
                    "RFT" -> 4
                    "EMOM", "Death By" -> cfg.duration
                    "Tabata" -> cfg.duration.coerceIn(4, 20) * 2
                    "Chipper" -> 1
                    "Ladder" -> 3
                    else -> null
                },
                ladderScheme = if (tpl == "Ladder") "21-15-9" else null,
                isPartner = cfg.isPartner,
                difficulty = cfg.difficulty,
                focus = cfg.focus
            )
        }

    private fun recentSessionsForMode(mode: TrainingMode, history: List<HistoryEntry>): List<List<String>> =
        history.filter { TrainingMode.fromId(it.mode) == mode }
            .take(3)
            .map { h -> h.exercises.map { it.exercise.id } + listOfNotNull(h.buyIn?.exercise?.id) }

    private fun evaluateWorkout(
        workout: Workout,
        config: WorkoutConfig,
        options: CritiqueOptions,
        history: List<HistoryEntry>
    ): WorkoutCritique {
        val recent = recentSessionsForMode(TrainingMode.fromId(workout.mode), history)
        return WorkoutAnalyzer.analyze(
            workout = workout,
            config = config,
            options = options,
            allExercises = exercises,
            injuryMap = injuryMap,
            recentExerciseIds = recent,
            history = history
        )
    }

    private fun scheduleDraftSave(mode: TrainingMode, draft: Workout) {
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(200L)
            storage.saveCustomDraft(mode, draft)
        }
    }

    fun setBuildSubMode(subMode: BuildSubMode) {
        _uiState.update { state ->
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                buildSubMode = subMode,
                liveCustomCritique = evaluateWorkout(draft, state.config, state.critiqueOptions, state.history)
            )
        }
    }

    fun updateCustomDraft(transform: (Workout) -> Workout) {
        val state = _uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val current = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        val updated = transform(current)
        val live = evaluateWorkout(updated, state.config, state.critiqueOptions, state.history)
        _uiState.update { s ->
            if (mode == TrainingMode.STRENGTH) {
                s.copy(customStrengthDraft = updated, liveCustomCritique = live)
            } else {
                s.copy(customWodDraft = updated, liveCustomCritique = live)
            }
        }
        scheduleDraftSave(mode, updated)
    }

    fun addExerciseToCustomDraft(exercise: Exercise, asBuyIn: Boolean = false) {
        updateCustomDraft { draft ->
            val mode = TrainingMode.fromId(draft.mode)
            if (asBuyIn && mode == TrainingMode.WOD) {
                val buyInReps = com.wodgen.ultimate.engine.WorkoutFixer.defaultBuyInReps(
                    exercise, draft.difficulty, draft.timeCap, draft.isPartner
                )
                draft.copy(buyIn = WorkoutExercise(exercise = exercise, reps = buyInReps))
            } else {
                val slot = WorkoutAnalyzer.makeCustomWorkoutExercise(
                    exercise = exercise,
                    mode = mode,
                    template = draft.template,
                    difficulty = draft.difficulty,
                    duration = draft.timeCap,
                    isPartner = draft.isPartner,
                    ladderScheme = draft.ladderScheme,
                    strengthGoal = draft.strengthGoal ?: "Hypertrophy",
                    index = draft.exercises.size
                )
                draft.copy(exercises = draft.exercises + slot)
            }
        }
    }

    fun removeExerciseFromCustomDraft(index: Int) {
        updateCustomDraft { draft ->
            if (index !in draft.exercises.indices) draft
            else draft.copy(exercises = draft.exercises.toMutableList().apply { removeAt(index) }.toList())
        }
    }

    fun clearBuyInFromCustomDraft() {
        updateCustomDraft { it.copy(buyIn = null) }
    }

    fun moveCustomExercise(fromIndex: Int, toIndex: Int) {
        updateCustomDraft { draft ->
            if (fromIndex !in draft.exercises.indices || toIndex !in draft.exercises.indices || fromIndex == toIndex) {
                draft
            } else {
                val list = draft.exercises.toMutableList()
                val item = list.removeAt(fromIndex)
                list.add(toIndex, item)
                draft.copy(exercises = list.toList())
            }
        }
    }

    fun updateCustomExercise(index: Int, transform: (WorkoutExercise) -> WorkoutExercise) {
        updateCustomDraft { draft ->
            if (index !in draft.exercises.indices) draft
            else {
                val list = draft.exercises.toMutableList()
                list[index] = transform(list[index])
                draft.copy(exercises = list.toList())
            }
        }
    }

    fun updateCustomBuyInReps(reps: RepValue) {
        updateCustomDraft { draft ->
            val cur = draft.buyIn ?: return@updateCustomDraft draft
            draft.copy(buyIn = cur.copy(reps = reps))
        }
    }

    fun applyStarterCustomDraft(presetId: String) {
        val state = _uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val starter = WorkoutAnalyzer.buildStarterWorkout(presetId, mode, state.config, exercises, injuryMap)
        updateCustomDraft { starter }
    }

    fun clearCustomDraft() {
        val state = _uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val fresh = defaultCustomDraft(mode, state.config)
        storage.clearCustomDraft(mode)
        _uiState.update { it.copy(editingBlueprintId = null) }
        updateCustomDraft { fresh }
        showNotice(LocalesCritique.get(state.lang).draftClearedNotice)
    }

    fun importParsedWorkout(parsed: ParsedWorkoutDraft, appendToExisting: Boolean = false) {
        val state = _uiState.value
        val targetMode = parsed.mode
        val existing = if (targetMode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        val imported = WorkoutTextParser.toWorkout(
            parsed = parsed,
            config = state.config,
            existingDraft = existing,
            appendToExisting = appendToExisting
        )
        val importedCount = parsed.matchedActiveCount
        if (importedCount == 0) {
            showNotice(LocalesCritique.get(state.lang).pasteNoMovesDetected)
            return
        }
        val nextCfg = if (TrainingMode.fromId(state.config.mode) != targetMode) {
            state.config.copy(mode = targetMode.id)
        } else {
            state.config
        }
        val live = evaluateWorkout(imported, nextCfg, state.critiqueOptions, state.history)
        _uiState.update { s ->
            val preserveEditId = if (appendToExisting) s.editingBlueprintId else null
            if (targetMode == TrainingMode.STRENGTH) {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customStrengthDraft = imported,
                    liveCustomCritique = live,
                    editingBlueprintId = preserveEditId,
                    buildSubMode = BuildSubMode.CUSTOM
                )
            } else {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customWodDraft = imported,
                    liveCustomCritique = live,
                    editingBlueprintId = preserveEditId,
                    buildSubMode = BuildSubMode.CUSTOM
                )
            }
        }
        scheduleDraftSave(targetMode, imported)
        showNotice(String.format(LocalesCritique.get(state.lang).pasteImportedNoticeFmt, importedCount))
    }

    // ---- In-Place Blueprint Editing ----

    fun openBlueprintForEditing(blueprint: Workout) {
        val targetMode = TrainingMode.fromId(blueprint.mode)
        val state = _uiState.value
        val nextCfg = if (TrainingMode.fromId(state.config.mode) != targetMode) {
            state.config.copy(mode = targetMode.id)
        } else {
            state.config
        }
        val live = evaluateWorkout(blueprint, nextCfg, state.critiqueOptions, state.history)
        _uiState.update { s ->
            if (targetMode == TrainingMode.STRENGTH) {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customStrengthDraft = blueprint,
                    liveCustomCritique = live,
                    editingBlueprintId = blueprint.id,
                    buildSubMode = BuildSubMode.CUSTOM,
                    screen = Screen.Config
                )
            } else {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customWodDraft = blueprint,
                    liveCustomCritique = live,
                    editingBlueprintId = blueprint.id,
                    buildSubMode = BuildSubMode.CUSTOM,
                    screen = Screen.Config
                )
            }
        }
        scheduleDraftSave(targetMode, blueprint)
    }

    fun saveEditingBlueprintInPlace() {
        val state = _uiState.value
        val editId = state.editingBlueprintId ?: return
        val mode = TrainingMode.fromId(state.config.mode)
        val draft = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        if (draft.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        val existingSaved = state.savedWorkouts.find { it.id == editId }
        val updatedBlueprint = draft.copy(
            id = editId,
            savedAt = existingSaved?.savedAt ?: draft.savedAt ?: WorkoutGenerator.nowIso()
        )
        val updatedSaved = if (existingSaved != null) {
            state.savedWorkouts.map { if (it.id == editId) updatedBlueprint else it }
        } else {
            listOf(updatedBlueprint) + state.savedWorkouts
        }
        storage.saveSavedWorkouts(updatedSaved)
        val detachedDraft = updatedBlueprint.copy(
            id = if (mode == TrainingMode.STRENGTH) "custom-str-${UUID.randomUUID()}" else "custom-wod-${UUID.randomUUID()}"
        )
        _uiState.update { s ->
            val syncedPreview = if (s.workout?.id == editId) updatedBlueprint else s.workout
            val syncedCritiqueTarget = if (s.critiqueTarget?.id == editId) updatedBlueprint else s.critiqueTarget
            val syncedCritiqueResult = syncedCritiqueTarget?.let {
                evaluateWorkout(it, s.config, s.critiqueOptions, s.history)
            }
            s.copy(
                savedWorkouts = updatedSaved,
                editingBlueprintId = null,
                workout = syncedPreview,
                critiqueTarget = syncedCritiqueTarget,
                critiqueResult = syncedCritiqueResult,
                customWodDraft = if (mode == TrainingMode.WOD) detachedDraft else s.customWodDraft,
                customStrengthDraft = if (mode == TrainingMode.STRENGTH) detachedDraft else s.customStrengthDraft
            )
        }
        scheduleDraftSave(mode, detachedDraft)
        showNotice(LocalesCritique.get(state.lang).blueprintUpdatedNotice)
    }

    fun saveEditingBlueprintAsCopy() {
        val state = _uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val draft = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        if (draft.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        if (state.savedWorkouts.size >= WodStorage.MAX_SAVED_WORKOUTS) {
            showNotice(Locales.get(state.lang).maxSavedMsg)
            return
        }
        val copyWorkout = draft.copy(
            id = "bp-${UUID.randomUUID()}",
            savedAt = WorkoutGenerator.nowIso()
        )
        val updatedSaved = listOf(copyWorkout) + state.savedWorkouts
        storage.saveSavedWorkouts(updatedSaved)
        val detachedDraft = copyWorkout.copy(
            id = if (mode == TrainingMode.STRENGTH) "custom-str-${UUID.randomUUID()}" else "custom-wod-${UUID.randomUUID()}"
        )
        _uiState.update { s ->
            s.copy(
                savedWorkouts = updatedSaved,
                editingBlueprintId = null,
                customWodDraft = if (mode == TrainingMode.WOD) detachedDraft else s.customWodDraft,
                customStrengthDraft = if (mode == TrainingMode.STRENGTH) detachedDraft else s.customStrengthDraft
            )
        }
        scheduleDraftSave(mode, detachedDraft)
        showNotice(LocalesCritique.get(state.lang).blueprintCopiedNotice)
    }

    fun cancelBlueprintEditing() {
        val state = _uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val draft = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        val detached = draft.copy(
            id = if (mode == TrainingMode.STRENGTH) "custom-str-${UUID.randomUUID()}" else "custom-wod-${UUID.randomUUID()}"
        )
        _uiState.update { s ->
            s.copy(
                editingBlueprintId = null,
                customWodDraft = if (mode == TrainingMode.WOD) detached else s.customWodDraft,
                customStrengthDraft = if (mode == TrainingMode.STRENGTH) detached else s.customStrengthDraft
            )
        }
        scheduleDraftSave(mode, detached)
    }

    // ---- Gym Equipment Profiles ----

    fun applyEquipmentProfile(profileId: String) {
        val profile = _uiState.value.gymProfiles.find { it.id == profileId } ?: return
        val c = LocalesCritique.get(_uiState.value.lang)
        updateConfig { cfg ->
            cfg.copy(
                equipment = profile.equipment,
                activeEquipmentProfileId = profile.id
            )
        }
        showNotice(String.format(c.profileAppliedNoticeFmt, LocalesCritique.profileDisplayName(profile, c)))
    }

    fun saveNewEquipmentProfile(name: String) {
        val cleanName = name.trim().take(WodStorage.MAX_PROFILE_NAME_LEN)
        if (cleanName.isEmpty()) return
        val state = _uiState.value
        val customProfiles = state.gymProfiles.filter { !it.isBuiltIn }
        val newProfile = WodStorage.sanitizeEquipmentProfile(
            EquipmentProfile(
                id = "profile-${UUID.randomUUID()}",
                name = cleanName,
                equipment = state.config.equipment,
                isBuiltIn = false
            )
        ) ?: return
        val updatedCustoms = (customProfiles + newProfile).take(WodStorage.MAX_GYM_PROFILES)
        storage.saveCustomGymProfiles(updatedCustoms)
        val allProfiles = EquipmentProfile.builtInDefaults() + updatedCustoms
        _uiState.update { it.copy(gymProfiles = allProfiles) }
        updateConfig { it.copy(activeEquipmentProfileId = newProfile.id) }
        showNotice(String.format(LocalesCritique.get(state.lang).profileSavedNoticeFmt, newProfile.name))
    }

    fun updateEquipmentProfile(profileId: String) {
        val state = _uiState.value
        val target = state.gymProfiles.find { it.id == profileId && !it.isBuiltIn } ?: return
        val updatedCustoms = state.gymProfiles
            .filter { !it.isBuiltIn }
            .map { if (it.id == profileId) it.copy(equipment = state.config.equipment) else it }
        storage.saveCustomGymProfiles(updatedCustoms)
        val allProfiles = EquipmentProfile.builtInDefaults() + updatedCustoms
        _uiState.update { it.copy(gymProfiles = allProfiles) }
        showNotice(String.format(LocalesCritique.get(state.lang).profileUpdatedNoticeFmt, target.name))
    }

    fun deleteEquipmentProfile(profileId: String) {
        val state = _uiState.value
        val updatedCustoms = state.gymProfiles.filter { !it.isBuiltIn && it.id != profileId }
        storage.saveCustomGymProfiles(updatedCustoms)
        val allProfiles = EquipmentProfile.builtInDefaults() + updatedCustoms
        _uiState.update { it.copy(gymProfiles = allProfiles) }
        if (state.config.activeEquipmentProfileId == profileId) {
            val matching = allProfiles.find { it.equipment == state.config.equipment }?.id
            updateConfig { it.copy(activeEquipmentProfileId = matching) }
        }
    }

    // ---- Custom Exercises ----

    fun saveCustomExercise(exercise: Exercise) {
        val sanitized = WodStorage.sanitizeCustomExercise(exercise) ?: return
        val exists = customExercisesList.any { it.id == sanitized.id }
        val updatedCustoms = if (exists) {
            customExercisesList.map { if (it.id == sanitized.id) sanitized else it }
        } else {
            (listOf(sanitized) + customExercisesList).take(WodStorage.MAX_CUSTOM_EXERCISES)
        }
        storage.saveCustomExercises(updatedCustoms)
        rebuildExerciseCatalog(updatedCustoms)
        _uiState.update { state ->
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                allExercises = exercises,
                customExercises = customExercisesList,
                validExercisesCount = countValidExercises(state.config),
                liveCustomCritique = evaluateWorkout(draft, state.config, state.critiqueOptions, state.history),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, state.critiqueOptions, state.history) }
            )
        }
        showNotice(LocalesCritique.get(_uiState.value.lang).customExerciseSavedNotice)
    }

    fun deleteCustomExercise(exerciseId: String) {
        val updatedCustoms = customExercisesList.filterNot { it.id == exerciseId }
        if (updatedCustoms.size == customExercisesList.size) return
        storage.saveCustomExercises(updatedCustoms)
        rebuildExerciseCatalog(updatedCustoms)
        _uiState.update { state ->
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                allExercises = exercises,
                customExercises = customExercisesList,
                validExercisesCount = countValidExercises(state.config),
                liveCustomCritique = evaluateWorkout(draft, state.config, state.critiqueOptions, state.history),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, state.critiqueOptions, state.history) }
            )
        }
        showNotice(LocalesCritique.get(_uiState.value.lang).customExerciseDeletedNotice)
    }

    fun cloneWorkoutToCustomDraft(workout: Workout) {
        val targetMode = TrainingMode.fromId(workout.mode)
        val cloned = workout.copy(id = "custom-${UUID.randomUUID()}")
        val state = _uiState.value
        val nextCfg = if (TrainingMode.fromId(state.config.mode) != targetMode) {
            state.config.copy(mode = targetMode.id)
        } else {
            state.config
        }
        val live = evaluateWorkout(cloned, nextCfg, state.critiqueOptions, state.history)
        _uiState.update { s ->
            val updated = if (targetMode == TrainingMode.STRENGTH) {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customStrengthDraft = cloned,
                    liveCustomCritique = live,
                    editingBlueprintId = null,
                    buildSubMode = BuildSubMode.CUSTOM,
                    screen = Screen.Config
                )
            } else {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customWodDraft = cloned,
                    liveCustomCritique = live,
                    editingBlueprintId = null,
                    buildSubMode = BuildSubMode.CUSTOM,
                    screen = Screen.Config
                )
            }
            updated
        }
        scheduleDraftSave(targetMode, cloned)
        showNotice(LocalesCritique.get(state.lang).clonedToBuilderNotice)
    }

    fun previewCustomDraft() {
        val state = _uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val draft = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        if (draft.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        val prepared = prepareWorkoutForPreview(draft, state.config)
        _uiState.update { it.copy(workout = prepared, screen = Screen.Preview) }
    }

    private fun prepareWorkoutForPreview(source: Workout, cfg: WorkoutConfig): Workout {
        val forbidden = EngineUtils.buildForbiddenTags(cfg.avoid, injuryMap)
        val isStrength = TrainingMode.fromId(source.mode) == TrainingMode.STRENGTH
        val warmup = if (source.warmup.isNotEmpty()) {
            source.warmup
        } else if (isStrength && cfg.strengthConfig.includeWarmup) {
            StrengthGenerator.buildWarmupForWorkout(
                source.strengthSplit ?: source.template,
                source.strengthFocus,
                source.exercises,
                forbidden
            )
        } else if (!isStrength && cfg.includeWarmup) {
            FlowRules.generateWarmupLogic(source.exercises, cfg, forbidden)
        } else {
            emptyList()
        }
        val strengthBlock = if (!isStrength && source.strength == null && cfg.includeStrength) {
            FlowRules.generateStrengthLogic(source.exercises, cfg, forbidden)
        } else {
            source.strength
        }
        return source.copy(
            generatedAt = source.generatedAt.ifEmpty { WorkoutGenerator.nowIso() },
            warmup = warmup,
            strength = strengthBlock
        )
    }

    fun openCritique(workout: Workout, returnScreen: Screen, originIsCustom: Boolean = false) {
        val state = _uiState.value
        if (workout.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        critiqueReturnScreen = returnScreen
        critiqueUndoStack.clear()
        val result = evaluateWorkout(workout, state.config, state.critiqueOptions, state.history)
        _uiState.update {
            it.copy(
                critiqueTarget = workout,
                critiqueResult = result,
                critiqueCanUndo = false,
                critiqueOriginIsCustom = originIsCustom,
                screen = Screen.Critique
            )
        }
    }

    fun closeCritique() {
        val dest = critiqueReturnScreen
        _uiState.update { it.copy(screen = dest) }
    }

    fun toggleCritiqueProfileCheck() {
        _uiState.update { state ->
            val nextOpts = state.critiqueOptions.copy(
                checkEquipmentAndInjuries = !state.critiqueOptions.checkEquipmentAndInjuries
            )
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                critiqueOptions = nextOpts,
                liveCustomCritique = evaluateWorkout(draft, state.config, nextOpts, state.history),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, nextOpts, state.history) }
            )
        }
    }

    fun toggleCritiqueRecoveryCheck() {
        _uiState.update { state ->
            val nextOpts = state.critiqueOptions.copy(
                checkRecentHistory = !state.critiqueOptions.checkRecentHistory
            )
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                critiqueOptions = nextOpts,
                liveCustomCritique = evaluateWorkout(draft, state.config, nextOpts, state.history),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, nextOpts, state.history) }
            )
        }
    }

    private fun syncMutatedCritiqueWorkout(updated: Workout, state: WodUiState) {
        val nextCritique = evaluateWorkout(updated, state.config, state.critiqueOptions, state.history)
        val mode = TrainingMode.fromId(updated.mode)
        val isSaved = state.savedWorkouts.any { it.id == updated.id }
        val updatedSaved = if (isSaved) {
            state.savedWorkouts.map { if (it.id == updated.id) updated else it }
        } else {
            state.savedWorkouts
        }
        if (isSaved) {
            storage.saveSavedWorkouts(updatedSaved)
        }
        if (state.critiqueOriginIsCustom) {
            scheduleDraftSave(mode, updated)
        }
        _uiState.update { s ->
            val syncedWodDraft = if (s.critiqueOriginIsCustom && mode == TrainingMode.WOD) updated else s.customWodDraft
            val syncedStrDraft = if (s.critiqueOriginIsCustom && mode == TrainingMode.STRENGTH) updated else s.customStrengthDraft
            val syncedPreview = if (s.workout?.id == updated.id) updated else s.workout
            val activeDraft = if (TrainingMode.fromId(s.config.mode) == TrainingMode.STRENGTH) syncedStrDraft else syncedWodDraft
            s.copy(
                critiqueTarget = updated,
                critiqueResult = nextCritique,
                critiqueCanUndo = critiqueUndoStack.isNotEmpty(),
                workout = syncedPreview,
                savedWorkouts = updatedSaved,
                customWodDraft = syncedWodDraft,
                customStrengthDraft = syncedStrDraft,
                liveCustomCritique = evaluateWorkout(activeDraft, s.config, s.critiqueOptions, s.history)
            )
        }
    }

    fun applyCritiqueFix(fix: CritiqueFix) {
        val state = _uiState.value
        val target = state.critiqueTarget ?: return
        val beforeScore = state.critiqueResult?.score ?: 0
        val updated = WorkoutAnalyzer.applyFix(target, fix, state.config, exercises, injuryMap)
        if (updated == target) return
        critiqueUndoStack.addLast(target)
        if (critiqueUndoStack.size > 15) critiqueUndoStack.removeFirst()
        syncMutatedCritiqueWorkout(updated, state)
        val afterScore = _uiState.value.critiqueResult?.score ?: beforeScore
        val c = LocalesCritique.get(state.lang)
        showNotice(
            if (afterScore != beforeScore) String.format(c.scoreDeltaNoticeFmt, beforeScore, afterScore)
            else c.fixAppliedNotice
        )
    }

    fun applyAllCritiqueFixes() {
        val state = _uiState.value
        val target = state.critiqueTarget ?: return
        val beforeScore = state.critiqueResult?.score ?: 0
        val recent = recentSessionsForMode(TrainingMode.fromId(target.mode), state.history)
        val updated = WorkoutAnalyzer.applyAllFixes(
            workout = target,
            config = state.config,
            options = state.critiqueOptions,
            allExercises = exercises,
            injuryMap = injuryMap,
            recentExerciseIds = recent,
            history = state.history
        )
        if (updated == target) return
        critiqueUndoStack.addLast(target)
        if (critiqueUndoStack.size > 15) critiqueUndoStack.removeFirst()
        syncMutatedCritiqueWorkout(updated, state)
        val afterScore = _uiState.value.critiqueResult?.score ?: beforeScore
        val c = LocalesCritique.get(state.lang)
        showNotice(String.format(c.scoreDeltaNoticeFmt, beforeScore, afterScore))
    }

    fun undoCritiqueFix() {
        val state = _uiState.value
        if (critiqueUndoStack.isEmpty()) return
        val prev = critiqueUndoStack.removeLast()
        syncMutatedCritiqueWorkout(prev, state)
        showNotice(LocalesCritique.get(state.lang).fixRevertedNotice)
    }

    fun runCritiquedWorkout() {
        val state = _uiState.value
        val target = state.critiqueTarget ?: return
        if (target.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        val prepared = prepareWorkoutForPreview(target, state.config)
        _uiState.update { it.copy(workout = prepared, screen = Screen.Preview) }
    }

    fun editCritiquedWorkoutInBuilder() {
        val state = _uiState.value
        val target = state.critiqueTarget ?: return
        if (state.savedWorkouts.any { it.id == target.id }) {
            openBlueprintForEditing(target)
        } else {
            cloneWorkoutToCustomDraft(target)
        }
    }

    override fun onCleared() {
        super.onCleared()
        configSaveJob?.cancel()
        storage.saveConfig(_uiState.value.config)
        draftSaveJob?.cancel()
        storage.saveCustomDraft(TrainingMode.WOD, _uiState.value.customWodDraft)
        storage.saveCustomDraft(TrainingMode.STRENGTH, _uiState.value.customStrengthDraft)
        historySaveJob?.cancel()
        synchronized(historyLock) {
            if (historyDirty) {
                storage.saveHistoryList(_uiState.value.history)
                historyDirty = false
            }
        }
        stopTimerLoop()
        stopStrengthLoop()
        stopTimerService()
        audioCoach.release()
    }
}
