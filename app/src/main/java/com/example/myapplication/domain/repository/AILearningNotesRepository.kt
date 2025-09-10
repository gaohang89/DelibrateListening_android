package com.example.myapplication.domain.repository

import com.example.myapplication.domain.model.AILearningNote
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for managing AI learning notes.
 * Handles persistence, retrieval, and management of AI-generated explanations.
 */
interface AILearningNotesRepository {
    
    /**
     * Saves an AI learning note to the repository.
     * 
     * @param note The AI learning note to save
     * @return The saved note with updated ID if applicable
     */
    suspend fun saveNote(note: AILearningNote): Result<AILearningNote>
    
    /**
     * Retrieves an AI learning note by its ID.
     * 
     * @param noteId The unique identifier of the note
     * @return The note if found, null otherwise
     */
    suspend fun getNoteById(noteId: String): AILearningNote?
    
    /**
     * Retrieves all AI learning notes.
     * 
     * @return Flow of all notes ordered by creation date (newest first)
     */
    fun getAllNotes(): Flow<List<AILearningNote>>
    
    /**
     * Retrieves AI learning notes for a specific audio file.
     * 
     * @param audioFileName The name of the audio file
     * @return Flow of notes for the specified audio file
     */
    fun getNotesForAudioFile(audioFileName: String): Flow<List<AILearningNote>>
    
    /**
     * Retrieves favorite AI learning notes.
     * 
     * @return Flow of favorite notes
     */
    fun getFavoriteNotes(): Flow<List<AILearningNote>>
    
    /**
     * Searches AI learning notes by text content.
     * 
     * @param query The search query
     * @return Flow of notes matching the search query
     */
    fun searchNotes(query: String): Flow<List<AILearningNote>>
    
    /**
     * Retrieves AI learning notes filtered by tags.
     * 
     * @param tags The list of tags to filter by
     * @return Flow of notes containing any of the specified tags
     */
    fun getNotesByTags(tags: List<String>): Flow<List<AILearningNote>>
    
    /**
     * Updates an existing AI learning note.
     * 
     * @param note The updated note
     * @return Result indicating success or failure
     */
    suspend fun updateNote(note: AILearningNote): Result<AILearningNote>
    
    /**
     * Deletes an AI learning note by its ID.
     * 
     * @param noteId The unique identifier of the note to delete
     * @return Result indicating success or failure
     */
    suspend fun deleteNote(noteId: String): Result<Unit>
    
    /**
     * Deletes all AI learning notes for a specific audio file.
     * 
     * @param audioFileName The name of the audio file
     * @return Result indicating success or failure
     */
    suspend fun deleteNotesForAudioFile(audioFileName: String): Result<Unit>
    
    /**
     * Toggles the favorite status of an AI learning note.
     * 
     * @param noteId The unique identifier of the note
     * @return Result with the updated note
     */
    suspend fun toggleFavorite(noteId: String): Result<AILearningNote>
    
    /**
     * Adds tags to an existing AI learning note.
     * 
     * @param noteId The unique identifier of the note
     * @param tags The tags to add
     * @return Result with the updated note
     */
    suspend fun addTags(noteId: String, tags: List<String>): Result<AILearningNote>
    
    /**
     * Removes tags from an existing AI learning note.
     * 
     * @param noteId The unique identifier of the note
     * @param tags The tags to remove
     * @return Result with the updated note
     */
    suspend fun removeTags(noteId: String, tags: List<String>): Result<AILearningNote>
    
    /**
     * Gets all unique tags used in AI learning notes.
     * 
     * @return Flow of all unique tags
     */
    fun getAllTags(): Flow<List<String>>
    
    /**
     * Gets the count of AI learning notes.
     * 
     * @return Flow of the total count of notes
     */
    fun getNotesCount(): Flow<Int>
    
    /**
     * Gets the count of AI learning notes for a specific audio file.
     * 
     * @param audioFileName The name of the audio file
     * @return Flow of the count of notes for the audio file
     */
    fun getNotesCountForAudioFile(audioFileName: String): Flow<Int>
}