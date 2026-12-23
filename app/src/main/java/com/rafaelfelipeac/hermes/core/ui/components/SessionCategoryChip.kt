package com.rafaelfelipeac.hermes.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SmallIconSize
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingSm

@Composable
internal fun SessionCategoryChip(
    label: String?,
    containerColor: Color,
    contentColor: Color,
    note: String?,
    iconTint: Color,
    modifier: Modifier = Modifier,
    fillChip: Boolean = false,
) {
    val hasNote = !note.isNullOrBlank()
    if (label == null && !hasNote) return

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpacingSm),
    ) {
        TitleChip(
            label = label ?: stringResource(R.string.category_uncategorized),
            containerColor = containerColor,
            contentColor = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = fillChip),
        )
        if (hasNote) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.StickyNote2,
                contentDescription = stringResource(R.string.knowledge_session),
                tint = iconTint,
                modifier = Modifier.size(SmallIconSize),
            )
        }
    }
}
