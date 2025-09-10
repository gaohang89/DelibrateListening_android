package com.example.myapplication.domain.service

import kotlinx.coroutines.flow.Flow

/**
 * Interface for AI model interactions.
 * Handles communication with AI services for generating explanations and responses.
 */
interface AIService {
    
    /**
     * Generates an AI explanation for the given text.
     * 
     * @param text The text to explain
     * @param context Additional context for better explanations
     * @param useLocalFirst Whether to try local AI first (placeholder for future local AI)
     * @return Flow of AI response results
     */
    suspend fun generateExplanation(
        text: String,
        context: String? = null,
        useLocalFirst: Boolean = false
    ): Flow<AIServiceResult>
    
    /**
     * Generates an AI explanation using local AI model.
     * This is a placeholder for future local AI integration.
     * 
     * @param text The text to explain
     * @param context Additional context
     * @return Flow of AI response results
     */
    suspend fun generateWithLocalAI(
        text: String,
        context: String? = null
    ): Flow<AIServiceResult>
    
    /**
     * Generates an AI explanation using cloud-based AI service.
     * This is a placeholder for cloud API integration (OpenAI, Google, etc.)
     * 
     * @param text The text to explain
     * @param context Additional context
     * @return Flow of AI response results
     */
    suspend fun generateWithCloudAI(
        text: String,
        context: String? = null
    ): Flow<AIServiceResult>
    
    /**
     * Checks if local AI model is available.
     * 
     * @return true if local AI is available
     */
    fun isLocalAIAvailable(): Boolean
    
    /**
     * Checks if cloud AI service is configured and available.
     * 
     * @return true if cloud AI is available
     */
    suspend fun isCloudAIAvailable(): Boolean
    
    /**
     * Sets the AI prompt template for generating explanations.
     * 
     * @param template The prompt template with {text} and {context} placeholders
     */
    fun setPromptTemplate(template: String)
    
    /**
     * Gets the current AI service configuration.
     * 
     * @return The current configuration
     */
    fun getConfig(): AIServiceConfig
    
    /**
     * Updates the AI service configuration.
     * 
     * @param config The new configuration
     */
    fun updateConfig(config: AIServiceConfig)
}

/**
 * Represents the result of AI service processing
 */
sealed class AIServiceResult {
    data class Success(
        val explanation: String,
        val confidence: Float = 1.0f,
        val tokensUsed: Int = 0
    ) : AIServiceResult()
    
    data class Error(
        val message: String,
        val throwable: Throwable? = null,
        val errorCode: String? = null
    ) : AIServiceResult()
    
    data class Processing(val progress: Float = 0f) : AIServiceResult()
    object Started : AIServiceResult()
}

/**
 * Configuration for AI services
 */
data class AIServiceConfig(
    val promptTemplate: String = "Please explain this in simple terms: {text}",
    val maxTokens: Int = 500,
    val temperature: Float = 0.7f,
    val model: String = "gpt-3.5-turbo",
    val apiKey: String? = null,
    val baseUrl: String? = null,
    val timeoutMs: Long = 30000,
    val retryAttempts: Int = 3,
    val useLocalFirst: Boolean = true
)

/**
 * Represents different AI service providers
 */
enum class AIProvider {
    LOCAL,
    OPENAI,
    GOOGLE_GEMINI,
    ANTHROPIC_CLAUDE,
    CUSTOM
}