package com.example.myapplication.domain.usecase

import com.example.myapplication.domain.service.TextToSpeechResult
import com.example.myapplication.domain.service.TextToSpeechService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import android.util.Log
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
        Log.d("TextToSpeechUseCase", "🎯 speak() called with text: '$text', useLocalFirst: $useLocalFirst, saveToFile: $saveToFile")
        
        return try {
            Log.d("TextToSpeechUseCase", "📞 Calling textToSpeechService.synthesizeSpeech()")
            
            textToSpeechService.synthesizeSpeech(text, useLocalFirst, saveToFile)
                .onEach { result ->
                    Log.d("TextToSpeechUseCase", "🔄 Flow emitted: ${result::class.simpleName}")
                    when (result) {
                        is TextToSpeechResult.Error -> {
                            Log.e("TextToSpeechUseCase", "❌ TTS Error in flow: ${result.message}")
                        }
                        is TextToSpeechResult.Started -> {
                            Log.d("TextToSpeechUseCase", "🚀 TTS Started in flow")
                        }
                        is TextToSpeechResult.Speaking -> {
                            Log.d("TextToSpeechUseCase", "🗣️ TTS Speaking in flow")
                        }
                        is TextToSpeechResult.Completed -> {
                            Log.d("TextToSpeechUseCase", "✅ TTS Completed in flow")
                        }
                        is TextToSpeechResult.Processing -> {
                            Log.d("TextToSpeechUseCase", "⚙️ TTS Processing in flow: ${result.progress}")
                        }
                        else -> {
                            Log.d("TextToSpeechUseCase", "ℹ️ Other TTS result: ${result::class.simpleName}")
                        }
                    }
                }
        } catch (e: Exception) {
            Log.e("TextToSpeechUseCase", "💥 Exception in speak(): ${e.message}", e)
            throw e
        }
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
     * Get the AndroidTTSEngine for debugging purposes
     * This is a temporary method to help debug Xiaomi TTS issues
     */
    fun getAndroidTTSEngine(): com.example.myapplication.data.service.AndroidTTSEngine? {
        return try {
            // Access the engine through the service implementation
            val serviceImpl = textToSpeechService as? com.example.myapplication.data.service.TextToSpeechServiceImpl
            serviceImpl?.getAndroidTTSEngine()
        } catch (e: Exception) {
            Log.e("TextToSpeechUseCase", "Error getting AndroidTTSEngine: ${e.message}")
            null
        }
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