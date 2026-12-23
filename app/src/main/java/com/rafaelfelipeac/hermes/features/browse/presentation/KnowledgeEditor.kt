package com.rafaelfelipeac.hermes.features.browse.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.DialogProperties
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.components.KeyboardAwareDialogForm
import com.rafaelfelipeac.hermes.core.ui.components.SessionNoteField
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingLg
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeEntry

internal const val KNOWLEDGE_BODY_TAG = "knowledge_body"

@Composable
internal fun EntryHeading(entry: KnowledgeEntry) {
    Text(
        entryMetadata(entry),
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
    var previewing by rememberSaveable(entry?.key) { mutableStateOf(false) }
    if (previewing && entry?.session != null) {
        SessionPreviewDialog(entry) { previewing = false }
        return
    }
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
                        SessionPreviewLink(entry) { previewing = true }
                        SessionNoteField(body) { body = it }
                    }
                    else -> {
                        StandaloneFields(title, { title = it }, body, { body = it })
                    }
                }
            }
        },
        confirmButton = {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (entry != null && !session && !deleting) {
                    IconButton(onClick = { deleting = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.knowledge_delete),
                            tint = colorScheme.error,
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(SpacingMd, Alignment.End),
                ) {
                    TextButton(onClick = dismiss) { Text(stringResource(R.string.add_workout_cancel)) }
                    TextButton(
                        enabled = deleting || canClear || body.isNotBlank(),
                        onClick = { if (deleting) onDelete() else onSave(title, body) },
                    ) {
                        val remove = deleting || (canClear && body.isBlank())
                        Text(stringResource(if (remove) R.string.knowledge_delete else R.string.save_changes))
                    }
                }
            }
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
