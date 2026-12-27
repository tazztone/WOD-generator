package com.wodgen.ultimate.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesExtras
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TermId
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.Pipeline
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.components.ExerciseAnimationThumbnail
import com.wodgen.ultimate.ui.components.InfoTipButton
import com.wodgen.ultimate.ui.components.TappableTermBadge
import com.wodgen.ultimate.ui.components.ThumbnailAnimationScope
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodModal
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlinx.coroutines.delay

@Composable
fun PreviewScreen(
    workout: Workout,
    config: WorkoutConfig,
    lang: String,
    unit: String = "kg",
    liftPRs: List<LiftPR> = emptyList(),
    isSaved: Boolean,
    validExercises: List<Exercise>,
    resolveExercise: (Exercise, String) -> Exercise,
    isExerciseValid: (Exercise, WorkoutConfig) -> Boolean,
    strengthSwapCandidates: (Int) -> List<Exercise> = { emptyList() },
    formatShareText: (Workout) -> String,
    onManualSwap: (Int, String) -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onRenameSaved: (String) -> Unit,
    onReroll: () -> Unit,
    onShowTerm: (String) -> Unit,
    onShowStyleInfo: (String) -> Unit,
    onShowExerciseInfo: (Exercise) -> Unit,
    onCritique: () -> Unit = {},
    onNotify: (String) -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val isStrength = TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH
    var swapIndex by remember { mutableIntStateOf(-1) }
    var renameOpen by rememberSaveable { mutableStateOf(false) }
    var draftTitle by rememberSaveable { mutableStateOf("") }
    var rerollArmed by remember { mutableStateOf(false) }

    LaunchedEffect(rerollArmed) {
        if (rerollArmed) {
            delay(2200L)
            rerollArmed = false
        }
    }

    val existingIds = remember(workout.exercises, workout.buyIn) {
        buildSet {
            workout.exercises.forEach { add(it.exercise.id) }
            workout.buyIn?.exercise?.id?.let { add(it) }
        }
    }

    val swapCandidates = remember(
        swapIndex, workout.id, workout.exercises, workout.difficulty, workout.template, workout.focus,
        isStrength, validExercises, config, existingIds
    ) {
        if (swapIndex < 0 || swapIndex >= workout.exercises.size) {
            emptyList()
        } else if (isStrength) {
            strengthSwapCandidates(swapIndex)
        } else {
            val effectiveCfg = config.copy(difficulty = workout.difficulty, focus = workout.focus)
            val current = workout.exercises[swapIndex].exercise
            val raw = validExercises.filter { ex ->
                if (ex.pattern != current.pattern) return@filter false
                val resolved = resolveExercise(ex, workout.difficulty)
                if (!isExerciseValid(resolved, effectiveCfg)) return@filter false
                if (Pipeline.focusRelevanceFilter(listOf(resolved), effectiveCfg).isEmpty()) return@filter false
                if (workout.template == "Death By" && ScalingEngine.usesFixedPrescription(resolved)) return@filter false
                ex.id !in existingIds && resolved.id !in existingIds
            }.distinctBy { resolveExercise(it, workout.difficulty).id }
            when (workout.template) {
                "Tabata" -> raw.filterNot {
                    resolveExercise(it, workout.difficulty).id in WorkoutConfigConstants.TABATA_EXCLUDED_IDS
                }.ifEmpty { raw }
                "Death By" -> raw.filterNot {
                    val r = resolveExercise(it, workout.difficulty)
                    "skill" in r.tags || r.intensity == "VeryHigh"
                }.ifEmpty { raw }
                else -> raw
            }
        }
    }

    // Swap modal
    WodModal(
        open = swapIndex >= 0,
        onDismiss = { swapIndex = -1 },
        title = t.selectSwap,
        subtitle = t.whySwap,
        closeContentDescription = ui.close
    ) {
        if (swapCandidates.isEmpty()) {
            Text(
                text = ui.noCompatibleReplacements,
                style = MaterialTheme.typography.bodyMedium,
                color = WodColors.InkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            )
        } else {
            val swapScrollState = rememberScrollState()
            ThumbnailAnimationScope(isScrolling = swapScrollState.isScrollInProgress) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(swapScrollState),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    swapCandidates.forEach { ex ->
                        val exName = EngineUtils.getExerciseName(ex, lang)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onManualSwap(swapIndex, ex.id)
                                    swapIndex = -1
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = WodColors.Canvas,
                            border = BorderStroke(1.dp, WodColors.Line)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ExerciseAnimationThumbnail(
                                    exerciseId = ex.id,
                                    size = 48.dp,
                                    cornerRadius = 9.dp,
                                    onClick = { onShowExerciseInfo(ex) },
                                    contentDescription = "$exName ${ui.infoTitle}"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = exName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WodColors.Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(ui.equipmentNames[ex.equipment] ?: ex.equipment, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
                                        if (ex.intensity == "VeryHigh") {
                                            Text("· ${ui.highIntensity}", style = MaterialTheme.typography.bodySmall, color = WodColors.Coral)
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = ui.swap,
                                    tint = WodColors.InkDim,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Rename Saved Workout modal
    WodModal(
        open = renameOpen,
        onDismiss = { renameOpen = false },
        title = ui.nameWorkout,
        subtitle = ui.nameWorkoutSub,
        closeContentDescription = ui.close
    ) {
        OutlinedTextField(
            value = draftTitle,
            onValueChange = { if (it.length <= WodStorage.MAX_TITLE_LEN) draftTitle = it },
            placeholder = { Text(ui.nameWorkoutHint, color = WodColors.InkDim) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.border,
                unfocusedBorderColor = WodColors.LineStrong,
                focusedTextColor = WodColors.Ink,
                unfocusedTextColor = WodColors.Ink,
                cursorColor = accent.primary,
                focusedContainerColor = WodColors.Canvas,
                unfocusedContainerColor = WodColors.Canvas
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            WodButton(onClick = { renameOpen = false }, variant = WodButtonVariant.GHOST) {
                Text(t.cancel)
            }
            Spacer(Modifier.width(8.dp))
            WodButton(onClick = {
                onRenameSaved(draftTitle)
                renameOpen = false
            }) {
                Text(ui.saveName)
            }
        }
    }

    val previewScrollState = rememberScrollState()

    ThumbnailAnimationScope(
        isScrolling = previewScrollState.isScrollInProgress,
        paused = swapIndex >= 0
    ) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(previewScrollState)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Back + Actions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WodButton(
                    onClick = onBack,
                    variant = WodButtonVariant.GHOST,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("preview_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(t.back, style = MaterialTheme.typography.titleMedium)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCritique,
                        modifier = Modifier.testTag("preview_critique_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = c.critiqueButton,
                            tint = accent.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, formatShareText(workout))
                                type = "text/plain"
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, workout.title ?: "Workout of the Day"))
                            }.onFailure {
                                onNotify(ui.noShareApp)
                            }
                        },
                        modifier = Modifier.testTag("share_workout_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = t.share, tint = WodColors.InkMuted, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onToggleSave, modifier = Modifier.testTag("save_workout_button")) {
                        Icon(
                            imageVector = if (isSaved) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (isSaved) t.saved else t.save,
                            tint = if (isSaved) accent.primary else WodColors.InkMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (isSaved) {
                        IconButton(
                            onClick = {
                                draftTitle = workout.title.orEmpty()
                                renameOpen = true
                            },
                            modifier = Modifier.testTag("rename_workout_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = ui.renameSavedWorkout, tint = WodColors.InkMuted, modifier = Modifier.size(20.dp))
                        }
                    }
                    WodButton(
                        onClick = {
                            if (rerollArmed) {
                                rerollArmed = false
                                onReroll()
                            } else {
                                rerollArmed = true
                            }
                        },
                        variant = if (rerollArmed) WodButtonVariant.DANGER else WodButtonVariant.SECONDARY,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("reroll_button")
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (rerollArmed) t.rerollConfirm else t.reroll,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (isStrength) {
                StrengthPreviewCard(
                    workout = workout,
                    lang = lang,
                    unit = unit,
                    liftPRs = liftPRs,
                    t = t,
                    ui = ui,
                    onSwapClick = { swapIndex = it },
                    onShowExerciseInfo = onShowExerciseInfo,
                    onShowTerm = onShowTerm,
                    onStart = onStart
                )
            } else {
                // Primary WOD Conditioning Card (Part B)
                WodCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${t.partB} · ${t.conditioning}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WodColors.InkMuted
                            )
                            InfoTipButton(
                                contentDescription = t.metconTitle,
                                onClick = { onShowTerm(TermId.PART_B) }
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TappableTermBadge(
                                text = workout.difficulty,
                                contentDescription = "${workout.difficulty} ${ui.infoTitle}",
                                onClick = { onShowTerm(TermId.DIFFICULTY) },
                                textColor = WodColors.InkMuted,
                                bgColor = WodColors.Canvas,
                                borderColor = WodColors.LineStrong,
                                modifier = Modifier.testTag("preview_wod_difficulty_tip")
                            )
                            if (workout.isPartner) {
                                TappableTermBadge(
                                    text = ui.partnerLabel,
                                    contentDescription = "${ui.partnerLabel} ${ui.infoTitle}",
                                    onClick = { onShowTerm(TermId.PARTNER) },
                                    textColor = accent.primary,
                                    bgColor = accent.soft,
                                    borderColor = accent.border,
                                    modifier = Modifier.testTag("preview_wod_partner_tip")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = workout.title?.takeIf { it.isNotBlank() } ?: workout.template,
                            style = MaterialTheme.typography.displayLarge,
                            color = WodColors.Ink,
                            modifier = Modifier.weight(1f)
                        )
                        InfoTipButton(
                            contentDescription = "${workout.template} ${ui.infoTitle}",
                            onClick = { onShowStyleInfo(workout.template) },
                            tint = accent.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!workout.title.isNullOrBlank()) {
                            Text(workout.template, fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accent.primary)
                            Text("·", color = WodColors.InkDim)
                        }
                        Text("${workout.timeCap} ${t.min}", fontFamily = MonoFont, fontSize = 13.sp, color = WodColors.InkMuted)
                        if (workout.rounds != null) {
                            Text("·", color = WodColors.InkDim)
                            Text("${workout.rounds} ${t.rounds}", fontFamily = MonoFont, fontSize = 13.sp, color = WodColors.InkMuted)
                        }
                        if (!workout.ladderScheme.isNullOrBlank()) {
                            Text("·", color = WodColors.InkDim)
                            Text(workout.ladderScheme, fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accent.primary)
                        }
                    }

                    // Buy-In block
                    workout.buyIn?.let { buyIn ->
                        val buyInName = EngineUtils.getExerciseName(buyIn.exercise, lang)
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.soft,
                            border = BorderStroke(1.dp, accent.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ExerciseAnimationThumbnail(
                                    exerciseId = buyIn.exercise.id,
                                    size = 48.dp,
                                    cornerRadius = 9.dp,
                                    onClick = { onShowExerciseInfo(buyIn.exercise) },
                                    contentDescription = "$buyInName ${ui.infoTitle}"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    TappableTermBadge(
                                        text = ui.buyIn,
                                        contentDescription = "${ui.buyIn} ${ui.infoTitle}",
                                        onClick = { onShowTerm(TermId.BUY_IN) },
                                        textColor = accent.primary,
                                        bgColor = WodColors.Canvas,
                                        borderColor = accent.border,
                                        modifier = Modifier.testTag("preview_buyin_tip")
                                    )
                                    Text(
                                        text = buyInName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WodColors.Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = ScalingEngine.formatReps(buyIn.reps, buyIn.exercise),
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = accent.primary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = WodColors.Line)
                    workout.exercises.forEachIndexed { idx, item ->
                        val exName = EngineUtils.getExerciseName(item.exercise, lang)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 66.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { swapIndex = idx }
                                .padding(vertical = 7.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExerciseAnimationThumbnail(
                                exerciseId = item.exercise.id,
                                size = 52.dp,
                                cornerRadius = 10.dp,
                                onClick = { onShowExerciseInfo(item.exercise) },
                                contentDescription = "$exName ${ui.infoTitle}",
                                modifier = Modifier.testTag("preview_exercise_info_${item.exercise.id}")
                            )

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = exName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WodColors.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ScalingEngine.formatReps(item.reps, item.exercise),
                                        fontFamily = MonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = accent.primary
                                    )
                                    Text("·", color = WodColors.InkDim, fontSize = 11.sp)
                                    Text(
                                        text = "${ui.patternNames[item.exercise.pattern] ?: item.exercise.pattern} · ${ui.equipmentNames[item.exercise.equipment] ?: item.exercise.equipment}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WodColors.InkDim,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }

                            IconButton(onClick = { swapIndex = idx }) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = ui.swap,
                                    tint = WodColors.InkDim,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = WodColors.Line)
                    }

                    Spacer(Modifier.height(18.dp))
                    WodButton(
                        onClick = onStart,
                        minHeight = 52.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_timer_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Text(t.start, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }

                // Part A Strength card (WOD mode optional strength primer)
                workout.strength?.let { strength ->
                    WodCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${t.partA} · ${t.strength}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WodColors.InkMuted
                            )
                            InfoTipButton(
                                contentDescription = t.strengthTitle,
                                onClick = { onShowTerm(TermId.PART_A) }
                            )
                        }
                        Text(
                            text = LocalesExtras.strengthName(strength, lang),
                            fontFamily = DisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            color = WodColors.Ink
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strength.sets, fontFamily = MonoFont, fontSize = 13.sp, color = accent.primary)
                            Text("·", color = WodColors.InkDim)
                            Text(LocalesExtras.strengthNote(strength, lang), style = MaterialTheme.typography.bodyMedium, color = WodColors.InkMuted)
                        }
                    }
                }
            }

            // Warmup Protocol card (shared for both WOD and Strength)
            if (workout.warmup.isNotEmpty()) {
                WodCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(t.warmup, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                        InfoTipButton(
                            contentDescription = t.warmupTitle,
                            onClick = { onShowTerm(TermId.WARMUP) }
                        )
                    }
                    workout.warmup.forEachIndexed { idx, raw ->
                        if (idx > 0) HorizontalDivider(color = WodColors.Line)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (idx + 1).toString().padStart(2, '0'),
                                fontFamily = MonoFont,
                                fontSize = 12.sp,
                                color = WodColors.InkDim
                            )
                            Text(
                                text = LocalesExtras.warmupLine(raw, lang, t),
                                style = MaterialTheme.typography.bodyMedium,
                                color = WodColors.InkMuted
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
    }
}
