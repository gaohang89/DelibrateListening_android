package com.example.myapplication.data.config

import android.content.Context
import com.example.myapplication.domain.service.AIProvider
import com.example.myapplication.domain.service.AIServiceConfig
import com.example.myapplication.domain.constants.AppConstants
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads AI configuration from assets/ai_config.properties file
 * This approach keeps API keys in code/assets rather than user input
 */
@Singleton
class AIConfigLoader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var cachedConfig: AIServiceConfig? = null
    private var cachedProvider: AIProvider? = null
    
    /**
     * Load AI configuration from properties file
     */
    fun loadConfig(): AIServiceConfig {
        if (cachedConfig != null) {
            return cachedConfig!!
        }
        
        val properties = loadProperties()
        val provider = getDefaultProvider(properties)
        
        cachedConfig = when (provider) {
            AIProvider.OPENAI -> createOpenAIConfig(properties)
            AIProvider.GOOGLE_GEMINI -> createGeminiConfig(properties)
            AIProvider.ANTHROPIC_CLAUDE -> createClaudeConfig(properties)
            AIProvider.LOCAL -> createLocalConfig(properties)
            AIProvider.CUSTOM -> createCustomConfig(properties)
        }
        
        return cachedConfig!!
    }
    
    /**
     * Get the default AI provider from configuration
     */
    fun getDefaultProvider(): AIProvider {
        if (cachedProvider != null) {
            return cachedProvider!!
        }
        
        val properties = loadProperties()
        cachedProvider = getDefaultProvider(properties)
        return cachedProvider!!
    }
    
    /**
     * Check if cloud AI is properly configured
     */
    fun isCloudConfigured(): Boolean {
        val config = loadConfig()
        return !config.apiKey.isNullOrBlank() && !config.baseUrl.isNullOrBlank()
    }
    
    /**
     * Reload configuration (clears cache)
     */
    fun reloadConfig() {
        cachedConfig = null
        cachedProvider = null
    }
    
    private fun loadProperties(): Properties {
        val properties = Properties()
        try {
            context.assets.open("ai_config.properties").use { inputStream ->
                properties.load(inputStream)
            }
        } catch (e: IOException) {
            // If file doesn't exist or can't be read, return empty properties
            // This will result in local-only configuration
        }
        return properties
    }
    
    private fun getDefaultProvider(properties: Properties): AIProvider {
        val providerName = properties.getProperty("default.provider", "local").lowercase()
        return when (providerName) {
            "openai" -> AIProvider.OPENAI
            "gemini" -> AIProvider.GOOGLE_GEMINI
            "claude" -> AIProvider.ANTHROPIC_CLAUDE
            "custom" -> AIProvider.CUSTOM
            else -> AIProvider.LOCAL
        }
    }
    
    private fun createOpenAIConfig(properties: Properties): AIServiceConfig {
        return AIServiceConfig(
            apiKey = properties.getProperty("openai.api.key"),
            baseUrl = properties.getProperty("openai.base.url", "https://api.openai.com/v1"),
            model = properties.getProperty("openai.model", "gpt-3.5-turbo"),
            maxTokens = properties.getProperty("max.tokens", "500").toIntOrNull() ?: 500,
            temperature = properties.getProperty("temperature", "0.7").toFloatOrNull() ?: 0.7f,
            timeoutMs = properties.getProperty("timeout.ms", "30000").toLongOrNull() ?: AppConstants.Timeouts.TTS_SYNTHESIS_TIMEOUT_MS,
            retryAttempts = properties.getProperty("retry.attempts", "3").toIntOrNull() ?: 3,
            useLocalFirst = properties.getProperty("use.local.first", "true").toBooleanStrictOrNull() ?: true
        )
    }
    
    private fun createGeminiConfig(properties: Properties): AIServiceConfig {
        return AIServiceConfig(
            apiKey = properties.getProperty("gemini.api.key"),
            baseUrl = properties.getProperty("gemini.base.url", "https://generativelanguage.googleapis.com/v1beta"),
            model = properties.getProperty("gemini.model", "gemini-pro"),
            maxTokens = properties.getProperty("max.tokens", "500").toIntOrNull() ?: 500,
            temperature = properties.getProperty("temperature", "0.7").toFloatOrNull() ?: 0.7f,
            timeoutMs = properties.getProperty("timeout.ms", "30000").toLongOrNull() ?: AppConstants.Timeouts.TTS_SYNTHESIS_TIMEOUT_MS,
            retryAttempts = properties.getProperty("retry.attempts", "3").toIntOrNull() ?: 3,
            useLocalFirst = properties.getProperty("use.local.first", "true").toBooleanStrictOrNull() ?: true
        )
    }
    
    private fun createClaudeConfig(properties: Properties): AIServiceConfig {
        return AIServiceConfig(
            apiKey = properties.getProperty("claude.api.key"),
            baseUrl = properties.getProperty("claude.base.url", "https://api.anthropic.com/v1"),
            model = properties.getProperty("claude.model", "claude-3-sonnet-20240229"),
            maxTokens = properties.getProperty("max.tokens", "500").toIntOrNull() ?: 500,
            temperature = properties.getProperty("temperature", "0.7").toFloatOrNull() ?: 0.7f,
            timeoutMs = properties.getProperty("timeout.ms", "30000").toLongOrNull() ?: AppConstants.Timeouts.TTS_SYNTHESIS_TIMEOUT_MS,
            retryAttempts = properties.getProperty("retry.attempts", "3").toIntOrNull() ?: 3,
            useLocalFirst = properties.getProperty("use.local.first", "true").toBooleanStrictOrNull() ?: true
        )
    }
    
    private fun createLocalConfig(properties: Properties): AIServiceConfig {
        return AIServiceConfig(
            apiKey = null,
            baseUrl = null,
            model = "local",
            maxTokens = properties.getProperty("max.tokens", "500").toIntOrNull() ?: 500,
            temperature = properties.getProperty("temperature", "0.7").toFloatOrNull() ?: 0.7f,
            timeoutMs = properties.getProperty("timeout.ms", "30000").toLongOrNull() ?: AppConstants.Timeouts.TTS_SYNTHESIS_TIMEOUT_MS,
            retryAttempts = properties.getProperty("retry.attempts", "3").toIntOrNull() ?: 3,
            useLocalFirst = true
        )
    }
    
    private fun createCustomConfig(properties: Properties): AIServiceConfig {
        return AIServiceConfig(
            apiKey = properties.getProperty("custom.api.key"),
            baseUrl = properties.getProperty("custom.base.url"),
            model = properties.getProperty("custom.model", "custom"),
            maxTokens = properties.getProperty("max.tokens", "500").toIntOrNull() ?: 500,
            temperature = properties.getProperty("temperature", "0.7").toFloatOrNull() ?: 0.7f,
            timeoutMs = properties.getProperty("timeout.ms", "30000").toLongOrNull() ?: AppConstants.Timeouts.TTS_SYNTHESIS_TIMEOUT_MS,
            retryAttempts = properties.getProperty("retry.attempts", "3").toIntOrNull() ?: 3,
            useLocalFirst = properties.getProperty("use.local.first", "true").toBooleanStrictOrNull() ?: true
        )
    }
}