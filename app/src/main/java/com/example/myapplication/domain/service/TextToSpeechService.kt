package com.example.myapplication.domain.service

import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * Interface for text-to-speech conversion services.
 * Supports both local Android TTS and cloud-based TTS with fallback mechanisms.
 */
interface TextToSpeechService {
    
    /**
     * Converts text to speech using the configured TTS method.
     * 
     * @param text The text to convert to speech
     * @param useLocalFirst Whether to try local TTS first (default: true)
     * @param saveToFile Whether to save the audio to a file (default: false)
     * @return Flow of TTS results with processing status
     */
    suspend fun synthesizeSpeech(
        text: String,
        useLocalFirst: Boolean = true,
        saveToFile: Boolean = false
    ): Flow<TextToSpeechResult>
    
    /**
     * Converts text to speech using local Android TTS.
     * 
     * @param text The text to convert
     * @param saveToFile Whether to save the audio to a file
     * @return Flow of TTS results
     */
    suspend fun synthesizeWithLocalTTS(
        text: String,
        saveToFile: Boolean = false
    ): Flow<TextToSpeechResult>
    
    /**
     * Converts text to speech using cloud-based TTS.
     * This is a placeholder for future cloud integration.
     * 
     * @param text The text to convert
     * @param saveToFile Whether to save the audio to a file
     * @return Flow of TTS results
     */
    suspend fun synthesizeWithCloudTTS(
        text: String,
        saveToFile: Boolean = false
    ): Flow<TextToSpeechResult>
    
    /**
     * Plays the synthesized speech directly without saving to file.
     * 
     * @param text The text to speak
     * @return Flow of playback status
     */
    suspend fun speak(text: String): Flow<TextToSpeechResult>
    
    /**
     * Stops any ongoing speech synthesis or playback.
     */
    suspend fun stop()
    
    /**
     * Checks if local TTS is available and initialized.
     * 
     * @return true if local TTS is available
     */
    fun isLocalTTSAvailable(): Boolean
    
    /**
     * Checks if cloud TTS is configured and available.
     * 
     * @return true if cloud TTS is available
     */
    fun isCloudTTSAvailable(): Boolean
    
    /**
     * Sets the speech rate for TTS.
     * 
     * @param rate Speech rate (0.1 to 3.0, where 1.0 is normal)
     */
    fun setSpeechRate(rate: Float)
    
    /**
     * Sets the pitch for TTS.
     * 
     * @param pitch Speech pitch (0.1 to 2.0, where 1.0 is normal)
     */
    fun setPitch(pitch: Float)
}

/**
 * Represents the result of text-to-speech processing
 */
sealed class TextToSpeechResult {
    data class Success(val audioFile: File? = null) : TextToSpeechResult()
    data class Error(val message: String, val throwable: Throwable? = null) : TextToSpeechResult()
    data class Processing(val progress: Float = 0f) : TextToSpeechResult()
    object Started : TextToSpeechResult()
    object Speaking : TextToSpeechResult()
    object Completed : TextToSpeechResult()
}

/**
 * Configuration for text-to-speech services
 */
data class TextToSpeechConfig(
    val language: String = "en-US",
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val voice: String? = null,
    val audioFormat: String = "wav",
    val sampleRate: Int = 22050
)