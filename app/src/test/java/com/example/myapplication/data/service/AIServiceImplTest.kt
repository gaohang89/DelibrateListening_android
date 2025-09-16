package com.example.myapplication.data.service

import com.example.myapplication.data.config.AIConfigLoader
import com.example.myapplication.domain.repository.ConfigurationRepository
import com.example.myapplication.domain.service.AIProvider
import com.example.myapplication.domain.service.AIServiceConfig
import com.example.myapplication.domain.service.AIServiceResult
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*

/**
 * Unit tests for AIServiceImpl.
 * Tests the local AI processing logic and configuration management.
 */
class AIServiceImplTest {
    
    private lateinit var aiService: AIServiceImpl
    private lateinit var mockAIConfigLoader: AIConfigLoader
    private lateinit var mockConfigurationRepository: ConfigurationRepository
    
    @Before
    fun setup() {
        mockAIConfigLoader = mockk()
        mockConfigurationRepository = mockk()
        
        // Setup default configuration with no cloud configuration
        val defaultConfig = AIServiceConfig(
            promptTemplate = "Please explain this in simple terms: {text}",
            maxTokens = 500,
            temperature = 0.7f,
            model = "local",
            apiKey = null,
            baseUrl = null,
            timeoutMs = 30000,
            retryAttempts = 3,
            useLocalFirst = true
        )
        every { mockAIConfigLoader.loadConfig() } returns defaultConfig
        every { mockAIConfigLoader.isCloudConfigured() } returns false
        every { mockAIConfigLoader.getDefaultProvider() } returns AIProvider.LOCAL
        
        aiService = AIServiceImpl(mockAIConfigLoader, mockConfigurationRepository)
    }
    
    @Test
    fun `generateWithLocalAI should return explanation for music chord term`() = runTest {
        // Arrange
        val inputText = "major chord"
        
        // Act
        val results = aiService.generateWithLocalAI(inputText).toList()
        
        // Assert
        val successResult = results.filterIsInstance<AIServiceResult.Success>().firstOrNull()
        assertNotNull("Should return success result", successResult)
        assertTrue("Should contain chord explanation", 
            successResult!!.explanation.contains("chord", ignoreCase = true))
        assertTrue("Should contain musical notes", 
            successResult.explanation.contains("musical notes", ignoreCase = true))
        assertTrue("Should have high confidence for known term", successResult.confidence >= 0.8f)
    }
    
    @Test
    fun `generateWithLocalAI should return explanation for scale term`() = runTest {
        // Arrange
        val inputText = "pentatonic scale"
        
        // Act
        val results = aiService.generateWithLocalAI(inputText).toList()
        
        // Assert
        val successResult = results.filterIsInstance<AIServiceResult.Success>().firstOrNull()
        assertNotNull("Should return success result", successResult)
        assertTrue("Should contain scale explanation", 
            successResult!!.explanation.contains("scale", ignoreCase = true))
        assertTrue("Should mention sequence of notes", 
            successResult.explanation.contains("sequence", ignoreCase = true))
        assertTrue("Should have high confidence for known term", successResult.confidence >= 0.8f)
    }
    
    @Test
    fun `generateWithLocalAI should return explanation for frequency term`() = runTest {
        // Arrange
        val inputText = "audio frequency"
        
        // Act
        val results = aiService.generateWithLocalAI(inputText).toList()
        
        // Assert
        val successResult = results.filterIsInstance<AIServiceResult.Success>().firstOrNull()
        assertNotNull("Should return success result", successResult)
        assertTrue("Should contain frequency explanation", 
            successResult!!.explanation.contains("frequency", ignoreCase = true))
        assertTrue("Should mention Hertz", 
            successResult.explanation.contains("Hertz", ignoreCase = true))
        assertTrue("Should mention sound waves", 
            successResult.explanation.contains("sound wave", ignoreCase = true))
        assertTrue("Should have high confidence for known term", successResult.confidence >= 0.8f)
    }
    
    @Test
    fun `generateWithLocalAI should return generic explanation for unknown term`() = runTest {
        // Arrange
        val inputText = "unknown technical term"
        
        // Act
        val results = aiService.generateWithLocalAI(inputText).toList()
        
        // Assert
        val successResult = results.filterIsInstance<AIServiceResult.Success>().firstOrNull()
        assertNotNull("Should return success result", successResult)
        assertTrue("Should contain generic explanation", 
            successResult!!.explanation.contains("audio, music, or media", ignoreCase = true))
        assertTrue("Should have lower confidence for unknown term", successResult.confidence < 0.8f)
    }
    
    @Test
    fun `generateWithLocalAI should handle short text appropriately`() = runTest {
        // Arrange
        val inputText = "beat"
        
        // Act
        val results = aiService.generateWithLocalAI(inputText).toList()
        
        // Assert
        val successResult = results.filterIsInstance<AIServiceResult.Success>().firstOrNull()
        assertNotNull("Should return success result", successResult)
        assertTrue("Should mention single word", 
            successResult!!.explanation.contains("single word", ignoreCase = true))
        assertTrue("Should have medium confidence", successResult.confidence >= 0.4f)
    }
    
    @Test
    fun `generateWithLocalAI should emit processing states`() = runTest {
        // Arrange
        val inputText = "rhythm pattern"
        
        // Act
        val results = aiService.generateWithLocalAI(inputText).toList()
        
        // Assert
        assertTrue("Should emit processing states", 
            results.any { it is AIServiceResult.Processing })
        assertTrue("Should emit success state", 
            results.any { it is AIServiceResult.Success })
        
        // Check processing progression
        val processingResults = results.filterIsInstance<AIServiceResult.Processing>()
        assertTrue("Should have multiple processing states", processingResults.size >= 2)
        
        // Verify progress increases
        for (i in 1 until processingResults.size) {
            assertTrue("Progress should increase", 
                processingResults[i].progress >= processingResults[i-1].progress)
        }
    }
    
    @Test
    fun `generateWithCloudAI should return error when cloud AI is not configured`() = runTest {
        // Arrange
        val inputText = "test input"
        
        // Act
        val results = aiService.generateWithCloudAI(inputText).toList()
        
        // Assert
        assertTrue("Should emit processing states", 
            results.any { it is AIServiceResult.Processing })
        assertTrue("Should emit error for missing cloud configuration", 
            results.any { it is AIServiceResult.Error && it.message.contains("Cloud AI not configured") })
    }
    
    @Test
    fun `generateWithCloudAI should return success when cloud AI is configured`() = runTest {
        // Arrange
        val inputText = "test input"
        every { mockAIConfigLoader.isCloudConfigured() } returns true
        
        // Act
        val results = aiService.generateWithCloudAI(inputText).toList()
        
        // Assert
        assertTrue("Should emit processing states", 
            results.any { it is AIServiceResult.Processing })
        assertTrue("Should emit success when cloud AI is configured", 
            results.any { it is AIServiceResult.Success && it.explanation.contains("Cloud AI is configured") })
    }
    
    @Test
    fun `generateExplanation should use local AI when useLocalFirst is true and available`() = runTest {
        // Arrange
        val inputText = "melody line"
        
        // Act
        val results = aiService.generateExplanation(inputText, useLocalFirst = true).toList()
        
        // Assert
        val successResult = results.filterIsInstance<AIServiceResult.Success>().firstOrNull()
        assertNotNull("Should return success result", successResult)
        assertTrue("Should contain melody explanation", 
            successResult!!.explanation.contains("melody", ignoreCase = true))
    }
    
    @Test
    fun `isLocalAIAvailable should return true`() {
        // Act & Assert
        assertTrue("Local AI should always be available", aiService.isLocalAIAvailable())
    }
    
    @Test
    fun `isCloudAIAvailable should return false when cloud AI is not configured`() = runTest {
        // Act & Assert
        assertFalse("Cloud AI should not be available without proper configuration", aiService.isCloudAIAvailable())
    }
    
    @Test
    fun `isCloudAIAvailable should return true when cloud AI is configured`() = runTest {
        // Arrange
        every { mockAIConfigLoader.isCloudConfigured() } returns true
        
        // Act & Assert
        assertTrue("Cloud AI should be available when configured", aiService.isCloudAIAvailable())
    }
    
    @Test
    fun `setPromptTemplate should update configuration`() {
        // Arrange
        val newTemplate = "Custom template: {text}"
        
        // Act
        aiService.setPromptTemplate(newTemplate)
        val config = aiService.getConfig()
        
        // Assert
        assertEquals("Should update prompt template", newTemplate, config.promptTemplate)
    }
    
    @Test
    fun `updateConfig should replace entire configuration`() {
        // Arrange
        val newConfig = AIServiceConfig(
            promptTemplate = "New template: {text}",
            maxTokens = 200,
            temperature = 0.8f,
            useLocalFirst = false
        )
        
        // Act
        aiService.updateConfig(newConfig)
        val retrievedConfig = aiService.getConfig()
        
        // Assert
        assertEquals("Should update prompt template", newConfig.promptTemplate, retrievedConfig.promptTemplate)
        assertEquals("Should update max tokens", newConfig.maxTokens, retrievedConfig.maxTokens)
        assertEquals("Should update temperature", newConfig.temperature, retrievedConfig.temperature, 0.01f)
        assertEquals("Should update useLocalFirst", newConfig.useLocalFirst, retrievedConfig.useLocalFirst)
    }
    
    @Test
    fun `confidence calculation should vary based on input content`() = runTest {
        // Test high confidence terms
        val highConfidenceResults = listOf(
            aiService.generateWithLocalAI("chord progression").toList(),
            aiService.generateWithLocalAI("frequency response").toList(),
            aiService.generateWithLocalAI("rhythm pattern").toList()
        )
        
        // Test medium confidence terms
        val mediumConfidenceResults = listOf(
            aiService.generateWithLocalAI("This is a longer text that should get medium confidence").toList()
        )
        
        // Test low confidence terms
        val lowConfidenceResults = listOf(
            aiService.generateWithLocalAI("xyz").toList(),
            aiService.generateWithLocalAI("short").toList()
        )
        
        // Assert confidence levels
        highConfidenceResults.forEach { results ->
            val success = results.filterIsInstance<AIServiceResult.Success>().first()
            assertTrue("High confidence terms should have confidence >= 0.8", success.confidence >= 0.8f)
        }
        
        mediumConfidenceResults.forEach { results ->
            val success = results.filterIsInstance<AIServiceResult.Success>().first()
            assertTrue("Medium confidence terms should have confidence >= 0.6", success.confidence >= 0.6f)
            assertTrue("Medium confidence terms should have confidence < 0.8", success.confidence < 0.8f)
        }
        
        lowConfidenceResults.forEach { results ->
            val success = results.filterIsInstance<AIServiceResult.Success>().first()
            assertTrue("Low confidence terms should have confidence < 0.6", success.confidence < 0.6f)
        }
    }
}