package com.example.myapplication.domain.usecase

import androidx.media3.exoplayer.ExoPlayer
import com.example.myapplication.data.service.AudioCaptureResult
import com.example.myapplication.data.service.AudioCaptureService
import com.example.myapplication.domain.model.AILearningNote
import com.example.myapplication.domain.model.AIProcessingStatus
import com.example.myapplication.domain.repository.AILearningNotesRepository
import com.example.myapplication.domain.repository.AudioPlayerRepository
import com.example.myapplication.domain.service.*
import com.example.myapplication.domain.service.AIProvider
import com.example.myapplication.domain.service.AIServiceResult
import com.example.myapplication.domain.service.SpeechRecognitionResult
import io.mockk.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import java.io.File
import java.time.LocalDateTime
import com.example.myapplication.domain.constants.AppConstants

/**
 * Unit tests for AIButtonUseCase.
 * Tests the complete AI learning workflow including audio capture, speech processing, and AI generation.
 */
class AIButtonUseCaseTest {
    
    // Mocked dependencies
    private val speechToTextService = mockk<SpeechToTextService>()
    private val aiService = mockk<AIService>()
    private val textToSpeechService = mockk<TextToSpeechService>()
    private val notesRepository = mockk<AILearningNotesRepository>()
    private val audioCaptureService = mockk<AudioCaptureService>()
    private val audioPlayerRepository = mockk<AudioPlayerRepository>()
    private val exoPlayer = mockk<ExoPlayer>()
    
    // Test subject
    private lateinit var aiButtonUseCase: AIButtonUseCase
    
    // Test data
    private val testAudioFile = mockk<File>()
    private val testText = "This is a test transcription"
    private val testExplanation = "This is a test AI explanation"
    private val testAudioOutputFile = mockk<File>()
    
    @Before
    fun setup() {
        MockKAnnotations.init(this)
        aiButtonUseCase = AIButtonUseCase(
            speechToTextService = speechToTextService,
            aiService = aiService,
            textToSpeechService = textToSpeechService,
            notesRepository = notesRepository,
            audioCaptureService = audioCaptureService,
            audioPlayerRepository = audioPlayerRepository
        )
        
        // Default mock behaviors
        every { testAudioFile.name } returns "test_audio.wav"
        every { testAudioFile.exists() } returns true
        every { testAudioOutputFile.name } returns "test_output.wav"
        every { testAudioOutputFile.absolutePath } returns "/test/path/test_audio_output.wav"
        every { exoPlayer.currentPosition } returns AppConstants.Capture.TEST_CURRENT_POSITION_MS
    }
    
    @After
    fun tearDown() {
        unmockkAll()
    }
    
    @Test
    fun `executeAILearningWorkflow should complete successfully with all steps`() = runTest {
        // Arrange
        setupSuccessfulWorkflow()
        
        // Act
        val resultsList = mutableListOf<AILearningWorkflowResult>()
        aiButtonUseCase.executeAILearningWorkflow(
            exoPlayer = exoPlayer,
            useLocalFirst = true,
            durationMs = AppConstants.Capture.EXTRACTION_DURATION_MS
        ).collect { result ->
            resultsList.add(result)
        }
        val results = resultsList
        
        // Assert
        assertTrue("Workflow should start", results.any { it is AILearningWorkflowResult.Started })
        assertTrue("Should capture audio", results.any { it is AILearningWorkflowResult.CapturingAudio })
        assertTrue("Should process speech", results.any { it is AILearningWorkflowResult.ProcessingSpeech })
        assertTrue("Should process AI", results.any { it is AILearningWorkflowResult.ProcessingAI })
        assertTrue("Should generate speech", results.any { it is AILearningWorkflowResult.GeneratingSpeech })
        assertTrue("Should save note", results.any { it is AILearningWorkflowResult.SavingNote })
        assertTrue("Should complete successfully", results.any { it is AILearningWorkflowResult.Success })
        
        // Verify all services were called
        coVerify { audioCaptureService.captureAudioSnippet(exoPlayer, AppConstants.Capture.AUDIO_SNIPPET_DURATION_MS) }
        coVerify { speechToTextService.transcribeAudio(testAudioFile, true) }
        coVerify { aiService.generateExplanation(testText, null, useLocalFirst = true) }
        coVerify { textToSpeechService.synthesizeSpeech(testExplanation, true, true) }
        coVerify { notesRepository.saveNote(any()) }
    }
    
    @Test
    fun `executeAILearningWorkflow should handle audio capture failure`() = runTest {
        // Arrange
        coEvery { audioCaptureService.captureAudioSnippet(any(), any()) } returns flowOf(
            AudioCaptureResult.Started,
            AudioCaptureResult.Error("Audio capture failed")
        )
        
        // Act
        val resultsList = mutableListOf<AILearningWorkflowResult>()
        aiButtonUseCase.executeAILearningWorkflow(
            exoPlayer = exoPlayer,
            useLocalFirst = true
        ).collect { result ->
            resultsList.add(result)
        }
        val results = resultsList
        
        // Assert
        assertTrue("Should start workflow", results.any { it is AILearningWorkflowResult.Started })
        assertTrue("Should capture audio", results.any { it is AILearningWorkflowResult.CapturingAudio })
        assertTrue("Should fail with error", results.any { 
            it is AILearningWorkflowResult.Error && it.message.contains("Audio capture failed")
        })
        
        // Verify other services were not called
        coVerify(exactly = 0) { speechToTextService.transcribeAudio(any(), any()) }
        coVerify(exactly = 0) { aiService.generateExplanation(any(), any()) }
    }
    
    @Test
    fun `executeAILearningWorkflow should handle speech-to-text failure`() = runTest {
        // Arrange
        setupAudioCaptureSuccess()
        coEvery { speechToTextService.transcribeAudio(any(), any()) } returns flowOf(
            SpeechRecognitionResult.Processing(0.5f),
            SpeechRecognitionResult.Error("Speech recognition failed")
        )
        
        // Act
        val resultsList = mutableListOf<AILearningWorkflowResult>()
        aiButtonUseCase.executeAILearningWorkflow(
            exoPlayer = exoPlayer,
            useLocalFirst = true
        ).collect { result ->
            resultsList.add(result)
        }
        val results = resultsList
        
        // Assert
        assertTrue("Should contain error", results.any { 
            it is AILearningWorkflowResult.Error && it.message.contains("Speech recognition failed")
        })
        
        // Verify AI service was not called
        coVerify(exactly = 0) { aiService.generateExplanation(any(), any(), any()) }
    }
    
    @Test
    fun `executeAILearningWorkflow should handle AI service failure`() = runTest {
        // Arrange
        setupAudioCaptureSuccess()
        setupSpeechToTextSuccess()
        coEvery { aiService.generateExplanation(any(), any(), any()) } returns flowOf(
            AIServiceResult.Processing(0.5f),
            AIServiceResult.Error("AI processing failed")
        )
        
        // Act
        val resultsList = mutableListOf<AILearningWorkflowResult>()
        aiButtonUseCase.executeAILearningWorkflow(
            exoPlayer = exoPlayer,
            useLocalFirst = true
        ).collect { result ->
            resultsList.add(result)
        }
        val results = resultsList
        
        // Assert
        assertTrue("Should contain error", results.any { 
            it is AILearningWorkflowResult.Error && it.message.contains("AI processing failed")
        })
        
        // Verify TTS service was not called
        coVerify(exactly = 0) { textToSpeechService.synthesizeSpeech(any(), any(), any()) }
    }
    
    @Test
    fun `validateAILearningCapabilities should return true when all services are available`() = runTest {
        // Arrange
        every { speechToTextService.isLocalRecognitionAvailable() } returns true
        every { speechToTextService.isCloudRecognitionAvailable() } returns true
        every { aiService.isLocalAIAvailable() } returns true
        coEvery { aiService.isCloudAIAvailable() } returns true
        every { textToSpeechService.isLocalTTSAvailable() } returns true
        every { textToSpeechService.isCloudTTSAvailable() } returns true
        
        // Act
        val result = aiButtonUseCase.validateAILearningCapabilities()
        
        // Assert
        assertTrue("All capabilities should be available", result.first)
        assertNull("Error message should be null", result.second)
    }

    @Test
    fun `validateAILearningCapabilities should return false when speech recognition is unavailable`() = runTest {
        // Arrange
        every { speechToTextService.isLocalRecognitionAvailable() } returns false
        every { speechToTextService.isCloudRecognitionAvailable() } returns false
        every { aiService.isLocalAIAvailable() } returns true
        coEvery { aiService.isCloudAIAvailable() } returns true
        every { textToSpeechService.isLocalTTSAvailable() } returns true
        every { textToSpeechService.isCloudTTSAvailable() } returns true
        
        // Act
        val result = aiButtonUseCase.validateAILearningCapabilities()
        
        // Assert
        assertFalse("Should return false when speech recognition is unavailable", result.first)
        assertNotNull("Error message should be provided", result.second)
        assertTrue("Error should mention speech recognition", result.second!!.contains("speech recognition"))
    }
    
    // Helper methods
    
    private fun setupSuccessfulWorkflow() {
        setupAudioCaptureSuccess()
        setupSpeechToTextSuccess()
        setupAIServiceSuccess()
        setupTextToSpeechSuccess()
        setupRepositorySuccess()
    }
    
    private fun setupAudioCaptureSuccess() {
        coEvery { audioCaptureService.captureAudioSnippet(any<ExoPlayer>(), any<Long>(), any<Long>(), any<Long>()) } returns flowOf(
            AudioCaptureResult.Started,
            AudioCaptureResult.Processing(0.5f),
            AudioCaptureResult.Success(
                audioFile = testAudioFile,
                durationMs = AppConstants.Capture.EXTRACTION_DURATION_MS,
                startPositionMs = AppConstants.Capture.TEST_START_POSITION_MS
            )
        )
    }
    
    private fun setupSpeechToTextSuccess() {
        coEvery { speechToTextService.transcribeAudio(any<File>(), any<Boolean>()) } returns flowOf(
            SpeechRecognitionResult.Processing(0.5f),
            SpeechRecognitionResult.Success(
                transcribedText = testText,
                confidence = 0.9f
            )
        )
    }
    
    private fun setupAIServiceSuccess() {
        every { aiService.isLocalAIAvailable() } returns true
        coEvery { aiService.isCloudAIAvailable() } returns true
        coEvery { aiService.generateExplanation(any<String>(), any(), any()) } returns flowOf(
            AIServiceResult.Processing(0.5f),
            AIServiceResult.Success(
                explanation = testExplanation,
                confidence = 0.85f,
                tokensUsed = 100
            )
        )
    }
    
    private fun setupTextToSpeechSuccess() {
        coEvery { textToSpeechService.synthesizeSpeech(any<String>(), any<Boolean>(), any<Boolean>()) } returns flowOf(
            TextToSpeechResult.Started,
            TextToSpeechResult.Processing(0.5f),
            TextToSpeechResult.Success(testAudioOutputFile)
        )
    }
    
    private fun setupRepositorySuccess() {
        coEvery { notesRepository.saveNote(any<AILearningNote>()) } returns Result.success(createTestNote())
    }
    
    private fun createTestNote(): AILearningNote {
        return AILearningNote(
            id = "test-id",
            audioFileName = "test_audio.wav",
            audioTimestamp = 0L,
            originalText = testText,
            translationPrompt = "Translate this: $testText",
            translationResponse = "Translation of $testText",
            explanationPrompt = "Explain this: $testText",
            explanationResponse = testExplanation,
            audioResponse = testAudioOutputFile.absolutePath,
            createdAt = LocalDateTime.now(),
            tags = listOf("test"),
            isFavorite = false
        )
    }
}