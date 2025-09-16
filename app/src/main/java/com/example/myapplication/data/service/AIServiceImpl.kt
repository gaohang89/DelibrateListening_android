package com.example.myapplication.data.service

import com.example.myapplication.domain.model.AILearningNote
import com.example.myapplication.domain.service.AIServiceConfig
import com.example.myapplication.domain.service.AIServiceResult
import com.example.myapplication.domain.service.AIService
import com.example.myapplication.domain.service.AIProvider
import com.example.myapplication.data.config.AIConfigLoader
import com.example.myapplication.domain.repository.ConfigurationRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import com.example.myapplication.domain.constants.AppConstants

/**
 * Implementation of AIService with local processing and cloud fallback.
 * Local processing uses simple rule-based explanations as placeholder.
 * Cloud integration placeholder for services like OpenAI, Gemini, etc.
 */
@Singleton
class AIServiceImpl @Inject constructor(
    private val aiConfigLoader: AIConfigLoader,
    private val configurationRepository: ConfigurationRepository
) : AIService {
    
    private var currentConfig: AIServiceConfig
    private val gson = Gson()
    private val httpClient: OkHttpClient
    
    init {
        currentConfig = aiConfigLoader.loadConfig()
        httpClient = OkHttpClient.Builder()
            .connectTimeout(currentConfig.timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(currentConfig.timeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(currentConfig.timeoutMs, TimeUnit.MILLISECONDS)
            .build()
    }
    private val localPromptTemplates = mapOf(
        "explain" to "Explain this concept: {text}",
        "summarize" to "Summarize the following: {text}",
        "define" to "Define and explain: {text}",
        "elaborate" to "Provide more details about: {text}"
    )
    
    override suspend fun generateExplanation(
        text: String,
        context: String?,
        useLocalFirst: Boolean
    ): Flow<AIServiceResult> = flow {
        try {
            // Get current configuration to check if explanation is enabled
            val configuration = configurationRepository.getConfiguration().first()
            
            // Always generate translation first
            generateTranslation(text, context).collect { result ->
                when (result) {
                    is AIServiceResult.Success -> {
                        // Emit translation result
                        emit(result)
                        
                        // If explanation is enabled, generate explanation as well
                        if (configuration.enableAIExplanation) {
                            generateExplanationOnly(text, context).collect { explanationResult ->
                                emit(explanationResult)
                            }
                        }
                    }
                    is AIServiceResult.Error -> {
                        emit(result)
                        return@collect
                    }
                    is AIServiceResult.Processing -> {
                        emit(result)
                    }
                    is AIServiceResult.Started -> {
                        emit(result)
                    }
                }
            }
        } catch (e: Exception) {
            emit(AIServiceResult.Error("AI service failed: ${e.message}", e))
        }
    }
    
    override suspend fun generateWithLocalAI(
        text: String,
        context: String?
    ): Flow<AIServiceResult> = flow {
        try {
            emit(AIServiceResult.Processing(0.2f))
            
            // Simulate processing time
            delay(500)
            
            emit(AIServiceResult.Processing(0.5f))
            
            // Simple local AI processing (rule-based explanations)
            val explanation = generateLocalExplanation(text)
            
            emit(AIServiceResult.Processing(0.8f))
            
            delay(200)
            
            emit(AIServiceResult.Success(
                explanation = explanation,
                confidence = calculateLocalConfidence(text),
                tokensUsed = 0
            ))
            
        } catch (e: Exception) {
            emit(AIServiceResult.Error("Local AI processing failed: ${e.message}", e))
        }
    }
    
    override suspend fun generateWithCloudAI(
        text: String,
        context: String?
    ): Flow<AIServiceResult> = flow {
        emit(AIServiceResult.Processing(0.1f))
        
        try {
            // Check if cloud AI is configured
            if (!aiConfigLoader.isCloudConfigured()) {
                emit(AIServiceResult.Error("Cloud AI not configured. Please check your API configuration in ai_config.properties."))
                return@flow
            }
            
            val config = currentConfig
            emit(AIServiceResult.Processing(0.3f))

            val promptTranslate = """你是一个有经验的英语老师，我正在练习英语听力，我听到下面这段没听太清楚也不太理解，请你帮我翻译成中文，
                需要注意的是这是一段音频的截取，然后通过语音识别生成的文字，所以并不保证开头和结尾是完整、连贯的，也可能会有错
                误的识别结果,你应该保持警觉并修正可能的错误识别,给出尽量合理连贯的中文翻译，不要添加多余信息。"""

            val promptText = """你是一个有经验的英语老师，我正在练习英语听力，我听到下面这段没听太清楚也不太理解，请你帮助我理解
                ，需要注意的是这是一段音频的截取，然后通过语音识别生成的文字，所以并不保证开头和结尾是完整、连贯的，也可能会有错
                误的识别结果,你应该保持警觉并修正可能的错误识别。 输出格式如下：给出解释，解释包括但不限于(段落里有
                的就解释，没有就跳过不要硬凑)：上下文理解、语法构成、惯用语或固定搭配、俚语、典故、轶事、长难句拆解、高阶单词及
                用法、常见单词的不常见用法等。整体力求精简有力，一些常见的点就不用赘述了，只解释难点，痛点，易错点，特殊用法，
                高级用法，精彩有表现力的用法等，精准点穴。记住，重点是在学英语，你在解释时要往如何帮我学好英语这方面去靠，
                不要硬凑内容"""
            
            // Prepare the prompt with context if available
            val fullPrompt = if (context != null) {
                "Context: $context\n\n$promptText: $text"
            } else {
                "$promptText: $text"
            }
            
            emit(AIServiceResult.Processing(0.5f))
            
            // Make actual API call to OpenAI/DeepSeek
            val response = withContext(Dispatchers.IO) {
                makeOpenAIRequest(fullPrompt, config)
            }
            
            emit(AIServiceResult.Processing(0.9f))
            
            emit(AIServiceResult.Success(
                explanation = response.explanation,
                confidence = 0.85f,
                tokensUsed = response.tokensUsed
            ))
            
        } catch (e: Exception) {
            emit(AIServiceResult.Error("Cloud AI failed: ${e.message}", e))
        }
    }
    
    override fun isLocalAIAvailable(): Boolean {
        // Local AI is always available (rule-based system)
        return true
    }
    
    override suspend fun isCloudAIAvailable(): Boolean {
        // Check if API key is configured in properties file
        return aiConfigLoader.isCloudConfigured()
    }
    
    override fun setPromptTemplate(template: String) {
        currentConfig = currentConfig.copy(promptTemplate = template)
    }
    
    override fun getConfig(): AIServiceConfig {
        return currentConfig
    }
    
    override fun updateConfig(config: AIServiceConfig) {
        currentConfig = config
    }

    /**
     * Generate translation for the given text.
     */
    suspend fun generateTranslation(
        text: String,
        context: String? = null
    ): Flow<AIServiceResult> = flow {
        emit(AIServiceResult.Processing(0.1f))
        
        try {
            // Check if cloud AI is configured
            if (!aiConfigLoader.isCloudConfigured()) {
                emit(AIServiceResult.Error("Cloud AI not configured. Please check your API configuration in ai_config.properties."))
                return@flow
            }
            
            val config = currentConfig
            emit(AIServiceResult.Processing(0.3f))

            val promptTranslate = "你是一个有经验的英语老师，我正在练习英语听力，我听到下面这段没听太清楚也不太理解，请你帮我翻译成中文，" +
                "需要注意的是这是一段音频的截取，然后通过语音识别生成的文字，所以并不保证开头和结尾是完整、连贯的，也可能会有错" +
                "误的识别结果,你应该保持警觉并修正可能的错误识别,给出尽量合理连贯的中文翻译，不要添加多余信息。"
            
            // Prepare the prompt with context if available
            val fullPrompt = if (context != null) {
                "Context: $context\n\n$promptTranslate: $text"
            } else {
                "$promptTranslate: $text"
            }
            
            emit(AIServiceResult.Processing(0.5f))
            
            // Make actual API call to OpenAI/DeepSeek
            val response = withContext(Dispatchers.IO) {
                makeOpenAIRequest(fullPrompt, config)
            }
            
            emit(AIServiceResult.Processing(0.9f))
            
            emit(AIServiceResult.Success(
                explanation = response.explanation,
                confidence = 0.85f,
                tokensUsed = response.tokensUsed
            ))
            
        } catch (e: Exception) {
            emit(AIServiceResult.Error("Translation failed: ${e.message}", e))
        }
    }

    /**
     * Generate explanation for the given text.
     */
    suspend fun generateExplanationOnly(
        text: String,
        context: String? = null
    ): Flow<AIServiceResult> = flow {
        emit(AIServiceResult.Processing(0.1f))
        
        try {
            // Check if cloud AI is configured
            if (!aiConfigLoader.isCloudConfigured()) {
                emit(AIServiceResult.Error("Cloud AI not configured. Please check your API configuration in ai_config.properties."))
                return@flow
            }
            
            val config = currentConfig
            emit(AIServiceResult.Processing(0.3f))

            val promptExplanation = "你是一个有经验的英语老师，我正在练习英语听力，我听到下面这段没听太清楚也不太理解，请你帮助我理解" +
                "，需要注意的是这是一段音频的截取，然后通过语音识别生成的文字，所以并不保证开头和结尾是完整、连贯的，也可能会有错" +
                "误的识别结果,你应该保持警觉并修正可能的错误识别。 输出格式如下：给出解释，解释包括但不限于(段落里有" +
                "的就解释，没有就跳过不要硬凑)：上下文理解、语法构成、惯用语或固定搭配、俚语、典故、轶事、长难句拆解、高阶单词及" +
                "用法、常见单词的不常见用法等。整体力求精简有力，一些常见的点就不用赘述了，只解释难点，痛点，易错点，特殊用法，" +
                "高级用法，精彩有表现力的用法等，精准点穴。记住，重点是在学英语，你在解释时要往如何帮我学好英语这方面去靠，" +
                "不要硬凑内容"
            
            // Prepare the prompt with context if available
            val fullPrompt = if (context != null) {
                "Context: $context\n\n$promptExplanation: $text"
            } else {
                "$promptExplanation: $text"
            }
            
            emit(AIServiceResult.Processing(0.5f))
            
            // Make actual API call to OpenAI/DeepSeek
            val response = withContext(Dispatchers.IO) {
                makeOpenAIRequest(fullPrompt, config)
            }
            
            emit(AIServiceResult.Processing(0.9f))
            
            emit(AIServiceResult.Success(
                explanation = response.explanation,
                confidence = 0.85f,
                tokensUsed = response.tokensUsed
            ))
            
        } catch (e: Exception) {
            emit(AIServiceResult.Error("Explanation failed: ${e.message}", e))
        }
    }
    
    /**
     * Generate a simple rule-based explanation for local processing.
     * This is a placeholder implementation that provides basic explanations.
     */
    private fun generateLocalExplanation(text: String): String {
        val cleanText = text.trim().lowercase()
        
        return when {
            // Music-related terms
            cleanText.contains("chord") -> {
                "A chord is a combination of three or more musical notes played simultaneously. " +
                "Chords form the harmonic foundation of music and create the emotional context of a song."
            }
            cleanText.contains("scale") -> {
                "A musical scale is a sequence of musical notes in ascending or descending order. " +
                "Scales provide the framework for melodies and help establish the key of a piece."
            }
            cleanText.contains("rhythm") -> {
                "Rhythm refers to the pattern of beats and timing in music. " +
                "It's what makes you want to tap your foot or dance along to a song."
            }
            cleanText.contains("melody") -> {
                "A melody is the main tune of a song - the part you typically sing along to. " +
                "It's a sequence of musical notes that creates a memorable musical line."
            }
            cleanText.contains("harmony") -> {
                "Harmony occurs when multiple musical notes are played together to create chords. " +
                "It provides depth and richness to music, supporting the main melody."
            }
            
            // Technical terms
            cleanText.contains("frequency") -> {
                "Frequency in audio refers to how many sound wave cycles occur per second, measured in Hertz (Hz). " +
                "Higher frequencies create higher-pitched sounds, while lower frequencies create lower-pitched sounds."
            }
            cleanText.contains("amplitude") -> {
                "Amplitude refers to the strength or intensity of a sound wave. " +
                "Greater amplitude means louder sound, while smaller amplitude means quieter sound."
            }
            cleanText.contains("decibel") || cleanText.contains("db") -> {
                "Decibels (dB) measure the intensity or loudness of sound. " +
                "It's a logarithmic scale where every 10 dB increase represents roughly a doubling of perceived loudness."
            }
            
            // General explanations
            cleanText.length < 10 -> {
                "This appears to be a short term or phrase. " +
                "For a more detailed explanation, try providing more context or a longer description."
            }
            cleanText.split(" ").size == 1 -> {
                "This is a single word: '$text'. " +
                "It could have multiple meanings depending on the context. " +
                "Consider providing more information for a more specific explanation."
            }
            else -> {
                "This text discusses: '$text'. " +
                "Based on the content, it appears to be related to audio, music, or media concepts. " +
                "For more detailed explanations, consider using cloud-based AI services when available."
            }
        }
    }
    
    /**
     * Calculate confidence score for local AI explanations.
     */
    private fun calculateLocalConfidence(text: String): Float {
        val cleanText = text.trim().lowercase()
        
        return when {
            // High confidence for known music/audio terms
            cleanText.contains("chord") || cleanText.contains("scale") || 
            cleanText.contains("rhythm") || cleanText.contains("melody") ||
            cleanText.contains("harmony") || cleanText.contains("frequency") ||
            cleanText.contains("amplitude") || cleanText.contains("decibel") -> AppConstants.AI.HIGH_CONFIDENCE_SCORE
            
            // Medium confidence for general terms
            cleanText.length > AppConstants.AI.CONTENT_LENGTH_THRESHOLD -> AppConstants.AI.MEDIUM_CONFIDENCE_SCORE
            
            // Lower confidence for short or unknown terms
            else -> AppConstants.AI.LOW_CONFIDENCE_SCORE
        }
    }
    
    /**
     * Format prompt using template and input text.
     */
    private fun formatPrompt(template: String, text: String): String {
        return template.replace("{text}", text)
    }
    
    /**
     * Makes an actual HTTP request to OpenAI/DeepSeek API
     */
    private suspend fun makeOpenAIRequest(prompt: String, config: AIServiceConfig): OpenAIResponse {
        val requestBody = JsonObject().apply {
            addProperty("model", config.model)
            add("messages", gson.toJsonTree(listOf(
                mapOf("role" to "user", "content" to prompt)
            )))
            addProperty("max_tokens", config.maxTokens)
            addProperty("temperature", config.temperature)
        }
        
        val request = Request.Builder()
            .url("${config.baseUrl}/chat/completions")
            .addHeader("Authorization", "Bearer ${config.apiKey}")
            .addHeader("Content-Type", "application/json")
            .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
            .build()
        
        val response = httpClient.newCall(request).execute()
        
        if (!response.isSuccessful) {
            throw IOException("API request failed: ${response.code} ${response.message}")
        }
        
        val responseBody = response.body?.string() ?: throw IOException("Empty response body")
        val jsonResponse = gson.fromJson(responseBody, JsonObject::class.java)
        
        val choices = jsonResponse.getAsJsonArray("choices")
        if (choices == null || choices.size() == 0) {
            throw IOException("No choices in API response")
        }
        
        val message = choices[0].asJsonObject
            .getAsJsonObject("message")
            .get("content").asString
        
        val usage = jsonResponse.getAsJsonObject("usage")
        val tokensUsed = usage?.get("total_tokens")?.asInt ?: 0
        
        return OpenAIResponse(
            explanation = message.trim(),
            tokensUsed = tokensUsed
        )
    }
    
    /**
     * Data class for OpenAI API response
     */
    private data class OpenAIResponse(
        val explanation: String,
        val tokensUsed: Int
    )
}