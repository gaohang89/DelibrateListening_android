package com.example.myapplication.data.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.myapplication.domain.service.SpeechRecognitionConfig
import com.example.myapplication.domain.service.SpeechRecognitionResult
import com.example.myapplication.domain.service.SpeechToTextService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl
import org.json.JSONObject
import java.io.File
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton
import com.example.myapplication.domain.constants.AppConstants

/**
 * Implementation of SpeechToTextService using Android's built-in speech recognition.
 * Includes placeholder for cloud-based speech recognition.
 */
@Singleton
class SpeechToTextServiceImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : SpeechToTextService {
    
    private val config = SpeechRecognitionConfig()
    
    /**
     * Check if RECORD_AUDIO permission is granted
     */
    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    override suspend fun transcribeAudio(
        audioFile: File,
        useLocalFirst: Boolean
    ): Flow<SpeechRecognitionResult> = flow {
        try {
            if (!hasRecordAudioPermission()) {
                emit(SpeechRecognitionResult.Error("❌ Record audio permission required for speech recognition"))
                return@flow
            }
            
            if (!isAudioFile(audioFile)) {
                emit(SpeechRecognitionResult.Error("❌ Invalid audio file format"))
                return@flow
            }
            
            // Use Baidu API for cloud-based speech recognition
            transcribeWithBaiduAPI(audioFile).collect { result ->
                emit(result)
            }
            
        } catch (e: Exception) {
            emit(SpeechRecognitionResult.Error("❌ Speech recognition failed: ${e.message}", e))
        }
    }
    
    override suspend fun transcribeWithLocalRecognition(audioFile: File): Flow<SpeechRecognitionResult> = flow {
        // Use the Baidu API for local recognition as well
        transcribeWithBaiduAPI(audioFile).collect { result ->
            emit(result)
        }
    }
    
    private suspend fun transcribeWithBaiduAPI(audioFile: File): Flow<SpeechRecognitionResult> = flow {
        try {
            // Validate audio file
            if (!audioFile.exists()) {
                emit(SpeechRecognitionResult.Error("❌ Audio file does not exist"))
                return@flow
            }

            if (!isAudioFile(audioFile)) {
                emit(SpeechRecognitionResult.Error("❌ Invalid audio file format"))
                return@flow
            }

            // Check network connectivity
            if (!isNetworkAvailable()) {
                emit(SpeechRecognitionResult.Error("❌ No network connection available"))
                return@flow
            }

            // Emit processing state
            emit(SpeechRecognitionResult.Processing(0.1f))

            // Get access token
            val accessToken = try {
                getBaiduAccessToken()
            } catch (e: Exception) {
                emit(SpeechRecognitionResult.Error("❌ Failed to get access token: ${e.message}"))
                return@flow
            }
            
            if (accessToken.isNullOrEmpty()) {
                emit(SpeechRecognitionResult.Error("❌ Received empty access token from Baidu API"))
                return@flow
            }

            emit(SpeechRecognitionResult.Processing(0.3f))

            // Read complete WAV file and convert to 16kHz if needed
            val audioData = withContext(Dispatchers.IO) {
                val originalData = audioFile.readBytes()
                convertAudioTo16kHz(originalData)
            }

            // Check if audio contains actual content (not just silence)
            val hasAudioContent = checkAudioContent(audioData)
            if (!hasAudioContent) {
                emit(SpeechRecognitionResult.Error("❌ Audio file contains no speech content (silence detected)"))
                return@flow
            }

            emit(SpeechRecognitionResult.Processing(0.5f))

            emit(SpeechRecognitionResult.Processing(0.7f))

            // Make API request with raw audio data
            val result = try {
                callBaiduSpeechAPI(audioData, accessToken)
            } catch (e: Exception) {
                emit(SpeechRecognitionResult.Error("❌ Speech API call failed: ${e.message}"))
                return@flow
            }

            emit(SpeechRecognitionResult.Processing(0.9f))

            if (result != null) {
                emit(SpeechRecognitionResult.Success(result.first, result.second))
            } else {
                emit(SpeechRecognitionResult.Error("❌ Speech recognition returned no result"))
            }

        } catch (e: Exception) {
            Log.e(TAG, "Baidu API transcription failed", e)
            emit(SpeechRecognitionResult.Error("❌ Transcription failed: ${e.message}", e))
        }
    }
    
    /**
     * Transcribe raw PCM audio data directly (optimization for PCM sources)
     */
    suspend fun transcribeRawPCM(pcmData: ByteArray): Flow<SpeechRecognitionResult> = flow {
        try {
            // Check network connectivity
            if (!isNetworkAvailable()) {
                emit(SpeechRecognitionResult.Error("❌ No network connection available"))
                return@flow
            }

            // Emit processing state
            emit(SpeechRecognitionResult.Processing(0.1f))

            // Get access token
            val accessToken = try {
                getBaiduAccessToken()
            } catch (e: Exception) {
                emit(SpeechRecognitionResult.Error("❌ Failed to get access token: ${e.message}"))
                return@flow
            }
            
            if (accessToken.isNullOrEmpty()) {
                emit(SpeechRecognitionResult.Error("❌ Received empty access token from Baidu API"))
                return@flow
            }

            emit(SpeechRecognitionResult.Processing(0.3f))

            // Convert raw PCM to 16kHz mono if needed and create WAV header
            val audioData = withContext(Dispatchers.IO) {
                convertPCMTo16kHzWAV(pcmData)
            }

            // Check if audio contains actual content (not just silence)
            val hasAudioContent = checkAudioContent(audioData)
            if (!hasAudioContent) {
                emit(SpeechRecognitionResult.Error("❌ Audio contains no speech content (silence detected)"))
                return@flow
            }

            emit(SpeechRecognitionResult.Processing(0.5f))

            emit(SpeechRecognitionResult.Processing(0.7f))

            // Make API request with audio data
            val result = try {
                callBaiduSpeechAPI(audioData, accessToken)
            } catch (e: Exception) {
                emit(SpeechRecognitionResult.Error("❌ Speech API call failed: ${e.message}"))
                return@flow
            }

            emit(SpeechRecognitionResult.Processing(0.9f))

            if (result != null) {
                emit(SpeechRecognitionResult.Success(result.first, result.second))
            } else {
                emit(SpeechRecognitionResult.Error("❌ Speech recognition returned no result"))
            }

        } catch (e: Exception) {
            Log.e(TAG, "Raw PCM transcription failed", e)
            emit(SpeechRecognitionResult.Error("❌ Transcription failed: ${e.message}", e))
        }
    }
    
    /**
     * Get audio file duration in milliseconds
     */
    private fun getAudioDuration(audioFile: File): Long {
        return try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(audioFile.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            retriever.release()
            duration
        } catch (e: Exception) {
            0L
        }
    }
    
    // This method is no longer needed with the mock implementation
    // In a real implementation, this would be replaced with actual cloud service calls
    private suspend fun callCloudSpeechService(audioFile: File): String {
        return withContext(Dispatchers.IO) {
            try {
                // Get access token first
                val accessToken = getBaiduAccessToken()
                if (accessToken == null) {
                    Log.e(TAG, "Failed to get Baidu access token")
                    return@withContext "Failed to get access token"
                }
                
                // Try with original WAV file first, then fallback to PCM extraction
                val wavData = audioFile.readBytes()
                Log.d(TAG, "Using original WAV file, size: ${wavData.size} bytes")
                
                // Call Baidu Speech API with WAV format
                val result = callBaiduSpeechAPI(wavData, accessToken, "wav")
                if (result != null) {
                    return@withContext result.first
                }
                
                // Fallback: Extract PCM data from WAV file
                Log.d(TAG, "WAV format failed, trying PCM extraction...")
                val pcmData = extractPCMFromWAV(audioFile)
                Log.d(TAG, "Extracted PCM data size: ${pcmData.size} bytes")
                
                // Call Baidu Speech API with PCM format
                val pcmResult = callBaiduSpeechAPI(pcmData, accessToken, "pcm")
                pcmResult?.first ?: "Speech recognition failed"
            } catch (e: Exception) {
                Log.e(TAG, "Error in cloud speech service", e)
                "Speech recognition error: ${e.message}"
            }
        }
    }
    
    override suspend fun transcribeWithCloudRecognition(audioFile: File): Flow<SpeechRecognitionResult> = flow {
        // Use the Baidu API for cloud recognition
        transcribeWithBaiduAPI(audioFile).collect { result ->
            emit(result)
        }
    }
    
    override fun isLocalRecognitionAvailable(): Boolean {
        return try {
            // For Baidu API, we consider it available if we have network connectivity
            isNetworkAvailable()
        } catch (e: Exception) {
            false
        }
    }
    
    override fun isCloudRecognitionAvailable(): Boolean {
        return isNetworkAvailable()
    }

    override suspend fun transcribeRawPCM(
        pcmData: ByteArray,
        useLocalFirst: Boolean
    ): Flow<SpeechRecognitionResult> = flow {
        emit(SpeechRecognitionResult.Started)
        emit(SpeechRecognitionResult.Processing(0.1f))
        
        try {
            if (!isNetworkAvailable()) {
                emit(SpeechRecognitionResult.Error("No network connection available for PCM transcription"))
                return@flow
            }
            
            if (!hasRecordAudioPermission()) {
                emit(SpeechRecognitionResult.Error("Record audio permission required for PCM transcription"))
                return@flow
            }
            
            emit(SpeechRecognitionResult.Processing(0.3f))
            
            // Get access token
            val accessToken = getBaiduAccessToken()
            if (accessToken.isNullOrEmpty()) {
                emit(SpeechRecognitionResult.Error("Failed to get access token for PCM transcription"))
                return@flow
            }
            
            emit(SpeechRecognitionResult.Processing(0.5f))
            
            // Convert PCM to WAV format for Baidu API
            val wavData = convertPCMTo16kHzWAV(pcmData)
            
            emit(SpeechRecognitionResult.Processing(0.7f))
            
            // Check if audio has content
            if (!checkAudioContent(wavData)) {
                emit(SpeechRecognitionResult.Error("No speech detected in PCM audio"))
                return@flow
            }
            
            emit(SpeechRecognitionResult.Processing(0.8f))
            
            // Call Baidu API
            val result = callBaiduSpeechAPI(wavData, accessToken)
            
            if (result != null && result.first.isNotEmpty()) {
                emit(SpeechRecognitionResult.Success(result.first, result.second))
            } else {
                emit(SpeechRecognitionResult.Error("No speech detected in PCM audio"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "PCM transcription failed: ${e.message}", e)
            emit(SpeechRecognitionResult.Error("PCM transcription failed: ${e.message}", e))
        }
    }

    private suspend fun getBaiduAccessToken(): String? {
        return try {
            withContext(Dispatchers.IO) {
                val client = OkHttpClient()
                val url = "https://aip.baidubce.com/oauth/2.0/token?grant_type=client_credentials&client_id=$BAIDU_API_KEY&client_secret=$BAIDU_SECRET_KEY"
                
                Log.d(TAG, "Attempting to get Baidu access token from: $url")
                
                val request = Request.Builder()
                    .url(url)
                    .build()

                val response = client.newCall(request).execute()
                if (response.isSuccessful) {
                    val responseBody = response.body?.string()
                    val json = JSONObject(responseBody ?: "")
                    val token = json.optString("access_token", "")
                    Log.d(TAG, "Successfully obtained Baidu access token")
                    token
                } else {
                    val errorMsg = "HTTP ${response.code}: ${response.message}"
                    Log.e(TAG, "Failed to get access token: $errorMsg")
                    throw Exception("Access token request failed: $errorMsg")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting access token: ${e.javaClass.simpleName}: ${e.message}", e)
            throw Exception("Network error getting access token: ${e.message}")
        }
    }

    private suspend fun callBaiduSpeechAPI(audioData: ByteArray, accessToken: String, format: String = "wav"): Pair<String, Float>? {
        return withContext(Dispatchers.IO) {
            try {
                val client = OkHttpClient()
                
                // Log audio data details for debugging
                Log.d(TAG, "Sending audio data: size=${audioData.size} bytes")
                Log.d(TAG, "Audio data sample rate: 16000, channels: 1, format: WAV")
                
                // Use the correct Baidu API endpoint - server_api as shown in working demo
                val url = "https://vop.baidu.com/server_api"
                Log.d(TAG, "Baidu API URL: $url")
                
                // Save extracted audio file for debugging - both in cache and Downloads
                val timestamp = System.currentTimeMillis()
                val extractedFile = File(context.cacheDir, "extracted_audio_${timestamp}.wav")
                try {
                    extractedFile.writeBytes(audioData)
                    Log.d(TAG, "Step 1: Saved extracted audio to ${extractedFile.absolutePath}")
                    Log.d(TAG, "Step 1: Extracted audio size: ${audioData.size} bytes")
                    
                    // Also save to Downloads folder for easy access
                    saveAudioToDownloads(audioData, "extracted_audio_${timestamp}.wav")
                    
                    // Log WAV header bytes for inspection
                    val headerBytes = audioData.take(44).map { String.format("%02X", it) }.joinToString(" ")
                    Log.d(TAG, "Step 1: WAV header bytes: $headerBytes")
                    
                    // Log some audio data bytes after header
                    if (audioData.size > 100) {
                        val audioSample = audioData.drop(44).take(20).map { String.format("%02X", it) }.joinToString(" ")
                        Log.d(TAG, "Step 1: Audio data sample: $audioSample")
                    }
                    
                    // Check for actual audio content in the file
                    var nonZeroBytes = 0
                    for (i in 44 until minOf(1044, audioData.size)) {
                        if (audioData[i] != 0.toByte()) nonZeroBytes++
                    }
                    Log.d(TAG, "Step 1: Extracted file has $nonZeroBytes non-zero audio bytes in first 1000 audio bytes")
                    
                    // Analyze audio quality metrics
                    analyzeAudioQuality(audioData)
                    
                } catch (e: Exception) {
                    Log.e(TAG, "Step 1: Failed to save extracted audio file", e)
                }
                
                // Save audio data before API call (same as extracted, but for verification)
                val preApiTimestamp = System.currentTimeMillis()
                val preApiFile = File(context.cacheDir, "pre_api_audio_${preApiTimestamp}.wav")
                try {
                    preApiFile.writeBytes(audioData)
                    Log.d(TAG, "Step 2: Saved pre-API audio to ${preApiFile.absolutePath}")
                    
                    // Also save to Downloads for comparison
                    saveAudioToDownloads(audioData, "pre_api_audio_${preApiTimestamp}.wav")
                    
                } catch (e: Exception) {
                    Log.e(TAG, "Step 2: Failed to save pre-API audio file", e)
                }
                
                // Base64 encode the audio data as required by Baidu API
                val base64Audio = android.util.Base64.encodeToString(audioData, android.util.Base64.NO_WRAP)
                Log.d(TAG, "Base64 encoded audio length: ${base64Audio.length}")
                Log.d(TAG, "Audio data size: ${audioData.size} bytes")
                
                // Create JSON request body - send complete WAV file as in working demo
                val jsonBody = JSONObject().apply {
                    put("format", "wav")  // Use wav format since we're sending complete WAV file
                    put("rate", 16000)  // Must be integer, not string
                    put("channel", 1)   // Must be integer, not string
                    put("cuid", "uyahqIxDjI4BgyiThSBywGM7cg0aKc0D")  // Use same cuid as working demo
                    put("dev_pid", 1737)  // Use 1737 for English - matches working Python test
                    put("token", accessToken)
                    put("len", audioData.size)  // Length of complete WAV file in bytes
                    put("speech", base64Audio)  // Base64 encoded complete WAV file
                }
                
                // Save JSON request body for debugging
                val jsonTimestamp = System.currentTimeMillis()
                val jsonFile = File(context.cacheDir, "api_request_${jsonTimestamp}.json")
                try {
                    val jsonString = jsonBody.toString(2)
                    jsonFile.writeText(jsonString)
                    Log.d(TAG, "Step 3: Saved JSON request to ${jsonFile.absolutePath}")
                    Log.d(TAG, "Step 3: JSON request size: ${jsonString.length} characters")
                    
                    // Also save to Downloads for easy access
                    saveJsonToDownloads(jsonString, "api_request_${jsonTimestamp}.json")
                    
                } catch (e: Exception) {
                    Log.e(TAG, "Step 3: Failed to save JSON request", e)
                }
                
                val requestBody = jsonBody.toString().toRequestBody("application/json".toMediaType())
                
                val request = Request.Builder()
                    .url(url)
                    .post(requestBody)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "application/json")
                    .build()
                
                val response = client.newCall(request).execute()
                val responseBody = response.body?.string() ?: ""
                
                Log.d(TAG, "Baidu API response: $responseBody")
                
                // Save API response for debugging
                try {
                    saveJsonToDownloads(responseBody, "api_response_${jsonTimestamp}.json")
                    Log.d(TAG, "Step 4: Saved API response to Downloads")
                } catch (e: Exception) {
                    Log.e(TAG, "Step 4: Failed to save API response", e)
                }
                
                if (!response.isSuccessful) {
                    val errorMsg = "HTTP ${response.code}: ${response.message} - $responseBody"
                    Log.e(TAG, "Baidu API HTTP error: $errorMsg")
                    throw Exception("Baidu Speech API HTTP error: $errorMsg")
                }
                
                val jsonResponse = JSONObject(responseBody)
                if (jsonResponse.has("err_no") && jsonResponse.getInt("err_no") == 0) {
                    val result = jsonResponse.optJSONArray("result")?.getString(0) ?: ""
                    Log.d(TAG, "Recognition successful: $result")
                    
                    // Log summary of saved debug files
                    Log.i(TAG, "🔍 DEBUG FILES SUMMARY:")
                    Log.i(TAG, "   📁 Check Downloads folder for:")
                    Log.i(TAG, "   🎵 extracted_audio_${timestamp}.wav - Original processed audio")
                    Log.i(TAG, "   🎵 pre_api_audio_${preApiTimestamp}.wav - Audio sent to API")
                    Log.i(TAG, "   📄 api_request_${jsonTimestamp}.json - API request payload")
                    Log.i(TAG, "   📄 api_response_${jsonTimestamp}.json - API response")
                    Log.i(TAG, "   💡 Compare audio files to check if quality degradation occurs during processing")
                    
                    Pair(result, 1.0f) // Default confidence
                } else {
                    val errorNo = jsonResponse.optInt("err_no", -1)
                    val errorMsg = jsonResponse.optString("err_msg", "Unknown error")
                    val fullError = "Baidu API error $errorNo: $errorMsg"
                    Log.e(TAG, fullError)
                    
                    // Still save debug files even on error
                    Log.i(TAG, "🔍 DEBUG FILES SAVED (Error Case):")
                    Log.i(TAG, "   📁 Check Downloads folder for debug files to analyze the issue")
                    
                    throw Exception(fullError)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error calling Baidu Speech API: ${e.javaClass.simpleName}: ${e.message}", e)
                throw Exception("Speech API network error: ${e.message}")
            }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = connectivityManager.activeNetwork ?: return false
            val networkCapabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } else {
            @Suppress("DEPRECATION")
            val activeNetworkInfo = connectivityManager.activeNetworkInfo
            @Suppress("DEPRECATION")
            activeNetworkInfo?.isConnected == true
        }
    }

    private fun getDeviceId(): String {
        return UUID.randomUUID().toString()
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

    private fun extractPCMFromWAV(file: File): ByteArray {
        val allBytes = file.readBytes()
        
        // WAV header is typically 44 bytes
        // Check if it's a valid WAV file by looking for "RIFF" and "WAVE" markers
        if (allBytes.size < 44) {
            Log.w(TAG, "File too small to be a valid WAV file, returning as-is")
            return allBytes
        }
        
        // Check for RIFF header
        val riffHeader = String(allBytes.sliceArray(0..3))
        val waveHeader = String(allBytes.sliceArray(8..11))
        
        if (riffHeader != "RIFF" || waveHeader != "WAVE") {
            Log.w(TAG, "Not a valid WAV file, returning as-is")
            return allBytes
        }
        
        // Find the "data" chunk
        var dataOffset = 12
        while (dataOffset < allBytes.size - 8) {
            val chunkId = String(allBytes.sliceArray(dataOffset..dataOffset + 3))
            val chunkSize = ByteArray(4)
            System.arraycopy(allBytes, dataOffset + 4, chunkSize, 0, 4)
            val size = java.nio.ByteBuffer.wrap(chunkSize).order(java.nio.ByteOrder.LITTLE_ENDIAN).int
            
            if (chunkId == "data") {
                // Found data chunk, return PCM data
                val pcmStart = dataOffset + 8
                val pcmData = allBytes.sliceArray(pcmStart until pcmStart + size)
                Log.d(TAG, "Extracting PCM data from offset $pcmStart, size: $size bytes")
                
                // Check if audio data contains actual sound (not just silence)
                val hasAudioContent = checkAudioContent(pcmData)
                Log.d(TAG, "Audio content validation: hasContent=$hasAudioContent")
                
                return pcmData
            }
            
            dataOffset += 8 + size
        }
        
        Log.w(TAG, "No data chunk found in WAV file, returning as-is")
        return allBytes
    }
    
    private fun checkAudioContent(pcmData: ByteArray): Boolean {
        if (pcmData.size < 100) return false
        
        // Skip WAV header (44 bytes) and check actual audio data
        val audioStart = if (pcmData.size > 44 && 
            pcmData[0] == 'R'.code.toByte() && 
            pcmData[1] == 'I'.code.toByte() && 
            pcmData[2] == 'F'.code.toByte() && 
            pcmData[3] == 'F'.code.toByte()) {
            44 // Skip WAV header
        } else {
            0 // Raw PCM data
        }
        
        // Check for non-zero audio content
        var nonZeroSamples = 0
        val samplesToCheck = minOf(1000, (pcmData.size - audioStart) / 2)
        
        for (i in 0 until samplesToCheck) {
            val sampleIndex = audioStart + i * 2
            if (sampleIndex + 1 < pcmData.size) {
                val sample = ((pcmData[sampleIndex + 1].toInt() shl 8) or (pcmData[sampleIndex].toInt() and 0xFF)).toShort()
                if (kotlin.math.abs(sample.toInt()) > 100) { // Threshold for non-silence
                    nonZeroSamples++
                }
            }
        }
        
        val nonSilenceRatio = nonZeroSamples.toFloat() / samplesToCheck
        Log.d(TAG, "Audio content check: $nonZeroSamples/$samplesToCheck non-zero samples (${(nonSilenceRatio * 100).toInt()}%)")
        
        return nonSilenceRatio > AppConstants.Audio.MIN_NON_SILENCE_RATIO // At least 1% non-silence
    }
    
    /**
     * Convert audio to 16kHz mono sample rate if needed
     */
    private fun convertAudioTo16kHz(wavData: ByteArray): ByteArray {
        if (wavData.size < 44) {
            Log.w(TAG, "Audio data too small to contain WAV header")
            return wavData
        }
        
        // Check if it's a valid WAV file
        if (wavData[0] != 'R'.code.toByte() || wavData[1] != 'I'.code.toByte() || 
            wavData[2] != 'F'.code.toByte() || wavData[3] != 'F'.code.toByte()) {
            Log.w(TAG, "Not a valid WAV file")
            return wavData
        }
        
        // Extract channels from WAV header (bytes 22-23, little endian)
        val originalChannels = ((wavData[23].toInt() and 0xFF) shl 8) or
                              (wavData[22].toInt() and 0xFF)
        
        // Extract sample rate from WAV header (bytes 24-27, little endian)
        val originalSampleRate = ((wavData[27].toInt() and 0xFF) shl 24) or
                                ((wavData[26].toInt() and 0xFF) shl 16) or
                                ((wavData[25].toInt() and 0xFF) shl 8) or
                                (wavData[24].toInt() and 0xFF)
        
        Log.d(TAG, "Original audio: $originalSampleRate Hz, $originalChannels channels")
        
        // If already 16kHz mono, return as is
        if (originalSampleRate == AppConstants.Audio.SAMPLE_RATE_16KHZ && originalChannels == AppConstants.Audio.CHANNELS_MONO) {
            Log.d(TAG, "Audio already at 16kHz mono, no conversion needed")
            return wavData
        }
        
        // Extract audio data (skip 44-byte header)
        val audioDataStart = 44
        val originalAudioData = wavData.sliceArray(audioDataStart until wavData.size)
        
        // Calculate downsample ratio
        val downsampleRatio = originalSampleRate / AppConstants.Audio.SAMPLE_RATE_16KHZ
        if (downsampleRatio <= 0) {
            Log.w(TAG, "Cannot downsample from $originalSampleRate to ${AppConstants.Audio.SAMPLE_RATE_16KHZ} Hz")
            return wavData
        }
        
        Log.d(TAG, "Converting: $originalSampleRate Hz -> 16kHz, $originalChannels channels -> mono, downsample ratio: $downsampleRatio")
        
        // Process audio data: downsample and convert to mono
        val downsampledData = mutableListOf<Byte>()
        val bytesPerSample = 2 // 16-bit
        val bytesPerFrame = originalChannels * bytesPerSample
        
        var i = 0
        while (i < originalAudioData.size - bytesPerFrame + 1) {
            // Convert stereo to mono by averaging channels (if stereo)
            val sample = if (originalChannels == 2) {
                // Read left and right channels (16-bit little endian)
                val leftSample = ((originalAudioData[i + 1].toInt() and 0xFF) shl 8) or
                               (originalAudioData[i].toInt() and 0xFF)
                val rightSample = ((originalAudioData[i + 3].toInt() and 0xFF) shl 8) or
                                (originalAudioData[i + 2].toInt() and 0xFF)
                
                // Convert to signed 16-bit
                val leftSigned = if (leftSample > 32767) leftSample - 65536 else leftSample
                val rightSigned = if (rightSample > 32767) rightSample - 65536 else rightSample
                
                // Average the channels
                (leftSigned + rightSigned) / 2
            } else {
                // Mono: just read the sample
                val sample = ((originalAudioData[i + 1].toInt() and 0xFF) shl 8) or
                           (originalAudioData[i].toInt() and 0xFF)
                if (sample > 32767) sample - 65536 else sample
            }
            
            // Convert back to unsigned 16-bit and store as little endian
            val unsignedSample = if (sample < 0) sample + 65536 else sample
            downsampledData.add((unsignedSample and 0xFF).toByte())
            downsampledData.add(((unsignedSample shr 8) and 0xFF).toByte())
            
            // Skip samples according to downsample ratio
            i += downsampleRatio * bytesPerFrame
        }
        
        val newAudioData = downsampledData.toByteArray()
        Log.d(TAG, "Converted audio: ${originalAudioData.size} -> ${newAudioData.size} bytes")
        
        // Create new WAV header with 16kHz mono
        val newWavData = ByteArray(44 + newAudioData.size)
        
        // Copy original header
        System.arraycopy(wavData, 0, newWavData, 0, 44)
        
        // Update channels to mono (bytes 22-23)
        newWavData[22] = 1 // 1 channel (mono)
        newWavData[23] = 0
        
        // Update sample rate in header (bytes 24-27)
        newWavData[24] = (16000 and 0xFF).toByte()
        newWavData[25] = ((16000 shr 8) and 0xFF).toByte()
        newWavData[26] = ((16000 shr 16) and 0xFF).toByte()
        newWavData[27] = ((16000 shr 24) and 0xFF).toByte()
        
        // Update byte rate (sample rate * channels * bytes per sample) - bytes 28-31
        val byteRate = 16000 * 1 * 2 // 16kHz, mono, 16-bit
        newWavData[28] = (byteRate and 0xFF).toByte()
        newWavData[29] = ((byteRate shr 8) and 0xFF).toByte()
        newWavData[30] = ((byteRate shr 16) and 0xFF).toByte()
        newWavData[31] = ((byteRate shr 24) and 0xFF).toByte()
        
        // Update block align (channels * bytes per sample) - bytes 32-33
        val blockAlign = 1 * 2 // mono, 16-bit
        newWavData[32] = (blockAlign and 0xFF).toByte()
        newWavData[33] = ((blockAlign shr 8) and 0xFF).toByte()
        
        // Update file size in header (bytes 4-7)
        val newFileSize = 36 + newAudioData.size
        newWavData[4] = (newFileSize and 0xFF).toByte()
        newWavData[5] = ((newFileSize shr 8) and 0xFF).toByte()
        newWavData[6] = ((newFileSize shr 16) and 0xFF).toByte()
        newWavData[7] = ((newFileSize shr 24) and 0xFF).toByte()
        
        // Update data chunk size (bytes 40-43)
        newWavData[40] = (newAudioData.size and 0xFF).toByte()
        newWavData[41] = ((newAudioData.size shr 8) and 0xFF).toByte()
        newWavData[42] = ((newAudioData.size shr 16) and 0xFF).toByte()
        newWavData[43] = ((newAudioData.size shr 24) and 0xFF).toByte()
        
        // Copy converted audio data
        System.arraycopy(newAudioData, 0, newWavData, 44, newAudioData.size)
        
        Log.d(TAG, "Successfully converted audio to 16kHz mono: ${newWavData.size} bytes")
        return newWavData
    }
    
    /**
     * Convert raw PCM data to 16kHz mono WAV format
     * Assumes input PCM is 16-bit signed little endian
     */
    private fun convertPCMTo16kHzWAV(pcmData: ByteArray): ByteArray {
        Log.d(TAG, "Converting raw PCM to 16kHz WAV: ${pcmData.size} bytes")
        
        // For now, assume the PCM data is already at the correct format (16kHz, mono, 16-bit)
        // In a real implementation, you might need to resample the PCM data
        
        // Create WAV header for 16kHz mono 16-bit PCM
        val sampleRate = 16000
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val fileSize = 36 + dataSize
        
        val wavHeader = ByteArray(44)
        
        // RIFF header
        wavHeader[0] = 'R'.code.toByte()
        wavHeader[1] = 'I'.code.toByte()
        wavHeader[2] = 'F'.code.toByte()
        wavHeader[3] = 'F'.code.toByte()
        
        // File size (little endian)
        wavHeader[4] = (fileSize and 0xFF).toByte()
        wavHeader[5] = ((fileSize shr 8) and 0xFF).toByte()
        wavHeader[6] = ((fileSize shr 16) and 0xFF).toByte()
        wavHeader[7] = ((fileSize shr 24) and 0xFF).toByte()
        
        // WAVE header
        wavHeader[8] = 'W'.code.toByte()
        wavHeader[9] = 'A'.code.toByte()
        wavHeader[10] = 'V'.code.toByte()
        wavHeader[11] = 'E'.code.toByte()
        
        // fmt chunk
        wavHeader[12] = 'f'.code.toByte()
        wavHeader[13] = 'm'.code.toByte()
        wavHeader[14] = 't'.code.toByte()
        wavHeader[15] = ' '.code.toByte()
        
        // fmt chunk size (16 for PCM)
        wavHeader[16] = 16
        wavHeader[17] = 0
        wavHeader[18] = 0
        wavHeader[19] = 0
        
        // Audio format (1 for PCM)
        wavHeader[20] = 1
        wavHeader[21] = 0
        
        // Number of channels
        wavHeader[22] = (channels and 0xFF).toByte()
        wavHeader[23] = ((channels shr 8) and 0xFF).toByte()
        
        // Sample rate
        wavHeader[24] = (sampleRate and 0xFF).toByte()
        wavHeader[25] = ((sampleRate shr 8) and 0xFF).toByte()
        wavHeader[26] = ((sampleRate shr 16) and 0xFF).toByte()
        wavHeader[27] = ((sampleRate shr 24) and 0xFF).toByte()
        
        // Byte rate
        wavHeader[28] = (byteRate and 0xFF).toByte()
        wavHeader[29] = ((byteRate shr 8) and 0xFF).toByte()
        wavHeader[30] = ((byteRate shr 16) and 0xFF).toByte()
        wavHeader[31] = ((byteRate shr 24) and 0xFF).toByte()
        
        // Block align
        wavHeader[32] = (blockAlign and 0xFF).toByte()
        wavHeader[33] = ((blockAlign shr 8) and 0xFF).toByte()
        
        // Bits per sample
        wavHeader[34] = (bitsPerSample and 0xFF).toByte()
        wavHeader[35] = ((bitsPerSample shr 8) and 0xFF).toByte()
        
        // data chunk
        wavHeader[36] = 'd'.code.toByte()
        wavHeader[37] = 'a'.code.toByte()
        wavHeader[38] = 't'.code.toByte()
        wavHeader[39] = 'a'.code.toByte()
        
        // Data size
        wavHeader[40] = (dataSize and 0xFF).toByte()
        wavHeader[41] = ((dataSize shr 8) and 0xFF).toByte()
        wavHeader[42] = ((dataSize shr 16) and 0xFF).toByte()
        wavHeader[43] = ((dataSize shr 24) and 0xFF).toByte()
        
        // Combine header and PCM data
        val wavData = ByteArray(44 + dataSize)
        System.arraycopy(wavHeader, 0, wavData, 0, 44)
        System.arraycopy(pcmData, 0, wavData, 44, dataSize)
        
        Log.d(TAG, "Successfully created WAV from PCM: ${wavData.size} bytes (${pcmData.size} PCM + 44 header)")
        return wavData
    }

    /**
     * Save audio file to Downloads folder for easy access and debugging
     */
    private fun saveAudioToDownloads(audioData: ByteArray, filename: String) {
        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }
            
            val downloadFile = File(downloadsDir, filename)
            downloadFile.writeBytes(audioData)
            
            Log.i(TAG, "✅ Audio file saved to Downloads: ${downloadFile.absolutePath}")
            Log.i(TAG, "📁 You can now access the audio file at: ${downloadFile.absolutePath}")
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to save audio to Downloads folder", e)
        }
    }
    
    /**
     * Save JSON data to Downloads folder for debugging
     */
    private fun saveJsonToDownloads(jsonData: String, filename: String) {
        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }
            
            val downloadFile = File(downloadsDir, filename)
            downloadFile.writeText(jsonData)
            
            Log.i(TAG, "✅ JSON file saved to Downloads: ${downloadFile.absolutePath}")
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to save JSON to Downloads folder", e)
        }
    }
    
    /**
     * Analyze audio quality metrics for debugging
     */
    private fun analyzeAudioQuality(audioData: ByteArray) {
        try {
            if (audioData.size < 44) {
                Log.w(TAG, "⚠️ Audio file too small for analysis")
                return
            }
            
            // Skip WAV header (44 bytes) and analyze audio content
            val audioContent = audioData.drop(44)
            
            // Calculate RMS (Root Mean Square) for volume analysis
            var sumSquares = 0.0
            var maxAmplitude = 0
            var minAmplitude = 0
            var silentSamples = 0
            
            for (i in audioContent.indices step 2) {
                if (i + 1 < audioContent.size) {
                    // Convert 16-bit PCM sample (little-endian)
                    val sample = (audioContent[i].toInt() and 0xFF) or 
                                ((audioContent[i + 1].toInt() and 0xFF) shl 8)
                    val signedSample = if (sample > 32767) sample - 65536 else sample
                    
                    sumSquares += (signedSample * signedSample).toDouble()
                    maxAmplitude = maxOf(maxAmplitude, kotlin.math.abs(signedSample))
                    minAmplitude = minOf(minAmplitude, kotlin.math.abs(signedSample))
                    
                    if (kotlin.math.abs(signedSample) < 100) { // Very quiet threshold
                        silentSamples++
                    }
                }
            }
            
            val numSamples = audioContent.size / 2
            val rms = kotlin.math.sqrt(sumSquares / numSamples)
            val silencePercentage = (silentSamples.toDouble() / numSamples) * 100
            
            Log.i(TAG, "🔊 Audio Quality Analysis:")
            Log.i(TAG, "   📊 RMS Level: ${String.format("%.2f", rms)} (higher = louder)")
            Log.i(TAG, "   📈 Max Amplitude: $maxAmplitude / 32767 (${String.format("%.1f", (maxAmplitude.toDouble() / 32767) * 100)}%)")
            Log.i(TAG, "   🔇 Silence: ${String.format("%.1f", silencePercentage)}% of samples")
            Log.i(TAG, "   📏 Duration: ~${String.format("%.1f", numSamples / 16000.0)} seconds")
            
            // Quality assessment
            when {
                rms < 100 -> Log.w(TAG, "⚠️ Audio seems very quiet - may affect recognition quality")
                rms > 10000 -> Log.w(TAG, "⚠️ Audio seems very loud - may be clipped")
                silencePercentage > 80 -> Log.w(TAG, "⚠️ Audio contains mostly silence - may affect recognition")
                else -> Log.i(TAG, "✅ Audio quality appears acceptable")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to analyze audio quality", e)
        }
    }

    companion object {
        private const val TAG = "SpeechToTextService"
        private const val BAIDU_API_KEY = "pBOcyTj3UTbsY7ByM6nAQ9I1"
        private const val BAIDU_SECRET_KEY = "8O8Nmw1ZNeSEJLgDP4yYNUw15MwymQBp"
    }
}