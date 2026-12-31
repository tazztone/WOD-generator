package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.wodgen.ultimate.data.AppLocale
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodModal
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

@Composable
internal fun EditHistoryEntryModal(
    entry: HistoryEntry,
    t: AppLocale,
    ui: UiStrings,
    onDismiss: () -> Unit,
    onSave: (score: String, notes: String, isPR: Boolean) -> Unit
) {
    val accent = LocalModeAccent.current
    var scoreDraft by remember(entry.id) { mutableStateOf(entry.score) }
    var notesDraft by remember(entry.id) { mutableStateOf(entry.notes) }
    var prDraft by remember(entry.id) { mutableStateOf(entry.isPR) }

    WodModal(
        open = true,
        onDismiss = onDismiss,
        title = ui.editEntry,
        closeContentDescription = ui.close
    ) {
        Text(ui.scoreLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = scoreDraft,
            onValueChange = { if (it.length <= WodStorage.MAX_SCORE_LEN) scoreDraft = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont, color = WodColors.Ink),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.border,
                unfocusedBorderColor = WodColors.LineStrong,
                focusedContainerColor = WodColors.Canvas,
                unfocusedContainerColor = WodColors.Canvas,
                cursorColor = accent.primary
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Text(ui.notesLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = notesDraft,
            onValueChange = { if (it.length <= WodStorage.MAX_NOTES_LEN) notesDraft = it },
            minLines = 2,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.border,
                unfocusedBorderColor = WodColors.Line,
                focusedContainerColor = WodColors.Canvas,
                unfocusedContainerColor = WodColors.Canvas,
                focusedTextColor = WodColors.Ink,
                unfocusedTextColor = WodColors.Ink,
                cursorColor = accent.primary
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .semantics {
                    role = Role.Checkbox
                    toggleableState = if (prDraft) ToggleableState.On else ToggleableState.Off
                }
                .clickable { prDraft = !prDraft },
            shape = RoundedCornerShape(12.dp),
            color = if (prDraft) accent.soft else WodColors.Canvas,
            border = BorderStroke(1.dp, if (prDraft) accent.border else WodColors.Line)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    ui.personalRecord,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (prDraft) accent.primary else WodColors.InkMuted
                )
                Icon(
                    Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = if (prDraft) accent.primary else WodColors.InkMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            WodButton(onClick = onDismiss, variant = WodButtonVariant.GHOST) {
                Text(t.cancel)
            }
            Spacer(Modifier.width(8.dp))
            WodButton(onClick = { onSave(scoreDraft, notesDraft, prDraft) }) {
                Text(ui.saveChanges)
            }
        }
    }
}

@Composable
internal fun RenameSavedWorkoutModal(
    workout: Workout,
    t: AppLocale,
    ui: UiStrings,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val accent = LocalModeAccent.current
    var titleDraft by remember(workout.id) { mutableStateOf(workout.title.orEmpty()) }

    WodModal(
        open = true,
        onDismiss = onDismiss,
        title = ui.renameSavedWorkout,
        closeContentDescription = ui.close
    ) {
        OutlinedTextField(
            value = titleDraft,
            onValueChange = { if (it.length <= WodStorage.MAX_TITLE_LEN) titleDraft = it },
            placeholder = { Text(ui.nameWorkoutHint, color = WodColors.InkDim) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.border,
                unfocusedBorderColor = WodColors.LineStrong,
                focusedContainerColor = WodColors.Canvas,
                unfocusedContainerColor = WodColors.Canvas,
                focusedTextColor = WodColors.Ink,
                unfocusedTextColor = WodColors.Ink,
                cursorColor = accent.primary
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            WodButton(onClick = onDismiss, variant = WodButtonVariant.GHOST) {
                Text(t.cancel)
            }
            Spacer(Modifier.width(8.dp))
            WodButton(onClick = { onSave(titleDraft) }) {
                Text(ui.saveName)
            }
        }
    }
}

@Composable
internal fun ConfirmDangerModal(
    open: Boolean,
    title: String,
    subtitle: String,
    confirmLabel: String,
    cancelLabel: String,
    closeDescription: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    WodModal(
        open = open,
        onDismiss = onDismiss,
        title = title,
        subtitle = subtitle,
        closeContentDescription = closeDescription
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WodButton(
                onClick = onConfirm,
                variant = WodButtonVariant.DANGER,
                minHeight = 48.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(confirmLabel)
            }
            WodButton(
                onClick = onDismiss,
                variant = WodButtonVariant.GHOST,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(cancelLabel)
            }
        }
    }
}
