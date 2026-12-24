package com.rafaelfelipeac.hermes.features.knowledge.domain

enum class KnowledgeNoteKind {
    SESSION,
    NOTE,

    // Retained only for reading older version 8 backup files.
    IMPORTANT,
}
