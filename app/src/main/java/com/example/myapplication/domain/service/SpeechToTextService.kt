package com.example.myapplication.domain.service

import com.example.myapplication.domain.model.AILearningResult
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * Interface for speech-to-text conversion services.
 * Supports both local and cloud-based speech recognition with fallback mechanisms.
 */
interface SpeechToTextService {
    
    /**
     * Converts audio file to text using the configured speech recognition method.
     * 
     * @param audioFile The audio file to transcribe
     * @param useLocalFirst Whether to try local recognition first (default: true)
     * @return Flow of transcription results with processing status
     */
    suspend fun transcribeAudio(
        audioFile: File,
        useLocalFirst: Boolean = true
    ): Flow<SpeechRecognitionResult>
    
    /**
     * Converts audio data to text using local Android speech recognition.
     * 
     * @param audioFile The audio file to transcribe
     * @return Flow of transcription results
     */
    suspend fun transcribeWithLocalRecognition(audioFile: File): Flow<SpeechRecognitionResult>
    
    /**
     * Converts audio data to text using cloud-based speech recognition.
     * This is a placeholder for future cloud integration.
     * 
     * @param audioFile The audio file to transcribe
     * @return Flow of transcription results
     */
    suspend fun transcribeWithCloudRecognition(audioFile: File): Flow<SpeechRecognitionResult>
    
    /**
     * Converts raw PCM audio data to text using cloud-based speech recognition.
     * 
     * @param pcmData The raw PCM audio data to transcribe
     * @param useLocalFirst Whether to try local recognition first (default: true)
     * @return Flow of transcription results
     */
    suspend fun transcribeRawPCM(
        pcmData: ByteArray,
        useLocalFirst: Boolean = true
    ): Flow<SpeechRecognitionResult>
    
    /**
     * Checks if local speech recognition is available on the device.
     * 
     * @return true if local recognition is available
     */
    fun isLocalRecognitionAvailable(): Boolean
    
    /**
     * Checks if cloud speech recognition is configured and available.
     * 
     * @return true if cloud recognition is available
     */
    fun isCloudRecognitionAvailable(): Boolean
}

/**
 * Represents the result of speech recognition processing
 */
sealed class SpeechRecognitionResult {
    data class Success(val transcribedText: String, val confidence: Float = 1.0f) : SpeechRecognitionResult()
    data class Error(val message: String, val throwable: Throwable? = null) : SpeechRecognitionResult()
    data class Processing(val progress: Float = 0f) : SpeechRecognitionResult()
    object Started : SpeechRecognitionResult()
}

/**
 * Configuration for speech recognition services
 */
data class SpeechRecognitionConfig(
    val language: String = "en-US",
    val maxResults: Int = 1,
    val partialResults: Boolean = false,
    val offlineMode: Boolean = false,
    val confidenceThreshold: Float = 0.5f
)