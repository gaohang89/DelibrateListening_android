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
            // Get current position on main thread (ExoPlayer requirement)
            val currentPosition = withContext(Dispatchers.Main) {
                exoPlayer.currentPosition
            }
            val startPosition = (currentPosition - beforeCurrentMs).coerceAtLeast(0)
            val endPosition = currentPosition + afterCurrentMs
            
            emit(AudioCaptureResult.Processing(0.2f))
            
            // Create output file on IO thread
            val outputFile = withContext(Dispatchers.IO) {
                createTempAudioFile()
            }
            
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
    }
    
    /**
     * Create a mock WAV file with silence for testing purposes.
     * In a real implementation, this would contain actual audio data.
     */
    private fun createMockWavFile(durationMs: Long): ByteArray {
        val sampleRate = SAMPLE_RATE
        val channels = 1 // Mono
        val bitsPerSample = 16
        val bytesPerSample = bitsPerSample / 8
        val frameSize = channels * bytesPerSample
        val numSamples = (sampleRate * durationMs / 1000).toInt()
        val dataSize = numSamples * frameSize
        val fileSize = 36 + dataSize
        
        val wavData = ByteArray(44 + dataSize)
        var offset = 0
        
        // WAV header
        "RIFF".toByteArray().copyInto(wavData, offset); offset += 4
        writeInt32LE(wavData, offset, fileSize); offset += 4
        "WAVE".toByteArray().copyInto(wavData, offset); offset += 4
        "fmt ".toByteArray().copyInto(wavData, offset); offset += 4
        writeInt32LE(wavData, offset, 16); offset += 4 // PCM format chunk size
        writeInt16LE(wavData, offset, 1); offset += 2 // PCM format
        writeInt16LE(wavData, offset, channels); offset += 2
        writeInt32LE(wavData, offset, sampleRate); offset += 4
        writeInt32LE(wavData, offset, sampleRate * frameSize); offset += 4 // Byte rate
        writeInt16LE(wavData, offset, frameSize); offset += 2 // Block align
        writeInt16LE(wavData, offset, bitsPerSample); offset += 2
        "data".toByteArray().copyInto(wavData, offset); offset += 4
        writeInt32LE(wavData, offset, dataSize); offset += 4
        
        // Generate some simple audio data (sine wave at 440Hz for testing)
        for (i in 0 until numSamples) {
            val sample = (32767 * 0.1 * kotlin.math.sin(2 * kotlin.math.PI * 440 * i / sampleRate)).toInt().toShort()
            writeInt16LE(wavData, offset, sample.toInt())
            offset += 2
        }
        
        return wavData
    }
    
    private fun writeInt32LE(array: ByteArray, offset: Int, value: Int) {
        array[offset] = (value and 0xFF).toByte()
        array[offset + 1] = ((value shr 8) and 0xFF).toByte()
        array[offset + 2] = ((value shr 16) and 0xFF).toByte()
        array[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }
    
    private fun writeInt16LE(array: ByteArray, offset: Int, value: Int) {
        array[offset] = (value and 0xFF).toByte()
        array[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }
    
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
            android.util.Log.d("AudioCapture", "Starting audio extraction: startMs=$startMs, endMs=$endMs")
            
            // For this implementation, we'll create a mock audio file
            // In a real implementation, you would:
            // 1. Access the audio decoder from ExoPlayer
            // 2. Extract raw audio data for the specified time range
            // 3. Write the audio data to the output file
            
            // Create a mock audio file with some content
            outputFile.createNewFile()
            
            // Write some mock audio data (WAV header + silence)
            val mockAudioData = createMockWavFile(endMs - startMs)
            outputFile.writeBytes(mockAudioData)
            
            android.util.Log.d("AudioCapture", "Mock audio file created: ${outputFile.absolutePath}, size: ${outputFile.length()} bytes")
            
            // Simulate processing time
            kotlinx.coroutines.delay(500)
            
            // Return true since we successfully created a mock file
            true
            
        } catch (e: Exception) {
            android.util.Log.e("AudioCapture", "Audio extraction failed", e)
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