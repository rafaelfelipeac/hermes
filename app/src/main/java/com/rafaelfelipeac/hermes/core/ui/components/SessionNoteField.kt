package com.rafaelfelipeac.hermes.core.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.rafaelfelipeac.hermes.R

internal const val SESSION_NOTE_FIELD_TAG = "session_note_field"

@Composable
internal fun SessionNoteField(
    value: String,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.knowledge_reflection)) },
        modifier = Modifier.fillMaxWidth().testTag(SESSION_NOTE_FIELD_TAG),
        keyboardOptions = DefaultTextFieldKeyboardOptions,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        maxLines = if (singleLine) 1 else 5,
    )
}
