package com.rafaelfelipeac.hermes.features.knowledge.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelfelipeac.hermes.core.flow.stateInWhileSubscribed
import com.rafaelfelipeac.hermes.features.knowledge.data.KnowledgeNoteRepository
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WeeklyTrainingCommandRepository
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.command.WorkoutNoteCommand
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.repository.WeeklyTrainingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class KnowledgeBaseViewModel
    @Inject
    constructor(
        training: WeeklyTrainingRepository,
        private val commands: WeeklyTrainingCommandRepository,
        private val notes: KnowledgeNoteRepository,
    ) : ViewModel() {
        val library =
            combine(training.observeAllWorkouts(), notes.observe()) { workouts, standalone ->
                buildLibrary(workouts, standalone)
            }.stateInWhileSubscribed(viewModelScope, KnowledgeLibrary())

        fun save(
            entry: KnowledgeEntry?,
            title: String,
            body: String,
            kind: KnowledgeNoteKind,
        ) {
            viewModelScope.launch {
                if (entry?.source != null) {
                    commands.updateNote(WorkoutNoteCommand(entry.id, body, System.currentTimeMillis()))
                } else {
                    notes.save(entry?.id, title, body, kind)
                }
            }
        }

        fun delete(entry: KnowledgeEntry) {
            if (entry.source == null) viewModelScope.launch { notes.delete(entry.id) }
        }
    }
