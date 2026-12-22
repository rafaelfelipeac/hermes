package com.rafaelfelipeac.hermes.features.knowledge.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "knowledge_notes")
data class KnowledgeNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val kind: String = "NOTE",
    val createdAt: Long,
    val updatedAt: Long,
)
