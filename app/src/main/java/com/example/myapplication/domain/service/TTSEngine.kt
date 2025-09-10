package com.example.myapplication.domain.service

import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * Abstraction for Text-to-Speech engine functionality.
 * This interface allows for easy testing and multiple implementations.
 */
interface TTSEngine {
    /**
     * Synthesize speech from text
     * @param text The text to synthesize
     * @param saveToFile Whether to save output to a file
     * @return Flow of TTS results
     */
    suspend fun synthesize(text: String, saveToFile: Boolean): Flow<TextToSpeechResult>
    
    /**
     * Speak text directly (no file output)
     * @param text The text to speak
     * @return Flow of TTS results
     */
    suspend fun speak(text: String): Flow<TextToSpeechResult>
    
    /**
     * Check if TTS engine is available and initialized
     */
    fun isAvailable(): Boolean
    
    /**
     * Set speech rate
     * @param rate Speech rate (0.1 to 3.0, 1.0 is normal)
     */
    fun setSpeechRate(rate: Float)
    
    /**
     * Set speech pitch
     * @param pitch Speech pitch (0.1 to 2.0, 1.0 is normal)
     */
    fun setPitch(pitch: Float)
    
    /**
     * Stop current speech
     */
    fun stop()
    
    /**
     * Shutdown the TTS engine
     */
    fun shutdown()
}

/**
 * Configuration for TTS operations
 */
data class TTSParams(
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val language: String = "en-US",
    val utteranceId: String? = null
)