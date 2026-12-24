package com.rafaelfelipeac.hermes.features.knowledge.domain

data class KnowledgeNote(
    val id: Long,
    val title: String,
    val body: String,
    val kind: KnowledgeNoteKind,
    val createdAt: Long,
    val updatedAt: Long,
)
