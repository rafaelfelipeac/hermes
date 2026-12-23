package com.rafaelfelipeac.hermes.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SmallIconSize
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingXs

internal const val SESSION_NOTE_FIELD_TAG = "session_note_field"

@Composable
internal fun SessionNoteField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.knowledge_reflection)) },
        modifier = Modifier.fillMaxWidth().testTag(SESSION_NOTE_FIELD_TAG),
        keyboardOptions = DefaultTextFieldKeyboardOptions,
        minLines = 2,
        maxLines = 5,
    )
}

@Composable
internal fun SessionTitle(
    title: String,
    note: String?,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpacingXs),
    ) {
        Text(
            text = title,
            style = typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (!note.isNullOrBlank()) {
            Icon(
                Icons.AutoMirrored.Outlined.StickyNote2,
                contentDescription = stringResource(R.string.knowledge_session),
                tint = color,
                modifier = Modifier.size(SmallIconSize),
            )
        }
    }
}
