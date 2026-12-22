package com.rafaelfelipeac.hermes.features.browse.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingSm
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.KnowledgeBaseViewModel

@Composable
internal fun KnowledgeBaseScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    viewModel: KnowledgeBaseViewModel = hiltViewModel(),
) {
    val workouts by viewModel.workouts.collectAsState()
    var query by remember { mutableStateOf("") }
    val notes = workouts.filter { !it.note.isNullOrBlank() && (query.isBlank() ||
        it.type.contains(query, true) || it.note.orEmpty().contains(query, true)) }
        .sortedByDescending { it.noteUpdatedAt ?: 0L }
    Column(modifier.fillMaxSize().padding(SpacingMd), verticalArrangement = Arrangement.spacedBy(SpacingMd)) {
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.personal_records_entry_note)) }, singleLine = true)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(SpacingSm)) {
            items(notes, key = { it.id }) { workout -> KnowledgeNoteRow(workout) }
        }
    }
}

@Composable
private fun KnowledgeNoteRow(workout: Workout) {
    Column(modifier = Modifier.fillMaxWidth().padding(SpacingSm)) {
        Text(workout.type.ifBlank { stringResource(R.string.personal_records_title) }, style = typography.titleMedium)
        Text(workout.note.orEmpty(), style = typography.bodyMedium, color = colorScheme.onSurfaceVariant)
        Text(workout.weekStartDate.toString(), style = typography.labelMedium, color = colorScheme.onSurfaceVariant)
    }
}
