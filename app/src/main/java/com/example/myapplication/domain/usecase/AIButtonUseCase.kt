package com.example.myapplication.domain.usecase

import com.example.myapplication.domain.model.AILearningConfig
import com.example.myapplication.domain.model.AILearningNote
import com.example.myapplication.domain.model.AILearningResult
import com.example.myapplication.domain.model.AIProcessingStatus
import com.example.myapplication.domain.repository.AILearningNotesRepository
import com.example.myapplication.domain.service.AIService
import com.example.myapplication.domain.service.AIServiceResult
import com.example.myapplication.domain.service.SpeechRecognitionResult
import com.example.myapplication.domain.service.SpeechToTextService
import com.example.myapplication.domain.service.TextToSpeechResult
import com.example.myapplication.domain.service.TextToSpeechService
import com.example.myapplication.data.service.AudioCaptureService
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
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
    object SavingNote : AILearningWorkflowResult()
    data class Success(val note: AILearningNote) : AILearningWorkflowResult()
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
    private val textToSpeechService: TextToSpeechService,
    private val notesRepository: AILearningNotesRepository,
    private val audioCaptureService: AudioCaptureService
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
        durationMs: Long = 10000L
    ): Flow<AILearningWorkflowResult> = flow {
        android.util.Log.d("AIButtonUseCase", "Starting AI learning workflow")
        emit(AILearningWorkflowResult.Started)
        
        try {
            // Step 1: Capture audio snippet
            android.util.Log.d("AIButtonUseCase", "Starting audio capture")
            emit(AILearningWorkflowResult.CapturingAudio)
            var audioFile: File? = null
            
            audioCaptureService.captureAudioSnippet(exoPlayer, durationMs).collect { captureResult ->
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
            
            if (audioFile == null) {
                android.util.Log.e("AIButtonUseCase", "Audio file is null after capture")
                emit(AILearningWorkflowResult.Error("Failed to capture audio"))
                return@flow
            }
            
            // Continue with existing workflow
            android.util.Log.d("AIButtonUseCase", "Starting workflow with audio file: ${audioFile.absolutePath}")
            executeWorkflowWithAudioFile(audioFile!!, useLocalFirst).collect { result ->
                android.util.Log.d("AIButtonUseCase", "Workflow result: $result")
                emit(result)
            }
            
        } catch (e: Exception) {
            android.util.Log.e("AIButtonUseCase", "Workflow failed with exception", e)
            emit(AILearningWorkflowResult.Error("Workflow failed: ${e.message}", e))
        }
    }
    
    /**
     * Execute the AI learning workflow with a provided audio file.
     */
    suspend fun executeWorkflowWithAudioFile(
        audioFile: File,
        useLocalFirst: Boolean = true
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
            
            if (transcribedText.isEmpty()) {
                emit(AILearningWorkflowResult.Error("No text was transcribed from audio"))
                return@flow
            }
            
            // Step 2: AI Processing
            emit(AILearningWorkflowResult.ProcessingAI)
            
            var explanation = ""
            aiService.generateExplanation(transcribedText, null, useLocalFirst)
                .catch { throwable ->
                    emit(AILearningWorkflowResult.Error("AI processing failed: ${throwable.message}", throwable))
                    return@catch
                }
                .collect { result ->
                    when (result) {
                        is AIServiceResult.Success -> {
                            explanation = result.explanation
                            emit(AILearningWorkflowResult.AIProcessed(explanation))
                        }
                        is AIServiceResult.Error -> {
                            emit(AILearningWorkflowResult.Error("AI processing error: ${result.message}", result.throwable))
                            return@collect
                        }
                        else -> { /* Handle processing states */ }
                    }
                }
            
            if (explanation.isEmpty()) {
                emit(AILearningWorkflowResult.Error("No explanation was generated"))
                return@flow
            }
            
            // Step 3: Text-to-Speech
            emit(AILearningWorkflowResult.GeneratingSpeech)
            
            var audioOutputFile: File? = null
            textToSpeechService.synthesizeSpeech(explanation, useLocalFirst, true)
                .catch { throwable ->
                    emit(AILearningWorkflowResult.Error("Text-to-speech failed: ${throwable.message}", throwable))
                    return@catch
                }
                .collect { result ->
                    when (result) {
                        is TextToSpeechResult.Success -> {
                            audioOutputFile = result.audioFile
                        }
                        is TextToSpeechResult.Error -> {
                            emit(AILearningWorkflowResult.Error("Text-to-speech error: ${result.message}", result.throwable))
                            return@collect
                        }
                        else -> { /* Handle processing states */ }
                    }
                }
            
            // Step 4: Save Note
            emit(AILearningWorkflowResult.SavingNote)
            
            val note = AILearningNote(
                id = UUID.randomUUID().toString(),
                audioFileName = audioFile.name,
                audioTimestamp = 0L,
                originalText = transcribedText,
                aiPrompt = "Please explain this in simple terms: $transcribedText",
                aiResponse = explanation,
                audioResponse = audioOutputFile?.absolutePath,
                createdAt = LocalDateTime.now(),
                tags = emptyList(),
                isFavorite = false
            )
            
            val saveResult = notesRepository.saveNote(note)
            if (saveResult.isSuccess) {
                emit(AILearningWorkflowResult.Success(note))
            } else {
                emit(AILearningWorkflowResult.Error("Failed to save note: ${saveResult.exceptionOrNull()?.message}", saveResult.exceptionOrNull()))
            }
            
        } catch (e: Exception) {
            emit(AILearningWorkflowResult.Error("Workflow failed: ${e.message}", e))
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
        
        emit(AILearningResult.Processing(AIProcessingStatus.CAPTURING_AUDIO, 0.1f))
        
        // Step 1: Speech Recognition
        emit(AILearningResult.Processing(AIProcessingStatus.PROCESSING_SPEECH, 0.2f))
        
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
                        emit(AILearningResult.Processing(AIProcessingStatus.PROCESSING_SPEECH, 0.4f))
                    }
                    is SpeechRecognitionResult.Error -> {
                        emit(AILearningResult.Error("Speech recognition error: ${result.message}", result.throwable))
                        return@collect
                    }
                    is SpeechRecognitionResult.Processing -> {
                        emit(AILearningResult.Processing(AIProcessingStatus.PROCESSING_SPEECH, 0.2f + result.progress * 0.2f))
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
        emit(AILearningResult.Processing(AIProcessingStatus.QUERYING_AI, 0.5f))
        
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
                        emit(AILearningResult.Processing(AIProcessingStatus.QUERYING_AI, 0.7f))
                    }
                    is AIServiceResult.Error -> {
                        emit(AILearningResult.Error("AI processing error: ${result.message}", result.throwable))
                        return@collect
                    }
                    is AIServiceResult.Processing -> {
                        emit(AILearningResult.Processing(AIProcessingStatus.QUERYING_AI, 0.5f + result.progress * 0.2f))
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
        emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, 0.8f))
        
        var audioResponsePath: String? = null
        
        textToSpeechService.synthesizeSpeech(aiResponse, config.useLocalSpeechRecognition, saveToFile = true)
            .catch { throwable ->
                // TTS failure is not critical, we can still save the note without audio
                emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, 0.9f))
            }
            .collect { result ->
                when (result) {
                    is TextToSpeechResult.Success -> {
                        audioResponsePath = result.audioFile?.absolutePath
                        emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, 0.9f))
                    }
                    is TextToSpeechResult.Error -> {
                        // Continue without audio response
                        emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, 0.9f))
                    }
                    is TextToSpeechResult.Processing -> {
                        emit(AILearningResult.Processing(AIProcessingStatus.GENERATING_AUDIO, 0.8f + result.progress * 0.1f))
                    }
                    else -> {
                        // Continue processing
                    }
                }
            }
        
        // Step 4: Save Note
        emit(AILearningResult.Processing(AIProcessingStatus.COMPLETED, 0.95f))
        
        val note = AILearningNote(
            id = UUID.randomUUID().toString(),
            audioFileName = audioFileName,
            audioTimestamp = audioTimestamp,
            originalText = transcribedText,
            aiPrompt = aiPrompt,
            aiResponse = aiResponse,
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
            textToSpeechService.speak(note.aiResponse)
        } else {
            // Generate and play audio on-the-fly
            textToSpeechService.synthesizeSpeech(note.aiResponse, useLocalFirst = true, saveToFile = false)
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
            !textToSpeechService.isLocalTTSAvailable() && !textToSpeechService.isCloudTTSAvailable() -> {
                false to "No text-to-speech service available"
            }
            else -> true to null
        }
    }
}