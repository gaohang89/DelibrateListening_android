package com.example.myapplication.data.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.myapplication.domain.service.TTSEngine
import com.example.myapplication.domain.service.TextToSpeechConfig
import com.example.myapplication.domain.service.TextToSpeechResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import com.example.myapplication.domain.constants.AppConstants

/**
 * Enhanced Android implementation of TTSEngine with comprehensive debugging and device compatibility.
 * Addresses common issues that cause TTS to work on emulator but fail on real devices.
 */
@Singleton
class AndroidTTSEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : TTSEngine {
    
    companion object {
        private const val TAG = "AndroidTTSEngine"
        private const val INITIALIZATION_TIMEOUT_MS = AppConstants.Timeouts.TTS_INITIALIZATION_TIMEOUT_MS
        private const val SYNTHESIS_TIMEOUT_MS = AppConstants.Timeouts.TTS_SYNTHESIS_TIMEOUT_MS
    }
    
    private var textToSpeech: TextToSpeech? = null
    private var isInitialized = false
    private var initializationError: String? = null
    private val config = TextToSpeechConfig()
    private var availableEngines: List<TextToSpeech.EngineInfo> = emptyList()
    private var currentEngine: String? = null
    
    init {
        Log.d(TAG, "AndroidTTSEngine created, will initialize on first use")
        checkDeviceCompatibility()
    }
    
    private fun checkDeviceCompatibility() {
        Log.d(TAG, "Checking device compatibility...")
        Log.d(TAG, "Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        Log.d(TAG, "Android Version: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        
        // Check if TTS is available
        val checkIntent = Intent()
        checkIntent.action = TextToSpeech.Engine.ACTION_CHECK_TTS_DATA
        val activities = context.packageManager.queryIntentActivities(checkIntent, PackageManager.MATCH_DEFAULT_ONLY)
        
        if (activities.isEmpty()) {
            Log.w(TAG, "No TTS engines found on device")
            initializationError = "No TTS engines available on this device"
        } else {
            Log.d(TAG, "Found ${activities.size} TTS engine(s)")
            activities.forEach { activity ->
                Log.d(TAG, "TTS Engine: ${activity.activityInfo.packageName}")
            }
        }
        
        // Check TTS data availability
        checkTTSDataAvailability()
        
        // Get available engines
        try {
            val tts = TextToSpeech(context, null)
            availableEngines = tts.engines ?: emptyList()
            currentEngine = tts.defaultEngine
            Log.d(TAG, "Default TTS engine: $currentEngine")
            Log.d(TAG, "Available engines: ${availableEngines.map { it.name }}")
            tts.shutdown()
        } catch (e: Exception) {
            Log.e(TAG, "Error checking TTS engines", e)
        }
    }
    
    private fun checkTTSDataAvailability() {
        try {
            val checkIntent = Intent(TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
            val packageManager = context.packageManager
            
            val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(checkIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(checkIntent, 0)
            }
            
            if (activities.isEmpty()) {
                Log.w(TAG, "No TTS data check activities found - TTS may not be properly installed")
            } else {
                Log.d(TAG, "TTS data check activities available: ${activities.size}")
                activities.forEach { activity ->
                    Log.d(TAG, "TTS data check activity: ${activity.activityInfo.packageName}")
                }
            }
            
            // Check system TTS settings
            try {
                val resolver = context.contentResolver
                val ttsDefaultSynth = android.provider.Settings.Secure.getString(
                    resolver, 
                    "tts_default_synth"
                )
                val ttsDefaultRate = android.provider.Settings.Secure.getString(
                    resolver, 
                    "tts_default_rate"
                )
                val ttsDefaultPitch = android.provider.Settings.Secure.getString(
                    resolver, 
                    "tts_default_pitch"
                )
                val ttsEnabledPlugins = android.provider.Settings.Secure.getString(
                    resolver, 
                    "tts_enabled_plugins"
                )
                
                Log.d(TAG, "System TTS settings:")
                Log.d(TAG, "  Default synth: $ttsDefaultSynth")
                Log.d(TAG, "  Default rate: $ttsDefaultRate")
                Log.d(TAG, "  Default pitch: $ttsDefaultPitch")
                Log.d(TAG, "  Enabled plugins: $ttsEnabledPlugins")
                
            } catch (e: Exception) {
                Log.w(TAG, "Could not read TTS system settings: ${e.message}")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error checking TTS data availability", e)
        }
    }
    
    private fun getAvailableTTSEngines() {
        try {
            val detectedEngines = mutableListOf<TextToSpeech.EngineInfo>()
            
            // Method 1: Use multiple Intent actions to find TTS services
            try {
                val packageManager = context.packageManager
                val ttsActions = listOf(
                    "android.intent.action.TTS_SERVICE",
                    "android.speech.tts.engine.TTS_SERVICE",
                    "android.speech.tts.TextToSpeechService"
                )
                
                ttsActions.forEach { action ->
                    try {
                        val ttsIntent = Intent(action)
                        val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            packageManager.queryIntentServices(ttsIntent, PackageManager.ResolveInfoFlags.of(0))
                        } else {
                            @Suppress("DEPRECATION")
                            packageManager.queryIntentServices(ttsIntent, 0)
                        }
                        
                        Log.d(TAG, "Found ${services.size} TTS services for action: $action")
                        services.forEach { service ->
                            val packageName = service.serviceInfo.packageName
                            if (detectedEngines.none { it.name == packageName }) {
                                val engineInfo = TextToSpeech.EngineInfo()
                                engineInfo.name = packageName
                                engineInfo.label = service.serviceInfo.loadLabel(packageManager).toString()
                                detectedEngines.add(engineInfo)
                                Log.d(TAG, "Found TTS service: ${engineInfo.name} - ${engineInfo.label}")
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not query TTS services for action $action: ${e.message}")
                    }
                }
                
            } catch (e: Exception) {
                Log.w(TAG, "Could not query TTS services: ${e.message}")
            }
            
            // Method 2: Try to get engines using a temporary TTS instance
            try {
                val tempTTS = TextToSpeech(context) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        Log.d(TAG, "Temporary TTS initialized successfully")
                    }
                }
                
                // Wait a bit for initialization
                Thread.sleep(500)
                
                // Try to get default engine info
                val defaultEngine = tempTTS.defaultEngine
                if (defaultEngine != null && detectedEngines.none { it.name == defaultEngine }) {
                    val engineInfo = TextToSpeech.EngineInfo()
                    engineInfo.name = defaultEngine
                    engineInfo.label = "System Default TTS"
                    detectedEngines.add(engineInfo)
                    Log.d(TAG, "Found default TTS engine: $defaultEngine")
                }
                
                tempTTS.shutdown()
                
            } catch (e: Exception) {
                Log.w(TAG, "Could not get default engine info: ${e.message}")
            }
            
            // Method 2.5: Check system settings for default TTS engine
            try {
                val resolver = context.contentResolver
                val defaultSynth = android.provider.Settings.Secure.getString(
                    resolver, 
                    "tts_default_synth"
                )
                Log.d(TAG, "System default TTS from settings: $defaultSynth")
                
                if (defaultSynth != null && detectedEngines.none { it.name == defaultSynth }) {
                    val engineInfo = TextToSpeech.EngineInfo()
                    engineInfo.name = defaultSynth
                    engineInfo.label = "System Default TTS (from settings)"
                    detectedEngines.add(engineInfo)
                    Log.d(TAG, "Added system default TTS engine from settings: $defaultSynth")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not get TTS engine from system settings: ${e.message}")
            }
            
            // Method 3: Check for Xiaomi-specific TTS services
             try {
                 val packageManager = context.packageManager
                 
                 // Check for Xiaomi TTS service intent
                 val xiaomiTTSIntent = Intent("android.intent.action.TTS_SERVICE")
                 xiaomiTTSIntent.setPackage("com.xiaomi.mibrain.speech")
                 
                 val xiaomiServices = packageManager.queryIntentServices(xiaomiTTSIntent, 0)
                 if (xiaomiServices.isNotEmpty()) {
                     val engineInfo = TextToSpeech.EngineInfo()
                     engineInfo.name = "com.xiaomi.mibrain.speech"
                     engineInfo.label = "Xiaomi AI Speech (Service)"
                     if (detectedEngines.none { it.name == engineInfo.name }) {
                         detectedEngines.add(engineInfo)
                         Log.d(TAG, "Found Xiaomi TTS service via Intent")
                     }
                 }
                 
                 // Also try MIUI voice assistant
                 val miuiIntent = Intent("android.intent.action.TTS_SERVICE")
                 miuiIntent.setPackage("com.miui.voiceassist")
                 
                 val miuiServices = packageManager.queryIntentServices(miuiIntent, 0)
                 if (miuiServices.isNotEmpty()) {
                     val engineInfo = TextToSpeech.EngineInfo()
                     engineInfo.name = "com.miui.voiceassist"
                     engineInfo.label = "MIUI Voice Assistant (Service)"
                     if (detectedEngines.none { it.name == engineInfo.name }) {
                         detectedEngines.add(engineInfo)
                         Log.d(TAG, "Found MIUI Voice Assistant service via Intent")
                     }
                 }
                 
             } catch (e: Exception) {
                 Log.w(TAG, "Could not check Xiaomi TTS services: ${e.message}")
             }
             
             // Method 4: Check known TTS engine packages (Xiaomi-specific first)
             val knownEngines = listOf(
                 // Xiaomi/MIUI TTS engines (prioritized)
                 "com.xiaomi.mibrain.speech" to "Xiaomi AI Speech",
                 "com.miui.tts" to "MIUI Text-to-Speech",
                 "com.xiaomi.speech" to "Xiaomi Speech",
                 "com.miui.voiceassist" to "MIUI Voice Assistant",
                 "com.xiaomi.ai.speech" to "Xiaomi AI TTS",
                 "com.mi.tts" to "Mi TTS",
                 "com.xiaomi.voiceassistant" to "Xiaomi Voice Assistant",
                 // Other common engines
                 "com.google.android.tts" to "Google Text-to-Speech",
                 "com.samsung.SMT" to "Samsung Text-to-Speech",
                 "com.svox.pico" to "Pico TTS",
                 "com.android.tts" to "Android TTS",
                 "com.baidu.duersdk.opensdk" to "Baidu TTS",
                 "com.iflytek.speechcloud" to "iFlytek TTS"
             )
            
            val packageManager = context.packageManager
            
            knownEngines.forEach { (packageName, label) ->
                try {
                    packageManager.getPackageInfo(packageName, 0)
                    // Check if already added
                    if (detectedEngines.none { it.name == packageName }) {
                        val engineInfo = TextToSpeech.EngineInfo()
                        engineInfo.name = packageName
                        engineInfo.label = label
                        detectedEngines.add(engineInfo)
                        Log.d(TAG, "Found TTS engine: $packageName - $label")
                    }
                } catch (e: PackageManager.NameNotFoundException) {
                    // Package not found, skip
                }
            }
            
            // Method 5: If no engines found, add a fallback null engine (system will choose)
            if (detectedEngines.isEmpty()) {
                val fallbackEngine = TextToSpeech.EngineInfo()
                fallbackEngine.name = null // null means use system default
                fallbackEngine.label = "System Default (Auto-detect)"
                detectedEngines.add(fallbackEngine)
                Log.d(TAG, "No specific engines found, using system default fallback")
            }
            
            availableEngines = detectedEngines
            Log.d(TAG, "Total TTS engines to try: ${availableEngines.size}")
            
        } catch (e: Exception) {
            Log.e(TAG, "Error getting available TTS engines", e)
            // Ensure we always have at least a fallback
            val fallbackEngine = TextToSpeech.EngineInfo()
            fallbackEngine.name = null
            fallbackEngine.label = "System Fallback"
            availableEngines = listOf(fallbackEngine)
        }
    }
    
    private fun initializeTTS() {
        Log.d(TAG, "Starting TTS initialization...")
        
        // First, get available engines using Intent query
        getAvailableTTSEngines()
        Log.d(TAG, "Available TTS engines: ${availableEngines.size}")
        availableEngines.forEach { engine ->
            Log.d(TAG, "Engine: ${engine.name} - ${engine.label}")
        }
        
        // Try to initialize with different engines
        tryInitializeWithEngines()
    }
    
    private fun tryInitializeWithEngines() {
        val enginesToTry = mutableListOf<String?>()
        
        // First, add known Xiaomi engine package names (from debug detection)
        val knownXiaomiEngines = listOf(
            "com.xiaomi.mibrain.speech",
            "com.miui.voiceassist",
            "com.xiaomi.speech",
            "com.mi.tts",
            "com.miui.tts"
        )
        
        Log.d(TAG, "Adding known Xiaomi engines first")
        knownXiaomiEngines.forEach { engineName ->
            enginesToTry.add(engineName)
            Log.d(TAG, "Added known Xiaomi engine: $engineName")
        }
        
        // Then, prioritize detected Xiaomi engines if available
        val xiaomiEngines = availableEngines.filter { engine ->
            engine.name?.contains("xiaomi", ignoreCase = true) == true ||
            engine.name?.contains("miui", ignoreCase = true) == true ||
            engine.name?.contains("mi.", ignoreCase = true) == true
        }
        
        if (xiaomiEngines.isNotEmpty()) {
            Log.d(TAG, "Found ${xiaomiEngines.size} detected Xiaomi-specific engines")
            xiaomiEngines.forEach { engine ->
                if (!enginesToTry.contains(engine.name)) {
                    enginesToTry.add(engine.name)
                    Log.d(TAG, "Added detected Xiaomi engine: ${engine.name} (${engine.label})")
                }
            }
        }
        
        // Add system default engine
        enginesToTry.add(null)
        
        // Add remaining available engines (non-Xiaomi)
        availableEngines.filter { engine ->
            !xiaomiEngines.contains(engine) && !knownXiaomiEngines.contains(engine.name)
        }.forEach { engine ->
            enginesToTry.add(engine.name)
        }
        
        // Add common engine names as fallback
        enginesToTry.addAll(listOf(
            "com.google.android.tts",
            "com.samsung.SMT",
            "com.svox.pico",
            "com.android.tts"
        ))
        
        Log.d(TAG, "Starting TTS initialization with ${enginesToTry.size} engines to try")
        enginesToTry.forEachIndexed { index, engine ->
            Log.d(TAG, "Engine $index: ${engine ?: "system default"}")
        }
        
        tryNextEngine(enginesToTry, 0)
    }
    
    private fun tryNextEngine(engines: List<String?>, index: Int) {
        if (index >= engines.size) {
            Log.e(TAG, "All TTS engines failed to initialize")
            // Try one more time with null engine (system default)
            Log.d(TAG, "Trying final fallback: system default TTS with null engine")
            trySystemDefaultFallback()
            return
        }
        
        val engineName = engines[index]
        currentEngine = engineName
        Log.d(TAG, "Trying TTS engine: ${engineName ?: "default"} (attempt ${index + 1}/${engines.size})")
        
        // For Xiaomi engines, try different initialization approaches
        if (engineName?.contains("xiaomi", ignoreCase = true) == true || 
            engineName?.contains("miui", ignoreCase = true) == true) {
            Log.d(TAG, "Detected Xiaomi/MIUI engine, using specialized initialization")
            tryXiaomiEngineInitialization(engineName, engines, index)
        } else {
            tryStandardEngineInitialization(engineName, engines, index)
        }
    }
    
    private fun tryStandardEngineInitialization(engineName: String?, engines: List<String?>, index: Int) {
        Log.d(TAG, "Standard TTS initialization for engine: $engineName")
        
        // Check if TTS data is available for this engine
        checkTTSDataAvailability(engineName) { isDataAvailable ->
            if (isDataAvailable) {
                Log.d(TAG, "TTS data is available for engine: $engineName")
                try {
                    textToSpeech = TextToSpeech(context, { status ->
                        Log.d(TAG, "Standard TTS initialization callback - status: $status, engine: ${engineName ?: "default"}")
                        handleTTSInitializationResult(status, engineName, engines, index)
                    }, engineName)
                } catch (e: Exception) {
                    Log.e(TAG, "Exception creating standard TTS with engine $engineName: ${e.message}")
                    tryNextEngine(engines, index + 1)
                }
            } else {
                Log.w(TAG, "TTS data not available for engine: $engineName, trying next engine")
                tryNextEngine(engines, index + 1)
            }
        }
    }
    
    private fun tryXiaomiEngineInitialization(engineName: String, engines: List<String?>, index: Int) {
        try {
            Log.d(TAG, "Attempting Xiaomi TTS initialization with engine: $engineName")
            
            // First try: Standard initialization
            textToSpeech = TextToSpeech(context, { status ->
                Log.d(TAG, "Xiaomi TTS initialization callback - status: $status, engine: $engineName")
                if (status == TextToSpeech.SUCCESS) {
                    handleTTSInitializationResult(status, engineName, engines, index)
                } else {
                    Log.w(TAG, "Xiaomi engine $engineName failed with status $status, trying fallback")
                    // Try without specifying engine (let system choose)
                    tryXiaomiFallback(engines, index)
                }
            }, engineName)
        } catch (e: Exception) {
            Log.e(TAG, "Exception creating Xiaomi TTS with engine $engineName: ${e.message}")
            tryXiaomiFallback(engines, index)
        }
    }
    
    private fun tryXiaomiFallback(engines: List<String?>, index: Int) {
        try {
            Log.d(TAG, "Trying Xiaomi fallback: system default without engine specification")
            textToSpeech = TextToSpeech(context) { status ->
                Log.d(TAG, "Xiaomi fallback TTS initialization callback - status: $status")
                if (status == TextToSpeech.SUCCESS) {
                    Log.d(TAG, "Xiaomi fallback successful!")
                    handleTTSInitializationResult(status, null, engines, index)
                } else {
                    Log.w(TAG, "Xiaomi fallback also failed, trying next engine")
                    tryNextEngine(engines, index + 1)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception in Xiaomi fallback: ${e.message}")
            tryNextEngine(engines, index + 1)
        }
    }
    
    private fun trySystemDefaultFallback() {
        try {
            Log.d(TAG, "Final fallback: Creating TTS without any engine specification")
            textToSpeech = TextToSpeech(context) { status ->
                Log.d(TAG, "System default fallback TTS initialization callback - status: $status")
                when (status) {
                    TextToSpeech.SUCCESS -> {
                        Log.d(TAG, "System default fallback successful!")
                        isInitialized = true
                        initializationError = null
                        currentEngine = "system_default"
                        
                        textToSpeech?.let { tts ->
                            Log.d(TAG, "Final fallback TTS engine: ${tts.defaultEngine}")
                            setupTTSConfiguration(tts)
                        }
                    }
                    else -> {
                        Log.e(TAG, "System default fallback failed with status: $status")
                        initializationError = "No TTS engine available on this device"
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception in system default fallback: ${e.message}")
            initializationError = "No TTS engine available on this device"
        }
    }
    
    private fun handleTTSInitializationResult(status: Int, engineName: String?, engines: List<String?>, index: Int) {
        when (status) {
            TextToSpeech.SUCCESS -> {
                textToSpeech?.let { tts ->
                    try {
                        Log.d(TAG, "TTS initialized successfully with engine: ${engineName ?: "default"}")
                        isInitialized = true
                        initializationError = null
                        setupTTSConfiguration(tts)
                        Log.d(TAG, "TTS engine ${engineName ?: "default"} initialized successfully")
                    } catch (e: Exception) {
                        Log.e(TAG, "Error during TTS setup: ${e.message}")
                        textToSpeech?.shutdown()
                        textToSpeech = null
                        tryNextEngine(engines, index + 1)
                    }
                }
            }
            TextToSpeech.ERROR -> {
                Log.e(TAG, "TTS initialization failed for engine: ${engineName ?: "default"} (status: ERROR)")
                // Try next engine
                textToSpeech?.shutdown()
                textToSpeech = null
                tryNextEngine(engines, index + 1)
            }
            -1 -> {
                Log.e(TAG, "TTS Error: Engine not available or voice data missing for engine: ${engineName ?: "default"}")
                // Try next engine
                textToSpeech?.shutdown()
                textToSpeech = null
                tryNextEngine(engines, index + 1)
            }
            else -> {
                Log.w(TAG, "Unknown TTS initialization status: $status for engine: ${engineName ?: "default"}")
                
                // Log specific error reasons for common status codes
                when (status) {
                    TextToSpeech.ERROR_INVALID_REQUEST -> Log.e(TAG, "TTS Error: Invalid request")
                    TextToSpeech.ERROR_NETWORK -> Log.e(TAG, "TTS Error: Network error")
                    TextToSpeech.ERROR_NETWORK_TIMEOUT -> Log.e(TAG, "TTS Error: Network timeout")
                    TextToSpeech.ERROR_NOT_INSTALLED_YET -> Log.e(TAG, "TTS Error: Voice data not installed")
                    TextToSpeech.ERROR_OUTPUT -> Log.e(TAG, "TTS Error: Output error")
                    TextToSpeech.ERROR_SERVICE -> Log.e(TAG, "TTS Error: Service error")
                    TextToSpeech.ERROR_SYNTHESIS -> Log.e(TAG, "TTS Error: Synthesis error")
                    else -> Log.e(TAG, "TTS Error: Unknown status code $status")
                }
                
                // Try next engine
                textToSpeech?.shutdown()
                textToSpeech = null
                tryNextEngine(engines, index + 1)
            }
        }
    }
    
    private fun setupTTSConfiguration(tts: TextToSpeech) {
        try {
            Log.d(TAG, "Setting up TTS configuration")
            
            // Check available languages and voices
            try {
                val availableLanguages = tts.availableLanguages
                Log.d(TAG, "Available languages: ${availableLanguages?.size ?: 0}")
                availableLanguages?.take(5)?.forEach { lang ->
                    Log.d(TAG, "Language: $lang")
                }
                
                val defaultLanguage = tts.defaultLanguage
                Log.d(TAG, "Default language: $defaultLanguage")
                
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    val voices = tts.voices
                    Log.d(TAG, "Available voices: ${voices?.size ?: 0}")
                    voices?.take(3)?.forEach { voice ->
                        Log.d(TAG, "Voice: ${voice.name} - ${voice.locale}")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not get TTS voice info: ${e.message}")
            }
            
            // Set language with fallback
            val targetLocale = Locale.forLanguageTag(config.language)
            val langResult = tts.setLanguage(targetLocale)
            
            when (langResult) {
                TextToSpeech.LANG_MISSING_DATA -> {
                    Log.w(TAG, "Language data missing for ${config.language}, trying default")
                    val defaultResult = tts.setLanguage(Locale.getDefault())
                    if (defaultResult == TextToSpeech.LANG_MISSING_DATA || defaultResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Log.w(TAG, "Default language also not supported, trying English")
                        tts.setLanguage(Locale.ENGLISH)
                    }
                }
                TextToSpeech.LANG_NOT_SUPPORTED -> {
                    Log.w(TAG, "Language not supported: ${config.language}, using default")
                    tts.setLanguage(Locale.getDefault())
                }
                else -> {
                    Log.d(TAG, "Language set successfully: ${config.language}")
                }
            }
            
            // Set speech rate and pitch
            tts.setSpeechRate(config.speechRate)
            tts.setPitch(config.pitch)
            
            // Set up utterance progress listener
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    Log.d(TAG, "TTS started speaking: $utteranceId")
                }
                
                override fun onDone(utteranceId: String?) {
                    Log.d(TAG, "TTS finished speaking: $utteranceId")
                }
                
                override fun onError(utteranceId: String?) {
                    Log.e(TAG, "TTS error during speech: $utteranceId")
                }
            })
            
            Log.d(TAG, "TTS engine fully configured and ready")
        } catch (e: Exception) {
            Log.e(TAG, "Error in setupTTSConfiguration: ${e.message}")
        }
    }
    
    override suspend fun synthesize(text: String, saveToFile: Boolean): Flow<TextToSpeechResult> = callbackFlow {
        Log.d(TAG, "Starting synthesis - Text length: ${text.length}, SaveToFile: $saveToFile")
        
        try {
            // Input validation
            if (text.isBlank()) {
                Log.w(TAG, "Empty or blank text provided")
                trySend(TextToSpeechResult.Error("Text cannot be empty or blank"))
                close()
                return@callbackFlow
            }
            
            // Initialize TTS if not already done
            if (!isInitialized && textToSpeech == null) {
                Log.d(TAG, "TTS not initialized, initializing now...")
                initializeTTS()
            }
            
            // Wait for initialization with timeout
            val initResult = withTimeoutOrNull(INITIALIZATION_TIMEOUT_MS) {
                while (!isInitialized && initializationError == null) {
                    delay(100)
                }
                isInitialized
            }
            
            when {
                initResult == null -> {
                    Log.e(TAG, "TTS initialization timeout")
                    trySend(TextToSpeechResult.Error("TTS initialization timeout after ${INITIALIZATION_TIMEOUT_MS}ms"))
                    close()
                    return@callbackFlow
                }
                initializationError != null -> {
                    Log.e(TAG, "TTS initialization error: $initializationError")
                    
                    // Provide helpful error message based on the type of error
                    val userFriendlyMessage = when {
                        initializationError!!.contains("No TTS engine available") -> 
                            "Text-to-Speech is not available on this device. Please install Google Text-to-Speech from the Play Store."
                        initializationError!!.contains("engine not available") -> 
                            "Text-to-Speech engine is not working. The note will be saved without audio."
                        else -> "Text-to-Speech is temporarily unavailable. The note will be saved without audio."
                    }
                    
                    trySend(TextToSpeechResult.Error(userFriendlyMessage))
                    close()
                    return@callbackFlow
                }
                textToSpeech == null -> {
                    Log.e(TAG, "TTS engine is null")
                    trySend(TextToSpeechResult.Error("TTS engine not available"))
                    close()
                    return@callbackFlow
                }
            }
            
            Log.d(TAG, "TTS ready, starting synthesis...")
            trySend(TextToSpeechResult.Processing(0.1f))
            
            val utteranceId = UUID.randomUUID().toString()
            var outputFile: File? = null
            var hasCompleted = false
            
            // Enhanced progress listener with better error handling
            textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    Log.d(TAG, "TTS started for utterance: $utteranceId")
                    trySend(TextToSpeechResult.Speaking)
                }
                
                override fun onDone(utteranceId: String?) {
                    Log.d(TAG, "TTS completed for utterance: $utteranceId")
                    if (!hasCompleted) {
                        hasCompleted = true
                        trySend(TextToSpeechResult.Success(outputFile))
                        close()
                    }
                }
                
                override fun onError(utteranceId: String?) {
                    Log.e(TAG, "TTS error for utterance: $utteranceId")
                    if (!hasCompleted) {
                        hasCompleted = true
                        trySend(TextToSpeechResult.Error("TTS synthesis failed for utterance: $utteranceId"))
                        close()
                    }
                }
                
                override fun onError(utteranceId: String?, errorCode: Int) {
                    val errorMessage = when (errorCode) {
                        TextToSpeech.ERROR_SYNTHESIS -> "Synthesis error"
                        TextToSpeech.ERROR_SERVICE -> "TTS service error"
                        TextToSpeech.ERROR_OUTPUT -> "Audio output error"
                        TextToSpeech.ERROR_NETWORK -> "Network error"
                        TextToSpeech.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                        TextToSpeech.ERROR_INVALID_REQUEST -> "Invalid request"
                        TextToSpeech.ERROR_NOT_INSTALLED_YET -> "TTS not installed"
                        else -> "Unknown error (code: $errorCode)"
                    }
                    Log.e(TAG, "TTS error for utterance $utteranceId: $errorMessage (code: $errorCode)")
                    if (!hasCompleted) {
                        hasCompleted = true
                        trySend(TextToSpeechResult.Error("TTS synthesis failed: $errorMessage"))
                        close()
                    }
                }
                
                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    val progress = if (text.isNotEmpty()) {
                        (end.toFloat() / text.length).coerceIn(0f, 1f)
                    } else 0.5f
                    trySend(TextToSpeechResult.Processing(0.2f + progress * 0.6f))
                }
            })
            
            // Enhanced parameters
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                putFloat(TextToSpeech.Engine.KEY_PARAM_PAN, 0.0f)
                
                // Add stream type for better audio routing
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, android.media.AudioManager.STREAM_MUSIC)
                }
            }
            
            val synthesisResult = if (saveToFile) {
                // Create output file with better error handling
                try {
                    val fileName = "tts_${System.currentTimeMillis()}.${config.audioFormat}"
                    outputFile = File(context.cacheDir, fileName)
                    
                    // Ensure cache directory exists
                    if (!context.cacheDir.exists()) {
                        context.cacheDir.mkdirs()
                    }
                    
                    Log.d(TAG, "Synthesizing to file: ${outputFile.absolutePath}")
                    textToSpeech?.synthesizeToFile(text, params, outputFile, utteranceId)
                } catch (e: Exception) {
                    Log.e(TAG, "Error creating output file", e)
                    TextToSpeech.ERROR
                }
            } else {
                Log.d(TAG, "Speaking directly - Text: ${text.take(50)}${if (text.length > 50) "..." else ""}")
                textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            }
            
            when (synthesisResult) {
                TextToSpeech.SUCCESS -> {
                    Log.d(TAG, "TTS synthesis started successfully")
                    
                    // Set up timeout for synthesis completion
                    withTimeoutOrNull(SYNTHESIS_TIMEOUT_MS) {
                        while (!hasCompleted) {
                            delay(100)
                        }
                    } ?: run {
                        Log.e(TAG, "TTS synthesis timeout")
                        if (!hasCompleted) {
                            hasCompleted = true
                            trySend(TextToSpeechResult.Error("TTS synthesis timeout after ${SYNTHESIS_TIMEOUT_MS}ms"))
                            close()
                        }
                    }
                }
                TextToSpeech.ERROR -> {
                    Log.e(TAG, "Failed to start TTS synthesis")
                    trySend(TextToSpeechResult.Error("Failed to start TTS synthesis - engine returned ERROR"))
                    close()
                }
                else -> {
                    Log.e(TAG, "Unknown TTS synthesis result: $synthesisResult")
                    trySend(TextToSpeechResult.Error("Unknown TTS synthesis result: $synthesisResult"))
                    close()
                }
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Exception during TTS synthesis", e)
            trySend(TextToSpeechResult.Error("TTS synthesis exception: ${e.message}"))
            close()
        }
        
        awaitClose {
            Log.d(TAG, "TTS synthesis flow closed")
        }
    }
    
    override suspend fun speak(text: String): Flow<TextToSpeechResult> {
        return synthesize(text, saveToFile = false)
    }
    
    override fun isAvailable(): Boolean {
        // Initialize TTS if not already done
        if (!isInitialized && textToSpeech == null && initializationError == null) {
            Log.d(TAG, "TTS not initialized, initializing now for availability check...")
            initializeTTS()
        }
        
        val available = isInitialized && textToSpeech != null && initializationError == null
        Log.d(TAG, "TTS availability check: $available (initialized: $isInitialized, engine: ${textToSpeech != null}, error: $initializationError)")
        return available
    }
    
    /**
     * Get detailed status information for debugging
     */
    fun getDebugInfo(): String {
        return buildString {
            appendLine("=== AndroidTTSEngine Debug Info ===")
            appendLine("Initialized: $isInitialized")
            appendLine("Engine available: ${textToSpeech != null}")
            appendLine("Initialization error: $initializationError")
            appendLine("Current engine: $currentEngine")
            appendLine("Available engines: ${availableEngines.map { it.name }}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Config - Language: ${config.language}, Rate: ${config.speechRate}, Pitch: ${config.pitch}")
            
            textToSpeech?.let { tts ->
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        appendLine("Current voice: ${tts.voice?.name ?: "Unknown"}")
                        appendLine("Available voices: ${tts.voices?.size ?: 0}")
                    }
                } catch (e: Exception) {
                    appendLine("Error getting voice info: ${e.message}")
                }
            }
        }
    }
    
    /**
     * Force engine detection and log all findings for debugging Xiaomi devices
     */
    fun debugEngineDetection() {
        Log.d(TAG, "=== Starting comprehensive TTS engine detection ===")
        
        // Force re-detection
        getAvailableTTSEngines()
        
        // Log system TTS settings
        try {
            val resolver = context.contentResolver
            val defaultSynth = android.provider.Settings.Secure.getString(resolver, "tts_default_synth")
            val defaultRate = android.provider.Settings.Secure.getString(resolver, "tts_default_rate")
            val defaultPitch = android.provider.Settings.Secure.getString(resolver, "tts_default_pitch")
            
            Log.d(TAG, "System TTS Settings:")
            Log.d(TAG, "  Default Synth: $defaultSynth")
            Log.d(TAG, "  Default Rate: $defaultRate")
            Log.d(TAG, "  Default Pitch: $defaultPitch")
        } catch (e: Exception) {
            Log.e(TAG, "Error reading system TTS settings: ${e.message}")
        }
        
        // Log all detected engines
        Log.d(TAG, "Detected TTS Engines (${availableEngines.size}):")
        availableEngines.forEachIndexed { index, engine ->
            Log.d(TAG, "  Engine $index: ${engine.name} - ${engine.label}")
        }
        
        // Test system default TTS creation
        try {
            Log.d(TAG, "Testing system default TTS creation...")
            var testTTS: TextToSpeech? = null
            testTTS = TextToSpeech(context) { status ->
                Log.d(TAG, "Test TTS initialization status: $status")
                when (status) {
                    TextToSpeech.SUCCESS -> {
                        Log.d(TAG, "Test TTS initialized successfully")
                        try {
                            val defaultEngine = testTTS?.defaultEngine
                            Log.d(TAG, "Test TTS default engine: $defaultEngine")
                            
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                val voices = testTTS?.voices
                                Log.d(TAG, "Test TTS available voices: ${voices?.size ?: 0}")
                                voices?.take(3)?.forEach { voice ->
                                    Log.d(TAG, "  Voice: ${voice.name} (${voice.locale})")
                                }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error getting test TTS info: ${e.message}")
                        }
                        testTTS?.shutdown()
                    }
                    else -> {
                        Log.e(TAG, "Test TTS initialization failed with status: $status")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error creating test TTS: ${e.message}")
        }
        
        Log.d(TAG, "=== Engine detection complete ===")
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
        Log.d(TAG, "Shutting down TTS engine")
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (e: Exception) {
            Log.e(TAG, "Error during TTS shutdown", e)
        } finally {
            textToSpeech = null
            isInitialized = false
            initializationError = null
        }
    }
    
    private fun checkTTSDataAvailability(engineName: String?, callback: (Boolean) -> Unit) {
        try {
            val intent = Intent(TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
            if (engineName != null) {
                intent.setPackage(engineName)
            }
            
            // Check if the intent can be resolved
            val packageManager = context.packageManager
            val activities = packageManager.queryIntentActivities(intent, 0)
            
            if (activities.isNotEmpty()) {
                Log.d(TAG, "TTS data check intent can be resolved for engine: $engineName")
                callback(true)
            } else {
                Log.w(TAG, "TTS data check intent cannot be resolved for engine: $engineName")
                // Still try to initialize - some engines might work without explicit data check
                callback(true)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking TTS data availability for engine: $engineName", e)
            // Assume data is available and let the TTS initialization handle any issues
            callback(true)
        }
    }
}