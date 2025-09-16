package com.example.myapplication.domain.usecase

import com.example.myapplication.domain.usecase.AIButtonUseCase
import com.example.myapplication.domain.model.AILearningConfig
import com.example.myapplication.domain.model.AILearningNote
import com.example.myapplication.domain.model.AILearningResult
import com.example.myapplication.domain.model.AIProcessingStatus
import com.example.myapplication.domain.repository.AILearningNotesRepository
import com.example.myapplication.domain.repository.AudioPlayerRepository
import com.example.myapplication.domain.service.AIService
import com.example.myapplication.domain.service.AIServiceResult
import com.example.myapplication.domain.service.SpeechRecognitionResult
import com.example.myapplication.domain.service.SpeechToTextService
import com.example.myapplication.domain.usecase.TextToSpeechUseCase
import com.example.myapplication.domain.service.TextToSpeechResult
import com.example.myapplication.data.service.AudioCaptureService
import com.example.myapplication.domain.constants.AppConstants
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.io.File
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Result types for the AI learning workflow.
 */
sealed class AILearningWorkflowResult {
    object Started : AILearningWorkflowResult()
    object CapturingAudio : AILearningWorkflowResult()
    object ProcessingSpeech : AILearningWorkflowResult()
    data class SpeechProcessed(val text: String) : AILearningWorkflowResult()
    data class SpeechRecognitionError(val message: String, val isServiceUnavailable: Boolean = false) : AILearningWorkflowResult()
    object ProcessingAI : AILearningWorkflowResult()
    data class AIProcessed(val explanation: String) : AILearningWorkflowResult()
    object GeneratingSpeech : AILearningWorkflowResult()
    object PlayingExplanation : AILearningWorkflowResult()
    object SavingNote : AILearningWorkflowResult()
    data class Success(val note: AILearningNote) : AILearningWorkflowResult()
    data class WorkflowCompleted(val note: AILearningNote) : AILearningWorkflowResult() // Emitted after TTS completion for UI notification
    data class Error(val message: String, val exception: Throwable? = null) : AILearningWorkflowResult()
}

/**
 * Use case for handling the complete AI learning workflow.
 * Orchestrates audio capture, speech recognition, AI processing, and text-to-speech.
 */
@Singleton
class AIButtonUseCase @Inject constructor(
    private val speechToTextService: SpeechToTextService,
    private val aiService: AIService,
    private val textToSpeechUseCase: TextToSpeechUseCase,
    private val notesRepository: AILearningNotesRepository,
    private val audioCaptureService: AudioCaptureService,
    private val audioPlayerRepository: AudioPlayerRepository
) {
    
    /**
     * Execute the complete AI learning workflow with audio capture.
     * 1. Capture audio snippet from current playback
     * 2. Convert audio to text using speech-to-text
     * 3. Generate AI explanation for the text
     * 4. Convert AI response back to speech
     * 5. Save the learning note
     */
    suspend fun executeAILearningWorkflow(
        exoPlayer: ExoPlayer,
        useLocalFirst: Boolean = true,
        durationMs: Long = AppConstants.Capture.EXTENDED_DURATION_MS, // Extended duration for longer audio extraction
        startPosition: Long? = null // Optional pre-calculated start position after rewind
    ): Flow<AILearningWorkflowResult> = flow {
        android.util.Log.d("AIButtonUseCase", "Starting AI learning workflow")
        
        val extractionStartPosition: Long
        val extractionEndPosition: Long
        
        if (startPosition != null) {
            // Use the provided start position (after rewind)
            extractionStartPosition = startPosition
            extractionEndPosition = startPosition + AppConstants.Capture.BEFORE_CURRENT_POSITION_MS // Extract 20 seconds from the rewound position
            android.util.Log.d("AIButtonUseCase", "Using provided startPosition: $extractionStartPosition, endPosition: $extractionEndPosition")
        } else {
            // Fallback: capture current position and calculate backward (legacy behavior)
            val currentPosition = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                exoPlayer.currentPosition
            }
            extractionStartPosition = (currentPosition - AppConstants.Capture.BEFORE_CURRENT_POSITION_MS).coerceAtLeast(0)
            extractionEndPosition = extractionStartPosition + AppConstants.Capture.BEFORE_CURRENT_POSITION_MS
            android.util.Log.d("AIButtonUseCase", "Fallback - currentPosition: $currentPosition, startPosition: $extractionStartPosition, endPosition: $extractionEndPosition")
        }
        
        emit(AILearningWorkflowResult.Started)
        
        try {
            // Step 1: Try PCM extraction first (optimization)
            android.util.Log.d("AIButtonUseCase", "Attempting PCM extraction for optimization")
            emit(AILearningWorkflowResult.CapturingAudio)
            
            // Try PCM extraction first
            val pcmData = audioCaptureService.extractAudioAsPCM(
                exoPlayer = exoPlayer,
                durationMs = durationMs,
                beforeCurrentMs = AppConstants.Capture.BEFORE_CURRENT_POSITION_MS,
                afterCurrentMs = AppConstants.Capture.AFTER_CURRENT_POSITION_MS
            )
            
            if (pcmData != null) {
                android.util.Log.d("AIButtonUseCase", "PCM extraction successful, using optimized path with timestamp: $extractionStartPosition")
                // Use PCM data directly
                executeWorkflowWithPCMData(pcmData, useLocalFirst, extractionStartPosition).collect { result ->
                    android.util.Log.d("AIButtonUseCase", "PCM workflow result: $result")
                    emit(result)
                }
            } else {
                android.util.Log.d("AIButtonUseCase", "PCM extraction failed, falling back to WAV method")
                // Fallback to original WAV method
                var audioFile: File? = null
                
                audioCaptureService.captureAudioSnippet(
                    exoPlayer = exoPlayer, 
                    durationMs = AppConstants.Capture.BEFORE_CURRENT_POSITION_MS, // Extract exactly 20 seconds
                    preCalculatedStartPosition = extractionStartPosition
                ).collect { captureResult ->
                    android.util.Log.d("AIButtonUseCase", "Audio capture result: $captureResult")
                    when (captureResult) {
                        is com.example.myapplication.data.service.AudioCaptureResult.Success -> {
                            audioFile = captureResult.audioFile
                            android.util.Log.d("AIButtonUseCase", "Audio captured successfully: ${audioFile?.absolutePath}")
                        }
                        is com.example.myapplication.data.service.AudioCaptureResult.Error -> {
                            android.util.Log.e("AIButtonUseCase", "Audio capture error: ${captureResult.message}")
                            emit(AILearningWorkflowResult.Error("Audio capture failed: ${captureResult.message}"))
                            return@collect
                        }
                        else -> { 
                            android.util.Log.d("AIButtonUseCase", "Audio capture processing: $captureResult")
                        }
                    }
                }
                
                val capturedAudioFile = audioFile
                if (capturedAudioFile == null) {
                    android.util.Log.e("AIButtonUseCase", "Audio file is null after capture")
                    emit(AILearningWorkflowResult.Error("Failed to capture audio"))
                    return@flow
                }
                
                // Continue with existing workflow
                android.util.Log.d("AIButtonUseCase", "Starting workflow with audio file: ${capturedAudioFile.absolutePath}, timestamp: $extractionStartPosition")
                executeWorkflowWithAudioFile(capturedAudioFile, useLocalFirst, extractionStartPosition).collect { result ->
                    android.util.Log.d("AIButtonUseCase", "Workflow result: $result")
                    emit(result)
                }
            }
            
        } catch (e: Exception) {
            android.util.Log.e("AIButtonUseCase", "Workflow failed with exception", e)
            emit(AILearningWorkflowResult.Error("Workflow failed: ${e.message}", e))
        }
    }
    
    /**
     * Execute the AI learning workflow with raw PCM data.
     */
    private suspend fun executeWorkflowWithPCMData(
        pcmData: ByteArray,
        useLocalFirst: Boolean = true,
        audioTimestamp: Long = 0L
    ): Flow<AILearningWorkflowResult> = flow {
        try {
            // Step 1: Speech Recognition with PCM data
            emit(AILearningWorkflowResult.ProcessingSpeech)
            
            var transcribedText = ""
            speechToTextService.transcribeRawPCM(pcmData, useLocalFirst)
                .catch { throwable ->
                    val isServiceUnavailable = throwable.message?.contains("not available", ignoreCase = true) == true ||
                                              throwable.message?.contains("unavailable", ignoreCase = true) == true
                    emit(AILearningWorkflowResult.SpeechRecognitionError("Speech recognition failed: ${throwable.message}", isServiceUnavailable))
                    return@catch
                }
                .collect { result ->
                    when (result) {
                        is SpeechRecognitionResult.Success -> {
                            transcribedText = result.transcribedText
                            emit(AILearningWorkflowResult.SpeechProcessed(transcribedText))
                        }
                        is SpeechRecognitionResult.Error -> {
                            val isServiceUnavailable = result.message.contains("not available", ignoreCase = true) ||
                                                      result.message.contains("unavailable", ignoreCase = true) ||
                                                      result.message.contains("service", ignoreCase = true)
                            emit(AILearningWorkflowResult.SpeechRecognitionError(result.message, isServiceUnavailable))
                            return@collect
                        }
                        else -> { /* Handle processing states */ }
                    }
                }
            
            if (transcribedText.isEmpty()) {
                emit(AILearningWorkflowResult.Error("No text was transcribed from audio"))
                return@flow
            }
            
            // Continue with AI processing and TTS (same as original workflow)
             continueWorkflowAfterSpeechRecognition(transcribedText, null, audioTimestamp).collect { result ->
                 emit(result)
             }
            
        } catch (e: Exception) {
            emit(AILearningWorkflowResult.Error("PCM workflow failed: ${e.message}", e))
        }
    }
    
    /**
     * Execute the AI learning workflow with a provided audio file.
     */
    suspend fun executeWorkflowWithAudioFile(
        audioFile: File,
        useLocalFirst: Boolean = true,
        audioTimestamp: Long = 0L
    ): Flow<AILearningWorkflowResult> = flow {
        try {
            // Step 1: Speech Recognition
            emit(AILearningWorkflowResult.ProcessingSpeech)
            
            var transcribedText = ""
            speechToTextService.transcribeAudio(audioFile, useLocalFirst)
                .catch { throwable ->
                    val isServiceUnavailable = throwable.message?.contains("not available", ignoreCase = true) == true ||
                                              throwable.message?.contains("unavailable", ignoreCase = true) == true
                    emit(AILearningWorkflowResult.SpeechRecognitionError("Speech recognition failed: ${throwable.message}", isServiceUnavailable))
                    return@catch
                }
                .collect { result ->
                    when (result) {
                        is SpeechRecognitionResult.Success -> {
                            transcribedText = result.transcribedText
                            emit(AILearningWorkflowResult.SpeechProcessed(transcribedText))
                        }
                        is SpeechRecognitionResult.Error -> {
                            val isServiceUnavailable = result.message.contains("not available", ignoreCase = true) ||
                                                      result.message.contains("unavailable", ignoreCase = true) ||
                                                      result.message.contains("service", ignoreCase = true)
                            emit(AILearningWorkflowResult.SpeechRecognitionError(result.message, isServiceUnavailable))
                            return@collect
                        }
                        else -> { /* Handle processing states */ }
                    }
                }
            
            if (transcribedText.isBlank()) {
                 emit(AILearningWorkflowResult.Error("No speech detected in audio"))
                 return@flow
             }
             
             // Continue with AI processing and TTS
             continueWorkflowAfterSpeechRecognition(transcribedText, audioFile, audioTimestamp).collect { result ->
                 emit(result)
             }
            
        } catch (e: Exception) {
            emit(AILearningWorkflowResult.Error("Workflow failed: ${e.message}", e))
        }
    }
    
    /**
      * Continue workflow after speech recognition is complete.
      */
     private suspend fun continueWorkflowAfterSpeechRecognition(
         transcribedText: String,
         audioFile: File? = null,
         audioTimestamp: Long = 0L
     ): Flow<AILearningWorkflowResult> = flow {
        // Step 2: AI Processing (Translation + Conditional Explanation)
        emit(AILearningWorkflowResult.ProcessingAI)
        
        var aiResponse: String? = null
        
        try {
            aiService.generateExplanation(transcribedText).collect { result ->
                 when (result) {
                     is AIServiceResult.Success -> {
                         aiResponse = result.explanation
                         emit(AILearningWorkflowResult.AIProcessed(result.explanation))
                     }
                     is AIServiceResult.Error -> {
                         emit(AILearningWorkflowResult.Error("AI processing failed: ${result.message}", result.throwable))
                         return@collect
                     }
                     is AIServiceResult.Processing -> {
                         // Continue processing
                     }
                     is AIServiceResult.Started -> {
                         // AI processing started
                     }
                 }
             }
        } catch (e: Exception) {
            emit(AILearningWorkflowResult.Error("AI processing failed: ${e.message}", e))
            return@flow
        }
        
        if (aiResponse.isNullOrBlank()) {
            emit(AILearningWorkflowResult.Error("AI failed to generate response"))
            return@flow
        }
        
        // Step 3: Text-to-Speech (for translation, and explanation if available)
        emit(AILearningWorkflowResult.GeneratingSpeech)
        
        // Determine what content to synthesize for TTS
        val ttsContent = aiResponse!!
        
        var speechFile: File? = null
        var ttsCompleted = false
         textToSpeechUseCase.speak(ttsContent, useLocalFirst = true, saveToFile = true, source = "AIButton")
             .catch { throwable ->
                 // TTS failure is not critical, continue with saving the note
                 ttsCompleted = true
                 return@catch
             }
             .collect { result ->
                 when (result) {
                     is TextToSpeechResult.Success -> {
                         speechFile = result.audioFile
                         ttsCompleted = true
                     }
                     is TextToSpeechResult.Error -> {
                         // TTS failure is not critical, continue with saving the note
                         ttsCompleted = true
                     }
                     else -> { /* Handle processing states */ }
                 }
             }
        
        // Wait for TTS to complete or timeout
        var ttsWaitTime = 0
        while (!ttsCompleted && ttsWaitTime < 10000) { // 10 second timeout
            kotlinx.coroutines.delay(100)
            ttsWaitTime += 100
        }
        
        // Step 4: Save Note (moved before TTS playback)
        emit(AILearningWorkflowResult.SavingNote)
        
        val note = AILearningNote(
             id = UUID.randomUUID().toString(),
             audioFileName = audioFile?.name ?: "PCM_DATA",
             audioTimestamp = audioTimestamp,
             originalText = transcribedText,
             translationPrompt = "Translate this: $transcribedText",
             translationResponse = aiResponse!!,
             explanationPrompt = null, // Single response mode
             explanationResponse = null, // Single response mode
             audioResponse = speechFile?.absolutePath,
             createdAt = LocalDateTime.now()
         )
         
         notesRepository.saveNote(note)
        
        // Emit Success immediately after note is saved - this stops the AI button processing state
        emit(AILearningWorkflowResult.Success(note))
        
        // Step 5: Wait for rewind to complete before starting TTS
        emit(AILearningWorkflowResult.PlayingExplanation)
        
        // Wait for playback speed to return to 1x (indicating rewind completion)
        // This ensures TTS starts only after the rewind segment finishes playing
        var waitTime = 0
        val maxWaitTime = 30000 // 30 seconds maximum wait
        var currentSpeed = audioPlayerRepository.playbackState.first().playbackSpeed
        
        // Wait for speed to return to original (1.0f) indicating rewind completion
        while (currentSpeed != 1.0f && waitTime < maxWaitTime) {
            kotlinx.coroutines.delay(100) // Check every 100ms for more responsive detection
            waitTime += 100
            currentSpeed = audioPlayerRepository.playbackState.first().playbackSpeed
        }
        
        // Add small buffer to ensure rewind is fully complete
        kotlinx.coroutines.delay(500)
        
        // Check if main audio is still playing after rewind completion
        val wasPlaying = audioPlayerRepository.playbackState.first().isPlaying
        
        // Use the TTS service to speak the AI response directly (no file needed)
        // The GlobalAudioStateManager will handle pausing main audio when TTS starts
        // This runs asynchronously and doesn't block workflow completion
        textToSpeechUseCase.speak(aiResponse!!, source = "AIButton")
            .catch { exception ->
                // Playback failure is not critical, note is already saved
                // The GlobalAudioStateManager will handle resuming main audio when TTS stops
            }
            .collect { result ->
                when (result) {
                    is TextToSpeechResult.Speaking -> {
                        // TTS is currently speaking the explanation
                    }
                    is TextToSpeechResult.Success -> {
                        // TTS playback completed successfully (AndroidTTSEngine emits Success)
                        // Resume main audio if it was playing before
                        if (wasPlaying) {
                            audioPlayerRepository.play()
                        }
                        // Emit WorkflowCompleted after TTS finishes for UI notification
                        emit(AILearningWorkflowResult.WorkflowCompleted(note))
                    }
                    is TextToSpeechResult.Completed -> {
                        // TTS playback completed successfully (other engines might emit Completed)
                        // Resume main audio if it was playing before
                        if (wasPlaying) {
                            audioPlayerRepository.play()
                        }
                        // Emit WorkflowCompleted after TTS finishes for UI notification
                        emit(AILearningWorkflowResult.WorkflowCompleted(note))
                    }
                    is TextToSpeechResult.Error -> {
                        // TTS playback failed, but note is already saved
                        // Resume main audio if it was playing before
                        if (wasPlaying) {
                            audioPlayerRepository.play()
                        }
                        // Emit WorkflowCompleted even if TTS failed, since note is saved
                        emit(AILearningWorkflowResult.WorkflowCompleted(note))
                    }
                    else -> { /* Handle other processing states */ }
                }
            }
    }
    
    /**
     * Executes the complete AI learning workflow.
     * 
     * @param audioFile The audio snippet to process
     * @param audioFileName Name of the current audio file being played
     * @param audioTimestamp Current timestamp in the audio (milliseconds)
     * @param config Configuration for the AI learning process
     * @return Flow of AI learning results with status updates
     */
    suspend fun executeAILearning(
        audioFile: File,
        audioFileName: String,
        audioTimestamp: Long,
        config: AILearningConfig = AILearningConfig()
    ): Flow<AILearningResult> = flow {
        
        emit(AILearningResult.Processing(AIProcessingStatus.CAPTURING_AUDIO, AppConstants.AI.PROGRESS_CAPTURE_START))
        
        // Step 1: Speech Recognition
        emit(AILearningResult.Processing(AIProcessingStatus.PROCESSING_SPEECH, AppConstants.AI.PROGRESS_SPEECH_PROCESSING_START))
        
        var transcribedText = ""
        speechToTextService.transcribeAudio(audioFile, config.useLocalSpeechRecognition)
            .catch { throwable ->
                emit(AILearningResult.Error("Speech recognition failed: ${throwable.message}", throwable))
                return@catch
            }
            .collect { result ->
                when (result) {
                    is SpeechRecognitionResult.Success -> {
                        transcribedText = result.transcribedText
                        emit(AILearningResult.Processing(AIProcessingStatus.PROCESSING_SPEECH, AppConstants.AI.PROGRESS_SPEECH_PROCESSING_MID))
                    }
                    is SpeechRecognitionResult.Error -> {
                        emit(AILearningResult.Error("Speech recognition error: ${result.message}", result.throwable))
                        return@collect
                    }
                    is SpeechRecognitionResult.Processing -> {
                        emit(AILearningResult.Processing(AIProcessingStatus.PROCESSING_SPEECH, AppConstants.AI.PROGRESS_SPEECH_PROCESSING_START + result.progress * 0.2f))
                    }
                    is SpeechRecognitionResult.Started -> {
                        // Continue processing
                    }
                }
            }
        
        if (transcribedText.isBlank()) {
            emit(AILearningResult.Error("No speech detected in audio snippet"))
            return@flow
        }
        
        // Step 2: AI Processing
        emit(AILearningResult.Processing(AIProcessingStatus.QUERYING_AI, AppConstants.AI.PROGRESS_AI_QUERY_START))
        
        // Generate AI explanation using service
        var aiResponse = ""
        val aiPrompt = config.aiPromptTemplate.replace("{text}", transcribedText)
        
        aiService.generateExplanation(transcribedText, audioFileName)
            .catch { throwable ->
                emit(AILearningResult.Error("AI processing failed: ${throwable.message}", throwable))
                return@catch
            }
            .collect { result ->
                when (result) {
                    is AIServiceResult.Success -> {
                        aiResponse = result.explanation
                        emit(AILearningResult.Processing(AIProcessingStatus.QUERYING_AI, AppConstants.AI.PROGRESS_AI_QUERY_MID))
                    }
                    is AIServiceResult.Error -> {
                        emit(AILearningResult.Error("AI processing error: ${result.message}", result.throwable))
                        return@collect
                    }
                    is AIServiceResult.Processing -> {
                        emit(AILearningResult.Processing(AIProcessingStatus.QUERYING_AI, AppConstants.AI.PROGRESS_AI_QUERY_START + result.progress * 0.2f))
                    }
                    is AIServiceResult.Started -> {
                        // Continue processing
                    }
                }
            }
        
        if (aiResponse.isBlank()) {
            emit(AILearningResult.Error("AI failed to generate explanation"))
            return@flow
        }
        
        // Step 3: Text-to-Speech (Optional)
        emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, AppConstants.AI.PROGRESS_TTS_START))
        
        var audioResponsePath: String? = null
        
        // Determine what content to synthesize for TTS
        val ttsContent = aiResponse
        
        textToSpeechUseCase.speak(ttsContent, useLocalFirst = config.useLocalSpeechRecognition, saveToFile = true, source = "AIButton")
            .catch { throwable ->
                // TTS failure is not critical, we can still save the note without audio
                emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, AppConstants.AI.PROGRESS_TTS_MID))
            }
            .collect { result ->
                when (result) {
                    is TextToSpeechResult.Success -> {
                        audioResponsePath = result.audioFile?.absolutePath
                        emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, AppConstants.AI.PROGRESS_TTS_MID))
                    }
                    is TextToSpeechResult.Error -> {
                        // Continue without audio response
                        emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, AppConstants.AI.PROGRESS_TTS_MID))
                    }
                    is TextToSpeechResult.Processing -> {
                        emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, AppConstants.AI.PROGRESS_TTS_START + result.progress * 0.1f))
                    }
                    else -> {
                        // Continue processing
                    }
                }
            }
        
        // Step 4: Save Note
        emit(AILearningResult.Processing(AIProcessingStatus.COMPLETED, AppConstants.AI.PROGRESS_COMPLETED))
        
        val note = AILearningNote(
            id = UUID.randomUUID().toString(),
            audioFileName = audioFileName,
            audioTimestamp = audioTimestamp,
            originalText = transcribedText,
            translationPrompt = aiPrompt,
            translationResponse = aiResponse,
            explanationPrompt = null, // Single response mode
            explanationResponse = null, // Single response mode
            audioResponse = audioResponsePath,
            createdAt = LocalDateTime.now()
        )
        
        val saveResult = notesRepository.saveNote(note)
        if (saveResult.isSuccess) {
            emit(AILearningResult.Success(saveResult.getOrThrow()))
        } else {
            emit(AILearningResult.Error("Failed to save note: ${saveResult.exceptionOrNull()?.message}", saveResult.exceptionOrNull()))
        }
    }
    
    /**
     * Plays the audio response of a saved AI learning note.
     * 
     * @param note The AI learning note containing the audio response
     * @return Flow of text-to-speech results
     */
    suspend fun playNoteAudioResponse(note: AILearningNote): Flow<TextToSpeechResult> {
        return if (note.audioResponse != null && File(note.audioResponse).exists()) {
            // Play saved audio file
            // Play existing audio file or generate combined content
            val ttsContent = if (note.explanationResponse != null) {
                "${note.translationResponse}. ${note.explanationResponse}"
            } else {
                note.translationResponse
            }
            textToSpeechUseCase.speak(ttsContent, source = "AIButton")
        } else {
            // Generate and play audio on-the-fly with combined translation and explanation
            val ttsContent = if (note.explanationResponse != null) {
                "${note.translationResponse}. ${note.explanationResponse}"
            } else {
                note.translationResponse
            }
            textToSpeechUseCase.speak(ttsContent, useLocalFirst = true, source = "AIButton")
        }
    }
    
    /**
     * Validates if the AI learning workflow can be executed.
     * 
     * @return Pair of (canExecute, errorMessage)
     */
    suspend fun validateAILearningCapabilities(): Pair<Boolean, String?> {
        return when {
            !speechToTextService.isLocalRecognitionAvailable() && !speechToTextService.isCloudRecognitionAvailable() -> {
                false to "No speech recognition service available"
            }
            !aiService.isLocalAIAvailable() && !aiService.isCloudAIAvailable() -> {
                false to "No AI service available"
            }
            !textToSpeechUseCase.isLocalTTSAvailable() && !textToSpeechUseCase.isCloudTTSAvailable() -> {
                false to "No text-to-speech service available"
            }
            else -> true to null
        }
    }
}