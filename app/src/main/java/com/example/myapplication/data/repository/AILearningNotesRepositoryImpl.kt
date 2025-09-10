package com.example.myapplication.data.repository

import com.example.myapplication.data.local.dao.AILearningNoteDao
import com.example.myapplication.data.mapper.AILearningNoteMapper
import com.example.myapplication.domain.model.AILearningNote
import com.example.myapplication.domain.repository.AILearningNotesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of AILearningNotesRepository using Room database.
 */
@Singleton
class AILearningNotesRepositoryImpl @Inject constructor(
    private val aiLearningNoteDao: AILearningNoteDao
) : AILearningNotesRepository {
    
    override suspend fun saveNote(note: AILearningNote): Result<AILearningNote> {
        return try {
            val entity = AILearningNoteMapper.toEntity(note)
            aiLearningNoteDao.insertNote(entity)
            Result.success(note)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun getNoteById(noteId: String): AILearningNote? {
        return try {
            val entity = aiLearningNoteDao.getNoteById(noteId)
            entity?.let { AILearningNoteMapper.toDomainModel(it) }
        } catch (e: Exception) {
            null
        }
    }
    
    override fun getAllNotes(): Flow<List<AILearningNote>> {
        return aiLearningNoteDao.getAllNotes()
            .map { entities -> AILearningNoteMapper.toDomainModelList(entities) }
    }
    
    override fun getNotesForAudioFile(audioFileName: String): Flow<List<AILearningNote>> {
        return aiLearningNoteDao.getNotesForAudioFile(audioFileName)
            .map { entities -> AILearningNoteMapper.toDomainModelList(entities) }
    }
    
    override fun getFavoriteNotes(): Flow<List<AILearningNote>> {
        return aiLearningNoteDao.getFavoriteNotes()
            .map { entities -> AILearningNoteMapper.toDomainModelList(entities) }
    }
    
    override fun searchNotes(query: String): Flow<List<AILearningNote>> {
        return aiLearningNoteDao.searchNotes(query)
            .map { entities -> AILearningNoteMapper.toDomainModelList(entities) }
    }
    
    override fun getNotesByTags(tags: List<String>): Flow<List<AILearningNote>> {
        // For simplicity, we'll search for notes containing any of the tags
        // In a more complex implementation, we could use a proper many-to-many relationship
        return if (tags.isEmpty()) {
            getAllNotes()
        } else {
            // Search for the first tag for now - can be enhanced later
            aiLearningNoteDao.getNotesByTag(tags.first())
                .map { entities -> AILearningNoteMapper.toDomainModelList(entities) }
        }
    }
    
    override suspend fun updateNote(note: AILearningNote): Result<AILearningNote> {
        return try {
            val entity = AILearningNoteMapper.toEntity(note)
            aiLearningNoteDao.updateNote(entity)
            Result.success(note)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun deleteNote(noteId: String): Result<Unit> {
        return try {
            aiLearningNoteDao.deleteNoteById(noteId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun deleteNotesForAudioFile(audioFileName: String): Result<Unit> {
        return try {
            aiLearningNoteDao.deleteNotesForAudioFile(audioFileName)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun toggleFavorite(noteId: String): Result<AILearningNote> {
        return try {
            val note = getNoteById(noteId)
            if (note != null) {
                val updatedNote = note.copy(isFavorite = !note.isFavorite)
                aiLearningNoteDao.updateFavoriteStatus(noteId, updatedNote.isFavorite)
                Result.success(updatedNote)
            } else {
                Result.failure(Exception("Note not found with ID: $noteId"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun addTags(noteId: String, tags: List<String>): Result<AILearningNote> {
        return try {
            val note = getNoteById(noteId)
            if (note != null) {
                val updatedTags = (note.tags + tags).distinct()
                val updatedNote = note.copy(tags = updatedTags)
                updateNote(updatedNote)
            } else {
                Result.failure(Exception("Note not found with ID: $noteId"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun removeTags(noteId: String, tags: List<String>): Result<AILearningNote> {
        return try {
            val note = getNoteById(noteId)
            if (note != null) {
                val updatedTags = note.tags.filterNot { it in tags }
                val updatedNote = note.copy(tags = updatedTags)
                updateNote(updatedNote)
            } else {
                Result.failure(Exception("Note not found with ID: $noteId"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override fun getAllTags(): Flow<List<String>> {
        return aiLearningNoteDao.getAllTags()
    }
    
    override fun getNotesCount(): Flow<Int> {
        return aiLearningNoteDao.getNotesCount()
    }
    
    override fun getNotesCountForAudioFile(audioFileName: String): Flow<Int> {
        return aiLearningNoteDao.getNotesCountForAudioFile(audioFileName)
    }
}