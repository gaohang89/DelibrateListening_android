package com.example.myapplication.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.delay
import com.example.myapplication.domain.constants.AppConstants
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Utility class for debugging TTS issues on real devices.
 * Provides comprehensive diagnostics and testing capabilities.
 */
class TTSDebugger(private val context: Context) {
    
    companion object {
        private const val TAG = "TTSDebugger"
        private const val TEST_TEXT = "Hello, this is a test of the text to speech system."
        private const val DEBUG_TIMEOUT_MS = AppConstants.Timeouts.TTS_DEBUG_TIMEOUT_MS
        private const val DELAY_BETWEEN_CHECKS_MS = AppConstants.Debug.DELAY_BETWEEN_CHECKS_MS
    }
    
    /**
     * Performs comprehensive TTS diagnostics
     */
    suspend fun performDiagnostics(): TTSDiagnosticResult {
        Log.d(TAG, "Starting TTS diagnostics...")
        
        val results = mutableListOf<String>()
        var hasErrors = false
        
        // Device information
        results.add("=== Device Information ===")
        results.add("Manufacturer: ${Build.MANUFACTURER}")
        results.add("Model: ${Build.MODEL}")
        results.add("Android Version: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        results.add("")
        
        // Check TTS availability
        results.add("=== TTS Availability Check ===")
        val ttsAvailable = checkTTSAvailability()
        results.add("TTS Available: $ttsAvailable")
        if (!ttsAvailable) {
            hasErrors = true
            results.add("ERROR: No TTS engines found on device")
        }
        results.add("")
        
        // Check TTS engines
        results.add("=== TTS Engines ===")
        val engineInfo = getTTSEngineInfo()
        results.addAll(engineInfo)
        results.add("")
        
        // Check audio system
        results.add("=== Audio System Check ===")
        val audioInfo = getAudioSystemInfo()
        results.addAll(audioInfo)
        results.add("")
        
        // Test TTS initialization
        results.add("=== TTS Initialization Test ===")
        val initResult = testTTSInitialization()
        results.addAll(initResult.messages)
        if (!initResult.success) {
            hasErrors = true
        }
        results.add("")
        
        // Test TTS synthesis
        if (initResult.success) {
            results.add("=== TTS Synthesis Test ===")
            val synthesisResult = testTTSSynthesis()
            results.addAll(synthesisResult.messages)
            if (!synthesisResult.success) {
                hasErrors = true
            }
        }
        
        return TTSDiagnosticResult(
            success = !hasErrors,
            messages = results,
            deviceInfo = getDeviceInfo(),
            recommendations = generateRecommendations(hasErrors, results)
        )
    }
    
    private fun checkTTSAvailability(): Boolean {
        return try {
            val checkIntent = Intent()
            checkIntent.action = TextToSpeech.Engine.ACTION_CHECK_TTS_DATA
            val activities = context.packageManager.queryIntentActivities(
                checkIntent, 
                PackageManager.MATCH_DEFAULT_ONLY
            )
            activities.isNotEmpty()
        } catch (e: Exception) {
            Log.e(TAG, "Error checking TTS availability", e)
            false
        }
    }
    
    private fun getTTSEngineInfo(): List<String> {
        val results = mutableListOf<String>()
        
        try {
            val tts = TextToSpeech(context, null)
            val engines = tts.engines ?: emptyList()
            val defaultEngine = tts.defaultEngine
            
            results.add("Default Engine: $defaultEngine")
            results.add("Available Engines: ${engines.size}")
            
            engines.forEach { engine ->
                results.add("  - ${engine.name} (${engine.label})")
            }
            
            tts.shutdown()
        } catch (e: Exception) {
            results.add("ERROR: Failed to get engine info - ${e.message}")
            Log.e(TAG, "Error getting TTS engine info", e)
        }
        
        return results
    }
    
    private fun getAudioSystemInfo(): List<String> {
        val results = mutableListOf<String>()
        
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            
            results.add("Audio Mode: ${audioManager.mode}")
            results.add("Music Volume: ${audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)}")
            results.add("Max Music Volume: ${audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}")
            results.add("Is Music Active: ${audioManager.isMusicActive}")
            results.add("Is Wired Headset On: ${audioManager.isWiredHeadsetOn}")
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                results.add("Is Microphone Mute: ${audioManager.isMicrophoneMute}")
            }
            
        } catch (e: Exception) {
            results.add("ERROR: Failed to get audio info - ${e.message}")
            Log.e(TAG, "Error getting audio system info", e)
        }
        
        return results
    }
    
    private suspend fun testTTSInitialization(): TestResult {
        val messages = mutableListOf<String>()
        
        return try {
            var initSuccess = false
            var initError: String? = null
            
            val tts = TextToSpeech(context) { status ->
                when (status) {
                    TextToSpeech.SUCCESS -> {
                        initSuccess = true
                        messages.add("TTS initialization: SUCCESS")
                    }
                    TextToSpeech.ERROR -> {
                        initError = "TTS initialization failed"
                        messages.add("TTS initialization: ERROR")
                    }
                    else -> {
                        initError = "Unknown initialization status: $status"
                        messages.add("TTS initialization: UNKNOWN ($status)")
                    }
                }
            }
            
            // Wait for initialization
            val result = withTimeoutOrNull(AppConstants.Timeouts.TTS_INITIALIZATION_TIMEOUT_MS) {
                while (!initSuccess && initError == null) {
                    delay(100)
                }
                initSuccess
            }
            
            when {
                result == true -> {
                    // Test language and voice settings
                    try {
                        val langResult = tts.setLanguage(Locale.getDefault())
                        messages.add("Language setting result: $langResult")
                        
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            val voices = tts.voices
                            messages.add("Available voices: ${voices?.size ?: 0}")
                            val currentVoice = tts.voice
                            messages.add("Current voice: ${currentVoice?.name ?: "Unknown"}")
                        }
                        
                        tts.shutdown()
                        TestResult(true, messages)
                    } catch (e: Exception) {
                        messages.add("ERROR during voice configuration: ${e.message}")
                        tts.shutdown()
                        TestResult(false, messages)
                    }
                }
                result == null -> {
                    messages.add("ERROR: TTS initialization timeout")
                    tts.shutdown()
                    TestResult(false, messages)
                }
                else -> {
                    messages.add("ERROR: ${initError ?: "Unknown initialization error"}")
                    tts.shutdown()
                    TestResult(false, messages)
                }
            }
            
        } catch (e: Exception) {
            messages.add("EXCEPTION during TTS initialization: ${e.message}")
            Log.e(TAG, "Exception during TTS initialization test", e)
            TestResult(false, messages)
        }
    }
    
    private suspend fun testTTSSynthesis(): TestResult {
        val messages = mutableListOf<String>()
        
        return try {
            var synthesisSuccess = false
            var synthesisError: String? = null
            var ttsReady = false
            
            val tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                }
            }
            
            // Wait for TTS to be ready
            withTimeoutOrNull(AppConstants.Timeouts.DEFAULT_TIMEOUT_MS) {
                while (!ttsReady) {
                    delay(100)
                }
            }
            
            if (!ttsReady) {
                messages.add("ERROR: TTS not ready for synthesis test")
                tts.shutdown()
                return TestResult(false, messages)
            }
            
            // Set up synthesis test
            tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    messages.add("Synthesis started for: $utteranceId")
                }
                
                override fun onDone(utteranceId: String?) {
                    messages.add("Synthesis completed for: $utteranceId")
                    synthesisSuccess = true
                }
                
                override fun onError(utteranceId: String?) {
                    synthesisError = "Synthesis failed for: $utteranceId"
                    messages.add("ERROR: $synthesisError")
                }
                
                override fun onError(utteranceId: String?, errorCode: Int) {
                    val errorMsg = when (errorCode) {
                        TextToSpeech.ERROR_SYNTHESIS -> "Synthesis error"
                        TextToSpeech.ERROR_SERVICE -> "TTS service error"
                        TextToSpeech.ERROR_OUTPUT -> "Audio output error"
                        TextToSpeech.ERROR_NETWORK -> "Network error"
                        TextToSpeech.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                        TextToSpeech.ERROR_INVALID_REQUEST -> "Invalid request"
                        TextToSpeech.ERROR_NOT_INSTALLED_YET -> "TTS not installed"
                        else -> "Unknown error (code: $errorCode)"
                    }
                    synthesisError = "$errorMsg for: $utteranceId"
                    messages.add("ERROR: $synthesisError")
                }
            })
            
            // Perform synthesis test
            val utteranceId = "test_${System.currentTimeMillis()}"
            val speakResult = tts.speak(TEST_TEXT, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            
            messages.add("Speak method result: $speakResult")
            
            if (speakResult == TextToSpeech.SUCCESS) {
                // Wait for synthesis to complete
                val result = withTimeoutOrNull(AppConstants.Timeouts.TTS_COMPLETION_TIMEOUT_MS) {
                    while (!synthesisSuccess && synthesisError == null) {
                        delay(100)
                    }
                    synthesisSuccess
                }
                
                when {
                    result == true -> {
                        messages.add("Synthesis test: SUCCESS")
                        tts.shutdown()
                        TestResult(true, messages)
                    }
                    result == null -> {
                        messages.add("ERROR: Synthesis timeout")
                        tts.shutdown()
                        TestResult(false, messages)
                    }
                    else -> {
                        messages.add("ERROR: ${synthesisError ?: "Unknown synthesis error"}")
                        tts.shutdown()
                        TestResult(false, messages)
                    }
                }
            } else {
                messages.add("ERROR: Failed to start synthesis (result: $speakResult)")
                tts.shutdown()
                TestResult(false, messages)
            }
            
        } catch (e: Exception) {
            messages.add("EXCEPTION during synthesis test: ${e.message}")
            Log.e(TAG, "Exception during TTS synthesis test", e)
            TestResult(false, messages)
        }
    }
    
    private fun getDeviceInfo(): DeviceInfo {
        return DeviceInfo(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            apiLevel = Build.VERSION.SDK_INT,
            brand = Build.BRAND,
            device = Build.DEVICE
        )
    }
    
    private fun generateRecommendations(hasErrors: Boolean, messages: List<String>): List<String> {
        val recommendations = mutableListOf<String>()
        
        if (hasErrors) {
            recommendations.add("=== Troubleshooting Recommendations ===")
            
            if (messages.any { it.contains("No TTS engines found") }) {
                recommendations.add("• Install Google Text-to-Speech from Play Store")
                recommendations.add("• Check if TTS data is downloaded in device settings")
            }
            
            if (messages.any { it.contains("initialization") && it.contains("ERROR") }) {
                recommendations.add("• Restart the device to reset TTS services")
                recommendations.add("• Clear cache for TTS apps in device settings")
                recommendations.add("• Check if device has sufficient storage space")
            }
            
            if (messages.any { it.contains("synthesis") && it.contains("ERROR") }) {
                recommendations.add("• Check audio output settings and volume levels")
                recommendations.add("• Test with different TTS engines if available")
                recommendations.add("• Ensure no other apps are using audio exclusively")
            }
            
            if (messages.any { it.contains("timeout") }) {
                recommendations.add("• Device may be under heavy load - try again later")
                recommendations.add("• Check for background apps consuming resources")
            }
            
            recommendations.add("• Try testing with a different device for comparison")
            recommendations.add("• Check device-specific TTS settings in Accessibility options")
        } else {
            recommendations.add("TTS system appears to be working correctly on this device.")
        }
        
        return recommendations
    }
    
    data class TTSDiagnosticResult(
        val success: Boolean,
        val messages: List<String>,
        val deviceInfo: DeviceInfo,
        val recommendations: List<String>
    )
    
    data class TestResult(
        val success: Boolean,
        val messages: List<String>
    )
    
    data class DeviceInfo(
        val manufacturer: String,
        val model: String,
        val androidVersion: String,
        val apiLevel: Int,
        val brand: String,
        val device: String
    )
}