package com.example.myapplication.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.myapplication.data.local.entity.AILearningNoteEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for AI learning notes.
 */
@Dao
interface AILearningNoteDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: AILearningNoteEntity): Long
    
    @Update
    suspend fun updateNote(note: AILearningNoteEntity)
    
    @Delete
    suspend fun deleteNote(note: AILearningNoteEntity)
    
    @Query("DELETE FROM ai_learning_notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: String)
    
    @Query("DELETE FROM ai_learning_notes WHERE audioFileName = :audioFileName")
    suspend fun deleteNotesForAudioFile(audioFileName: String)
    
    @Query("SELECT * FROM ai_learning_notes WHERE id = :noteId")
    suspend fun getNoteById(noteId: String): AILearningNoteEntity?
    
    @Query("SELECT * FROM ai_learning_notes ORDER BY createdAt DESC")
    fun getAllNotes(): Flow<List<AILearningNoteEntity>>
    
    @Query("SELECT * FROM ai_learning_notes WHERE audioFileName = :audioFileName ORDER BY audioTimestamp ASC")
    fun getNotesForAudioFile(audioFileName: String): Flow<List<AILearningNoteEntity>>
    
    @Query("SELECT * FROM ai_learning_notes WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun getFavoriteNotes(): Flow<List<AILearningNoteEntity>>
    
    @Query("""
        SELECT * FROM ai_learning_notes 
        WHERE originalText LIKE '%' || :query || '%' 
        OR translationResponse LIKE '%' || :query || '%' 
        OR explanationResponse LIKE '%' || :query || '%'
        OR translationPrompt LIKE '%' || :query || '%'
        OR explanationPrompt LIKE '%' || :query || '%'
        ORDER BY createdAt DESC
    """)
    fun searchNotes(query: String): Flow<List<AILearningNoteEntity>>
    
    @Query("""
        SELECT * FROM ai_learning_notes 
        WHERE tags LIKE '%' || :tag || '%'
        ORDER BY createdAt DESC
    """)
    fun getNotesByTag(tag: String): Flow<List<AILearningNoteEntity>>
    
    @Query("UPDATE ai_learning_notes SET isFavorite = :isFavorite WHERE id = :noteId")
    suspend fun updateFavoriteStatus(noteId: String, isFavorite: Boolean)
    
    @Query("SELECT COUNT(*) FROM ai_learning_notes")
    fun getNotesCount(): Flow<Int>
    
    @Query("SELECT COUNT(*) FROM ai_learning_notes WHERE audioFileName = :audioFileName")
    fun getNotesCountForAudioFile(audioFileName: String): Flow<Int>
    
    @Query("""
        SELECT DISTINCT tag FROM (
            SELECT TRIM(json_each.value) as tag 
            FROM ai_learning_notes, json_each(ai_learning_notes.tags)
        ) WHERE tag != ''
        ORDER BY tag ASC
    """)
    fun getAllTags(): Flow<List<String>>
    
    @Query("SELECT * FROM ai_learning_notes WHERE createdAt >= datetime('now', '-7 days') ORDER BY createdAt DESC")
    fun getRecentNotes(): Flow<List<AILearningNoteEntity>>
    
    @Query("SELECT * FROM ai_learning_notes ORDER BY createdAt DESC LIMIT :limit")
    fun getLatestNotes(limit: Int): Flow<List<AILearningNoteEntity>>
    
    @Query("""
        SELECT * FROM ai_learning_notes 
        WHERE audioFileName = :audioFileName 
        AND audioTimestamp BETWEEN :startTime AND :endTime
        ORDER BY audioTimestamp ASC
    """)
    fun getNotesInTimeRange(
        audioFileName: String,
        startTime: Long,
        endTime: Long
    ): Flow<List<AILearningNoteEntity>>
}