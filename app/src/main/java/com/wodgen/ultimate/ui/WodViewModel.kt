package com.wodgen.ultimate.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wodgen.ultimate.audio.AudioCoach
import com.wodgen.ultimate.data.DetectedPr
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.ExerciseRepository
import com.wodgen.ultimate.data.GlossaryCatalog
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.StrengthConfig
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.engine.CritiqueFix
import com.wodgen.ultimate.engine.CritiqueOptions
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ParsedWorkoutDraft
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.SplitProgram
import com.wodgen.ultimate.engine.StrengthGenerator
import com.wodgen.ultimate.engine.WeeklyLoadAnalyzer
import com.wodgen.ultimate.engine.WeeklyLoadSummary
import com.wodgen.ultimate.engine.WorkoutGenerator
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.timer.TimerBus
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

class WodViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = WodStorage(application)
    private val audioCoach = AudioCoach(application)
    private val builtInExercises: List<Exercise> = ExerciseRepository.loadExercises(application)
    private var customExercisesList: List<Exercise> = emptyList()
    private var exercises: List<Exercise> = builtInExercises
    private var exerciseMap: Map<String, Exercise> = builtInExercises.associateBy { it.id }
    private val injuryMap: Map<String, List<String>> = ExerciseRepository.loadInjuryMap(application)

    private var noticeJob: Job? = null
    private var configSaveJob: Job? = null
    private var historySaveJob: Job? = null
    private val historyLock = Any()
    private var historyGeneration: Long = 0L
    @Volatile
    private var historyDirty: Boolean = false

    private val _uiState = MutableStateFlow(WodUiState())
    val uiState: StateFlow<WodUiState> = _uiState.asStateFlow()

    private val sessions = ActiveSessionCoordinator(
        app = application,
        scope = viewModelScope,
        uiState = _uiState,
        storage = storage,
        audioCoach = audioCoach,
        persistHistory = ::persistHistory,
        showNotice = ::showNotice,
        findResumeCandidate = ::findResumeCandidate
    )

    private lateinit var critique: CritiqueCoordinator
    private lateinit var customBuilder: CustomBuilderCoordinator

    // Held in ViewModel so rotating while the POST_NOTIFICATIONS dialog is open doesn't cancel start.
    private var pendingStart: Pair<Workout, Screen>? = null

    init {
        customBuilder = CustomBuilderCoordinator(
            scope = viewModelScope,
            uiState = _uiState,
            storage = storage,
            injuryMap = injuryMap,
            allExercises = { exercises },
            customExercises = { customExercisesList },
            rebuildExerciseCatalog = ::rebuildExerciseCatalog,
            countValidExercises = ::countValidExercises,
            evaluateWorkout = { w, cfg, opts, hist -> critique.evaluateWorkout(w, cfg, opts, hist) },
            updateConfig = ::updateConfig,
            showNotice = ::showNotice
        )
        critique = CritiqueCoordinator(
            uiState = _uiState,
            storage = storage,
            injuryMap = injuryMap,
            allExercises = { exercises },
            scheduleDraftSave = customBuilder::scheduleDraftSave,
            prepareWorkoutForPreview = customBuilder::prepareWorkoutForPreview,
            openBlueprintForEditing = customBuilder::openBlueprintForEditing,
            cloneWorkoutToCustomDraft = customBuilder::cloneWorkoutToCustomDraft,
            showNotice = ::showNotice
        )

        val cfg = storage.loadConfig()
        val lang = storage.loadLanguage()
        val unit = storage.loadUnit()
        val history = storage.loadHistory()
        val saved = storage.loadSavedWorkouts()
        val prs = storage.loadLiftPRs()
        val loadedCustomExercises = storage.loadCustomExercises()
        rebuildExerciseCatalog(loadedCustomExercises)
        val profiles = storage.loadAllGymProfiles()
        val wodDraft = storage.loadCustomDraft(TrainingMode.WOD) ?: customBuilder.defaultCustomDraft(TrainingMode.WOD, cfg)
        val strDraft = storage.loadCustomDraft(TrainingMode.STRENGTH) ?: customBuilder.defaultCustomDraft(TrainingMode.STRENGTH, cfg)
        audioCoach.volume = cfg.volume

        val activeDraft = if (TrainingMode.fromId(cfg.mode) == TrainingMode.STRENGTH) strDraft else wodDraft
        val initialCritique = critique.evaluateWorkout(activeDraft, cfg, CritiqueOptions(), history)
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
                    sessions.handleTogglePauseCommand()
                }
            }
        }
    }

    fun hasAskedNotifications(): Boolean = storage.hasAskedNotifications()
    fun markNotificationsAsked() = storage.markNotificationsAsked()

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
    fun exerciseMap(): Map<String, Exercise> = exerciseMap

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
            sessions.stopAllActiveServices()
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
        sessions.stopAllActiveServices()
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
        sessions.updateAudioSettings(next.audioSettings)
        val count = countValidExercises(next)
        _uiState.update { current ->
            val draft = if (TrainingMode.fromId(next.mode) == TrainingMode.STRENGTH) {
                current.customStrengthDraft
            } else {
                current.customWodDraft
            }
            val refreshedLive = critique.evaluateWorkout(draft, next, current.critiqueOptions, current.history)
            val refreshedCritique = current.critiqueTarget?.let {
                critique.evaluateWorkout(it, next, current.critiqueOptions, current.history)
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
        sessions.stopAllActiveServices()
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

    // ---- Active Timer & Strength Session Delegates ----

    fun startWorkout(workout: Workout, returnScreen: Screen = Screen.Preview) =
        sessions.startWorkout(workout, returnScreen)
    fun dismissResumeCheckpoint() = sessions.dismissResumeCheckpoint()
    fun startStrengthSession(workout: Workout, returnScreen: Screen = Screen.Preview) =
        sessions.startStrengthSession(workout, returnScreen)
    fun resumeSavedStrengthSession() = sessions.resumeSavedStrengthSession()
    fun dismissStrengthResumeCheckpoint() = sessions.dismissStrengthResumeCheckpoint()
    fun toggleStrengthSet(exerciseIndex: Int, setIndex: Int) = sessions.toggleStrengthSet(exerciseIndex, setIndex)
    fun updateStrengthWeight(exerciseIndex: Int, setIndex: Int, weight: Double?) =
        sessions.updateStrengthWeight(exerciseIndex, setIndex, weight)
    fun updateStrengthReps(exerciseIndex: Int, setIndex: Int, reps: Int?) =
        sessions.updateStrengthReps(exerciseIndex, setIndex, reps)
    fun addStrengthSet(exerciseIndex: Int) = sessions.addStrengthSet(exerciseIndex)
    fun removeStrengthSet(exerciseIndex: Int, setIndex: Int) = sessions.removeStrengthSet(exerciseIndex, setIndex)
    fun startStrengthRest(seconds: Int) = sessions.startStrengthRest(seconds)
    fun adjustStrengthRest(deltaSeconds: Int) = sessions.adjustStrengthRest(deltaSeconds)
    fun skipStrengthRest() = sessions.skipStrengthRest()
    fun toggleStrengthRestPause() = sessions.toggleStrengthRestPause()
    fun finishStrengthSession() = sessions.finishStrengthSession()
    fun saveStrengthSession(notes: String, selectedPrs: List<DetectedPr>) =
        sessions.saveStrengthSession(notes, selectedPrs)
    fun discardStrengthSession() = sessions.discardStrengthSession()
    fun persistTimerOnBackground() = sessions.persistTimerOnBackground()
    fun skipPreCountdown() = sessions.skipPreCountdown()
    fun setTimerPaused(paused: Boolean) = sessions.setTimerPaused(paused)
    fun setTimerRound(round: Int) = sessions.setTimerRound(round)
    fun finishTimerWorkout() = sessions.finishTimerWorkout()
    fun exitTimerToPreview(discardCheckpoint: Boolean) = sessions.exitTimerToPreview(discardCheckpoint)
    fun saveWorkoutResult(workout: Workout, score: String, notes: String, isPR: Boolean, timeTaken: Int) =
        sessions.saveWorkoutResult(workout, score, notes, isPR, timeTaken)

    // ---- History, Saved Blueprints, PRs & Backup ----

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
                liveCustomCritique = critique.evaluateWorkout(draft, state.config, state.critiqueOptions, updated),
                critiqueResult = state.critiqueTarget?.let { critique.evaluateWorkout(it, state.config, state.critiqueOptions, updated) }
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
                liveCustomCritique = critique.evaluateWorkout(draft, state.config, state.critiqueOptions, emptyList()),
                critiqueResult = state.critiqueTarget?.let { critique.evaluateWorkout(it, state.config, state.critiqueOptions, emptyList()) }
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
            sessions.updateAudioSettings(cfg.audioSettings)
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
                    liveCustomCritique = critique.evaluateWorkout(draft, cfg, current.critiqueOptions, loadedHistory),
                    critiqueResult = current.critiqueTarget?.let { critique.evaluateWorkout(it, cfg, current.critiqueOptions, loadedHistory) }
                )
            }
            showNotice(LocalesUi.get(_uiState.value.lang).backupRestored)
        }
        return ok
    }

    fun formatShareText(workout: Workout): String =
        WorkoutShareFormatter.format(workout, _uiState.value.lang)

    // ---- Custom Workout Builder, Blueprints, Profiles & Custom Exercises Delegates ----

    fun setBuildSubMode(subMode: BuildSubMode) = customBuilder.setBuildSubMode(subMode)
    fun updateCustomDraft(transform: (Workout) -> Workout) = customBuilder.updateCustomDraft(transform)
    fun addExerciseToCustomDraft(exercise: Exercise, asBuyIn: Boolean = false) =
        customBuilder.addExerciseToCustomDraft(exercise, asBuyIn)
    fun removeExerciseFromCustomDraft(index: Int) = customBuilder.removeExerciseFromCustomDraft(index)
    fun clearBuyInFromCustomDraft() = customBuilder.clearBuyInFromCustomDraft()
    fun moveCustomExercise(fromIndex: Int, toIndex: Int) = customBuilder.moveCustomExercise(fromIndex, toIndex)
    fun updateCustomExercise(index: Int, transform: (WorkoutExercise) -> WorkoutExercise) =
        customBuilder.updateCustomExercise(index, transform)
    fun updateCustomBuyInReps(reps: RepValue) = customBuilder.updateCustomBuyInReps(reps)
    fun applyStarterCustomDraft(presetId: String) = customBuilder.applyStarterCustomDraft(presetId)
    fun clearCustomDraft() = customBuilder.clearCustomDraft()
    fun importParsedWorkout(parsed: ParsedWorkoutDraft, appendToExisting: Boolean = false) =
        customBuilder.importParsedWorkout(parsed, appendToExisting)
    fun openBlueprintForEditing(blueprint: Workout) = customBuilder.openBlueprintForEditing(blueprint)
    fun saveEditingBlueprintInPlace() = customBuilder.saveEditingBlueprintInPlace()
    fun saveEditingBlueprintAsCopy() = customBuilder.saveEditingBlueprintAsCopy()
    fun cancelBlueprintEditing() = customBuilder.cancelBlueprintEditing()
    fun applyEquipmentProfile(profileId: String) = customBuilder.applyEquipmentProfile(profileId)
    fun saveNewEquipmentProfile(name: String) = customBuilder.saveNewEquipmentProfile(name)
    fun updateEquipmentProfile(profileId: String) = customBuilder.updateEquipmentProfile(profileId)
    fun deleteEquipmentProfile(profileId: String) = customBuilder.deleteEquipmentProfile(profileId)
    fun saveCustomExercise(exercise: Exercise) = customBuilder.saveCustomExercise(exercise)
    fun deleteCustomExercise(exerciseId: String) = customBuilder.deleteCustomExercise(exerciseId)
    fun cloneWorkoutToCustomDraft(workout: Workout) = customBuilder.cloneWorkoutToCustomDraft(workout)
    fun previewCustomDraft() = customBuilder.previewCustomDraft()

    // ---- Offline Workout Critique Delegates ----

    fun openCritique(workout: Workout, returnScreen: Screen, originIsCustom: Boolean = false) =
        critique.openCritique(workout, returnScreen, originIsCustom)
    fun closeCritique() = critique.closeCritique()
    fun toggleCritiqueProfileCheck() = critique.toggleCritiqueProfileCheck()
    fun toggleCritiqueRecoveryCheck() = critique.toggleCritiqueRecoveryCheck()
    fun applyCritiqueFix(fix: CritiqueFix) = critique.applyCritiqueFix(fix)
    fun applyAllCritiqueFixes() = critique.applyAllCritiqueFixes()
    fun undoCritiqueFix() = critique.undoCritiqueFix()
    fun runCritiquedWorkout() = critique.runCritiquedWorkout()
    fun editCritiquedWorkoutInBuilder() = critique.editCritiquedWorkoutInBuilder()

    override fun onCleared() {
        super.onCleared()
        configSaveJob?.cancel()
        storage.saveConfig(_uiState.value.config)
        customBuilder.flushOnCleared()
        historySaveJob?.cancel()
        synchronized(historyLock) {
            if (historyDirty) {
                storage.saveHistoryList(_uiState.value.history)
                historyDirty = false
            }
        }
        sessions.stopAllActiveServices()
        audioCoach.release()
    }
}
