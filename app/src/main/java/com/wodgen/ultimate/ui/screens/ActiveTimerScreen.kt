package com.wodgen.ultimate.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.wodgen.ultimate.R
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TimerState
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.TimerEngine
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodModal
import com.wodgen.ultimate.ui.components.WodSwitch
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.roundToInt

private fun formatClock(seconds: Int): String {
    val safe = maxOf(0, seconds)
    val m = safe / 60
    val s = safe % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

@Composable
fun ActiveTimerScreen(
    workout: Workout,
    timerState: TimerState,
    phaseDuration: Int,
    config: WorkoutConfig,
    lang: String,
    onSetPaused: (Boolean) -> Unit,
    onSetRound: (Int) -> Unit,
    onFinish: () -> Unit,
    onSaveResult: (score: String, notes: String, isPR: Boolean, timeTaken: Int) -> Unit,
    onExitDiscard: () -> Unit,
    onToggleAudio: (String) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSkipPreCountdown: () -> Unit = {}
) {
    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val context = LocalContext.current
    var showAudioDialog by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var wasPausedBeforeExit by remember { mutableStateOf(false) }

    // Keep screen awake while timer is active
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val openExitConfirm: () -> Unit = {
        wasPausedBeforeExit = timerState.isPaused
        if (timerState.status != "finished") onSetPaused(true)
        showExitConfirm = true
    }

    val closeExitConfirm: () -> Unit = {
        showExitConfirm = false
        if (timerState.status != "finished" && !wasPausedBeforeExit) {
            onSetPaused(false)
        }
    }

    BackHandler {
        if (timerState.status == "finished") {
            onExitDiscard()
        } else {
            openExitConfirm()
        }
    }

    // FINISHED CELEBRATION & LOGGING VIEW
    if (timerState.status == "finished") {
        var score by rememberSaveable(workout.id) { mutableStateOf("") }
        var notes by rememberSaveable(workout.id) { mutableStateOf("") }
        var isPR by rememberSaveable(workout.id) { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WodColors.Canvas)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = WodColors.VoltSoft,
                    border = BorderStroke(1.dp, WodColors.VoltBorder),
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = WodColors.Volt,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = t.greatJob,
                        style = MaterialTheme.typography.displayLarge,
                        color = WodColors.Ink
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${workout.title?.takeIf { it.isNotBlank() } ?: workout.template} · ${formatClock(timerState.totalTime)}",
                        fontFamily = MonoFont,
                        fontSize = 14.sp,
                        color = WodColors.InkMuted
                    )
                }

                WodCard {
                    Text(t.score, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = score,
                        onValueChange = { if (it.length <= WodStorage.MAX_SCORE_LEN) score = it },
                        placeholder = {
                            Text(
                                text = if (workout.template == "AMRAP") ui.scoreHintAmrap else ui.scoreHintTime,
                                color = WodColors.InkDim
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFont,
                            fontSize = 18.sp,
                            color = WodColors.Ink
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WodColors.VoltBorder,
                            unfocusedBorderColor = WodColors.LineStrong,
                            focusedContainerColor = WodColors.Canvas,
                            unfocusedContainerColor = WodColors.Canvas,
                            cursorColor = WodColors.Volt
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("score_input")
                    )

                    Spacer(Modifier.height(14.dp))
                    Text(ui.notesOptional, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { if (it.length <= WodStorage.MAX_NOTES_LEN) notes = it },
                        placeholder = { Text(ui.notesHint, color = WodColors.InkDim) },
                        minLines = 2,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WodColors.VoltBorder,
                            unfocusedBorderColor = WodColors.Line,
                            focusedContainerColor = WodColors.Canvas,
                            unfocusedContainerColor = WodColors.Canvas,
                            focusedTextColor = WodColors.Ink,
                            unfocusedTextColor = WodColors.Ink,
                            cursorColor = WodColors.Volt
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(14.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .semantics {
                                role = Role.Checkbox
                                toggleableState = if (isPR) ToggleableState.On else ToggleableState.Off
                            }
                            .clickable { isPR = !isPR }
                            .testTag("pr_toggle"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPR) WodColors.VoltSoft else WodColors.Canvas,
                        border = BorderStroke(1.dp, if (isPR) WodColors.VoltBorder else WodColors.Line)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ui.personalRecord,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isPR) WodColors.Volt else WodColors.InkMuted
                            )
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = if (isPR) WodColors.Volt else WodColors.InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WodButton(
                        onClick = { onSaveResult(score, notes, isPR, timerState.totalTime) },
                        minHeight = 52.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_result_button")
                    ) {
                        Text(t.save, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    WodButton(
                        onClick = onExitDiscard,
                        variant = WodButtonVariant.GHOST,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(t.cancel)
                    }
                }
            }
        }
        return
    }

    // ACTIVE TIMER VIEW
    val isMinuteInterval = workout.template == "EMOM" || workout.template == "Tabata" || workout.template == "Death By"
    val safeDuration = maxOf(1, phaseDuration)
    val rawProgress = (timerState.timeLeft.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 180),
        label = "ringProgress"
    )

    val phaseColor by animateColorAsState(
        targetValue = when (timerState.status) {
            "rest" -> WodColors.Rest
            "pre" -> WodColors.Amber
            else -> WodColors.Volt
        },
        label = "phaseColor"
    )
    val bgColor by animateColorAsState(
        targetValue = if (timerState.status == "rest") WodColors.RestBg else WodColors.Canvas,
        label = "timerBg"
    )
    val phaseLabel = when (timerState.status) {
        "pre" -> ui.getReady
        "rest" -> t.rest
        else -> t.workMode
    }

    val exerciseCue = remember(workout, lang, ui.buyIn) {
        val main = workout.exercises.joinToString(" · ") {
            "${ScalingEngine.formatReps(it.reps, it.exercise)} ${EngineUtils.getExerciseName(it.exercise, lang)}"
        }
        val buyIn = workout.buyIn
        if (buyIn != null) {
            val buyInText = "${ui.buyIn}: ${ScalingEngine.formatReps(buyIn.reps, buyIn.exercise)} ${EngineUtils.getExerciseName(buyIn.exercise, lang)}"
            if (main.isNotEmpty()) "$buyInText → $main" else buyInText
        } else {
            main
        }
    }

    // Audio Coach modal
    WodModal(
        open = showAudioDialog,
        onDismiss = { showAudioDialog = false },
        title = ui.audioCoach,
        subtitle = ui.audioCoachSub,
        closeContentDescription = ui.close,
        scrollable = true
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            t.audioSettings.forEach { (key, label) ->
                val checked = config.audioSettings.isEnabled(key)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .toggleable(
                            value = checked,
                            role = Role.Switch,
                            onValueChange = { onToggleAudio(key) }
                        ),
                    shape = RoundedCornerShape(12.dp),
                    color = WodColors.Canvas,
                    border = BorderStroke(1.dp, WodColors.Line)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (checked) WodColors.Ink else WodColors.InkMuted, modifier = Modifier.weight(1f))
                        WodSwitch(checked = checked, onCheckedChange = {}, label = label, interactive = false)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, tint = WodColors.InkMuted, modifier = Modifier.size(18.dp))
                Slider(
                    value = config.volume,
                    onValueChange = { onVolumeChange((it * 10f).roundToInt() / 10f) },
                    valueRange = 0f..1f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = WodColors.Volt,
                        activeTrackColor = WodColors.Volt,
                        inactiveTrackColor = WodColors.PanelHover
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "${ui.audioCoach} ${(config.volume * 100).roundToInt()}%"
                        }
                )
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = WodColors.Volt, modifier = Modifier.size(18.dp))
            }
        }
    }

    // Exit Confirmation modal
    WodModal(
        open = showExitConfirm,
        onDismiss = closeExitConfirm,
        title = t.confirmExit,
        subtitle = ui.discardProgressWarning,
        closeContentDescription = ui.close
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WodButton(
                onClick = {
                    showExitConfirm = false
                    onExitDiscard()
                },
                variant = WodButtonVariant.DANGER,
                minHeight = 50.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(t.yesExit, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            WodButton(
                onClick = closeExitConfirm,
                variant = WodButtonVariant.GHOST,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(t.noStay)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(phaseColor.copy(alpha = if (timerState.status == "rest") 0.14f else 0.08f), bgColor),
                    radius = 900f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WodColors.Panel,
                    border = BorderStroke(1.dp, WodColors.Line),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { openExitConfirm() }
                        .testTag("timer_exit_button")
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = t.cancel, tint = WodColors.InkMuted, modifier = Modifier.size(18.dp))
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
                        text = workout.title?.takeIf { it.isNotBlank() } ?: workout.template,
                        style = MaterialTheme.typography.headlineSmall,
                        color = WodColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (timerState.isPaused) {
                        Text(
                            text = ui.paused,
                            fontFamily = MonoFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WodColors.Amber
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (showAudioDialog) WodColors.Volt else WodColors.Panel,
                    border = BorderStroke(1.dp, if (showAudioDialog) WodColors.Volt else WodColors.Line),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showAudioDialog = true }
                        .testTag("timer_audio_button")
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
            }

            // Center adaptive radial stopwatch + round stepper + controls
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                val isCompactHeight = maxHeight < 520.dp || (maxWidth > maxHeight && maxHeight < 620.dp)
                val ringSize = if (isCompactHeight) minOf(210.dp, maxHeight - 24.dp) else minOf(286.dp, maxWidth - 24.dp)

                val timerRingContent: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier.size(maxOf(140.dp, ringSize)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = if (isCompactHeight) 9.dp.toPx() else 11.dp.toPx()
                            val arcSize = size.minDimension - strokePx
                            val topLeft = Offset((size.width - arcSize) / 2f, (size.height - arcSize) / 2f)
                            drawArc(
                                color = Color.White.copy(alpha = 0.08f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = Size(arcSize, arcSize),
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = phaseColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                topLeft = topLeft,
                                size = Size(arcSize, arcSize),
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val bigText = if (timerState.status == "pre" || isMinuteInterval) {
                                timerState.timeLeft.toString()
                            } else {
                                formatClock(timerState.timeLeft)
                            }
                            Text(
                                text = bigText,
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = when {
                                    isCompactHeight -> 48.sp
                                    timerState.status == "pre" || isMinuteInterval -> 78.sp
                                    else -> 58.sp
                                },
                                color = WodColors.Ink,
                                lineHeight = if (isCompactHeight) 52.sp else 76.sp,
                                modifier = Modifier.semantics {
                                    contentDescription = "$phaseLabel $bigText"
                                }
                            )
                            Spacer(Modifier.height(if (isCompactHeight) 4.dp else 8.dp))
                            Text(
                                text = phaseLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 3.sp
                                ),
                                color = phaseColor,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                            if (timerState.status != "pre") {
                                Spacer(Modifier.height(if (isCompactHeight) 2.dp else 6.dp))
                                Text(
                                    text = "${ui.elapsed} ${formatClock(timerState.totalTime)}",
                                    fontFamily = MonoFont,
                                    fontSize = 12.sp,
                                    color = WodColors.InkDim
                                )
                            }
                        }
                    }
                }

                val controlsContent: @Composable () -> Unit = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (workout.rounds != null || workout.template == "AMRAP" || workout.template == "Death By") {
                            val roundLabel = when {
                                workout.template == "Death By" -> "${t.rounds} (${timerState.currentRound} ${t.reps})"
                                workout.rounds != null -> "${t.rounds} · ${timerState.currentRound} / ${workout.rounds}"
                                else -> t.rounds
                            }
                            Text(roundLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                            Spacer(Modifier.height(10.dp))
                            val maxRound = if (workout.template == "Death By") 500 else workout.rounds?.takeIf { it > 0 }
                            val canIncrementRound = maxRound == null || timerState.currentRound < maxRound
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = WodColors.Panel,
                                    border = BorderStroke(1.dp, WodColors.Line),
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSetRound(maxOf(1, timerState.currentRound - 1)) },
                                        enabled = timerState.currentRound > 1,
                                        modifier = Modifier.testTag("timer_round_prev_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = ui.previousRound,
                                            tint = if (timerState.currentRound > 1) WodColors.InkMuted else WodColors.InkDim.copy(alpha = 0.4f),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${timerState.currentRound}",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 36.sp,
                                    color = WodColors.Volt,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.widthIn(min = 52.dp)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = WodColors.Panel,
                                    border = BorderStroke(1.dp, WodColors.Line),
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSetRound(timerState.currentRound + 1) },
                                        enabled = canIncrementRound,
                                        modifier = Modifier.testTag("timer_round_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = ui.nextRound,
                                            tint = if (canIncrementRound) WodColors.InkMuted else WodColors.InkDim.copy(alpha = 0.4f),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }

                        if (timerState.status == "pre") {
                            WodButton(
                                onClick = onSkipPreCountdown,
                                variant = WodButtonVariant.SECONDARY,
                                minHeight = 48.dp,
                                modifier = Modifier.testTag("timer_skip_countdown_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(R.string.skip_countdown),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WodButton(
                                    onClick = { onSetPaused(!timerState.isPaused) },
                                    variant = if (timerState.isPaused) WodButtonVariant.PRIMARY else WodButtonVariant.SECONDARY,
                                    minHeight = 52.dp,
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                    modifier = Modifier.testTag("timer_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (timerState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (timerState.isPaused) ui.resume else ui.pause,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = WodColors.PanelHover,
                                    border = BorderStroke(1.dp, WodColors.VoltBorder),
                                    modifier = Modifier
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onFinish() }
                                        .testTag("timer_finish_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Flag, contentDescription = null, tint = WodColors.Volt, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = ui.finish,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = WodColors.Volt
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isCompactHeight) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        timerRingContent()
                        controlsContent()
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        timerRingContent()
                        Spacer(Modifier.height(22.dp))
                        controlsContent()
                    }
                }
            }

            // Bottom movement cue bar
            val currentIdx = TimerEngine.currentExerciseIndex(workout, timerState)
            Surface(
                color = WodColors.CanvasElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = WodColors.Line)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        if (currentIdx != null) {
                            val isRest = timerState.status == "rest"
                            val displayIdx = if (isRest) (currentIdx + 1).mod(workout.exercises.size) else currentIdx
                            val displayWe = workout.exercises[displayIdx]
                            val displayText = "${ScalingEngine.formatReps(displayWe.reps, displayWe.exercise)} ${EngineUtils.getExerciseName(displayWe.exercise, lang)}"
                            Text(
                                text = if (isRest) t.next else ui.nowLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isRest) WodColors.Rest else WodColors.Volt
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = displayText,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = WodColors.Ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isRest && workout.exercises.size > 1) {
                                val nextWe = workout.exercises[(currentIdx + 1).mod(workout.exercises.size)]
                                val nextText = "${ScalingEngine.formatReps(nextWe.reps, nextWe.exercise)} ${EngineUtils.getExerciseName(nextWe.exercise, lang)}"
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${t.next} · $nextText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WodColors.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            val headerLabel = if (workout.template == "Death By" && timerState.status != "pre") {
                                "${timerState.currentRound} ${t.reps}"
                            } else {
                                t.next
                            }
                            Text(headerLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.Volt)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = exerciseCue,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = WodColors.Ink,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
