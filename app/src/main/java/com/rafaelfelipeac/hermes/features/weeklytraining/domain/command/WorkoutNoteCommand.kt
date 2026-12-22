package com.rafaelfelipeac.hermes.features.weeklytraining.domain.command

data class WorkoutNoteCommand(
    val workoutId: Long,
    val note: String?,
    val updatedAt: Long?,
)
