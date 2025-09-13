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
import com.example.myapplication.domain.constants.AppConstants

/**
 * Service for capturing audio snippets from current playback.
 * Supports both live recording and extracting segments from media files.
 */
@Singleton
class AudioCaptureService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    
    companion object {
        private const val SAMPLE_RATE = AppConstants.Audio.SAMPLE_RATE_16KHZ
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val DEFAULT_DURATION_MS = AppConstants.Capture.DEFAULT_CAPTURE_DURATION_MS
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
        beforeCurrentMs: Long = AppConstants.Capture.BEFORE_CURRENT_POSITION_MS,
        afterCurrentMs: Long = AppConstants.Capture.AFTER_CURRENT_POSITION_MS,
        preCalculatedStartPosition: Long? = null // Use pre-calculated timestamp if provided
    ): Flow<AudioCaptureResult> = flow {
        emit(AudioCaptureResult.Started)
        
        // Test WAV header creation for debugging
        testWavHeaderCreation()
        
        try {
            val startPosition: Long
            val endPosition: Long
            
            if (preCalculatedStartPosition != null) {
                // Use pre-calculated timestamp (more accurate for button click timing)
                // Extract 20 seconds from the pre-calculated start position
                startPosition = preCalculatedStartPosition
                endPosition = startPosition + AppConstants.Capture.EXTRACTION_DURATION_MS // Extract exactly 20 seconds from start position
                android.util.Log.d("AudioCapture", "Using pre-calculated startPosition: $startPosition, endPosition: $endPosition")
            } else {
                // Fallback to current position calculation
                val currentPosition = withContext(Dispatchers.Main) {
                    exoPlayer.currentPosition
                }
                startPosition = (currentPosition - beforeCurrentMs).coerceAtLeast(0)
                endPosition = currentPosition + afterCurrentMs
                android.util.Log.d("AudioCapture", "Calculated startPosition from current: $startPosition")
            }
            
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
     * Create WAV header for recorded audio data.
     */
    private fun createWavHeader(dataSize: Int, sampleRate: Int = SAMPLE_RATE, channels: Int = 1): ByteArray {
        val bitsPerSample = 16
        val bytesPerSample = bitsPerSample / 8
        val frameSize = channels * bytesPerSample
        val fileSize = 36 + dataSize
        
        android.util.Log.d("AudioCapture", "Creating WAV header: dataSize=$dataSize, fileSize=$fileSize, sampleRate=$sampleRate, channels=$channels")
        
        val header = ByteArray(44)
        var offset = 0
        
        // WAV header
        "RIFF".toByteArray().copyInto(header, offset); offset += 4
        writeInt32LE(header, offset, fileSize); offset += 4
        "WAVE".toByteArray().copyInto(header, offset); offset += 4
        "fmt ".toByteArray().copyInto(header, offset); offset += 4
        writeInt32LE(header, offset, 16); offset += 4 // PCM format chunk size
        writeInt16LE(header, offset, 1); offset += 2 // PCM format
        writeInt16LE(header, offset, channels); offset += 2
        writeInt32LE(header, offset, sampleRate); offset += 4
        writeInt32LE(header, offset, sampleRate * frameSize); offset += 4 // Byte rate
        writeInt16LE(header, offset, frameSize); offset += 2 // Block align
        writeInt16LE(header, offset, bitsPerSample); offset += 2
        "data".toByteArray().copyInto(header, offset); offset += 4
        writeInt32LE(header, offset, dataSize); offset += 4
        
        android.util.Log.d("AudioCapture", "WAV header created: ${header.take(44).joinToString(" ") { "%02x".format(it) }}")
        return header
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
            android.util.Log.d("AudioCapture", "Starting audio extraction from ExoPlayer: startMs=$startMs, endMs=$endMs")
            
            val durationMs = endMs - startMs
            
            // Get the current media source from ExoPlayer
            val mediaItem = withContext(Dispatchers.Main) {
                exoPlayer.currentMediaItem
            }
            
            if (mediaItem?.localConfiguration?.uri != null) {
                val uriString = mediaItem.localConfiguration!!.uri.toString()
                android.util.Log.d("AudioCapture", "Attempting to extract from URI: $uriString")
                
                // Try different approaches for different URI schemes
                val success = when {
                    uriString.startsWith("file://") -> {
                        // Local file - use MediaExtractor
                        val filePath = mediaItem.localConfiguration!!.uri.path
                        if (filePath != null && File(filePath).exists()) {
                            extractAudioUsingMediaExtractor(filePath, startMs, endMs, outputFile)
                        } else {
                            android.util.Log.w("AudioCapture", "Local file not found: $filePath")
                            false
                        }
                    }
                    uriString.startsWith("content://") -> {
                        // Content URI - try MediaExtractor with URI
                        extractAudioUsingMediaExtractor(uriString, startMs, endMs, outputFile)
                    }
                    uriString.startsWith("http") -> {
                        // Network stream - try MediaExtractor with URL
                        extractAudioUsingMediaExtractor(uriString, startMs, endMs, outputFile)
                    }
                    else -> {
                        android.util.Log.w("AudioCapture", "Unsupported URI scheme: $uriString")
                        false
                    }
                }
                
                if (success) {
                    android.util.Log.d("AudioCapture", "Audio extracted from media: ${outputFile.absolutePath}, size: ${outputFile.length()} bytes")
                    return@withContext true
                } else {
                    android.util.Log.w("AudioCapture", "MediaExtractor failed, trying alternative approach")
                }
            }
            
            // Log the failure reason for debugging
            android.util.Log.w("AudioCapture", "MediaExtractor failed for all URI schemes")
            
            // Final fallback: Record from microphone for the duration
            android.util.Log.w("AudioCapture", "Using microphone fallback - please speak during audio capture")
            val success = recordAudioToFile(outputFile, durationMs) { progress ->
                android.util.Log.v("AudioCapture", "Recording progress: ${(progress * 100).toInt()}%")
            }
            
            if (success && outputFile.exists() && outputFile.length() > 44) {
                android.util.Log.d("AudioCapture", "Microphone audio recorded: ${outputFile.absolutePath}, size: ${outputFile.length()} bytes")
                true
            } else {
                android.util.Log.e("AudioCapture", "Failed to create audio file")
                false
            }
            
        } catch (e: Exception) {
            android.util.Log.e("AudioCapture", "Audio extraction failed", e)
            false
        }
    }
    
    /**
     * Normalize audio volume to boost quiet audio
     */
    private fun normalizeAudioVolume(audioData: ByteArray): ByteArray {
        if (audioData.size < 2) return audioData
        
        // Convert byte array to 16-bit samples
        val samples = ShortArray(audioData.size / 2)
        for (i in samples.indices) {
            val byteIndex = i * 2
            samples[i] = ((audioData[byteIndex + 1].toInt() shl 8) or (audioData[byteIndex].toInt() and 0xFF)).toShort()
        }
        
        // Find peak amplitude
        var maxAmplitude = 0
        for (sample in samples) {
            val amplitude = kotlin.math.abs(sample.toInt())
            if (amplitude > maxAmplitude) {
                maxAmplitude = amplitude
            }
        }
        
        android.util.Log.d("AudioCapture", "Original peak amplitude: $maxAmplitude")
        
        // If audio is too quiet, boost it
        if (maxAmplitude > 0 && maxAmplitude < 8000) { // Boost if peak is less than ~25% of max
            val boostFactor = kotlin.math.min(4.0, 8000.0 / maxAmplitude) // Max 4x boost
            android.util.Log.d("AudioCapture", "Applying volume boost factor: $boostFactor")
            
            for (i in samples.indices) {
                val boosted = (samples[i] * boostFactor).toInt()
                samples[i] = kotlin.math.max(-32768, kotlin.math.min(32767, boosted)).toShort()
            }
        }
        
        // Convert back to byte array
        val normalizedData = ByteArray(audioData.size)
        for (i in samples.indices) {
            val byteIndex = i * 2
            normalizedData[byteIndex] = (samples[i].toInt() and 0xFF).toByte()
            normalizedData[byteIndex + 1] = ((samples[i].toInt() shr 8) and 0xFF).toByte()
        }
        
        return normalizedData
    }
    
    /**
     * Resample audio to target sample rate (16kHz for API compatibility)
     */
    private fun resampleAudio(audioData: ByteArray, originalSampleRate: Int, originalChannels: Int, targetSampleRate: Int = SAMPLE_RATE, targetChannels: Int = 1): ByteArray {
        if (originalSampleRate == targetSampleRate && originalChannels == targetChannels) {
            return audioData
        }
        
        android.util.Log.d("AudioCapture", "Resampling audio: ${originalSampleRate}Hz ${originalChannels}ch -> ${targetSampleRate}Hz ${targetChannels}ch")
        
        // Convert to 16-bit samples
        val originalSamples = ShortArray(audioData.size / 2)
        for (i in originalSamples.indices) {
            val byteIndex = i * 2
            originalSamples[i] = ((audioData[byteIndex + 1].toInt() shl 8) or (audioData[byteIndex].toInt() and 0xFF)).toShort()
        }
        
        // Calculate resampling ratio
        val sampleRatio = originalSampleRate.toDouble() / targetSampleRate.toDouble()
        val originalFrames = originalSamples.size / originalChannels
        val targetFrames = (originalFrames / sampleRatio).toInt()
        
        // Resample and convert to mono if needed
        val targetSamples = ShortArray(targetFrames * targetChannels)
        
        for (i in 0 until targetFrames) {
            val originalIndex = (i * sampleRatio).toInt()
            if (originalIndex < originalFrames) {
                if (originalChannels == 1 && targetChannels == 1) {
                    // Mono to mono
                    targetSamples[i] = originalSamples[originalIndex]
                } else if (originalChannels == 2 && targetChannels == 1) {
                    // Stereo to mono - average both channels
                    val leftIndex = originalIndex * 2
                    val rightIndex = leftIndex + 1
                    if (rightIndex < originalSamples.size) {
                        val avgSample = (originalSamples[leftIndex].toInt() + originalSamples[rightIndex].toInt()) / 2
                        targetSamples[i] = avgSample.toShort()
                    } else {
                        targetSamples[i] = originalSamples[leftIndex]
                    }
                } else {
                    // Other combinations - just take first channel
                    targetSamples[i] = originalSamples[originalIndex * originalChannels]
                }
            }
        }
        
        // Convert back to byte array
        val resampledData = ByteArray(targetSamples.size * 2)
        for (i in targetSamples.indices) {
            val byteIndex = i * 2
            resampledData[byteIndex] = (targetSamples[i].toInt() and 0xFF).toByte()
            resampledData[byteIndex + 1] = ((targetSamples[i].toInt() shr 8) and 0xFF).toByte()
        }
        
        android.util.Log.d("AudioCapture", "Resampling completed: ${audioData.size} bytes -> ${resampledData.size} bytes")
        return resampledData
    }
    
    /**
     * Extract audio as raw PCM data (optimized for APIs that accept PCM directly)
     */
    suspend fun extractAudioAsPCM(
        exoPlayer: ExoPlayer,
        durationMs: Long = DEFAULT_DURATION_MS,
        beforeCurrentMs: Long = AppConstants.Capture.BEFORE_CURRENT_POSITION_MS,
        afterCurrentMs: Long = AppConstants.Capture.AFTER_CURRENT_POSITION_MS
    ): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val currentPosition = exoPlayer.currentPosition
            val startMs = maxOf(0, currentPosition - beforeCurrentMs)
            val endMs = currentPosition + afterCurrentMs
            
            android.util.Log.d("AudioCapture", "Extracting PCM audio from ${startMs}ms to ${endMs}ms (current: ${currentPosition}ms)")
            
            val mediaItem = exoPlayer.currentMediaItem
            val localConfig = mediaItem?.localConfiguration
            if (localConfig?.uri != null) {
                val uriString = localConfig.uri.toString()
                android.util.Log.d("AudioCapture", "Extracting PCM from URI: $uriString")
                
                return@withContext extractPCMUsingMediaExtractor(uriString, startMs, endMs)
            } else {
                android.util.Log.w("AudioCapture", "No media URI available for PCM extraction")
                return@withContext null
            }
        } catch (e: Exception) {
            android.util.Log.e("AudioCapture", "PCM extraction failed", e)
            return@withContext null
        }
    }

    /**
     * Extract audio using MediaExtractor from media file
     */
    private suspend fun extractAudioUsingMediaExtractor(
        mediaPath: String,
        startMs: Long,
        endMs: Long,
        outputFile: File
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("AudioCapture", "Attempting MediaExtractor for: $mediaPath")
            
            val extractor = android.media.MediaExtractor()
            
            // Handle content URIs properly using ContentResolver
            if (mediaPath.startsWith("content://")) {
                android.util.Log.d("AudioCapture", "Using ContentResolver for content URI")
                val uri = android.net.Uri.parse(mediaPath)
                val fileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                if (fileDescriptor != null) {
                    extractor.setDataSource(fileDescriptor.fileDescriptor)
                    fileDescriptor.close()
                } else {
                    android.util.Log.e("AudioCapture", "Failed to open file descriptor for content URI")
                    return@withContext false
                }
            } else {
                // For file:// and http:// URIs, use the original method
                extractor.setDataSource(mediaPath)
            }
            
            // Find audio track
            var audioTrackIndex = -1
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    android.util.Log.d("AudioCapture", "Found audio track $i: $mime")
                    break
                }
            }
            
            if (audioTrackIndex == -1) {
                android.util.Log.w("AudioCapture", "No audio track found in media file")
                extractor.release()
                return@withContext false
            }
            
            extractor.selectTrack(audioTrackIndex)
            val format = extractor.getTrackFormat(audioTrackIndex)
            
            // Get the actual sample rate from the media format
            val actualSampleRate = format.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
            val actualChannelCount = format.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT)
            android.util.Log.d("AudioCapture", "Source audio format - Sample Rate: $actualSampleRate Hz, Channels: $actualChannelCount")
            
            // Seek to start position
            extractor.seekTo(startMs * 1000, android.media.MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            
            // Create audio decoder
            val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: ""
            val decoder = android.media.MediaCodec.createDecoderByType(mime)
            decoder.configure(format, null, null, 0)
            decoder.start()
            
            val inputBuffers = decoder.inputBuffers
            val outputBuffers = decoder.outputBuffers
            val bufferInfo = android.media.MediaCodec.BufferInfo()
            
            val audioData = mutableListOf<ByteArray>()
            var totalSamples = 0
            val endTimeUs = endMs * 1000
            
            var inputEOS = false
            var outputEOS = false
            
            while (!outputEOS) {
                // Feed input
                if (!inputEOS) {
                    val inputBufferIndex = decoder.dequeueInputBuffer(0)
                    if (inputBufferIndex >= 0) {
                        val inputBuffer = inputBuffers[inputBufferIndex]
                        val sampleSize = extractor.readSampleData(inputBuffer, 0)
                        
                        if (sampleSize < 0 || extractor.sampleTime > endTimeUs) {
                            decoder.queueInputBuffer(inputBufferIndex, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEOS = true
                        } else {
                            decoder.queueInputBuffer(inputBufferIndex, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                
                // Get output
                val outputBufferIndex = decoder.dequeueOutputBuffer(bufferInfo, 0)
                if (outputBufferIndex >= 0) {
                    val outputBuffer = outputBuffers[outputBufferIndex]
                    
                    if (bufferInfo.size > 0) {
                        // Position the buffer correctly
                        outputBuffer.position(bufferInfo.offset)
                        outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                        
                        val chunk = ByteArray(bufferInfo.size)
                        outputBuffer.get(chunk)
                        audioData.add(chunk)
                        totalSamples += bufferInfo.size / 2 // 16-bit samples
                        
                        android.util.Log.v("AudioCapture", "Decoded chunk: ${bufferInfo.size} bytes, first few bytes: ${chunk.take(8).joinToString(" ") { "%02x".format(it) }}")
                    }
                    
                    decoder.releaseOutputBuffer(outputBufferIndex, false)
                    
                    if ((bufferInfo.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputEOS = true
                    }
                } else if (outputBufferIndex == android.media.MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                    // Update output buffers reference
                    // Note: This is deprecated but still needed for older API levels
                } else if (outputBufferIndex == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFormat = decoder.outputFormat
                    android.util.Log.d("AudioCapture", "Decoder output format changed: $newFormat")
                }
            }
            
            decoder.stop()
            decoder.release()
            extractor.release()
            
            if (audioData.isEmpty()) {
                android.util.Log.w("AudioCapture", "No audio data extracted")
                return@withContext false
            }
            
            // Combine all audio chunks
            val totalSize = audioData.sumOf { it.size }
            val combinedAudio = ByteArray(totalSize)
            var offset = 0
            for (chunk in audioData) {
                System.arraycopy(chunk, 0, combinedAudio, offset, chunk.size)
                offset += chunk.size
            }

            // Normalize audio volume (boost quiet audio)
            val normalizedAudio = normalizeAudioVolume(combinedAudio)
            android.util.Log.d("AudioCapture", "Audio normalization completed. Original size: ${combinedAudio.size}, Normalized size: ${normalizedAudio.size}")

            // Resample to 16kHz mono for API compatibility
            val resampledAudio = resampleAudio(normalizedAudio, actualSampleRate, actualChannelCount, SAMPLE_RATE, 1)
            android.util.Log.d("AudioCapture", "Audio resampling completed. Normalized size: ${normalizedAudio.size}, Resampled size: ${resampledAudio.size}")

            // Create WAV file with target sample rate (16kHz mono)
            val header = createWavHeader(resampledAudio.size, SAMPLE_RATE, 1)
            android.util.Log.d("AudioCapture", "Writing WAV file to: ${outputFile.absolutePath}")
            android.util.Log.d("AudioCapture", "Converted from source: ${actualSampleRate} Hz ${actualChannelCount}ch -> ${SAMPLE_RATE} Hz 1ch")
            android.util.Log.d("AudioCapture", "Header size: ${header.size}, Audio data size: ${resampledAudio.size}")
            
            FileOutputStream(outputFile).use { fileOutputStream ->
                fileOutputStream.write(header)
                fileOutputStream.write(resampledAudio)
                fileOutputStream.flush()
                fileOutputStream.getFD().sync() // Force sync to disk
            }
            
            // Small delay to ensure file is fully written
            kotlinx.coroutines.delay(100)
            
            // Verify the file was written correctly
            val writtenBytes = outputFile.readBytes()
            android.util.Log.d("AudioCapture", "File written successfully. Total size: ${writtenBytes.size}")
            android.util.Log.d("AudioCapture", "First 44 bytes (header): ${writtenBytes.take(44).joinToString(" ") { "%02x".format(it) }}")
            android.util.Log.d("AudioCapture", "Audio data sample: ${writtenBytes.drop(44).take(8).joinToString(" ") { "%02x".format(it) }}")
            
            // Create debug copy for analysis
            createDebugCopy(outputFile)
            
            android.util.Log.d("AudioCapture", "Successfully extracted ${normalizedAudio.size} bytes of normalized audio data")
            true
            
        } catch (e: Exception) {
            android.util.Log.e("AudioCapture", "MediaExtractor failed", e)
            false
        }
    }
    
    /**
     * Extract raw PCM data using MediaExtractor (without WAV header)
     */
    private suspend fun extractPCMUsingMediaExtractor(
        mediaPath: String,
        startMs: Long,
        endMs: Long
    ): ByteArray? = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("AudioCapture", "Extracting PCM using MediaExtractor for: $mediaPath")
            
            val extractor = android.media.MediaExtractor()
            
            // Handle content URIs properly using ContentResolver
            if (mediaPath.startsWith("content://")) {
                android.util.Log.d("AudioCapture", "Using ContentResolver for content URI")
                val uri = android.net.Uri.parse(mediaPath)
                val fileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                if (fileDescriptor != null) {
                    extractor.setDataSource(fileDescriptor.fileDescriptor)
                    fileDescriptor.close()
                } else {
                    android.util.Log.e("AudioCapture", "Failed to open file descriptor for content URI")
                    return@withContext null
                }
            } else {
                // For file:// and http:// URIs, use the original method
                extractor.setDataSource(mediaPath)
            }
            
            // Find audio track
            var audioTrackIndex = -1
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    android.util.Log.d("AudioCapture", "Found audio track $i: $mime")
                    break
                }
            }
            
            if (audioTrackIndex == -1) {
                android.util.Log.w("AudioCapture", "No audio track found in media file")
                extractor.release()
                return@withContext null
            }
            
            extractor.selectTrack(audioTrackIndex)
            val format = extractor.getTrackFormat(audioTrackIndex)
            
            // Get the actual sample rate from the media format
            val actualSampleRate = format.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
            val actualChannelCount = format.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT)
            android.util.Log.d("AudioCapture", "Source audio format - Sample Rate: $actualSampleRate Hz, Channels: $actualChannelCount")
            
            // Seek to start position
            extractor.seekTo(startMs * 1000, android.media.MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            
            // Create audio decoder
            val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: ""
            val decoder = android.media.MediaCodec.createDecoderByType(mime)
            decoder.configure(format, null, null, 0)
            decoder.start()
            
            val inputBuffers = decoder.inputBuffers
            val outputBuffers = decoder.outputBuffers
            val bufferInfo = android.media.MediaCodec.BufferInfo()
            
            val audioData = mutableListOf<ByteArray>()
            val endTimeUs = endMs * 1000
            
            var inputEOS = false
            var outputEOS = false
            
            while (!outputEOS) {
                // Feed input
                if (!inputEOS) {
                    val inputBufferIndex = decoder.dequeueInputBuffer(0)
                    if (inputBufferIndex >= 0) {
                        val inputBuffer = inputBuffers[inputBufferIndex]
                        val sampleSize = extractor.readSampleData(inputBuffer, 0)
                        
                        if (sampleSize < 0 || extractor.sampleTime > endTimeUs) {
                            decoder.queueInputBuffer(inputBufferIndex, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEOS = true
                        } else {
                            decoder.queueInputBuffer(inputBufferIndex, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                
                // Get output
                val outputBufferIndex = decoder.dequeueOutputBuffer(bufferInfo, 0)
                if (outputBufferIndex >= 0) {
                    val outputBuffer = outputBuffers[outputBufferIndex]
                    
                    if (bufferInfo.size > 0) {
                        // Position the buffer correctly
                        outputBuffer.position(bufferInfo.offset)
                        outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                        
                        val chunk = ByteArray(bufferInfo.size)
                        outputBuffer.get(chunk)
                        audioData.add(chunk)
                        
                        android.util.Log.v("AudioCapture", "Decoded PCM chunk: ${bufferInfo.size} bytes")
                    }
                    
                    decoder.releaseOutputBuffer(outputBufferIndex, false)
                    
                    if ((bufferInfo.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputEOS = true
                    }
                } else if (outputBufferIndex == android.media.MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                    // Update output buffers reference
                } else if (outputBufferIndex == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFormat = decoder.outputFormat
                    android.util.Log.d("AudioCapture", "Decoder output format changed: $newFormat")
                }
            }
            
            decoder.stop()
            decoder.release()
            extractor.release()
            
            if (audioData.isEmpty()) {
                android.util.Log.w("AudioCapture", "No PCM audio data extracted")
                return@withContext null
            }
            
            // Combine all audio chunks into raw PCM data
            val totalSize = audioData.sumOf { it.size }
            val combinedPCM = ByteArray(totalSize)
            var offset = 0
            for (chunk in audioData) {
                System.arraycopy(chunk, 0, combinedPCM, offset, chunk.size)
                offset += chunk.size
            }
            
            // Normalize audio volume (boost quiet audio)
            val normalizedPCM = normalizeAudioVolume(combinedPCM)
            android.util.Log.d("AudioCapture", "Successfully extracted ${normalizedPCM.size} bytes of raw PCM data")
            
            return@withContext normalizedPCM
            
        } catch (e: Exception) {
            android.util.Log.e("AudioCapture", "PCM extraction using MediaExtractor failed", e)
            return@withContext null
        }
    }

    /**
     * Test WAV header creation - for debugging purposes
     */
    fun testWavHeaderCreation() {
        android.util.Log.d("AudioCapture", "Testing WAV header creation...")
        
        // Create a small test audio data (1000 bytes)
        val testAudioData = ByteArray(1000) { (it % 256).toByte() }
        val header = createWavHeader(testAudioData.size, SAMPLE_RATE, 1)
        
        android.util.Log.d("AudioCapture", "Test header created: ${header.joinToString(" ") { "%02x".format(it) }}")
        
        // Create a test file
        val testFile = File(context.cacheDir, "test_wav_header.wav")
        try {
            val fileOutputStream = FileOutputStream(testFile)
            fileOutputStream.write(header)
            fileOutputStream.write(testAudioData)
            fileOutputStream.close()
            
            // Read it back and verify
            val readBack = testFile.readBytes()
            android.util.Log.d("AudioCapture", "Test file size: ${readBack.size}")
            android.util.Log.d("AudioCapture", "Test file header: ${readBack.take(44).joinToString(" ") { "%02x".format(it) }}")
            
            testFile.delete()
        } catch (e: Exception) {
            android.util.Log.e("AudioCapture", "Test WAV header creation failed", e)
        }
    }
    
    /**
     * Create sample audio file with non-silent content for testing
     */
    private suspend fun createSampleAudioFile(
        outputFile: File,
        durationMs: Long
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val sampleRate = SAMPLE_RATE
            val channels = 1
            val bitsPerSample = 16
            val bytesPerSample = bitsPerSample / 8
            val totalSamples = (sampleRate * durationMs / 1000).toInt()
            val dataSize = totalSamples * channels * bytesPerSample
            
            val header = createWavHeader(dataSize, SAMPLE_RATE, 1)
            val fileOutputStream = FileOutputStream(outputFile)
            
            // Write WAV header
            fileOutputStream.write(header)
            
            // Generate sample audio data with varying amplitudes (not silence)
            val audioData = ByteArray(dataSize)
            for (i in 0 until totalSamples) {
                // Generate a simple sine wave with some variation
                val time = i.toDouble() / sampleRate
                val frequency = 440.0 + (i % 100) * 2.0 // Varying frequency
                val amplitude = (Math.sin(2 * Math.PI * frequency * time) * 1000).toInt()
                
                // Convert to 16-bit PCM
                val sample = amplitude.coerceIn(-32768, 32767)
                audioData[i * 2] = (sample and 0xFF).toByte()
                audioData[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
            }
            
            fileOutputStream.write(audioData)
            fileOutputStream.close()
            
            android.util.Log.d("AudioCapture", "Created sample audio file with non-silent content: ${outputFile.length()} bytes")
            true
            
        } catch (e: Exception) {
            android.util.Log.e("AudioCapture", "Failed to create sample audio file", e)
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
            
            // Try different audio sources to capture system audio
            // VOICE_RECOGNITION is optimized for speech and may capture system audio better
            audioRecord = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT,
                    bufferSize
                )
            } catch (e: Exception) {
                android.util.Log.w("AudioCapture", "VOICE_RECOGNITION failed, trying MIC", e)
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT,
                    bufferSize
                )
            }
            
            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                return@withContext false
            }
            
            val audioData = ByteArray(bufferSize)
            val fileOutputStream = FileOutputStream(outputFile)
            val recordedData = mutableListOf<ByteArray>()
            
            audioRecord?.startRecording()
            isRecording = true
            
            val startTime = System.currentTimeMillis()
            val endTime = startTime + durationMs
            
            // Record audio data
            while (isRecording && System.currentTimeMillis() < endTime) {
                val bytesRead = audioRecord?.read(audioData, 0, audioData.size) ?: 0
                
                if (bytesRead > 0) {
                    recordedData.add(audioData.copyOf(bytesRead))
                }
                
                // Calculate and report progress
                val elapsed = System.currentTimeMillis() - startTime
                val progress = (elapsed.toFloat() / durationMs).coerceIn(0f, 1f)
                onProgress(progress)
                
                // Small delay to prevent excessive CPU usage
                kotlinx.coroutines.delay(50)
            }
            
            stopRecording()
            
            // Create WAV file with proper header
            val totalDataSize = recordedData.sumOf { it.size }
            val header = createWavHeader(totalDataSize, SAMPLE_RATE, 1)
            
            // Write header first
            fileOutputStream.write(header)
            
            // Write all recorded data
            recordedData.forEach { chunk ->
                fileOutputStream.write(chunk)
            }
            
            fileOutputStream.close()
            
            android.util.Log.d("AudioCapture", "Created WAV file with header, total size: ${header.size + totalDataSize} bytes, data size: $totalDataSize bytes")
            
            true
            
        } catch (e: Exception) {
            stopRecording()
            android.util.Log.e("AudioCapture", "Recording failed: ${e.message}", e)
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
     * Create a debug copy of audio file in external storage for analysis.
     */
    private fun createDebugCopy(sourceFile: File) {
        try {
            val externalDir = context.getExternalFilesDir(null)
            if (externalDir != null) {
                val debugFile = File(externalDir, "debug_${sourceFile.name}")
                sourceFile.copyTo(debugFile, overwrite = true)
                android.util.Log.d("AudioCapture", "Debug copy saved to: ${debugFile.absolutePath}")
            }
        } catch (e: Exception) {
            android.util.Log.e("AudioCapture", "Failed to create debug copy", e)
        }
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