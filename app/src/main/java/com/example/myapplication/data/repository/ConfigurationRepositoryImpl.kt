package com.example.myapplication.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.myapplication.domain.model.Configuration
import com.example.myapplication.domain.repository.ConfigurationRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConfigurationRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : ConfigurationRepository {
    
    companion object {
        private const val PREFS_NAME = "audio_player_config"
        private const val KEY_REWIND_TIME = "rewind_time_seconds"
        private const val KEY_REWIND_SPEED = "rewind_speed"
        private const val KEY_DEFAULT_PLAYBACK_SPEED = "default_playback_speed"
        private const val KEY_ENABLE_AI_EXPLANATION = "enable_ai_explanation"
    }
    
    private val sharedPreferences: SharedPreferences = 
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    private val _configuration = MutableStateFlow(loadConfiguration())
    
    override fun getConfiguration(): Flow<Configuration> {
        return _configuration.asStateFlow()
    }
    
    override suspend fun updateRewindTime(seconds: Int): Result<Unit> {
        return try {
            sharedPreferences.edit()
                .putInt(KEY_REWIND_TIME, seconds)
                .apply()
            
            _configuration.value = _configuration.value.copy(rewindTimeSeconds = seconds)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun updateRewindSpeed(speed: Float): Result<Unit> {
        return try {
            sharedPreferences.edit()
                .putFloat(KEY_REWIND_SPEED, speed)
                .apply()
            
            _configuration.value = _configuration.value.copy(rewindSpeed = speed)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun updateDefaultPlaybackSpeed(speed: Float): Result<Unit> {
        return try {
            val currentConfig = _configuration.value
            val updatedConfig = currentConfig.copy(defaultPlaybackSpeed = speed)
            
            sharedPreferences.edit()
                .putFloat(KEY_DEFAULT_PLAYBACK_SPEED, speed)
                .apply()
            
            _configuration.value = updatedConfig
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    

    
    override suspend fun updateEnableAIExplanation(enabled: Boolean): Result<Unit> {
        return try {
            sharedPreferences.edit()
                .putBoolean(KEY_ENABLE_AI_EXPLANATION, enabled)
                .apply()
            
            _configuration.value = _configuration.value.copy(enableAIExplanation = enabled)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun updateConfiguration(configuration: Configuration): Result<Unit> {
        return try {
            sharedPreferences.edit()
                .putInt(KEY_REWIND_TIME, configuration.rewindTimeSeconds)
                .putFloat(KEY_REWIND_SPEED, configuration.rewindSpeed)
                .putFloat(KEY_DEFAULT_PLAYBACK_SPEED, configuration.defaultPlaybackSpeed)
                .putBoolean(KEY_ENABLE_AI_EXPLANATION, configuration.enableAIExplanation)
                .apply()
            
            _configuration.value = configuration
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun resetToDefaults(): Result<Unit> {
        return try {
            sharedPreferences.edit().clear().apply()
            _configuration.value = Configuration.DEFAULT
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    private fun loadConfiguration(): Configuration {
        return Configuration(
            rewindTimeSeconds = sharedPreferences.getInt(
                KEY_REWIND_TIME, 
                Configuration.DEFAULT.rewindTimeSeconds
            ),
            rewindSpeed = sharedPreferences.getFloat(
                KEY_REWIND_SPEED, 
                Configuration.DEFAULT.rewindSpeed
            ),
            defaultPlaybackSpeed = sharedPreferences.getFloat(
                KEY_DEFAULT_PLAYBACK_SPEED,
                Configuration.DEFAULT.defaultPlaybackSpeed
            ),
            enableAIExplanation = sharedPreferences.getBoolean(
                KEY_ENABLE_AI_EXPLANATION,
                Configuration.DEFAULT.enableAIExplanation
            )
        )
    }
}