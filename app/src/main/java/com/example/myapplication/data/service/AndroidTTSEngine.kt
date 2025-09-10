package com.example.myapplication.data.service

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.myapplication.domain.service.TTSEngine
import com.example.myapplication.domain.service.TextToSpeechConfig
import com.example.myapplication.domain.service.TextToSpeechResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android implementation of TTSEngine using Android's TextToSpeech API.
 */
@Singleton
class AndroidTTSEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : TTSEngine {
    
    private var textToSpeech: TextToSpeech? = null
    private var isInitialized = false
    private val config = TextToSpeechConfig()
    
    init {
        initializeTTS()
    }
    
    private fun initializeTTS() {
        textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.let { tts ->
                    val result = tts.setLanguage(Locale.forLanguageTag(config.language))
                    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        // Fallback to default language
                        tts.setLanguage(Locale.getDefault())
                    }
                    tts.setSpeechRate(config.speechRate)
                    tts.setPitch(config.pitch)
                    isInitialized = true
                }
            }
        }
    }
    
    override suspend fun synthesize(text: String, saveToFile: Boolean): Flow<TextToSpeechResult> = callbackFlow {
        try {
            if (text.isBlank()) {
                trySend(TextToSpeechResult.Error("Text cannot be empty or blank"))
                close()
                return@callbackFlow
            }
            
            if (!isInitialized || textToSpeech == null) {
                trySend(TextToSpeechResult.Error("TTS not initialized"))
                close()
                return@callbackFlow
            }
            
            trySend(TextToSpeechResult.Processing(0.1f))
            
            val utteranceId = UUID.randomUUID().toString()
            var outputFile: File? = null
            
            // Set up progress listener
            textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    trySend(TextToSpeechResult.Speaking)
                }
                
                override fun onDone(utteranceId: String?) {
                    trySend(TextToSpeechResult.Success(outputFile))
                    close()
                }
                
                override fun onError(utteranceId: String?) {
                    trySend(TextToSpeechResult.Error("TTS synthesis failed"))
                    close()
                }
                
                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    val progress = if (text.isNotEmpty()) {
                        (end.toFloat() / text.length).coerceIn(0f, 1f)
                    } else 0.5f
                    trySend(TextToSpeechResult.Processing(0.2f + progress * 0.6f))
                }
            })
            
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            }
            
            if (saveToFile) {
                // Create output file
                val fileName = "tts_${System.currentTimeMillis()}.${config.audioFormat}"
                outputFile = File(context.cacheDir, fileName)
                
                // Synthesize to file
                val result = textToSpeech?.synthesizeToFile(text, params, outputFile, utteranceId)
                if (result != TextToSpeech.SUCCESS) {
                    trySend(TextToSpeechResult.Error("Failed to start TTS synthesis"))
                    close()
                }
            } else {
                // Speak directly
                val result = textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                if (result != TextToSpeech.SUCCESS) {
                    trySend(TextToSpeechResult.Error("Failed to start TTS speech"))
                    close()
                }
            }
            
        } catch (e: Exception) {
            trySend(TextToSpeechResult.Error("TTS error: ${e.message}"))
            close()
        }
        
        awaitClose {
            // Cleanup if needed
        }
    }
    
    override suspend fun speak(text: String): Flow<TextToSpeechResult> {
        return synthesize(text, saveToFile = false)
    }
    
    override fun isAvailable(): Boolean {
        return isInitialized && textToSpeech != null
    }
    
    override fun setSpeechRate(rate: Float) {
        textToSpeech?.setSpeechRate(rate)
    }
    
    override fun setPitch(pitch: Float) {
        textToSpeech?.setPitch(pitch)
    }
    
    override fun stop() {
        textToSpeech?.stop()
    }
    
    override fun shutdown() {
        textToSpeech?.shutdown()
        textToSpeech = null
        isInitialized = false
    }
}