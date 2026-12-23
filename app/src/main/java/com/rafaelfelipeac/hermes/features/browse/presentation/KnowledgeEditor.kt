package com.rafaelfelipeac.hermes.features.browse.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.DialogProperties
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.components.KeyboardAwareDialogForm
import com.rafaelfelipeac.hermes.core.ui.components.SessionNoteField
import com.rafaelfelipeac.hermes.core.ui.components.formatWorkoutDate
import com.rafaelfelipeac.hermes.core.ui.currentLocale
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingLg
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeEntry
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType

internal const val KNOWLEDGE_BODY_TAG = "knowledge_body"

@Composable
internal fun EntryHeading(entry: KnowledgeEntry) {
    val label =
        when (entry.source) {
            EventType.WORKOUT -> R.string.knowledge_workout
            EventType.RACE_EVENT -> R.string.race_event_label
            else -> R.string.knowledge_regular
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
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
) {
    var title by rememberSaveable(entry?.key) { mutableStateOf(entry?.title.orEmpty()) }
    var body by rememberSaveable(entry?.key) { mutableStateOf(entry?.body.orEmpty()) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val session = entry?.source != null
    val heading =
        when {
            deleting -> R.string.knowledge_delete_title
            session -> R.string.knowledge_session
            entry != null -> R.string.knowledge_edit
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
                        SessionNoteField(body, singleLine = false) { body = it }
                    }
                    else -> {
                        StandaloneFields(title, { title = it }, body, { body = it })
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
                onClick = { if (deleting) onDelete() else onSave(title, body) },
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
}
