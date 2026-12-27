package com.wodgen.ultimate.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.DetectedPr
import com.wodgen.ultimate.data.ExerciseSessionLog
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.LoggedSet
import com.wodgen.ultimate.data.StrengthSessionState
import com.wodgen.ultimate.data.TermId
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.Calculator
import com.wodgen.ultimate.engine.StrengthSessionEngine
import com.wodgen.ultimate.ui.components.TappableTermBadge
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

@Composable
fun ActiveStrengthScreen(
    session: StrengthSessionState,
    config: WorkoutConfig,
    lang: String,
    existingPrs: List<LiftPR>,
    onToggleSet: (exerciseIndex: Int, setIndex: Int) -> Unit,
    onUpdateWeight: (exerciseIndex: Int, setIndex: Int, weight: Double?) -> Unit,
    onUpdateReps: (exerciseIndex: Int, setIndex: Int, reps: Int?) -> Unit,
    onAddSet: (exerciseIndex: Int) -> Unit,
    onRemoveSet: (exerciseIndex: Int, setIndex: Int) -> Unit,
    onStartRest: (seconds: Int) -> Unit,
    onAdjustRest: (deltaSeconds: Int) -> Unit,
    onSkipRest: () -> Unit,
    onToggleRestPause: () -> Unit,
    onFinish: () -> Unit,
    onSaveSession: (notes: String, selectedPrs: List<DetectedPr>) -> Unit,
    onExitDiscard: () -> Unit,
    onToggleAudio: (String) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onShowExerciseInfoById: (String) -> Unit,
    onShowTerm: (String) -> Unit = {}
) {
    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val accent = LocalModeAccent.current
    val context = LocalContext.current

    var showAudioDialog by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var plateLoaderWeight by remember { mutableStateOf<Double?>(null) }
    var showPlateLoader by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler {
        if (session.isFinished) {
            onExitDiscard()
        } else {
            showExitConfirm = true
        }
    }

    if (session.isFinished) {
        val detectedPrs = remember(session, existingPrs) {
            StrengthSessionEngine.detectNewPrs(session, existingPrs)
        }
        StrengthFinishedView(
            session = session,
            detectedPrs = detectedPrs,
            t = t,
            ui = ui,
            onSaveSession = onSaveSession,
            onExitDiscard = onExitDiscard
        )
        return
    }

    StrengthAudioModal(
        open = showAudioDialog,
        config = config,
        t = t,
        ui = ui,
        onToggleAudio = onToggleAudio,
        onVolumeChange = onVolumeChange,
        onDismiss = { showAudioDialog = false }
    )

    StrengthExitConfirmModal(
        open = showExitConfirm,
        t = t,
        ui = ui,
        onConfirmDiscard = {
            showExitConfirm = false
            onExitDiscard()
        },
        onDismiss = { showExitConfirm = false }
    )

    InlinePlateLoaderModal(
        open = showPlateLoader,
        initialWeight = plateLoaderWeight,
        unit = session.unit,
        ui = ui,
        onDismiss = { showPlateLoader = false }
    )

    val progressFraction by animateFloatAsState(
        targetValue = if (session.totalSets > 0) session.completedSets.toFloat() / session.totalSets.toFloat() else 0f,
        animationSpec = tween(220),
        label = "strengthProgress"
    )
    val splitLabel = ui.splitNames[session.split] ?: session.split
    val focusLabel = session.focusArea?.let { ui.focusAreaNames[it] ?: it }
    val headerTitle = if (focusLabel != null) "$splitLabel · $focusLabel" else splitLabel

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.primary.copy(alpha = 0.06f), WodColors.Canvas),
                    radius = 1000f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Sticky Header
            Surface(color = WodColors.Canvas.copy(alpha = 0.94f), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = WodColors.Panel,
                            border = BorderStroke(1.dp, WodColors.Line),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showExitConfirm = true }
                                .testTag("strength_exit_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = ui.exit, tint = WodColors.InkMuted, modifier = Modifier.size(18.dp))
                                Text(ui.exit, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        ) {
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = WodColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatStrengthClock(session.elapsedSeconds),
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = accent.primary
                                )
                                Text("·", color = WodColors.InkDim, fontSize = 12.sp)
                                Text(
                                    text = String.format(ui.setsProgressFmt, session.completedSets, session.totalSets),
                                    fontFamily = MonoFont,
                                    fontSize = 12.sp,
                                    color = WodColors.InkMuted
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (showAudioDialog) accent.primary else WodColors.Panel,
                                border = BorderStroke(1.dp, if (showAudioDialog) accent.primary else WodColors.Line),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showAudioDialog = true }
                                    .testTag("strength_audio_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = ui.audioCoach,
                                        tint = if (showAudioDialog) WodColors.Canvas else WodColors.InkMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            WodButton(
                                onClick = onFinish,
                                minHeight = 48.dp,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("finish_strength_button")
                            ) {
                                Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(ui.finish, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        color = accent.primary,
                        trackColor = WodColors.Line,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }

            // Exercise Cards List
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 14.dp,
                        bottom = if (session.isResting) 24.dp else 32.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(
                        items = session.exercises,
                        key = { idx, ex -> "${ex.exerciseId}_$idx" }
                    ) { exIdx, ex ->
                        StrengthExerciseCard(
                            exerciseIndex = exIdx,
                            exercise = ex,
                            unit = session.unit,
                            ui = ui,
                            onToggleSet = { setIdx -> onToggleSet(exIdx, setIdx) },
                            onUpdateWeight = { setIdx, weight -> onUpdateWeight(exIdx, setIdx, weight) },
                            onUpdateReps = { setIdx, reps -> onUpdateReps(exIdx, setIdx, reps) },
                            onAddSet = { onAddSet(exIdx) },
                            onRemoveLastSet = { onRemoveSet(exIdx, ex.sets.lastIndex) },
                            onStartRest = { onStartRest(ex.restSeconds) },
                            onShowInfo = { onShowExerciseInfoById(ex.exerciseId) },
                            onShowTerm = onShowTerm,
                            onOpenPlates = {
                                plateLoaderWeight = ex.sets.lastOrNull { (it.weight ?: 0.0) > 0.0 }?.weight
                                showPlateLoader = true
                            }
                        )
                    }
                }
            }

            // Docked Rest Timer Bar
            AnimatedVisibility(
                visible = session.isResting,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                StrengthRestBar(
                    secondsLeft = session.restSecondsLeft,
                    totalSeconds = session.restTotalSeconds,
                    paused = session.restPaused,
                    ui = ui,
                    onAdjustRest = onAdjustRest,
                    onTogglePause = onToggleRestPause,
                    onSkip = onSkipRest
                )
            }
            if (!session.isResting) {
                Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StrengthExerciseCard(
    exerciseIndex: Int,
    exercise: ExerciseSessionLog,
    unit: String,
    ui: UiStrings,
    onToggleSet: (Int) -> Unit,
    onUpdateWeight: (Int, Double?) -> Unit,
    onUpdateReps: (Int, Int?) -> Unit,
    onAddSet: () -> Unit,
    onRemoveLastSet: () -> Unit,
    onStartRest: () -> Unit,
    onShowInfo: () -> Unit,
    onShowTerm: (String) -> Unit,
    onOpenPlates: () -> Unit
) {
    val accent = LocalModeAccent.current
    val roleLabel = ui.roleNames[exercise.role] ?: exercise.role
    val allDone = exercise.sets.isNotEmpty() && exercise.sets.all { it.completed }

    WodCard(
        borderColor = if (allDone) accent.border else WodColors.Line,
        contentPadding = PaddingValues(14.dp)
    ) {
        // Card Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.Center,
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    if (exercise.supersetGroup != null) {
                        TappableTermBadge(
                            text = String.format(ui.supersetBadgeFmt, exercise.supersetGroup),
                            contentDescription = "${ui.supersetAccessories} ${ui.infoTitle}",
                            onClick = { onShowTerm(TermId.SUPERSETS) },
                            textColor = accent.primary,
                            bgColor = accent.soft,
                            borderColor = accent.border,
                            modifier = Modifier.testTag("active_superset_tip_$exerciseIndex")
                        )
                    }
                    Text(
                        text = roleLabel.uppercase(),
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (exercise.role == "primary") accent.primary else WodColors.InkDim
                    )
                    if (exercise.rpeTarget != null) {
                        TappableTermBadge(
                            text = exercise.rpeTarget,
                            contentDescription = "${exercise.rpeTarget} ${ui.infoTitle}",
                            onClick = { onShowTerm(TermId.RPE) },
                            textColor = WodColors.InkMuted,
                            bgColor = WodColors.Canvas,
                            borderColor = WodColors.LineStrong,
                            modifier = Modifier.testTag("active_rpe_tip_$exerciseIndex")
                        )
                    }
                }
                Text(
                    text = exercise.exerciseName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = WodColors.Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (exercise.equipment == "Barbell") {
                    IconButton(
                        onClick = onOpenPlates,
                        modifier = Modifier.testTag("strength_plates_$exerciseIndex")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = ui.plateLoader,
                            tint = WodColors.InkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onShowInfo,
                    modifier = Modifier.testTag("strength_info_$exerciseIndex")
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "${exercise.exerciseName} ${ui.infoTitle}",
                        tint = WodColors.InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WodColors.RestSoft,
                    border = BorderStroke(1.dp, WodColors.Rest.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onStartRest)
                        .testTag("strength_rest_chip_$exerciseIndex")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Timer, contentDescription = ui.startRestNow, tint = WodColors.Rest, modifier = Modifier.size(14.dp))
                        Text(
                            text = "${exercise.restSeconds}s",
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = WodColors.Rest
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Column headers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(ui.setCol, fontFamily = MonoFont, fontSize = 10.sp, color = WodColors.InkDim, modifier = Modifier.width(30.dp), textAlign = TextAlign.Center)
            Text(ui.targetCol, fontFamily = MonoFont, fontSize = 10.sp, color = WodColors.InkDim, modifier = Modifier.width(50.dp), textAlign = TextAlign.Center)
            Text("${ui.weightCol} ($unit)", fontFamily = MonoFont, fontSize = 10.sp, color = WodColors.InkDim, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text(ui.repsCol, fontFamily = MonoFont, fontSize = 10.sp, color = WodColors.InkDim, modifier = Modifier.width(64.dp), textAlign = TextAlign.Center)
            Spacer(Modifier.width(48.dp))
        }

        Spacer(Modifier.height(6.dp))

        // Set Rows
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            exercise.sets.forEachIndexed { setIdx, set ->
                StrengthSetRow(
                    exerciseIndex = exerciseIndex,
                    setIndex = setIdx,
                    set = set,
                    onToggle = { onToggleSet(setIdx) },
                    onWeightChange = { onUpdateWeight(setIdx, it) },
                    onRepsChange = { onUpdateReps(setIdx, it) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WodButton(
                onClick = onAddSet,
                variant = WodButtonVariant.GHOST,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("add_set_$exerciseIndex")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(ui.addSet, style = MaterialTheme.typography.labelMedium)
            }
            if (exercise.sets.size > 1) {
                IconButton(
                    onClick = onRemoveLastSet,
                    modifier = Modifier.testTag("remove_set_$exerciseIndex")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = ui.delete,
                        tint = WodColors.InkDim,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StrengthSetRow(
    exerciseIndex: Int,
    setIndex: Int,
    set: LoggedSet,
    onToggle: () -> Unit,
    onWeightChange: (Double?) -> Unit,
    onRepsChange: (Int?) -> Unit
) {
    val accent = LocalModeAccent.current
    var weightText by remember(exerciseIndex, setIndex) {
        mutableStateOf(set.weight?.let { Calculator.formatPlateWeight(it) }.orEmpty())
    }
    var repsText by remember(exerciseIndex, setIndex) {
        mutableStateOf(set.reps?.toString().orEmpty())
    }
    androidx.compose.runtime.LaunchedEffect(set.weight) {
        val currentParsed = Calculator.parseDecimal(weightText)
        if (currentParsed != set.weight) {
            weightText = set.weight?.let { Calculator.formatPlateWeight(it) }.orEmpty()
        }
    }
    androidx.compose.runtime.LaunchedEffect(set.reps) {
        val currentParsed = repsText.toIntOrNull()
        if (currentParsed != set.reps) {
            repsText = set.reps?.toString().orEmpty()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (set.completed) accent.soft else WodColors.Canvas)
            .border(1.dp, if (set.completed) accent.border else WodColors.Line, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "${set.setNumber}",
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = if (set.completed) accent.primary else WodColors.InkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(24.dp)
        )
        Text(
            text = set.targetReps,
            fontFamily = MonoFont,
            fontSize = 12.sp,
            color = WodColors.InkDim,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(48.dp)
        )

        // Weight input
        CompactNumericInput(
            value = weightText,
            placeholder = "—",
            keyboardType = KeyboardType.Decimal,
            onValueChange = { raw ->
                if (raw.length <= 7) {
                    weightText = raw
                    onWeightChange(Calculator.parseDecimal(raw))
                }
            },
            modifier = Modifier
                .weight(1f)
                .testTag("set_weight_${exerciseIndex}_${setIndex}")
        )

        // Reps input
        CompactNumericInput(
            value = repsText,
            placeholder = "0",
            keyboardType = KeyboardType.Number,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(3)
                repsText = digits
                onRepsChange(digits.toIntOrNull())
            },
            modifier = Modifier
                .width(60.dp)
                .testTag("set_reps_${exerciseIndex}_${setIndex}")
        )

        // Complete set checkmark (>= 48.dp touch target)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (set.completed) accent.primary else WodColors.PanelHover,
            border = BorderStroke(1.dp, if (set.completed) accent.primary else WodColors.LineStrong),
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .semantics {
                    role = Role.Checkbox
                    toggleableState = if (set.completed) ToggleableState.On else ToggleableState.Off
                }
                .clickable(onClick = onToggle)
                .testTag("set_check_${exerciseIndex}_${setIndex}")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Set ${set.setNumber}",
                    tint = if (set.completed) WodColors.Canvas else WodColors.InkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactNumericInput(
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(WodColors.Panel)
            .border(1.dp, WodColors.Line, RoundedCornerShape(9.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontFamily = MonoFont,
                fontSize = 14.sp,
                color = WodColors.InkDim,
                textAlign = TextAlign.Center
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            cursorBrush = SolidColor(accent.primary),
            textStyle = TextStyle(
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = WodColors.Ink,
                textAlign = TextAlign.Center
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StrengthRestBar(
    secondsLeft: Int,
    totalSeconds: Int,
    paused: Boolean,
    ui: UiStrings,
    onAdjustRest: (Int) -> Unit,
    onTogglePause: () -> Unit,
    onSkip: () -> Unit
) {
    val safeTotal = maxOf(1, totalSeconds)
    val restFraction = (secondsLeft.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = WodColors.RestBg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("strength_rest_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { restFraction },
                color = WodColors.Rest,
                trackColor = WodColors.Rest.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
            HorizontalDivider(color = WodColors.Rest.copy(alpha = 0.25f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (paused) ui.paused else ui.restTimerLabel,
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.5.sp,
                        color = WodColors.Rest
                    )
                    Text(
                        text = formatStrengthClock(secondsLeft),
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        color = WodColors.Ink
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RestActionChip(label = "-15s", onClick = { onAdjustRest(-15) }, tag = "rest_minus_15")
                    RestActionChip(label = "+30s", onClick = { onAdjustRest(30) }, tag = "rest_plus_30")
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = WodColors.PanelHover,
                        border = BorderStroke(1.dp, WodColors.Rest.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onTogglePause)
                            .testTag("rest_pause_toggle")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (paused) ui.resume else ui.pause,
                                tint = WodColors.Rest,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    RestActionChip(label = ui.skipRest, highlighted = true, onClick = onSkip, tag = "rest_skip_button")
                }
            }
        }
    }
}

@Composable
private fun RestActionChip(
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) WodColors.Rest else WodColors.PanelHover,
        border = BorderStroke(1.dp, if (highlighted) WodColors.Rest else WodColors.Rest.copy(alpha = 0.35f)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(
                text = label,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (highlighted) WodColors.Canvas else WodColors.Rest
            )
        }
    }
}
