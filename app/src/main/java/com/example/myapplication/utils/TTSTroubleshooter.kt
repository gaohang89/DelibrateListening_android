package com.example.myapplication.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class TTSTroubleshooter(private val context: Context) {
    
    companion object {
        private const val TAG = "TTSTroubleshooter"
        
        // Common TTS engine packages
        private val COMMON_TTS_ENGINES = listOf(
            "com.google.android.tts" to "Google Text-to-Speech",
            "com.xiaomi.mibrain.speech" to "Xiaomi TTS",
            "com.miui.voiceassist" to "MIUI Voice Assistant",
            "com.samsung.SMT" to "Samsung TTS",
            "com.svox.pico" to "Pico TTS",
            "com.android.tts" to "Android TTS"
        )
    }
    
    data class TTSEngineInfo(
        val packageName: String,
        val displayName: String,
        val isInstalled: Boolean,
        val isEnabled: Boolean,
        val initializationStatus: Int? = null,
        val hasVoiceData: Boolean? = null,
        val errorMessage: String? = null
    )
    
    data class TTSDiagnosticReport(
        val deviceInfo: String,
        val defaultEngine: String?,
        val availableEngines: List<TTSEngineInfo>,
        val workingEngines: List<String>,
        val recommendations: List<String>,
        val canInstallGoogleTTS: Boolean
    )
    
    suspend fun performComprehensiveDiagnosis(): TTSDiagnosticReport {
        Log.d(TAG, "Starting comprehensive TTS diagnosis...")
        
        val deviceInfo = getDeviceInfo()
        val defaultEngine = getDefaultTTSEngine()
        val availableEngines = mutableListOf<TTSEngineInfo>()
        val workingEngines = mutableListOf<String>()
        
        // Check each common TTS engine
        for ((packageName, displayName) in COMMON_TTS_ENGINES) {
            val engineInfo = checkTTSEngine(packageName, displayName)
            availableEngines.add(engineInfo)
            
            if (engineInfo.initializationStatus == TextToSpeech.SUCCESS) {
                workingEngines.add(packageName)
            }
        }
        
        // Check system TTS engines
        val systemEngines = getSystemTTSEngines()
        for (engine in systemEngines) {
            if (!availableEngines.any { it.packageName == engine.name }) {
                val engineInfo = checkTTSEngine(engine.name, engine.label)
                availableEngines.add(engineInfo)
                
                if (engineInfo.initializationStatus == TextToSpeech.SUCCESS) {
                    workingEngines.add(engine.name)
                }
            }
        }
        
        val recommendations = generateRecommendations(availableEngines, workingEngines, defaultEngine)
        val canInstallGoogleTTS = canInstallFromPlayStore("com.google.android.tts")
        
        return TTSDiagnosticReport(
            deviceInfo = deviceInfo,
            defaultEngine = defaultEngine,
            availableEngines = availableEngines,
            workingEngines = workingEngines,
            recommendations = recommendations,
            canInstallGoogleTTS = canInstallGoogleTTS
        )
    }
    
    private suspend fun checkTTSEngine(packageName: String, displayName: String): TTSEngineInfo {
        val isInstalled = isPackageInstalled(packageName)
        val isEnabled = if (isInstalled) isPackageEnabled(packageName) else false
        
        var initStatus: Int? = null
        var hasVoiceData: Boolean? = null
        var errorMessage: String? = null
        
        if (isInstalled && isEnabled) {
            try {
                initStatus = testTTSEngineInitialization(packageName)
                hasVoiceData = checkVoiceDataAvailability(packageName)
            } catch (e: Exception) {
                errorMessage = e.message
                Log.e(TAG, "Error testing TTS engine $packageName", e)
            }
        }
        
        return TTSEngineInfo(
            packageName = packageName,
            displayName = displayName,
            isInstalled = isInstalled,
            isEnabled = isEnabled,
            initializationStatus = initStatus,
            hasVoiceData = hasVoiceData,
            errorMessage = errorMessage
        )
    }
    
    private suspend fun testTTSEngineInitialization(engineName: String): Int {
        return suspendCancellableCoroutine { continuation ->
            var tts: TextToSpeech? = null
            
            try {
                tts = TextToSpeech(context, { status ->
                    tts?.shutdown()
                    if (continuation.isActive) {
                        continuation.resume(status)
                    }
                }, engineName)
            } catch (e: Exception) {
                tts?.shutdown()
                if (continuation.isActive) {
                    continuation.resume(TextToSpeech.ERROR)
                }
            }
            
            continuation.invokeOnCancellation {
                tts?.shutdown()
            }
        }
    }
    
    private fun checkVoiceDataAvailability(packageName: String): Boolean {
        return try {
            val intent = Intent(TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
            intent.setPackage(packageName)
            val activities = context.packageManager.queryIntentActivities(intent, 0)
            activities.isNotEmpty()
        } catch (e: Exception) {
            Log.w(TAG, "Could not check voice data for $packageName", e)
            false
        }
    }
    
    private fun getDeviceInfo(): String {
        return "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (Android ${android.os.Build.VERSION.RELEASE})"
    }
    
    private fun getDefaultTTSEngine(): String? {
        return try {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                "tts_default_synth"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not get default TTS engine", e)
            null
        }
    }
    
    private fun getSystemTTSEngines(): List<TextToSpeech.EngineInfo> {
        return try {
            val tts = TextToSpeech(context, null)
            val engines = tts.engines
            tts.shutdown()
            engines
        } catch (e: Exception) {
            Log.w(TAG, "Could not get system TTS engines", e)
            emptyList()
        }
    }
    
    private fun isPackageInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }
    
    private fun isPackageEnabled(packageName: String): Boolean {
        return try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            appInfo.enabled
        } catch (e: Exception) {
            false
        }
    }
    
    private fun canInstallFromPlayStore(packageName: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            val activities = context.packageManager.queryIntentActivities(intent, 0)
            activities.isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }
    
    private fun generateRecommendations(
        engines: List<TTSEngineInfo>,
        workingEngines: List<String>,
        defaultEngine: String?
    ): List<String> {
        val recommendations = mutableListOf<String>()
        
        if (workingEngines.isEmpty()) {
            recommendations.add("❌ No working TTS engines found")
            
            val googleTTS = engines.find { it.packageName == "com.google.android.tts" }
            if (googleTTS?.isInstalled != true) {
                recommendations.add("📥 Install Google Text-to-Speech from Play Store")
            } else if (googleTTS.isEnabled == false) {
                recommendations.add("⚙️ Enable Google Text-to-Speech in Settings")
            }
            
            val xiaomiTTS = engines.find { it.packageName == "com.xiaomi.mibrain.speech" }
            if (xiaomiTTS?.isInstalled == true && xiaomiTTS.hasVoiceData == false) {
                recommendations.add("🗣️ Download voice data for Xiaomi TTS")
            }
            
            recommendations.add("⚙️ Check TTS settings: Settings > Additional Settings > Accessibility > Text-to-Speech")
            recommendations.add("🔄 Try restarting the device")
        } else {
            recommendations.add("✅ Found ${workingEngines.size} working TTS engine(s)")
            
            if (defaultEngine !in workingEngines) {
                val workingEngine = engines.find { it.packageName in workingEngines }
                recommendations.add("🔧 Consider changing default TTS engine to ${workingEngine?.displayName}")
            }
        }
        
        return recommendations
    }
    
    fun openTTSSettings() {
        try {
            val intent = Intent("com.android.settings.TTS_SETTINGS")
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Could not open TTS settings", e)
        }
    }
    
    fun openPlayStoreForGoogleTTS() {
        try {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.tts")
            )
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Could not open Play Store for Google TTS", e)
        }
    }
}