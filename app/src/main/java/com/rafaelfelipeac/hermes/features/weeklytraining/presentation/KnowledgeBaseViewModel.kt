package com.rafaelfelipeac.hermes.features.weeklytraining.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelfelipeac.hermes.core.flow.stateInWhileSubscribed
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.model.Workout
import com.rafaelfelipeac.hermes.features.weeklytraining.domain.repository.WeeklyTrainingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class KnowledgeBaseViewModel @Inject constructor(repository: WeeklyTrainingRepository) : ViewModel() {
    val workouts: StateFlow<List<Workout>> =
        repository.observeAllWorkouts().stateInWhileSubscribed(viewModelScope, emptyList())
}
