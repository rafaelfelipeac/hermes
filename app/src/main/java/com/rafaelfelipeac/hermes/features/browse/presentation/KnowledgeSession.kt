package com.rafaelfelipeac.hermes.features.browse.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.components.KeyboardAwareDialogForm
import com.rafaelfelipeac.hermes.core.ui.components.TitleChip
import com.rafaelfelipeac.hermes.core.ui.components.calendar.weeklytraining.labelRes
import com.rafaelfelipeac.hermes.core.ui.components.formatWorkoutDate
import com.rafaelfelipeac.hermes.core.ui.currentLocale
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SmallIconSize
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingLg
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingSm
import com.rafaelfelipeac.hermes.core.ui.theme.categoryAccentColor
import com.rafaelfelipeac.hermes.core.ui.theme.contentColorForBackground
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.COLOR_UNCATEGORIZED
import com.rafaelfelipeac.hermes.features.knowledge.presentation.KnowledgeEntry
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.EventType
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.model.WorkoutUi

@Composable
internal fun entryMetadata(entry: KnowledgeEntry): String {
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
    return stringResource(R.string.knowledge_metadata, stringResource(label), date)
}

@Composable
internal fun SessionEntryHeading(
    entry: KnowledgeEntry,
    reserveDeleteSpace: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SpacingSm)) {
        Text(
            entryMetadata(entry),
            modifier = if (reserveDeleteSpace) Modifier.padding(end = SmallIconSize + SpacingMd) else Modifier,
            color = colorScheme.primary,
            style = typography.labelMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SpacingMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                entry.title,
                modifier = Modifier.weight(2f),
                style = typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            entry.session?.let {
                SessionBadge(it, modifier = Modifier.weight(1f).wrapContentWidth(Alignment.End), compact = true)
            }
        }
    }
}

@Composable
internal fun SessionPreviewLink(
    entry: KnowledgeEntry,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth().clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.weekly_training_summary_expand_details),
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpacingMd),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SpacingSm)) {
            EntryHeading(entry)
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun SessionPreviewDialog(
    entry: KnowledgeEntry,
    onBack: () -> Unit,
) {
    val session = entry.session ?: return
    AlertDialog(
        onDismissRequest = onBack,
        title = { Text(entryMetadata(entry), style = typography.titleMedium, color = colorScheme.primary) },
        text = {
            KeyboardAwareDialogForm(verticalArrangement = Arrangement.spacedBy(SpacingLg)) {
                SessionBadge(session)
                Text(entry.title, style = typography.titleLarge, color = colorScheme.onSurface)
                session.timeSlot?.let { Text(stringResource(it.labelRes())) }
                if (session.description.isNotBlank()) {
                    Text(session.description, style = typography.bodyLarge)
                }
                if (session.isCompleted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SpacingSm),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, Modifier.size(SmallIconSize), tint = colorScheme.primary)
                        Text(stringResource(R.string.challenges_status_completed))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onBack) { Text(stringResource(R.string.trophies_back)) }
        },
    )
}

@Composable
private fun SessionBadge(
    session: WorkoutUi,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val accent = categoryAccentColor(session.categoryColorId ?: COLOR_UNCATEGORIZED)
    TitleChip(
        label = session.categoryName ?: stringResource(R.string.category_uncategorized),
        containerColor = accent,
        contentColor = contentColorForBackground(accent),
        modifier = modifier,
        maxLines = if (compact) 1 else Int.MAX_VALUE,
        overflow = TextOverflow.Ellipsis,
    )
}
