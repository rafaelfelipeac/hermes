package com.rafaelfelipeac.hermes.features.browse.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.DialogProperties
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.components.KeyboardAwareDialogForm
import com.rafaelfelipeac.hermes.core.ui.components.SessionNoteField
import com.rafaelfelipeac.hermes.core.ui.components.formatWorkoutDate
import com.rafaelfelipeac.hermes.core.ui.currentLocale
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingLg
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingSm
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeEntry
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType

internal const val KNOWLEDGE_BODY_TAG = "knowledge_body"

private fun KnowledgeNoteKind.label(): Int =
    when (this) {
        KnowledgeNoteKind.SESSION -> R.string.knowledge_session
        KnowledgeNoteKind.IMPORTANT -> R.string.knowledge_important
        KnowledgeNoteKind.NOTE -> R.string.knowledge_regular
    }

@Composable
internal fun EntryHeading(entry: KnowledgeEntry) {
    val label =
        when (entry.source) {
            EventType.WORKOUT -> R.string.knowledge_workout
            EventType.RACE_EVENT -> R.string.race_event_label
            else -> entry.kind.label()
        }
    val date =
        if (entry.weekStart == null) {
            formatWorkoutDate(entry.date, currentLocale())
        } else {
            stringResource(R.string.knowledge_week, formatWorkoutDate(entry.weekStart, currentLocale()))
        }
    Text(
        stringResource(R.string.knowledge_metadata, stringResource(label), date),
        color = colorScheme.primary,
        style = typography.labelMedium,
    )
    if (entry.title.isNotBlank()) {
        Text(entry.title, style = typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun KnowledgeEditor(
    entry: KnowledgeEntry?,
    kind: KnowledgeNoteKind,
    onDismiss: () -> Unit,
    onSave: (String, String, KnowledgeNoteKind) -> Unit,
    onDelete: () -> Unit,
) {
    var title by rememberSaveable(entry?.key) { mutableStateOf(entry?.title.orEmpty()) }
    var body by rememberSaveable(entry?.key) { mutableStateOf(entry?.body.orEmpty()) }
    var important by rememberSaveable(entry?.key) { mutableStateOf(kind == KnowledgeNoteKind.IMPORTANT) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val session = entry?.source != null
    val type =
        when {
            session -> KnowledgeNoteKind.SESSION
            important -> KnowledgeNoteKind.IMPORTANT
            else -> KnowledgeNoteKind.NOTE
        }
    val heading =
        when {
            deleting -> R.string.knowledge_delete_title
            session -> R.string.knowledge_session
            entry != null -> R.string.knowledge_edit
            important -> R.string.knowledge_add_important
            else -> R.string.knowledge_add
        }
    val dismiss = { if (deleting) deleting = false else onDismiss() }
    val canClear = session && !entry?.body.isNullOrBlank()
    AlertDialog(
        modifier = Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = dismiss,
        title = { Text(stringResource(heading)) },
        text = {
            KeyboardAwareDialogForm(verticalArrangement = Arrangement.spacedBy(SpacingLg)) {
                when {
                    deleting -> Text(stringResource(R.string.knowledge_delete_body))
                    session && entry != null -> {
                        EntryHeading(entry)
                        SessionNoteField(body) { body = it }
                    }
                    else -> {
                        StandaloneFields(title, { title = it }, body, { body = it }, important, { important = it })
                        if (entry != null) {
                            TextButton(onClick = { deleting = true }) {
                                Text(stringResource(R.string.knowledge_delete), color = colorScheme.error)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = deleting || canClear || body.isNotBlank(),
                onClick = { if (deleting) onDelete() else onSave(title, body, type) },
            ) {
                val remove = deleting || (canClear && body.isBlank())
                Text(stringResource(if (remove) R.string.knowledge_delete else R.string.save_changes))
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss) { Text(stringResource(R.string.add_workout_cancel)) }
        },
    )
}

@Composable
private fun StandaloneFields(
    title: String,
    onTitle: (String) -> Unit,
    body: String,
    onBody: (String) -> Unit,
    important: Boolean,
    onImportant: (Boolean) -> Unit,
) {
    OutlinedTextField(
        value = title,
        onValueChange = onTitle,
        label = { Text(stringResource(R.string.workout_dialog_add_workout_title)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = body,
        onValueChange = onBody,
        label = { Text(stringResource(R.string.knowledge_regular)) },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier.fillMaxWidth().testTag(KNOWLEDGE_BODY_TAG),
    )
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(important, role = Role.Checkbox, onValueChange = onImportant),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpacingSm),
    ) {
        Checkbox(checked = important, onCheckedChange = null)
        Text(stringResource(R.string.knowledge_important), style = typography.bodyLarge)
    }
}
