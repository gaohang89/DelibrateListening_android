package com.example.myapplication.domain.model

/**
 * Data class representing user configuration settings
 */
data class Configuration(
    val rewindTimeSeconds: Int = 10,
    val rewindSpeed: Float = 0.5f,
    val defaultPlaybackSpeed: Float = 1.0f,
    val appVersion: String = "1.0",
    val appName: String = "Audio Player",
    val enableAIExplanation: Boolean = true
) {
    companion object {
        val DEFAULT = Configuration()
        
        // Predefined rewind time options (in seconds)
        val REWIND_TIME_OPTIONS = listOf(5, 10, 15, 30)
        
        // Predefined rewind speed options
        val REWIND_SPEED_OPTIONS = listOf(0.25f, 0.5f, 0.75f, 1.0f)
        
        // Predefined default playback speed options
        val DEFAULT_PLAYBACK_SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    }
}