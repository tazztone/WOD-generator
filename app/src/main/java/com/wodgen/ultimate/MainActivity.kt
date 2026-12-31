package com.wodgen.ultimate

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.ui.Screen
import com.wodgen.ultimate.ui.WodViewModel
import com.wodgen.ultimate.ui.components.ExerciseDetailModal
import com.wodgen.ultimate.ui.components.PreferencesDialog
import com.wodgen.ultimate.ui.components.StyleInfoModal
import com.wodgen.ultimate.ui.components.TermTooltipBottomSheet
import com.wodgen.ultimate.ui.screens.ActiveStrengthScreen
import com.wodgen.ultimate.ui.screens.ActiveTimerScreen
import com.wodgen.ultimate.ui.screens.ConfigScreen
import com.wodgen.ultimate.ui.screens.CritiqueScreen
import com.wodgen.ultimate.ui.screens.GuideScreen
import com.wodgen.ultimate.ui.screens.GuideTab
import com.wodgen.ultimate.ui.screens.HistoryScreen
import com.wodgen.ultimate.ui.screens.OneRepMaxScreen
import com.wodgen.ultimate.ui.screens.PreviewScreen
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import com.wodgen.ultimate.ui.theme.WodGenTheme

class MainActivity : ComponentActivity() {
    private val viewModel: WodViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            WodGenApp(viewModel = viewModel)
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.persistTimerOnBackground()
    }
}

@Composable
private fun WodGenApp(viewModel: WodViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeMode = when (state.screen) {
        Screen.Preview, Screen.ActiveTimer, Screen.ActiveStrength ->
            TrainingMode.fromId(state.workout?.mode ?: state.config.mode)
        Screen.Critique ->
            TrainingMode.fromId(state.critiqueTarget?.mode ?: state.config.mode)
        else -> TrainingMode.fromId(state.config.mode)
    }

    WodGenTheme(mode = activeMode) {
        WodGenAppContent(viewModel = viewModel, state = state)
    }
}

@Composable
private fun WodGenAppContent(
    viewModel: WodViewModel,
    state: com.wodgen.ultimate.ui.WodUiState
) {
    val accent = LocalModeAccent.current
    val isFullScreenSession = state.screen == Screen.ActiveTimer || state.screen == Screen.ActiveStrength
    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.consumePendingStart()
    }
    val startWorkoutWithNotifPrompt: (Workout, Screen) -> Unit = { workout, returnScreen ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !viewModel.hasAskedNotifications() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.markNotificationsAsked()
            viewModel.setPendingStart(workout, returnScreen)
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startWorkout(workout, returnScreen)
        }
    }

    val ui = LocalesUi.get(state.lang)

    // Exercise detail modal
    ExerciseDetailModal(
        exercise = state.selectedExerciseInfo,
        guideEntry = state.selectedExerciseInfo?.let { state.exerciseGuides[it.id] },
        lang = state.lang,
        onShowTerm = viewModel::showTerm,
        onDismiss = viewModel::clearExerciseInfo
    )

    // Workout style info modal
    StyleInfoModal(
        styleId = state.selectedStyleInfoId,
        lang = state.lang,
        onDismiss = viewModel::clearStyleInfo,
        onOpenStylesGuide = { viewModel.openGuide(GuideTab.STYLES) }
    )

    // Contextual term tooltip bottom sheet (placed after modals so it layers cleanly on top)
    TermTooltipBottomSheet(
        tooltip = state.activeTooltip,
        lang = state.lang,
        onDismiss = viewModel::clearInfo,
        onOpenFormatsGuide = { viewModel.openGuide(GuideTab.STYLES) }
    )

    // Preferences dialog
    PreferencesDialog(
        open = state.prefsOpen,
        onDismiss = { viewModel.setPrefsOpen(false) },
        lang = state.lang,
        onSelectLang = viewModel::setLang,
        unit = state.unit,
        onSelectUnit = viewModel::setUnit,
        config = state.config,
        onToggleAudio = { key ->
            viewModel.updateConfig { cfg -> cfg.copy(audioSettings = cfg.audioSettings.toggle(key)) }
        },
        onVolumeChange = { vol ->
            viewModel.updateConfig { cfg -> cfg.copy(volume = vol) }
        }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.primary.copy(alpha = 0.055f), WodColors.Canvas),
                    radius = 1200f
                )
            )
    ) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (!isFullScreenSession) {
                    val activeMode = when (state.screen) {
                        Screen.Preview, Screen.ActiveTimer, Screen.ActiveStrength ->
                            TrainingMode.fromId(state.workout?.mode ?: state.config.mode)
                        Screen.Critique ->
                            TrainingMode.fromId(state.critiqueTarget?.mode ?: state.config.mode)
                        else -> TrainingMode.fromId(state.config.mode)
                    }
                    val showModeBadge = state.screen != Screen.Config &&
                        state.screen != Screen.Guide &&
                        state.screen != Screen.Calculator
                    WodTopBar(
                        modeLabel = if (showModeBadge) {
                            if (activeMode == TrainingMode.STRENGTH) ui.modeStrength.uppercase() else ui.modeWod
                        } else {
                            null
                        },
                        preferencesLabel = ui.preferences,
                        onBrandClick = viewModel::clearWorkoutToConfig,
                        onOpenPreferences = { viewModel.setPrefsOpen(true) }
                    )
                }
            },
            bottomBar = {
                if (!isFullScreenSession) {
                    WodBottomNav(
                        buildLabel = ui.navBuild,
                        guideLabel = ui.navGuide,
                        logbookLabel = ui.navLogbook,
                        calcLabel = ui.navCalc,
                        current = state.screen,
                        onSelectBuild = viewModel::clearWorkoutToConfig,
                        onSelectGuide = { viewModel.openGuide() },
                        onSelectHistory = { viewModel.navigate(Screen.History) },
                        onSelectCalc = { viewModel.navigate(Screen.Calculator) }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val renderConfig: @Composable () -> Unit = {
                    val activeCustomDraft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                        state.customStrengthDraft
                    } else {
                        state.customWodDraft
                    }
                    ConfigScreen(
                        config = state.config,
                        lang = state.lang,
                        validExercisesCount = state.validExercisesCount,
                        resumeCandidate = state.resumeCandidate,
                        strengthResumeCandidate = state.strengthResumeCandidate,
                        buildSubMode = state.buildSubMode,
                        customDraft = activeCustomDraft,
                        liveCustomCritique = state.liveCustomCritique,
                        allExercises = state.allExercises,
                        gymProfiles = state.gymProfiles,
                        editingBlueprintId = state.editingBlueprintId,
                        isExerciseSafe = { ex -> viewModel.isExerciseValidForConfig(ex, state.config) },
                        lastWorkout = state.workout,
                        suggestedNextSplitDays = state.suggestedNextSplitDays,
                        onSelectMode = viewModel::setTrainingMode,
                        onSelectSubMode = viewModel::setBuildSubMode,
                        onUpdateConfig = viewModel::updateConfig,
                        onUpdateStrengthConfig = viewModel::updateStrengthConfig,
                        onSelectStrengthProgram = viewModel::selectStrengthProgram,
                        onSelectStrengthSplit = viewModel::selectStrengthSplit,
                        onSelectStrengthFocus = viewModel::selectStrengthFocusArea,
                        onApplyEquipmentProfile = viewModel::applyEquipmentProfile,
                        onSaveNewEquipmentProfile = viewModel::saveNewEquipmentProfile,
                        onUpdateEquipmentProfile = viewModel::updateEquipmentProfile,
                        onDeleteEquipmentProfile = viewModel::deleteEquipmentProfile,
                        onSaveCustomExercise = viewModel::saveCustomExercise,
                        onDeleteCustomExercise = viewModel::deleteCustomExercise,
                        onGenerate = viewModel::generateWorkout,
                        onReset = viewModel::resetConfig,
                        onResumeWorkout = { startWorkoutWithNotifPrompt(it, Screen.Config) },
                        onDismissCheckpoint = viewModel::dismissResumeCheckpoint,
                        onResumeStrengthSession = viewModel::resumeSavedStrengthSession,
                        onDismissStrengthCheckpoint = viewModel::dismissStrengthResumeCheckpoint,
                        onShowTerm = viewModel::showTerm,
                        onShowStyleInfo = viewModel::showStyleInfo,
                        onShowExerciseInfo = viewModel::showExerciseInfo,
                        onUpdateCustomDraft = viewModel::updateCustomDraft,
                        onAddCustomExercise = viewModel::addExerciseToCustomDraft,
                        onRemoveCustomExercise = viewModel::removeExerciseFromCustomDraft,
                        onClearCustomBuyIn = viewModel::clearBuyInFromCustomDraft,
                        onMoveCustomExercise = viewModel::moveCustomExercise,
                        onUpdateCustomExercise = viewModel::updateCustomExercise,
                        onUpdateCustomBuyInReps = viewModel::updateCustomBuyInReps,
                        onApplyCustomStarter = viewModel::applyStarterCustomDraft,
                        onCloneWorkoutToCustom = viewModel::cloneWorkoutToCustomDraft,
                        onClearCustomDraft = viewModel::clearCustomDraft,
                        onImportParsedWorkout = viewModel::importParsedWorkout,
                        onSaveEditingBlueprintInPlace = viewModel::saveEditingBlueprintInPlace,
                        onSaveEditingBlueprintAsCopy = viewModel::saveEditingBlueprintAsCopy,
                        onCancelBlueprintEditing = viewModel::cancelBlueprintEditing,
                        onInspectCustomCritique = {
                            viewModel.openCritique(
                                workout = activeCustomDraft,
                                returnScreen = Screen.Config,
                                originIsCustom = true
                            )
                        },
                        onPreviewCustomDraft = viewModel::previewCustomDraft
                    )
                }
                AnimatedContent(
                    targetState = state.screen,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                    },
                    label = "screenTransition"
                ) { targetScreen ->
                    when (targetScreen) {
                        Screen.Config -> renderConfig()
                        Screen.Critique -> {
                            val target = state.critiqueTarget
                            val result = state.critiqueResult
                            if (target != null && result != null) {
                                CritiqueScreen(
                                    workout = target,
                                    critique = result,
                                    options = state.critiqueOptions,
                                    canUndo = state.critiqueCanUndo,
                                    isSaved = state.savedWorkouts.any { it.id == target.id },
                                    exerciseMap = viewModel.exerciseMap(),
                                    gymProfiles = state.gymProfiles,
                                    activeEquipmentProfileId = state.config.activeEquipmentProfileId,
                                    lang = state.lang,
                                    onBack = viewModel::closeCritique,
                                    onToggleProfileCheck = viewModel::toggleCritiqueProfileCheck,
                                    onToggleRecoveryCheck = viewModel::toggleCritiqueRecoveryCheck,
                                    onApplyEquipmentProfile = viewModel::applyEquipmentProfile,
                                    onApplyFix = viewModel::applyCritiqueFix,
                                    onApplyAllFixes = viewModel::applyAllCritiqueFixes,
                                    onUndo = viewModel::undoCritiqueFix,
                                    onRunInPreview = viewModel::runCritiquedWorkout,
                                    onToggleSave = { viewModel.toggleSaveWorkout(target) },
                                    onEditCustom = viewModel::editCritiquedWorkoutInBuilder
                                )
                            } else {
                                renderConfig()
                            }
                        }
                        Screen.Preview -> {
                            val w = state.workout
                            if (w != null) {
                                PreviewScreen(
                                    workout = w,
                                    config = state.config,
                                    lang = state.lang,
                                    unit = state.unit,
                                    liftPRs = state.liftPRs,
                                    isSaved = state.savedWorkouts.any { it.id == w.id },
                                    validExercises = viewModel.validExercisesForCurrentConfig(w.difficulty),
                                    resolveExercise = viewModel::resolveExercise,
                                    isExerciseValid = viewModel::isExerciseValidForConfig,
                                    strengthSwapCandidates = viewModel::strengthSwapCandidates,
                                    formatShareText = viewModel::formatShareText,
                                    onManualSwap = viewModel::swapExercise,
                                    onStart = { startWorkoutWithNotifPrompt(w, Screen.Preview) },
                                    onBack = viewModel::clearWorkoutToConfig,
                                    onToggleSave = { viewModel.toggleSaveWorkout(w) },
                                    onRenameSaved = { title -> viewModel.renameSavedWorkout(w.id, title) },
                                    onReroll = viewModel::generateWorkout,
                                    onShowTerm = viewModel::showTerm,
                                    onShowStyleInfo = viewModel::showStyleInfo,
                                    onShowExerciseInfo = viewModel::showExerciseInfo,
                                    onCritique = {
                                        viewModel.openCritique(
                                            workout = w,
                                            returnScreen = Screen.Preview,
                                            originIsCustom = false
                                        )
                                    },
                                    onNotify = viewModel::showNotice
                                )
                            } else {
                                renderConfig()
                            }
                        }
                        Screen.Guide -> GuideScreen(
                            exercises = state.allExercises,
                            exerciseGuides = state.exerciseGuides,
                            lang = state.lang,
                            activeTab = state.guideTab,
                            onSelectTab = viewModel::setGuideTab,
                            onSelectExercise = viewModel::showExerciseInfo,
                            onShowTerm = viewModel::showTerm,
                            onSaveCustomExercise = viewModel::saveCustomExercise,
                            onDeleteCustomExercise = viewModel::deleteCustomExercise,
                            onBack = { viewModel.navigate(Screen.Config) }
                        )
                        Screen.ActiveTimer -> {
                            val w = state.workout
                            if (w != null) {
                                ActiveTimerScreen(
                                    workout = w,
                                    timerState = state.timerState,
                                    phaseDuration = state.phaseDuration,
                                    config = state.config,
                                    lang = state.lang,
                                    onSetPaused = viewModel::setTimerPaused,
                                    onSetRound = viewModel::setTimerRound,
                                    onFinish = viewModel::finishTimerWorkout,
                                    onSaveResult = { score, notes, isPR, timeTaken ->
                                        viewModel.saveWorkoutResult(w, score, notes, isPR, timeTaken)
                                    },
                                    onExitDiscard = { viewModel.exitTimerToPreview(discardCheckpoint = true) },
                                    onToggleAudio = { key ->
                                        viewModel.updateConfig { cfg -> cfg.copy(audioSettings = cfg.audioSettings.toggle(key)) }
                                    },
                                    onVolumeChange = { vol ->
                                        viewModel.updateConfig { cfg -> cfg.copy(volume = vol) }
                                    },
                                    onSkipPreCountdown = viewModel::skipPreCountdown
                                )
                            } else {
                                renderConfig()
                            }
                        }
                        Screen.ActiveStrength -> {
                            val session = state.strengthSession
                            if (session != null) {
                                ActiveStrengthScreen(
                                    session = session,
                                    config = state.config,
                                    lang = state.lang,
                                    existingPrs = state.liftPRs,
                                    onToggleSet = viewModel::toggleStrengthSet,
                                    onUpdateWeight = viewModel::updateStrengthWeight,
                                    onUpdateReps = viewModel::updateStrengthReps,
                                    onAddSet = viewModel::addStrengthSet,
                                    onRemoveSet = viewModel::removeStrengthSet,
                                    onStartRest = viewModel::startStrengthRest,
                                    onAdjustRest = viewModel::adjustStrengthRest,
                                    onSkipRest = viewModel::skipStrengthRest,
                                    onToggleRestPause = viewModel::toggleStrengthRestPause,
                                    onFinish = viewModel::finishStrengthSession,
                                    onSaveSession = viewModel::saveStrengthSession,
                                    onExitDiscard = viewModel::discardStrengthSession,
                                    onToggleAudio = { key ->
                                        viewModel.updateConfig { cfg -> cfg.copy(audioSettings = cfg.audioSettings.toggle(key)) }
                                    },
                                    onVolumeChange = { vol ->
                                        viewModel.updateConfig { cfg -> cfg.copy(volume = vol) }
                                    },
                                    onShowExerciseInfoById = viewModel::showExerciseInfoById,
                                    onShowTerm = viewModel::showTerm
                                )
                            } else {
                                renderConfig()
                            }
                        }
                        Screen.History -> HistoryScreen(
                            history = state.history,
                            savedWorkouts = state.savedWorkouts,
                            weeklyLoadSummary = state.weeklyLoadSummary,
                            activeMode = TrainingMode.fromId(state.config.mode),
                            lang = state.lang,
                            exportJson = viewModel::exportBackupJson,
                            exportCsv = viewModel::exportHistoryCsv,
                            onImportJson = viewModel::importBackupJson,
                            onUpdateEntry = viewModel::updateHistoryEntry,
                            onDeleteEntry = viewModel::deleteHistoryEntry,
                            onDeleteSaved = viewModel::toggleSaveWorkout,
                            onRenameSaved = viewModel::renameSavedWorkout,
                            onEditBlueprint = viewModel::openBlueprintForEditing,
                            onPreviewWorkout = viewModel::previewWorkout,
                            onStartWorkout = { startWorkoutWithNotifPrompt(it, Screen.History) },
                            onCritiqueWorkout = { w ->
                                viewModel.openCritique(
                                    workout = w,
                                    returnScreen = Screen.History,
                                    originIsCustom = false
                                )
                            },
                            onClearHistory = viewModel::clearHistory,
                            onNotify = viewModel::showNotice,
                            onBack = { viewModel.navigate(Screen.Config) }
                        )
                        Screen.Calculator -> OneRepMaxScreen(
                            lang = state.lang,
                            unit = state.unit,
                            liftPRs = state.liftPRs,
                            onSavePR = viewModel::saveLiftPR,
                            onDeletePR = viewModel::deleteLiftPR,
                            onShowTerm = viewModel::showTerm,
                            onBack = { viewModel.navigate(Screen.Config) }
                        )
                    }
                }
            }
        }

        // Transient status notice banner
        AnimatedVisibility(
            visible = state.notice != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WodColors.PanelHover,
                border = BorderStroke(1.dp, accent.border),
                shadowElevation = 8.dp,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = state.notice.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = WodColors.Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    IconButton(onClick = viewModel::clearNotice) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = ui.dismissNotice,
                            tint = WodColors.InkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WodTopBar(
    modeLabel: String?,
    preferencesLabel: String,
    onBrandClick: () -> Unit,
    onOpenPreferences: () -> Unit
) {
    val accent = LocalModeAccent.current
    Surface(
        color = WodColors.Canvas.copy(alpha = 0.94f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .heightIn(min = 52.dp)
                    .padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onBrandClick() }
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.brand_wordmark),
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        color = WodColors.Ink
                    )
                    if (!modeLabel.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.soft,
                            border = BorderStroke(1.dp, accent.border)
                        ) {
                            Text(
                                text = modeLabel,
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = accent.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenPreferences,
                    modifier = Modifier.testTag("preferences_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(WodColors.Panel)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = preferencesLabel,
                            tint = WodColors.InkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = WodColors.Line)
        }
    }
}

@Composable
private fun WodBottomNav(
    buildLabel: String,
    guideLabel: String,
    logbookLabel: String,
    calcLabel: String,
    current: Screen,
    onSelectBuild: () -> Unit,
    onSelectGuide: () -> Unit,
    onSelectHistory: () -> Unit,
    onSelectCalc: () -> Unit
) {
    val isBuild = current == Screen.Config || current == Screen.Preview || current == Screen.Critique
    val isGuide = current == Screen.Guide
    val isHistory = current == Screen.History
    val isCalc = current == Screen.Calculator

    Surface(
        color = WodColors.Canvas.copy(alpha = 0.96f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = WodColors.Line)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    label = buildLabel,
                    activeIcon = Icons.Filled.FitnessCenter,
                    inactiveIcon = Icons.Outlined.FitnessCenter,
                    active = isBuild,
                    onClick = onSelectBuild,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_build")
                )
                BottomNavItem(
                    label = guideLabel,
                    activeIcon = Icons.AutoMirrored.Filled.MenuBook,
                    inactiveIcon = Icons.AutoMirrored.Outlined.MenuBook,
                    active = isGuide,
                    onClick = onSelectGuide,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_guide")
                )
                BottomNavItem(
                    label = logbookLabel,
                    activeIcon = Icons.Filled.History,
                    inactiveIcon = Icons.Outlined.History,
                    active = isHistory,
                    onClick = onSelectHistory,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_logbook")
                )
                BottomNavItem(
                    label = calcLabel,
                    activeIcon = Icons.Filled.Calculate,
                    inactiveIcon = Icons.Outlined.Calculate,
                    active = isCalc,
                    onClick = onSelectCalc,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_1rm")
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    inactiveIcon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    val tint = if (active) accent.primary else WodColors.InkMuted
    Column(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                role = Role.Tab
                selected = active
            }
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (active) accent.soft else androidx.compose.ui.graphics.Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = if (active) activeIcon else inactiveIcon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1
        )
    }
}
