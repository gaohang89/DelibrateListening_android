package com.example.myapplication.data.service

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service for capturing audio snippets from current playback.
 * Supports both live recording and extracting segments from media files.
 */
@Singleton
class AudioCaptureService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    
    companion object {
        private const val SAMPLE_RATE = 44100
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val DEFAULT_DURATION_MS = 10000L // 10 seconds
        private const val BUFFER_SIZE_FACTOR = 2
    }
    
    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    
    /**
     * Capture audio snippet from current playback position.
     * This method extracts audio around the current playback position.
     */
    suspend fun captureAudioSnippet(
        exoPlayer: ExoPlayer,
        durationMs: Long = DEFAULT_DURATION_MS,
        beforeCurrentMs: Long = 3000L,
        afterCurrentMs: Long = 7000L
    ): Flow<AudioCaptureResult> = flow {
        emit(AudioCaptureResult.Started)
        
        try {
            val currentPosition = exoPlayer.currentPosition
            val startPosition = (currentPosition - beforeCurrentMs).coerceAtLeast(0)
            val endPosition = currentPosition + afterCurrentMs
            
            emit(AudioCaptureResult.Processing(0.2f))
            
            // Create output file
            val outputFile = createTempAudioFile()
            
            emit(AudioCaptureResult.Processing(0.4f))
            
            // Extract audio segment from media
            val success = extractAudioSegment(
                exoPlayer = exoPlayer,
                startMs = startPosition,
                endMs = endPosition,
                outputFile = outputFile
            )
            
            emit(AudioCaptureResult.Processing(0.8f))
            
            if (success) {
                emit(AudioCaptureResult.Success(
                    audioFile = outputFile,
                    durationMs = endPosition - startPosition,
                    startPositionMs = startPosition
                ))
            } else {
                emit(AudioCaptureResult.Error("Failed to extract audio segment"))
            }
            
        } catch (e: Exception) {
            emit(AudioCaptureResult.Error("Audio capture failed: ${e.message}", e))
        }
    }.flowOn(Dispatchers.IO)
    
    /**
     * Record live audio from microphone.
     * Useful for capturing external audio or user speech.
     */
    suspend fun recordLiveAudio(
        durationMs: Long = DEFAULT_DURATION_MS
    ): Flow<AudioCaptureResult> = flow {
        emit(AudioCaptureResult.Started)
        
        try {
            val outputFile = createTempAudioFile()
            
            emit(AudioCaptureResult.Processing(0.1f))
            
            val success = recordAudioToFile(outputFile, durationMs) { progress ->
                // Emit progress updates during recording
                emit(AudioCaptureResult.Processing(0.1f + progress * 0.8f))
            }
            
            if (success) {
                emit(AudioCaptureResult.Success(
                    audioFile = outputFile,
                    durationMs = durationMs,
                    startPositionMs = 0L
                ))
            } else {
                emit(AudioCaptureResult.Error("Failed to record audio"))
            }
            
        } catch (e: Exception) {
            emit(AudioCaptureResult.Error("Live recording failed: ${e.message}", e))
        }
    }.flowOn(Dispatchers.IO)
    
    /**
     * Extract audio segment from ExoPlayer's current media.
     * This is a simplified implementation - in a real app, you might need
     * more sophisticated audio extraction depending on the media source.
     */
    private suspend fun extractAudioSegment(
        exoPlayer: ExoPlayer,
        startMs: Long,
        endMs: Long,
        outputFile: File
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            // For this implementation, we'll use a placeholder approach
            // In a real implementation, you would:
            // 1. Access the audio decoder from ExoPlayer
            // 2. Extract raw audio data for the specified time range
            // 3. Write the audio data to the output file
            
            // Placeholder: Create a simple audio file
            // TODO: Implement actual audio extraction from ExoPlayer
            
            // For now, we'll simulate the process and create an empty file
            // This would be replaced with actual audio extraction logic
            outputFile.createNewFile()
            
            // Simulate processing time
            kotlinx.coroutines.delay(1000)
            
            // Return false for now since this is a placeholder
            // Will return true when actual implementation is added
            false
            
        } catch (e: Exception) {
            false
        }
    }
    
    /**
     * Record audio from microphone to file.
     */
    private suspend fun recordAudioToFile(
        outputFile: File,
        durationMs: Long,
        onProgress: suspend (Float) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val bufferSize = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT
            ) * BUFFER_SIZE_FACTOR
            
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            )
            
            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                return@withContext false
            }
            
            val audioData = ByteArray(bufferSize)
            val fileOutputStream = FileOutputStream(outputFile)
            
            audioRecord?.startRecording()
            isRecording = true
            
            val startTime = System.currentTimeMillis()
            val endTime = startTime + durationMs
            
            while (isRecording && System.currentTimeMillis() < endTime) {
                val bytesRead = audioRecord?.read(audioData, 0, audioData.size) ?: 0
                
                if (bytesRead > 0) {
                    fileOutputStream.write(audioData, 0, bytesRead)
                }
                
                // Calculate and report progress
                val elapsed = System.currentTimeMillis() - startTime
                val progress = (elapsed.toFloat() / durationMs).coerceIn(0f, 1f)
                onProgress(progress)
                
                // Small delay to prevent excessive CPU usage
                kotlinx.coroutines.delay(50)
            }
            
            fileOutputStream.close()
            stopRecording()
            
            true
            
        } catch (e: Exception) {
            stopRecording()
            false
        }
    }
    
    /**
     * Stop current recording.
     */
    fun stopRecording() {
        isRecording = false
        audioRecord?.apply {
            if (state == AudioRecord.STATE_INITIALIZED) {
                stop()
            }
            release()
        }
        audioRecord = null
    }
    
    /**
     * Create a temporary audio file for storing captured audio.
     */
    private fun createTempAudioFile(): File {
        val fileName = "audio_capture_${System.currentTimeMillis()}.wav"
        return File(context.cacheDir, fileName)
    }
    
    /**
     * Check if audio recording permission is available.
     */
    fun hasRecordingPermission(): Boolean {
        return try {
            val bufferSize = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT
            )
            
            val testRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            )
            
            val hasPermission = testRecord.state == AudioRecord.STATE_INITIALIZED
            testRecord.release()
            hasPermission
            
        } catch (e: Exception) {
            false
        }
    }
    
    /**
     * Clean up resources.
     */
    fun cleanup() {
        stopRecording()
    }
}

/**
 * Sealed class representing audio capture results.
 */
sealed class AudioCaptureResult {
    object Started : AudioCaptureResult()
    data class Processing(val progress: Float) : AudioCaptureResult()
    data class Success(
        val audioFile: File,
        val durationMs: Long,
        val startPositionMs: Long
    ) : AudioCaptureResult()
    data class Error(
        val message: String,
        val exception: Throwable? = null
    ) : AudioCaptureResult()
}