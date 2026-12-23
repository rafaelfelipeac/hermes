package com.rafaelfelipeac.hermes.features.backup.domain.model

import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNote

data class BackupSnapshot(
    val schemaVersion: Int,
    val exportedAt: String,
    val appVersion: String? = null,
    val challenges: List<BackupChallengeRecord> = emptyList(),
    val challengeProgressEntries: List<BackupChallengeProgressEntryRecord> = emptyList(),
    val workouts: List<BackupWorkoutRecord>,
    val categories: List<BackupCategoryRecord>,
    val personalRecordFamilies: List<BackupPersonalRecordFamilyRecord>,
    val personalRecordEntries: List<BackupPersonalRecordEntryRecord>,
    val userActions: List<BackupUserActionRecord>,
    val settings: BackupSettingsRecord? = null,
    val knowledgeNotes: List<KnowledgeNote> = emptyList(),
)
