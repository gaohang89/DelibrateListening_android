package com.example.myapplication.domain.usecase

import com.example.myapplication.domain.service.TextToSpeechResult
import com.example.myapplication.domain.service.TextToSpeechService
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Use case for handling text-to-speech operations.
 * Provides a clean interface for ViewModels to interact with TTS functionality.
 */
@Singleton
class TextToSpeechUseCase @Inject constructor(
    private val textToSpeechService: TextToSpeechService
) {
    
    /**
     * Converts text to speech and plays it.
     * 
     * @param text The text to convert to speech
     * @param useLocalFirst Whether to try local TTS first
     * @param saveToFile Whether to save the audio to a file
     * @return Flow of TTS results
     */
    suspend fun speak(
        text: String,
        useLocalFirst: Boolean = true,
        saveToFile: Boolean = false
    ): Flow<TextToSpeechResult> {
        return textToSpeechService.synthesizeSpeech(text, useLocalFirst, saveToFile)
    }
    
    /**
     * Plays text directly without saving to file.
     * 
     * @param text The text to speak
     * @return Flow of playback status
     */
    suspend fun playText(text: String): Flow<TextToSpeechResult> {
        return textToSpeechService.speak(text)
    }
    
    /**
     * Stops any ongoing speech synthesis or playback.
     */
    suspend fun stop() {
        textToSpeechService.stop()
    }
    
    /**
     * Checks if local TTS is available.
     * 
     * @return true if local TTS is available
     */
    fun isLocalTTSAvailable(): Boolean {
        return textToSpeechService.isLocalTTSAvailable()
    }
    
    /**
     * Checks if cloud TTS is available.
     * 
     * @return true if cloud TTS is available
     */
    fun isCloudTTSAvailable(): Boolean {
        return textToSpeechService.isCloudTTSAvailable()
    }
    
    /**
     * Sets the speech rate for TTS.
     * 
     * @param rate Speech rate (0.1 to 3.0, where 1.0 is normal)
     */
    fun setSpeechRate(rate: Float) {
        textToSpeechService.setSpeechRate(rate)
    }
    
    /**
     * Sets the pitch for TTS.
     * 
     * @param pitch Speech pitch (0.1 to 2.0, where 1.0 is normal)
     */
    fun setPitch(pitch: Float) {
        textToSpeechService.setPitch(pitch)
    }
}