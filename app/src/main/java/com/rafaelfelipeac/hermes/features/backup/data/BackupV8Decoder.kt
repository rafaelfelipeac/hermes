package com.rafaelfelipeac.hermes.features.backup.data

import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError.INVALID_FIELD_VALUE
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeError.MISSING_REQUIRED_SECTION
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult.Failure
import com.rafaelfelipeac.hermes.features.backup.domain.model.BackupDecodeResult.Success
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNote
import com.rafaelfelipeac.hermes.features.knowledge.domain.KnowledgeNoteKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

internal object BackupV8Decoder {
    fun decode(root: JsonObject): BackupDecodeResult {
        val raw = root[KEY_KNOWLEDGE_NOTES]
        val notes = (raw as? JsonArray)?.let(::readNotes)
        val workouts = root[KEY_WORKOUTS] as? JsonArray
        if (notes == null || workouts?.any { it !is JsonObject || !it.validNoteFields() } == true) {
            return Failure(if (raw == null) MISSING_REQUIRED_SECTION else INVALID_FIELD_VALUE)
        }
        return when (val previous = BackupV7Decoder.decode(root)) {
            is Failure -> previous
            is Success ->
                previous.copy(
                    snapshot =
                        previous.snapshot.copy(
                            schemaVersion = BackupJsonCodec.SCHEMA_VERSION_V8,
                            knowledgeNotes = notes,
                        ),
                )
        }
    }

    private fun readNotes(raw: JsonArray): List<KnowledgeNote>? {
        val notes = raw.mapNotNull { (it as? JsonObject)?.let(::readNote) }
        return notes.takeIf { notes.distinctBy { it.id }.size == raw.size }
    }

    private fun readNote(obj: JsonObject): KnowledgeNote? {
        val id = obj.number(KEY_ID)
        val title = obj.text(KEY_TITLE)
        val body = obj.text(KEY_BODY)
        val created = obj.number(KEY_CREATED_AT)
        val updated = obj.number(KEY_UPDATED_AT)
        val kind =
            when (obj.text(KEY_KIND)) {
                KnowledgeNoteKind.NOTE.name -> KnowledgeNoteKind.NOTE
                KnowledgeNoteKind.IMPORTANT.name -> KnowledgeNoteKind.IMPORTANT
                else -> null
            }
        // Early editors allowed saving title-only notes. Preserve them on restore.
        val validText = title != null && body != null
        val validDates = created != null && updated != null
        val validId = id != null && id > 0 && kind != null
        return if (validId && validText && validDates) {
            KnowledgeNote(id, title, body, kind, created, updated)
        } else {
            null
        }
    }

    private fun JsonObject.validNoteFields(): Boolean {
        val validBody = KEY_NOTE !in this || !text(KEY_NOTE).isNullOrBlank()
        val validTime = KEY_NOTE_UPDATED_AT !in this || (KEY_NOTE in this && number(KEY_NOTE_UPDATED_AT) != null)
        return validBody && validTime
    }

    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.number(key: String) = (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
}
