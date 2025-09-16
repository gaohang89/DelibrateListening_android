package com.example.myapplication.domain.repository

import com.example.myapplication.domain.model.Configuration
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for configuration settings operations
 */
interface ConfigurationRepository {
    
    /**
     * Get current configuration settings as a flow
     */
    fun getConfiguration(): Flow<Configuration>
    
    /**
     * Update rewind time setting
     */
    suspend fun updateRewindTime(seconds: Int): Result<Unit>
    
    /**
     * Update rewind speed setting
     */
    suspend fun updateRewindSpeed(speed: Float): Result<Unit>
    
    /**
     * Update default playback speed setting
     */
    suspend fun updateDefaultPlaybackSpeed(speed: Float): Result<Unit>
    
    /**
     * Update AI explanation enabled setting
     */
    suspend fun updateEnableAIExplanation(enabled: Boolean): Result<Unit>
    
    /**
     * Update entire configuration
     */
    suspend fun updateConfiguration(configuration: Configuration): Result<Unit>
    
    /**
     * Reset configuration to default values
     */
    suspend fun resetToDefaults(): Result<Unit>
}