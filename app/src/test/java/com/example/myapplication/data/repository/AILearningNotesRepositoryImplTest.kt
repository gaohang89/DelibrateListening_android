package com.example.myapplication.data.repository

import com.example.myapplication.data.local.dao.AILearningNoteDao
import com.example.myapplication.data.local.entity.AILearningNoteEntity
import com.example.myapplication.data.mapper.AILearningNoteMapper
import com.example.myapplication.domain.model.AILearningNote
import io.mockk.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDateTime

/**
 * Unit tests for AILearningNotesRepositoryImpl.
 * Tests repository functionality and data layer operations.
 */
class AILearningNotesRepositoryImplTest {
    
    private val dao = mockk<AILearningNoteDao>()
    private lateinit var repository: AILearningNotesRepositoryImpl
    
    private val testNote = AILearningNote(
        id = "1",
        audioFileName = "test_audio.wav",
        audioTimestamp = 0L,
        originalText = "What is machine learning?",
        translationPrompt = "Translate: What is machine learning?",
        translationResponse = "什么是机器学习？",
        explanationPrompt = "Explain machine learning",
        explanationResponse = "Machine learning is a subset of artificial intelligence...",
        audioResponse = null,
        createdAt = LocalDateTime.now(),
        tags = listOf("AI", "ML", "Education"),
        isFavorite = false
    )
    
    private val testEntity = AILearningNoteEntity(
        id = "1",
        audioFileName = "test_audio.wav",
        audioTimestamp = 0L,
        originalText = "What is machine learning?",
        translationPrompt = "Translate: What is machine learning?",
        translationResponse = "什么是机器学习？",
        explanationPrompt = "Explain machine learning",
        explanationResponse = "Machine learning is a subset of artificial intelligence...",
        audioResponse = null,
        createdAt = System.currentTimeMillis(),
        tags = "[\"AI\", \"ML\", \"Education\"]",
        isFavorite = false
    )
    
    @Before
    fun setup() {
        MockKAnnotations.init(this)
        
        // Mock mapper static methods
        mockkObject(AILearningNoteMapper)
        every { AILearningNoteMapper.toEntity(any()) } returns testEntity
        every { AILearningNoteMapper.toDomainModel(any()) } returns testNote
        every { AILearningNoteMapper.toDomainModelList(any()) } returns listOf(testNote)
        
        repository = AILearningNotesRepositoryImpl(dao)
    }
    
    @After
    fun tearDown() {
        unmockkAll()
    }
    
    @Test
    fun `saveNote should insert note and return success result`() = runTest {
        // Arrange
        val noteToSave = testNote.copy(id = "0") // New note without ID
        val generatedId = 5L
        coEvery { dao.insertNote(any()) } returns generatedId
        
        // Act
        val result = repository.saveNote(noteToSave)
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        assertEquals("Should return the note", noteToSave, result.getOrNull())
        coVerify { dao.insertNote(any()) }
        verify { AILearningNoteMapper.toEntity(noteToSave) }
    }
    
    @Test
    fun `getNoteById should return note when found`() = runTest {
        // Arrange
        val noteId = "1"
        coEvery { dao.getNoteById(noteId) } returns testEntity
        
        // Act
        val result = repository.getNoteById(noteId)
        
        // Assert
        assertEquals("Should return mapped note", testNote, result)
        coVerify { dao.getNoteById(noteId) }
        verify { AILearningNoteMapper.toDomainModel(testEntity) }
    }
    
    @Test
    fun `getNoteById should return null when not found`() = runTest {
        // Arrange
        val noteId = "999"
        coEvery { dao.getNoteById(noteId) } returns null
        
        // Act
        val result = repository.getNoteById(noteId)
        
        // Assert
        assertNull("Should return null when note not found", result)
        coVerify { dao.getNoteById(noteId) }
        verify(exactly = 0) { AILearningNoteMapper.toDomainModel(any()) }
    }
    
    @Test
    fun `getNotesForAudioFile should return notes when found`() = runTest {
        // Arrange
        val audioFileName = "test_audio.wav"
        val entities = listOf(testEntity)
        val expectedNotes = listOf(testNote)
        every { dao.getNotesForAudioFile(audioFileName) } returns flowOf(entities)
        every { AILearningNoteMapper.toDomainModelList(entities) } returns expectedNotes
        
        // Act
        val result = repository.getNotesForAudioFile(audioFileName).toList()
        
        // Assert
        assertEquals("Should return mapped notes", listOf(expectedNotes), result)
        verify { dao.getNotesForAudioFile(audioFileName) }
        verify { AILearningNoteMapper.toDomainModelList(entities) }
    }
    
    @Test
    fun `getNotesForAudioFile should return empty list when not found`() = runTest {
        // Arrange
        val audioFileName = "nonexistent.wav"
        every { dao.getNotesForAudioFile(audioFileName) } returns flowOf(emptyList())
        
        // Act
        val result = repository.getNotesForAudioFile(audioFileName).toList()
        
        // Assert
        assertEquals("Should return empty list when no notes found", listOf(emptyList<AILearningNote>()), result)
        verify { dao.getNotesForAudioFile(audioFileName) }
    }
    
    @Test
    fun `getAllNotes should return flow of all notes`() = runTest {
        // Arrange
        val entities = listOf(testEntity, testEntity.copy(id = "2"))
        val expectedNotes = listOf(testNote, testNote.copy(id = "2"))
        every { dao.getAllNotes() } returns flowOf(entities)
        every { AILearningNoteMapper.toDomainModelList(entities) } returns expectedNotes
        
        // Act
        val result = repository.getAllNotes().toList()
        
        // Assert
        assertEquals("Should return mapped notes", listOf(expectedNotes), result)
        verify { dao.getAllNotes() }
        verify { AILearningNoteMapper.toDomainModelList(entities) }
    }
    
    @Test
    fun `getFavoriteNotes should return flow of favorite notes`() = runTest {
        // Arrange
        val favoriteEntity = testEntity.copy(isFavorite = true)
        val entities = listOf(favoriteEntity)
        val expectedNotes = listOf(testNote.copy(isFavorite = true))
        every { dao.getFavoriteNotes() } returns flowOf(entities)
        every { AILearningNoteMapper.toDomainModelList(entities) } returns expectedNotes
        
        // Act
        val result = repository.getFavoriteNotes().toList()
        
        // Assert
        assertEquals("Should return favorite notes", listOf(expectedNotes), result)
        verify { dao.getFavoriteNotes() }
        verify { AILearningNoteMapper.toDomainModelList(entities) }
    }
    
    @Test
    fun `getNotesByTags should return flow of notes with specific tag`() = runTest {
        // Arrange
        val tag = "AI"
        val entities = listOf(testEntity)
        val expectedNotes = listOf(testNote)
        every { dao.getNotesByTag(tag) } returns flowOf(entities)
        every { AILearningNoteMapper.toDomainModelList(entities) } returns expectedNotes
        
        // Act
        val result = repository.getNotesByTags(listOf(tag)).toList()
        
        // Assert
        assertEquals("Should return notes with tag", listOf(expectedNotes), result)
        verify { dao.getNotesByTag(tag) }
        verify { AILearningNoteMapper.toDomainModelList(entities) }
    }
    
    @Test
    fun `searchNotes should return flow of notes matching query`() = runTest {
        // Arrange
        val query = "machine learning"
        val entities = listOf(testEntity)
        val expectedNotes = listOf(testNote)
        every { dao.searchNotes("%$query%") } returns flowOf(entities)
        every { AILearningNoteMapper.toDomainModelList(entities) } returns expectedNotes
        
        // Act
        val result = repository.searchNotes(query).toList()
        
        // Assert
        assertEquals("Should return matching notes", listOf(expectedNotes), result)
        verify { dao.searchNotes("%$query%") }
        verify { AILearningNoteMapper.toDomainModelList(entities) }
    }
    
    @Test
    fun `updateNote should call dao update`() = runTest {
        // Arrange
        coEvery { dao.updateNote(any()) } just Runs
        
        // Act
        val result = repository.updateNote(testNote)
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        assertEquals("Should return the updated note", testNote, result.getOrNull())
        coVerify { dao.updateNote(any()) }
        verify { AILearningNoteMapper.toEntity(testNote) }
    }
    
    @Test
    fun `deleteNote should call dao delete by ID`() = runTest {
        // Arrange
        val noteId = "1"
        coEvery { dao.deleteNoteById(noteId) } just Runs
        
        // Act
        val result = repository.deleteNote(noteId)
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        coVerify { dao.deleteNoteById(noteId) }
    }
    
    @Test
    fun `deleteNotesForAudioFile should call dao delete by audio file`() = runTest {
        // Arrange
        val audioFileName = "test_audio.wav"
        coEvery { dao.deleteNotesForAudioFile(audioFileName) } just Runs
        
        // Act
        val result = repository.deleteNotesForAudioFile(audioFileName)
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        coVerify { dao.deleteNotesForAudioFile(audioFileName) }
    }
    
    @Test
    fun `toggleFavorite should update favorite status`() = runTest {
        // Arrange
        val noteId = "1"
        coEvery { dao.getNoteById(noteId) } returns testEntity
        coEvery { dao.updateFavoriteStatus(noteId, true) } just Runs
        
        // Act
        val result = repository.toggleFavorite(noteId)
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        val updatedNote = result.getOrNull()
        assertEquals("Should toggle favorite status", true, updatedNote?.isFavorite)
        coVerify { dao.getNoteById(noteId) }
        coVerify { dao.updateFavoriteStatus(noteId, true) }
    }
    
    @Test
    fun `addTagToNote should update note tags`() = runTest {
        // Arrange
        val noteId = "1"
        val newTag = "NewTag"
        val currentNote = testNote.copy(tags = listOf("AI", "ML"))
        
        coEvery { dao.getNoteById(noteId) } returns AILearningNoteMapper.toEntity(currentNote)
        coEvery { dao.updateNote(any()) } just Runs
        every { AILearningNoteMapper.toDomainModel(any()) } returns currentNote
        every { AILearningNoteMapper.toEntity(any()) } returns testEntity.copy(tags = "[\"AI\", \"ML\", \"Education\", \"$newTag\"]")
        
        // Act
        val result = repository.addTags(noteId, listOf(newTag))
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        coVerify { dao.getNoteById(noteId) }
        coVerify { dao.updateNote(any()) }
    }
    
    @Test
    fun `addTagToNote should not add duplicate tag`() = runTest {
        // Arrange
        val noteId = "1"
        val existingTag = "AI"
        val currentNote = testNote.copy(tags = listOf("AI", "ML"))
        
        coEvery { dao.getNoteById(noteId) } returns AILearningNoteMapper.toEntity(currentNote)
        coEvery { dao.updateNote(any()) } just Runs
        every { AILearningNoteMapper.toDomainModel(any()) } returns currentNote
        
        // Act
        val result = repository.addTags(noteId, listOf(existingTag))
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        coVerify { dao.getNoteById(noteId) }
        // Should not update since tag already exists
        coVerify(exactly = 0) { dao.updateNote(any()) }
    }
    
    @Test
    fun `removeTagFromNote should update note tags`() = runTest {
        // Arrange
        val noteId = "1"
        val tagToRemove = "ML"
        val currentNote = testNote.copy(tags = listOf("AI", "ML", "Education"))
        
        coEvery { dao.getNoteById(noteId) } returns AILearningNoteMapper.toEntity(currentNote)
        coEvery { dao.updateNote(any()) } just Runs
        every { AILearningNoteMapper.toDomainModel(any()) } returns currentNote
        every { AILearningNoteMapper.toEntity(any()) } returns testEntity.copy(tags = "[\"AI\", \"Education\"]")
        
        // Act
        val result = repository.removeTags(noteId, listOf(tagToRemove))
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        coVerify { dao.getNoteById(noteId) }
        coVerify { dao.updateNote(any()) }
    }
    
    @Test
    fun `removeTagFromNote should not update if tag does not exist`() = runTest {
        // Arrange
        val noteId = "1"
        val nonExistentTag = "NonExistent"
        val currentNote = testNote.copy(tags = listOf("AI", "ML"))
        
        coEvery { dao.getNoteById(noteId) } returns AILearningNoteMapper.toEntity(currentNote)
        every { AILearningNoteMapper.toDomainModel(any()) } returns currentNote
        
        // Act
        val result = repository.removeTags(noteId, listOf(nonExistentTag))
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        coVerify { dao.getNoteById(noteId) }
        // Should not update since tag doesn't exist
        coVerify(exactly = 0) { dao.updateNote(any()) }
    }
    
    @Test
    fun `getAllTags should return distinct tags from all notes`() = runTest {
        // Arrange
        val expectedTags = listOf("AI", "ML", "Education", "Science")
        every { dao.getAllTags() } returns flowOf(expectedTags)
        
        // Act
        val result = repository.getAllTags().toList()
        
        // Assert
        assertEquals("Should return all distinct tags", listOf(expectedTags), result)
        verify { dao.getAllTags() }
    }
    
    @Test
    fun `repository should handle dao exceptions gracefully`() = runTest {
        // Arrange
        val noteId = "1"
        coEvery { dao.getNoteById(noteId) } throws Exception("Database error")
        
        // Act & Assert
        try {
            repository.getNoteById(noteId)
            fail("Should have thrown exception")
        } catch (e: Exception) {
            assertEquals("Should propagate dao exception", "Database error", e.message)
        }
    }
    
    @Test
    fun `repository should handle mapper exceptions gracefully`() = runTest {
        // Arrange
        coEvery { dao.getNoteById("1") } returns testEntity
        every { AILearningNoteMapper.toDomainModel(any()) } throws Exception("Mapping error")
        
        // Act & Assert
        try {
            repository.getNoteById("1")
            fail("Should have thrown exception")
        } catch (e: Exception) {
            assertEquals("Should propagate mapper exception", "Mapping error", e.message)
        }
    }
    
    @Test
    fun `saveNote should handle entity with existing ID`() = runTest {
        // Arrange
        val existingNote = testNote.copy(id = "5")
        val updatedId = 5L
        coEvery { dao.insertNote(any()) } returns updatedId
        
        // Act
        val result = repository.saveNote(existingNote)
        
        // Assert
        assertTrue("Should return success result", result.isSuccess)
        assertEquals("Should return the note", existingNote, result.getOrNull())
        coVerify { dao.insertNote(any()) }
    }
    
    @Test
    fun `searchNotes should handle empty query`() = runTest {
        // Arrange
        val emptyQuery = ""
        val entities = listOf(testEntity)
        val expectedNotes = listOf(testNote)
        every { dao.searchNotes("%$emptyQuery%") } returns flowOf(entities)
        every { AILearningNoteMapper.toDomainModelList(entities) } returns expectedNotes
        
        // Act
        val result = repository.searchNotes(emptyQuery).toList()
        
        // Assert
        assertEquals("Should handle empty query", listOf(expectedNotes), result)
        verify { dao.searchNotes("%%") }
    }
    
    @Test
    fun `getNotesByTags should handle empty tag`() = runTest {
        // Arrange
        val emptyTag = ""
        val entities: List<AILearningNoteEntity> = listOf(testEntity)
        val expectedNotes: List<AILearningNote> = listOf(testNote)
        every { dao.getNotesByTag(emptyTag) } returns flowOf(entities)
        every { AILearningNoteMapper.toDomainModelList(entities) } returns expectedNotes
        
        // Act
        val result = repository.getNotesByTags(listOf(emptyTag)).toList()
        
        // Assert
        assertEquals("Should handle empty tag", listOf(expectedNotes), result)
        verify { dao.getNotesByTag(emptyTag) }
        verify { AILearningNoteMapper.toDomainModelList(entities) }
    }
}