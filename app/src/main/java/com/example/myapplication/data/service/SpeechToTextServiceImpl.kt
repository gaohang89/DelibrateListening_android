package com.example.myapplication.data.service

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.myapplication.domain.service.SpeechRecognitionConfig
import com.example.myapplication.domain.service.SpeechRecognitionResult
import com.example.myapplication.domain.service.SpeechToTextService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of SpeechToTextService using Android's built-in speech recognition.
 * Includes placeholder for cloud-based speech recognition.
 */
@Singleton
class SpeechToTextServiceImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : SpeechToTextService {
    
    private var speechRecognizer: SpeechRecognizer? = null
    private val config = SpeechRecognitionConfig()
    
    override suspend fun transcribeAudio(
        audioFile: File,
        useLocalFirst: Boolean
    ): Flow<SpeechRecognitionResult> = flow {
        emit(SpeechRecognitionResult.Started)
        
        if (useLocalFirst && isLocalRecognitionAvailable()) {
            transcribeWithLocalRecognition(audioFile).collect { result ->
                emit(result)
                // If local recognition fails, try cloud fallback
                if (result is SpeechRecognitionResult.Error && isCloudRecognitionAvailable()) {
                    transcribeWithCloudRecognition(audioFile).collect { cloudResult ->
                        emit(cloudResult)
                    }
                }
            }
        } else if (isCloudRecognitionAvailable()) {
            transcribeWithCloudRecognition(audioFile).collect { result ->
                emit(result)
            }
        } else {
            emit(SpeechRecognitionResult.Error("No speech recognition service available"))
        }
    }
    
    override suspend fun transcribeWithLocalRecognition(audioFile: File): Flow<SpeechRecognitionResult> = callbackFlow {
        try {
            // Validate audio file
            if (!audioFile.exists() || !isAudioFile(audioFile)) {
                trySend(SpeechRecognitionResult.Error("Invalid audio file"))
                close()
                return@callbackFlow
            }
            
            trySend(SpeechRecognitionResult.Processing(0.1f))
            
            // Initialize speech recognizer
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            
            if (speechRecognizer == null) {
                trySend(SpeechRecognitionResult.Error("Speech recognizer not available"))
                close()
                return@callbackFlow
            }
            
            // Set up recognition listener
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    trySend(SpeechRecognitionResult.Processing(0.2f))
                }
                
                override fun onBeginningOfSpeech() {
                    trySend(SpeechRecognitionResult.Processing(0.3f))
                }
                
                override fun onRmsChanged(rmsdB: Float) {
                    // Optional: Update progress based on audio level
                }
                
                override fun onBufferReceived(buffer: ByteArray?) {
                    trySend(SpeechRecognitionResult.Processing(0.5f))
                }
                
                override fun onEndOfSpeech() {
                    trySend(SpeechRecognitionResult.Processing(0.8f))
                }
                
                override fun onError(error: Int) {
                    val errorMessage = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_CLIENT -> "Client side error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
                        SpeechRecognizer.ERROR_NETWORK -> "Network error"
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech input"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognition service busy"
                        SpeechRecognizer.ERROR_SERVER -> "Server error"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input"
                        else -> "Unknown error: $error"
                    }
                    trySend(SpeechRecognitionResult.Error(errorMessage))
                    close()
                }
                
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val confidences = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                    
                    if (!matches.isNullOrEmpty()) {
                        val bestMatch = matches[0]
                        val confidence = confidences?.getOrNull(0) ?: 1.0f
                        
                        if (confidence >= config.confidenceThreshold) {
                            trySend(SpeechRecognitionResult.Success(bestMatch, confidence))
                        } else {
                            trySend(SpeechRecognitionResult.Error("Low confidence recognition: $confidence"))
                        }
                    } else {
                        trySend(SpeechRecognitionResult.Error("No recognition results"))
                    }
                    close()
                }
                
                override fun onPartialResults(partialResults: Bundle?) {
                    if (config.partialResults) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        if (!matches.isNullOrEmpty()) {
                            trySend(SpeechRecognitionResult.Processing(0.6f))
                        }
                    }
                }
                
                override fun onEvent(eventType: Int, params: Bundle?) {
                    // Handle additional events if needed
                }
            })
            
            // Create recognition intent
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, config.language)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, config.maxResults)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, config.partialResults)
                
                // Note: Android's SpeechRecognizer doesn't directly support file input
                // In a real implementation, you would need to:
                // 1. Play the audio file through MediaPlayer
                // 2. Use the microphone to capture the played audio
                // 3. Or use a more advanced library that supports file input
                // For now, we'll simulate this process
            }
            
            // Start recognition
            speechRecognizer?.startListening(intent)
            
        } catch (e: Exception) {
            trySend(SpeechRecognitionResult.Error("Recognition setup failed: ${e.message}", e))
            close()
        }
        
        awaitClose {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
    }
    
    override suspend fun transcribeWithCloudRecognition(audioFile: File): Flow<SpeechRecognitionResult> = flow {
        // Placeholder for cloud-based speech recognition
        // This would integrate with services like:
        // - Google Cloud Speech-to-Text
        // - OpenAI Whisper API
        // - Azure Speech Services
        // - Amazon Transcribe
        
        emit(SpeechRecognitionResult.Processing(0.1f))
        
        try {
            // Validate audio file
            if (!audioFile.exists() || !isAudioFile(audioFile)) {
                emit(SpeechRecognitionResult.Error("Invalid audio file"))
                return@flow
            }
            
            emit(SpeechRecognitionResult.Processing(0.3f))
            
            // Simulate cloud processing delay
            kotlinx.coroutines.delay(1500)
            
            emit(SpeechRecognitionResult.Processing(0.7f))
            
            // Simulate more processing
            kotlinx.coroutines.delay(1000)
            
            emit(SpeechRecognitionResult.Processing(0.9f))
            
            // TODO: Implement actual cloud API integration
            // For now, return mock transcribed text for testing
            val mockTranscribedText = "This is a mock transcription of the audio content for testing purposes."
            emit(SpeechRecognitionResult.Success(mockTranscribedText, confidence = 0.85f))
            
        } catch (e: Exception) {
            emit(SpeechRecognitionResult.Error("Cloud recognition failed: ${e.message}", e))
        }
    }
    
    override fun isLocalRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }
    
    override fun isCloudRecognitionAvailable(): Boolean {
        // TODO: Check if cloud API credentials are configured
        // For now, return true to enable fallback when local recognition is unavailable
        return true // Temporary fallback for testing
    }
    
    /**
     * Validates if the file is a supported audio format.
     */
    private fun isAudioFile(file: File): Boolean {
        return try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(file.absolutePath)
            val mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            retriever.release()
            mimeType?.startsWith("audio/") == true
        } catch (e: Exception) {
            false
        }
    }
}