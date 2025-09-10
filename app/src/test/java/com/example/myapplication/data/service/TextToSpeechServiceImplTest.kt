package com.example.myapplication.data.service

import com.example.myapplication.domain.service.TTSEngine
import com.example.myapplication.domain.service.TextToSpeechResult
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for TextToSpeechServiceImpl using TDD approach with mocked TTSEngine
 */
class TextToSpeechServiceImplTest {

    // Mock dependencies
    private val mockTTSEngine = mockk<TTSEngine>()
    
    private lateinit var textToSpeechService: TextToSpeechServiceImpl
    
    @Before
    fun setup() {
        clearAllMocks()
        textToSpeechService = TextToSpeechServiceImpl(mockTTSEngine)
    }
    
    @After
    fun tearDown() {
        clearAllMocks()
    }
    
    @Test
    fun `textToSpeechService should be initialized correctly`() {
        // Simple test to verify basic setup
        assertTrue("Service should be initialized", ::textToSpeechService.isInitialized)
    }
    
    @Test
    fun `isLocalTTSAvailable should delegate to TTSEngine`() {
        // Arrange
        every { mockTTSEngine.isAvailable() } returns true
        
        // Act
        val result = textToSpeechService.isLocalTTSAvailable()
        
        // Assert
        assertTrue("Should return true when TTS engine is available", result)
        verify { mockTTSEngine.isAvailable() }
    }
    
    @Test
    fun `stop should delegate to TTSEngine`() {
        // Arrange
        every { mockTTSEngine.stop() } returns Unit
        
        // Act
        runBlocking {
            textToSpeechService.stop()
        }
        
        // Assert
        verify { mockTTSEngine.stop() }
    }
}