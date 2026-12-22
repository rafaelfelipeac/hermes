package com.rafaelfelipeac.hermes.features.browse.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingSm
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import com.rafaelfelipeac.hermes.features.knowledge.data.local.KnowledgeNoteEntity
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.KnowledgeBaseViewModel
import com.rafaelfelipeac.hermes.features.weeklytraining.presentation.WeeklyTrainingViewModel

@Composable
internal fun KnowledgeBaseScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    viewModel: KnowledgeBaseViewModel = hiltViewModel(),
    trainingViewModel: WeeklyTrainingViewModel = hiltViewModel(),
) {
    BackHandler(onBack = onBack)
    val workouts by viewModel.workouts.collectAsState()
    val standaloneNotes by viewModel.standaloneNotes.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedWorkout by remember { mutableStateOf<Workout?>(null) }
    var draft by remember { mutableStateOf(EMPTY) }
    var adding by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf(EMPTY) }
    var newBody by remember { mutableStateOf(EMPTY) }
    var newKind by remember { mutableStateOf(KnowledgeNoteKind.NOTE.name) }
    var selectedStandalone by remember { mutableStateOf<KnowledgeNoteEntity?>(null) }
    var deletingStandalone by remember { mutableStateOf<KnowledgeNoteEntity?>(null) }
    val notes = workouts.filter {
        !it.note.isNullOrBlank() &&
            (query.isBlank() || it.type.contains(query, true) || it.note.orEmpty().contains(query, true))
    }
        .sortedByDescending { it.noteUpdatedAt ?: 0L }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null) }
                Text(stringResource(R.string.browse_title), style = typography.titleLarge)
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Default.Add, contentDescription = null) }
        },
    ) { padding ->
    Column(
        modifier = Modifier.fillMaxSize().padding(padding).padding(SpacingMd),
        verticalArrangement = Arrangement.spacedBy(SpacingMd),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.personal_records_entry_note)) },
            singleLine = true,
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(SpacingSm)) {
            items(standaloneNotes, key = { "note-${it.id}" }) { note ->
                KnowledgeNoteRow("${note.kind} · ${note.title}", note.body) {
                    selectedStandalone = note
                    newTitle = note.title
                    newBody = note.body
                    newKind = note.kind
                }
            }
            items(notes, key = { it.id }) { workout ->
                KnowledgeNoteRow(workout.type, workout.note.orEmpty()) {
                    selectedWorkout = workout
                    draft = workout.note.orEmpty()
                }
            }
        }
    }
    }

    if (adding || selectedStandalone != null) {
        AlertDialog(
            onDismissRequest = { adding = false; selectedStandalone = null },
            title = { Text(stringResource(R.string.personal_records_entry_note)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SpacingSm)) {
                    OutlinedTextField(newTitle, { newTitle = it }, label = { Text(stringResource(R.string.workout_dialog_add_workout_title)) })
                    OutlinedTextField(newBody, { newBody = it }, label = { Text(stringResource(R.string.personal_records_entry_note)) }, minLines = 4)
                    Row(horizontalArrangement = Arrangement.spacedBy(SpacingSm)) {
                        KnowledgeNoteKind.values().forEach { kind ->
                            FilterChip(selected = newKind == kind.name, onClick = { newKind = kind.name }, label = { Text(kind.name) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedStandalone?.let { viewModel.updateNote(it, newTitle, newBody) }
                        ?: viewModel.addNote(newTitle, newBody, newKind)
                    adding = false
                    selectedStandalone = null
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                Row {
                    if (selectedStandalone != null) {
                        TextButton(onClick = { deletingStandalone = selectedStandalone }) { Text(stringResource(android.R.string.cut)) }
                    }
                    TextButton(onClick = { adding = false; selectedStandalone = null }) { Text(stringResource(android.R.string.cancel)) }
                }
            },
        )
    }

    deletingStandalone?.let { note ->
        AlertDialog(
            onDismissRequest = { deletingStandalone = null },
            title = { Text(stringResource(R.string.personal_records_entry_note)) },
            text = { Text(note.title) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteNote(note)
                    deletingStandalone = null
                    selectedStandalone = null
                    adding = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { deletingStandalone = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    selectedWorkout?.let { workout ->
        AlertDialog(
            onDismissRequest = { selectedWorkout = null },
            title = { Text(workout.type) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                )
            },
            dismissButton = {
                TextButton(onClick = { selectedWorkout = null }) { Text(stringResource(android.R.string.cancel)) }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        trainingViewModel.updateWorkoutNote(workout.id, draft)
                        selectedWorkout = null
                    },
                ) { Text(stringResource(android.R.string.ok)) }
            },
        )
    }
}

@Composable
private fun KnowledgeNoteRow(title: String, body: String, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(SpacingSm)) {
        Text(title.ifBlank { stringResource(R.string.personal_records_title) }, style = typography.titleMedium)
        Text(body, style = typography.bodyMedium, color = colorScheme.onSurfaceVariant)
    }
}
