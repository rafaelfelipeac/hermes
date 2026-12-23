package com.rafaelfelipeac.hermes.features.knowledge.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KnowledgeNoteDao {
    @Query("SELECT * FROM knowledge_notes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<KnowledgeNoteEntity>>

    @Query("SELECT * FROM knowledge_notes WHERE id = :id")
    suspend fun get(id: Long): KnowledgeNoteEntity?

    @Query("SELECT * FROM knowledge_notes ORDER BY id")
    suspend fun getAll(): List<KnowledgeNoteEntity>

    @Query("DELETE FROM knowledge_notes")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(notes: List<KnowledgeNoteEntity>)

    @Insert
    suspend fun insert(note: KnowledgeNoteEntity): Long

    @Update
    suspend fun update(note: KnowledgeNoteEntity)

    @Delete
    suspend fun delete(note: KnowledgeNoteEntity)
}
