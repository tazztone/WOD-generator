package com.wodgen.ultimate.ui

import android.app.Application
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.wodgen.ultimate.audio.AudioCoach
import com.wodgen.ultimate.data.AudioSettings
import com.wodgen.ultimate.data.DetectedPr
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TimerEvent
import com.wodgen.ultimate.data.TimerState
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.engine.Calculator
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.StrengthSessionEngine
import com.wodgen.ultimate.engine.TimerEngine
import com.wodgen.ultimate.engine.WorkoutGenerator
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.timer.TimerBus
import com.wodgen.ultimate.timer.TimerNotice
import com.wodgen.ultimate.timer.TimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Coordinates active WOD interval timer and Strength training sessions:
 * 100 ms tick loops, foreground TimerService notifications, checkpoint persistence, and AudioCoach cues.
 */
internal class ActiveSessionCoordinator(
    private val app: Application,
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<WodUiState>,
    private val storage: WodStorage,
    private val audioCoach: AudioCoach,
    private val persistHistory: (List<HistoryEntry>) -> Unit,
    private val showNotice: (String) -> Unit,
    private val findResumeCandidate: (List<Workout>) -> ResumeCandidate?
) {
    private var timerEngine: TimerEngine? = null
    private var timerJob: Job? = null
    private var strengthEngine: StrengthSessionEngine? = null
    private var strengthJob: Job? = null
    private var lastCheckpointRound: Int = 1
    private var lastCheckpointStatus: String = "pre"
    private var lastCheckpointPaused: Boolean = false
    private var lastPeriodicSaveMs: Long = 0L
    private var lastStrengthSaveMs: Long = 0L
    private var lastNoticeKey: String? = null
    private var resultSavedForActiveRun: Boolean = false
    private var timerReturnScreen: Screen = Screen.Preview
    private var strengthReturnScreen: Screen = Screen.Preview

    fun updateAudioSettings(settings: AudioSettings) {
        timerEngine?.audioSettings = settings
        strengthEngine?.audioSettings = settings
    }

    fun handleTogglePauseCommand() {
        val se = strengthEngine
        if (se != null && !se.state.isFinished) {
            if (se.state.isResting) toggleStrengthRestPause()
            return
        }
        val engine = timerEngine ?: return
        if (engine.state.status != "finished") {
            setTimerPaused(!engine.state.isPaused)
        }
    }

    fun stopAllActiveServices() {
        stopTimerLoop()
        stopStrengthLoop()
        stopTimerService()
        audioCoach.clearSpeechQueue()
    }

    fun startWorkout(workout: Workout, returnScreen: Screen = Screen.Preview) {
        if (TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH) {
            startStrengthSession(workout, returnScreen)
            return
        }
        val cfg = uiState.value.config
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
        uiState.update {
            it.copy(
                workout = workout,
                screen = Screen.ActiveTimer,
                timerState = engine.state,
                phaseDuration = engine.getPhaseDuration(),
                resumeCandidate = null
            )
        }
        if (autoFinishedWhileAway) {
            showNotice(Locales.get(uiState.value.lang).greatJob)
        } else {
            startTimerLoop()
        }
    }

    fun dismissResumeCheckpoint() {
        storage.clearTimerCheckpoint()
        uiState.update { it.copy(resumeCandidate = null) }
    }

    // ---- Strength Session Tracker Lifecycle ----

    fun startStrengthSession(workout: Workout, returnScreen: Screen = Screen.Preview) {
        val state = uiState.value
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
        uiState.update {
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
        uiState.update { it.copy(strengthResumeCandidate = null) }
    }

    private fun startStrengthLoop() {
        strengthJob?.cancel()
        strengthEngine?.let { startStrengthService(it) }
        strengthJob = scope.launch {
            while (true) {
                delay(100L)
                val engine = strengthEngine ?: break
                if (!engine.state.isFinished) {
                    val elapsedNow = SystemClock.elapsedRealtime()
                    val result = engine.tick(elapsedNow)
                    result.events.forEach { handleTimerEvent(it, engine.workout) }
                    uiState.update { it.copy(strengthSession = result.state) }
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
        scope.launch(Dispatchers.IO) {
            storage.saveStrengthSessionCheckpoint(snapshot)
        }
    }

    private fun buildStrengthNotice(engine: StrengthSessionEngine): TimerNotice {
        val st = engine.state
        val ui = LocalesUi.get(uiState.value.lang)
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
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, TimerService::class.java))
        }
    }

    fun toggleStrengthSet(exerciseIndex: Int, setIndex: Int) {
        val engine = strengthEngine ?: return
        val next = engine.toggleSetComplete(exerciseIndex, setIndex)
        audioCoach.vibrateLight()
        uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
        persistStrengthCheckpointAsync(engine)
    }

    fun updateStrengthWeight(exerciseIndex: Int, setIndex: Int, weight: Double?) {
        val engine = strengthEngine ?: return
        val next = engine.updateSetWeight(exerciseIndex, setIndex, weight)
        uiState.update { it.copy(strengthSession = next) }
    }

    fun updateStrengthReps(exerciseIndex: Int, setIndex: Int, reps: Int?) {
        val engine = strengthEngine ?: return
        val next = engine.updateSetReps(exerciseIndex, setIndex, reps)
        uiState.update { it.copy(strengthSession = next) }
    }

    fun addStrengthSet(exerciseIndex: Int) {
        val engine = strengthEngine ?: return
        val next = engine.addSet(exerciseIndex)
        uiState.update { it.copy(strengthSession = next) }
        persistStrengthCheckpointAsync(engine)
    }

    fun removeStrengthSet(exerciseIndex: Int, setIndex: Int) {
        val engine = strengthEngine ?: return
        val next = engine.removeSet(exerciseIndex, setIndex)
        uiState.update { it.copy(strengthSession = next) }
        persistStrengthCheckpointAsync(engine)
    }

    fun startStrengthRest(seconds: Int) {
        val engine = strengthEngine ?: return
        val next = engine.startRest(seconds)
        uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
        persistStrengthCheckpointAsync(engine)
    }

    fun adjustStrengthRest(deltaSeconds: Int) {
        val engine = strengthEngine ?: return
        val next = engine.adjustRest(deltaSeconds)
        uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
    }

    fun skipStrengthRest() {
        val engine = strengthEngine ?: return
        val next = engine.skipRest()
        uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
        persistStrengthCheckpointAsync(engine)
    }

    fun toggleStrengthRestPause() {
        val engine = strengthEngine ?: return
        val next = engine.toggleRestPause()
        uiState.update { it.copy(strengthSession = next) }
        publishStrengthNotice(engine)
    }

    fun finishStrengthSession() {
        audioCoach.clearSpeechQueue()
        val engine = strengthEngine ?: return
        val next = engine.finish()
        storage.clearStrengthSessionCheckpoint()
        stopStrengthLoop()
        stopTimerService()
        uiState.update { it.copy(strengthSession = next) }
    }

    fun saveStrengthSession(notes: String, selectedPrs: List<DetectedPr>) {
        if (resultSavedForActiveRun) return
        val engine = strengthEngine ?: return
        resultSavedForActiveRun = true
        val session = engine.state
        val workout = engine.workout
        val ui = LocalesUi.get(uiState.value.lang)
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
            val updatedPrs = (newRecords + uiState.value.liftPRs).take(WodStorage.MAX_PRS)
            storage.saveLiftPRs(updatedPrs)
            uiState.update { it.copy(liftPRs = updatedPrs) }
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
        val updated = (listOf(entry) + uiState.value.history).take(WodStorage.MAX_HISTORY)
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
            uiState.value.workout != null -> Screen.Preview
            else -> Screen.Config
        }
        uiState.update {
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
        val lang = uiState.value.lang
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
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, TimerService::class.java))
        }
    }

    private fun stopTimerService() {
        lastNoticeKey = null
        TimerBus.notice.value = null
        runCatching {
            app.stopService(Intent(app, TimerService::class.java))
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerEngine?.let { startTimerService(it) }
        timerJob = scope.launch {
            while (true) {
                delay(100L)
                val engine = timerEngine ?: break
                if (!engine.state.isPaused && engine.state.status != "finished") {
                    val elapsedNow = SystemClock.elapsedRealtime()
                    val result = engine.tick(elapsedNow)
                    result.events.forEach { handleTimerEvent(it, engine.workout) }
                    uiState.update {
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
            scope.launch(Dispatchers.IO) {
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
        uiState.update { it.copy(timerState = result.state, phaseDuration = engine.getPhaseDuration()) }
        publishTimerNotice(engine)
        maybePersistCheckpoint(engine, SystemClock.elapsedRealtime())
    }

    fun setTimerPaused(paused: Boolean) {
        val engine = timerEngine ?: return
        val elapsedNow = SystemClock.elapsedRealtime()
        val next = engine.setPaused(paused, elapsedNow)
        uiState.update { it.copy(timerState = next, phaseDuration = engine.getPhaseDuration()) }
        publishTimerNotice(engine)
        maybePersistCheckpoint(engine, elapsedNow)
    }

    fun setTimerRound(round: Int) {
        val engine = timerEngine ?: return
        val next = engine.setRound(round)
        uiState.update { it.copy(timerState = next) }
        publishTimerNotice(engine)
        maybePersistCheckpoint(engine, SystemClock.elapsedRealtime())
    }

    fun finishTimerWorkout() {
        audioCoach.clearSpeechQueue()
        val engine = timerEngine ?: return
        val next = engine.finish()
        storage.clearTimerCheckpoint()
        stopTimerService()
        uiState.update { it.copy(timerState = next, phaseDuration = engine.getPhaseDuration()) }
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
            uiState.value.workout != null -> Screen.Preview
            else -> Screen.Config
        }
        uiState.update {
            it.copy(
                screen = target,
                resumeCandidate = findResumeCandidate(it.savedWorkouts)
            )
        }
    }

    fun saveWorkoutResult(workout: Workout, score: String, notes: String, isPR: Boolean, timeTaken: Int) {
        if (resultSavedForActiveRun) return
        resultSavedForActiveRun = true
        val ui = LocalesUi.get(uiState.value.lang)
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
        val updated = (listOf(stamped) + uiState.value.history).take(WodStorage.MAX_HISTORY)
        persistHistory(updated)
        exitTimerToPreview(discardCheckpoint = true)
        if (updated.size >= WodStorage.HISTORY_WARN_AT) {
            showNotice(String.format(ui.logbookNearlyFullFmt, updated.size, WodStorage.MAX_HISTORY))
        }
    }

    private fun handleTimerEvent(event: TimerEvent, workout: Workout) {
        val lang = uiState.value.lang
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
}
