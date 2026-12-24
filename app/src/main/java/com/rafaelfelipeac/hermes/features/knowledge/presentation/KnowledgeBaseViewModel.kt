package com.rafaelfelipeac.hermes.features.knowledge.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelfelipeac.hermes.core.flow.stateInWhileSubscribed
import com.rafaelfelipeac.hermes.features.categories.domain.repository.CategoryRepository
import com.rafaelfelipeac.hermes.features.knowledge.data.KnowledgeNoteRepository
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
        categories: CategoryRepository,
        private val commands: WeeklyTrainingCommandRepository,
        private val notes: KnowledgeNoteRepository,
    ) : ViewModel() {
        val library =
            combine(
                training.observeAllWorkouts(),
                notes.observe(),
                categories.observeCategories(),
            ) { workouts, standalone, sessionCategories ->
                buildLibrary(workouts, standalone, categories = sessionCategories)
            }.stateInWhileSubscribed(viewModelScope, KnowledgeLibrary())

        fun save(
            entry: KnowledgeEntry?,
            title: String,
            body: String,
        ) {
            viewModelScope.launch {
                if (entry?.source != null) {
                    commands.updateNote(WorkoutNoteCommand(entry.id, body, System.currentTimeMillis()))
                } else {
                    notes.save(entry?.id, title, body)
                }
            }
        }

        fun delete(entry: KnowledgeEntry) {
            viewModelScope.launch {
                if (entry.source == null) {
                    notes.delete(entry.id)
                } else {
                    commands.updateNote(WorkoutNoteCommand(entry.id, note = null, updatedAt = null))
                }
            }
        }
    }
