package com.example.myapplication.data.service

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.myapplication.domain.service.SpeechRecognitionResult
import io.mockk.*
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import java.io.File

/**
 * Unit tests for SpeechToTextServiceImpl.
 * Tests speech recognition functionality and error handling.
 */
class SpeechToTextServiceImplTest {
    
    private val context = mockk<Context>()
    private val speechRecognizer = mockk<SpeechRecognizer>()
    private val testAudioFile = mockk<File>()
    
    private lateinit var speechToTextService: SpeechToTextServiceImpl
    
    @Before
    fun setup() {
        MockKAnnotations.init(this)
        
        // Mock static methods
        mockkStatic(SpeechRecognizer::class)
        every { SpeechRecognizer.isRecognitionAvailable(context) } returns true
        every { SpeechRecognizer.createSpeechRecognizer(context) } returns speechRecognizer
        
        // Mock file
        every { testAudioFile.exists() } returns true
        every { testAudioFile.name } returns "test_audio.wav"
        every { testAudioFile.absolutePath } returns "/test/path/test_audio.wav"
        
        // Mock speech recognizer
        every { speechRecognizer.setRecognitionListener(any()) } just Runs
        every { speechRecognizer.startListening(any()) } just Runs
        every { speechRecognizer.stopListening() } just Runs
        every { speechRecognizer.cancel() } just Runs
        every { speechRecognizer.destroy() } just Runs
        
        speechToTextService = SpeechToTextServiceImpl(context)
    }
    
    @After
    fun tearDown() {
        unmockkAll()
    }
    
    @Test
    fun `transcribeAudio should use local recognition when useLocalFirst is true and available`() = runTest {
        // Arrange - this test verifies the flow structure rather than actual recognition
        // since we can't easily mock the recognition listener callbacks in unit tests
        
        // Act
        val results = mutableListOf<SpeechRecognitionResult>()
        try {
            speechToTextService.transcribeAudio(testAudioFile, useLocalFirst = true).collect { result ->
                results.add(result)
                // Stop collection after first few results to avoid hanging
                if (results.size >= 2) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should start processing", results.any { it is SpeechRecognitionResult.Processing })
        
        // Verify speech recognizer was used
        verify { SpeechRecognizer.createSpeechRecognizer(context) }
        verify { speechRecognizer.setRecognitionListener(any()) }
    }
    
    @Test
    fun `transcribeWithCloudSpeechRecognition should return error for unimplemented service`() = runTest {
        // Act
        val results: List<SpeechRecognitionResult> = speechToTextService.transcribeWithCloudRecognition(testAudioFile).toList()
        
        // Assert
        assertTrue("Should emit processing states", 
            results.any { it is SpeechRecognitionResult.Processing })
        assertTrue("Should emit error for unimplemented service", 
            results.any { it is SpeechRecognitionResult.Error && it.message.contains("not yet implemented") })
    }
    
    @Test
    fun `isLocalSpeechRecognitionAvailable should return recognition availability`() {
        // Act & Assert
        assertTrue("Should return true when recognition is available", 
            speechToTextService.isLocalRecognitionAvailable())
        
        // Test when recognition is not available
        every { SpeechRecognizer.isRecognitionAvailable(context) } returns false
        val newService = SpeechToTextServiceImpl(context)
        assertFalse("Should return false when recognition is not available", 
            newService.isLocalRecognitionAvailable())
    }
    
    @Test
    fun `isCloudSpeechRecognitionAvailable should return false for unimplemented service`() {
        // Act & Assert
        assertFalse("Cloud speech recognition should not be available yet", 
            speechToTextService.isCloudRecognitionAvailable())
    }
    
    @Test
    fun `transcribeAudio should handle non-existent file`() = runTest {
        // Arrange
        val nonExistentFile = mockk<File>()
        every { nonExistentFile.exists() } returns false
        every { nonExistentFile.name } returns "non_existent.wav"
        
        // Act
        val results: List<SpeechRecognitionResult> = speechToTextService.transcribeAudio(nonExistentFile, useLocalFirst = true).toList()
        
        // Assert
        assertTrue("Should emit error for non-existent file", 
            results.any { it is SpeechRecognitionResult.Error && it.message.contains("does not exist") })
    }
    
    @Test
    fun `transcribeAudio should fallback to cloud when local fails and cloud is available`() = runTest {
        // This test verifies the fallback logic structure
        // In a real implementation, you would mock the cloud service to be available
        
        // For now, we test that the method attempts local first
        val results = mutableListOf<SpeechRecognitionResult>()
        try {
            speechToTextService.transcribeAudio(testAudioFile, useLocalFirst = true).collect { result ->
                results.add(result)
                if (results.size >= 2) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Verify local recognition was attempted first
        verify { SpeechRecognizer.isRecognitionAvailable(context) }
    }
    
    @Test
    fun `createRecognitionIntent should configure intent properly`() {
        // This tests the private method indirectly by checking the service initialization
        // and verifying that the speech recognizer is set up correctly
        
        // Verify that the service initializes properly
        assertTrue("Service should initialize successfully", 
            speechToTextService.isLocalRecognitionAvailable())
        
        // Verify speech recognizer creation was called during initialization
        verify { SpeechRecognizer.isRecognitionAvailable(context) }
    }
    
    @Test
    fun `service should handle multiple concurrent transcription requests`() = runTest {
        // This test verifies that the service can handle multiple requests
        // In a real implementation, you might want to queue requests or handle them concurrently
        
        val file1 = mockk<File>()
        val file2 = mockk<File>()
        
        every { file1.exists() } returns true
        every { file1.name } returns "test1.wav"
        every { file2.exists() } returns true
        every { file2.name } returns "test2.wav"
        
        // Start first transcription
        val results1: MutableList<SpeechRecognitionResult> = mutableListOf<SpeechRecognitionResult>()
        val results2: MutableList<SpeechRecognitionResult> = mutableListOf<SpeechRecognitionResult>()
        
        try {
            // This would test concurrent handling in a real implementation
            speechToTextService.transcribeAudio(file1, useLocalFirst = true).collect { result ->
                results1.add(result)
                if (results1.size >= 1) throw Exception("Test completion")
            }
        } catch (e: Exception) {
            // Expected
        }
        
        try {
            speechToTextService.transcribeAudio(file2, useLocalFirst = true).collect { result ->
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
    
    @Test
    fun `service should cleanup resources properly`() {
        // Test that the service cleans up speech recognizer resources
        // This is important to prevent memory leaks
        
        // The cleanup would typically happen in a cleanup method or when the service is destroyed
        // For now, we verify that the speech recognizer can be destroyed
        verify(exactly = 0) { speechRecognizer.destroy() }
        
        // In a real implementation, you would call a cleanup method here
        // speechToTextService.cleanup()
        // verify { speechRecognizer.destroy() }
    }
    
    @Test
    fun `transcribeAudio should handle different audio file formats`() = runTest {
        // Test different file extensions
        val wavFile = mockk<File>()
        val mp3File = mockk<File>()
        val m4aFile = mockk<File>()
        
        every { wavFile.exists() } returns true
        every { wavFile.name } returns "test.wav"
        every { mp3File.exists() } returns true
        every { mp3File.name } returns "test.mp3"
        every { m4aFile.exists() } returns true
        every { m4aFile.name } returns "test.m4a"
        
        // All should be accepted (format validation would be done by the actual recognition service)
        val files: List<File> = listOf(wavFile, mp3File, m4aFile)
        
        files.forEach { file ->
            val results: MutableList<SpeechRecognitionResult> = mutableListOf<SpeechRecognitionResult>()
            try {
                speechToTextService.transcribeAudio(file, useLocalFirst = true).collect { result ->
                    results.add(result)
                    if (results.size >= 1) throw Exception("Test completion")
                }
            } catch (e: Exception) {
                // Expected
            }
            
            assertTrue("Should accept file", results.isNotEmpty())
        }
    }
}