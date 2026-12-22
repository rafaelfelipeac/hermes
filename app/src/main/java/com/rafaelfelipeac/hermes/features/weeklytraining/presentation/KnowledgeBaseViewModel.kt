package com.rafaelfelipeac.hermes.features.weeklytraining.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelfelipeac.hermes.core.flow.stateInWhileSubscribed
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.repository.WeeklyTrainingRepository
import com.rafaelfelipeac.hermes.features.knowledge.data.local.KnowledgeNoteDao
import com.rafaelfelipeac.hermes.features.knowledge.data.local.KnowledgeNoteEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class KnowledgeBaseViewModel @Inject constructor(
    repository: WeeklyTrainingRepository,
    private val noteDao: KnowledgeNoteDao,
) : ViewModel() {
    val workouts: StateFlow<List<Workout>> =
        repository.observeAllWorkouts().stateInWhileSubscribed(viewModelScope, emptyList())
    val standaloneNotes = noteDao.observeAll().stateInWhileSubscribed(viewModelScope, emptyList())

    fun addNote(title: String, body: String, kind: String) {
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            noteDao.insert(KnowledgeNoteEntity(title = title.trim(), body = body.trim(), kind = kind, createdAt = now, updatedAt = now))
        }
    }

    fun updateNote(note: KnowledgeNoteEntity, title: String, body: String) {
        viewModelScope.launch {
            noteDao.update(note.copy(title = title.trim(), body = body.trim(), updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteNote(note: KnowledgeNoteEntity) {
        viewModelScope.launch { noteDao.delete(note) }
    }
}
