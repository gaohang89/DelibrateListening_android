package com.example.myapplication.domain.model

/**
 * Represents the current state of audio playback
 */
data class PlaybackState(
    val isPlaying: Boolean = false,
    val currentPosition: Long = 0L, // Current position in milliseconds
    val duration: Long = 0L, // Total duration in milliseconds
    val playbackSpeed: Float = 1.0f, // Playback speed multiplier
    val currentAudioFile: AudioFile? = null,
    val isLoading: Boolean = false,
    val error: String? = null
) {
    /**
     * Returns the progress as a percentage (0.0 to 1.0)
     */
    val progress: Float
        get() = if (duration > 0) currentPosition.toFloat() / duration.toFloat() else 0f
    
    /**
     * Returns formatted time string for current position
     */
    val formattedCurrentTime: String
        get() = formatTime(currentPosition)
    
    /**
     * Returns formatted time string for total duration
     */
    val formattedDuration: String
        get() = formatTime(duration)
    
    private fun formatTime(timeMs: Long): String {
        val totalSeconds = timeMs / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format("%02d:%02d", minutes, seconds)
    }
}