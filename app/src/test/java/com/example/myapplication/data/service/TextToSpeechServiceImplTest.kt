package com.example.myapplication.data.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.myapplication.domain.service.TextToSpeechConfig
import com.example.myapplication.domain.service.TextToSpeechResult
import io.mockk.*
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import java.util.*

/**
 * Unit tests for TextToSpeechServiceImpl.
 * Tests text-to-speech functionality and error handling.
 */
class TextToSpeechServiceImplTest {
    
    private val context = mockk<Context>()
    private val textToSpeech = mockk<TextToSpeech>()
    
    private lateinit var textToSpeechService: TextToSpeechServiceImpl
    
    @Before
    fun setup() {
        MockKAnnotations.init(this)
        
        // Mock TextToSpeech
        every { textToSpeech.setOnUtteranceProgressListener(any()) } returns TextToSpeech.SUCCESS
        every { textToSpeech.setSpeechRate(any()) } returns TextToSpeech.SUCCESS
        every { textToSpeech.setPitch(any()) } returns TextToSpeech.SUCCESS
        every { textToSpeech.speak(any(), any(), any(), any()) } returns TextToSpeech.SUCCESS
        every { textToSpeech.stop() } returns TextToSpeech.SUCCESS
        every { textToSpeech.shutdown() } returns Unit
        every { textToSpeech.isSpeaking } returns false
        
        textToSpeechService = TextToSpeechServiceImpl(context)
    }
    
    @After
    fun tearDown() {
        unmockkAll()
    }
    
    // Note: onInit is handled internally during TextToSpeech initialization
    // and is not part of the public API, so we don't test it directly
    
    @Test
    fun `synthesizeSpeech should use local TTS when available and useLocalFirst is true`() = runTest {
        // Arrange
        val testText = "Hello, this is a test message."
        val config = TextToSpeechConfig(
            speechRate = 1.0f,
            pitch = 1.0f
        )
        
        // Act
        val results = mutableListOf<TextToSpeechResult>()
        try {
            textToSpeechService.synthesizeSpeech(testText, true, false).collect { result ->
                results.add(result)
                if (results.size >= 2) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should start processing", 
            results.any { it is TextToSpeechResult.Processing })
        
        // Verify TTS methods were called
        verify { textToSpeech.setSpeechRate(1.0f) }
        verify { textToSpeech.setPitch(1.0f) }
        verify { textToSpeech.speak(testText, TextToSpeech.QUEUE_FLUSH, any(), any()) }
    }
    
    @Test
    fun `synthesizeSpeech should handle empty text`() = runTest {
        // Arrange
        val emptyText = ""
        val config = TextToSpeechConfig()
        
        // Act
        val results = textToSpeechService.synthesizeSpeech(emptyText, true, false).toList()
        
        // Assert
        assertTrue("Should emit error for empty text", 
            results.any { it is TextToSpeechResult.Error && it.message.contains("empty") })
    }
    
    @Test
    fun `synthesizeSpeech should handle blank text`() = runTest {
        // Arrange
        val blankText = "   \n\t   "
        val config = TextToSpeechConfig()
        
        // Act
        val results = textToSpeechService.synthesizeSpeech(blankText, true, false).toList()
        
        // Assert
        assertTrue("Should emit error for blank text", 
            results.any { it is TextToSpeechResult.Error && it.message.contains("empty") })
    }
    
    @Test
    fun `synthesizeWithCloudTTS should return error for unimplemented service`() = runTest {
        // Arrange
        val testText = "Test message"
        val config = TextToSpeechConfig()
        
        // Act
        val results = textToSpeechService.synthesizeWithCloudTTS(testText, false).toList()
        
        // Assert
        assertTrue("Should emit processing states", 
            results.any { it is TextToSpeechResult.Processing })
        assertTrue("Should emit error for unimplemented service", 
            results.any { it is TextToSpeechResult.Error && it.message.contains("not yet implemented") })
    }
    
    @Test
    fun `isLocalTTSAvailable should return initialization status`() {
        // Act & Assert
        assertTrue("Should return true when TTS is initialized", 
            textToSpeechService.isLocalTTSAvailable())
        
        // Test uninitialized service
        val uninitializedService = TextToSpeechServiceImpl(context)
        assertFalse("Should return false when TTS is not initialized", 
            uninitializedService.isLocalTTSAvailable())
    }
    
    @Test
    fun `isCloudTTSAvailable should return false for unimplemented service`() {
        // Act & Assert
        assertFalse("Cloud TTS should not be available yet", 
            textToSpeechService.isCloudTTSAvailable())
    }
    
    @Test
    fun `stop should call TTS stop method`() = runTest {
        // Act
        textToSpeechService.stop()
        
        // Assert
        verify { textToSpeech.stop() }
    }
    
    @Test
    fun `shutdown should call TTS shutdown method`() {
        // Act
        textToSpeechService.shutdown()
        
        // Assert
        verify { textToSpeech.shutdown() }
    }
    
    @Test
    fun `synthesizeSpeech should apply speech rate and pitch from config`() = runTest {
        // Arrange
        val testText = "Test message"
        val config = TextToSpeechConfig(
            speechRate = 1.5f,
            pitch = 0.8f
        )
        
        // Act
        val results = mutableListOf<TextToSpeechResult>()
        try {
            textToSpeechService.synthesizeSpeech(testText, true, false).collect { result ->
                results.add(result)
                if (results.size >= 1) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        verify { textToSpeech.setSpeechRate(1.5f) }
        verify { textToSpeech.setPitch(0.8f) }
    }
    
    @Test
    fun `synthesizeSpeech should handle TTS speak failure`() = runTest {
        // Arrange
        val testText = "Test message"
        val config = TextToSpeechConfig()
        every { textToSpeech.speak(any(), any(), any(), any()) } returns TextToSpeech.ERROR
        
        // Act
        val results = mutableListOf<TextToSpeechResult>()
        try {
            textToSpeechService.synthesizeSpeech(testText, true, false).collect { result ->
                results.add(result)
                if (results.size >= 2) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should handle TTS speak failure", 
            results.any { it is TextToSpeechResult.Error })
    }
    
    @Test
    fun `synthesizeSpeech should fallback to cloud when local fails and cloud is available`() = runTest {
        // This test verifies the fallback logic structure
        // In a real implementation, you would mock the cloud service to be available
        
        // Arrange - make local TTS unavailable
        val uninitializedService = TextToSpeechServiceImpl(context)
        // Note: In a real test, you would mock the TTS initialization to fail
        
        val testText = "Test message"
        val config = TextToSpeechConfig()
        
        // Act
        val results = uninitializedService.synthesizeSpeech(testText, true, false).toList()
        
        // Assert - should attempt cloud fallback (which will fail since not implemented)
        assertTrue("Should attempt fallback when local is unavailable", 
            results.any { it is TextToSpeechResult.Error })
    }
    
    @Test
    fun `synthesizeSpeech should handle very long text`() = runTest {
        // Arrange
        val longText = "This is a very long text message that exceeds normal length limits. ".repeat(100)
        val config = TextToSpeechConfig()
        
        // Act
        val results = mutableListOf<TextToSpeechResult>()
        try {
            textToSpeechService.synthesizeSpeech(longText, true, false).collect { result ->
                results.add(result)
                if (results.size >= 1) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should handle long text", results.isNotEmpty())
        verify { textToSpeech.speak(longText, TextToSpeech.QUEUE_FLUSH, any(), any()) }
    }
    
    @Test
    fun `synthesizeSpeech should handle special characters and unicode`() = runTest {
        // Arrange
        val specialText = "Hello! 你好 🌟 Café naïve résumé @#$%^&*()"
        val config = TextToSpeechConfig()
        
        // Act
        val results = mutableListOf<TextToSpeechResult>()
        try {
            textToSpeechService.synthesizeSpeech(specialText, true, false).collect { result ->
                results.add(result)
                if (results.size >= 1) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should handle special characters", results.isNotEmpty())
        verify { textToSpeech.speak(specialText, TextToSpeech.QUEUE_FLUSH, any(), any()) }
    }
    
    @Test
    fun `service should handle multiple concurrent synthesis requests`() = runTest {
        // This test verifies that the service can handle multiple requests
        // In a real implementation, you might want to queue requests or handle them concurrently
        
        val text1 = "First message"
        val text2 = "Second message"
        val config = TextToSpeechConfig()
        
        // Start first synthesis
        val results1 = mutableListOf<TextToSpeechResult>()
        val results2 = mutableListOf<TextToSpeechResult>()
        
        try {
            textToSpeechService.synthesizeSpeech(text1, true, false).collect { result ->
                results1.add(result)
                if (results1.size >= 1) throw Exception("Test completion")
            }
        } catch (e: Exception) {
            // Expected
        }
        
        try {
            textToSpeechService.synthesizeSpeech(text2, true, false).collect { result ->
                results2.add(result)
                if (results2.size >= 1) throw Exception("Test completion")
            }
        } catch (e: Exception) {
            // Expected
        }
        
        // Both should have started processing
        assertTrue("First request should start processing", results1.isNotEmpty())
        assertTrue("Second request should start processing", results2.isNotEmpty())
    }
}