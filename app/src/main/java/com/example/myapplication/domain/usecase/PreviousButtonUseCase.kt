package com.example.myapplication.domain.usecase

import com.example.myapplication.domain.repository.AudioPlayerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreviousButtonUseCase @Inject constructor(
    private val audioPlayerRepository: AudioPlayerRepository
) {
    private var slowPlaybackJob: Job? = null
    
    suspend operator fun invoke(rewindDurationMs: Long = 10_000L, rewindSpeed: Float = 0.5f) {
        // Cancel any existing slow playback job
        slowPlaybackJob?.cancel()
        
        // Get current state and remember the original playback speed
        val currentState = audioPlayerRepository.playbackState.first()
        val currentPosition = currentState.currentPosition
        val wasPlaying = currentState.isPlaying
        val originalPlaybackSpeed = currentState.playbackSpeed // Remember user's selected speed
        
        // Calculate new position (rewind 10 seconds)
        val newPosition = maxOf(0L, currentPosition - rewindDurationMs)
        val actualRewindAmount = currentPosition - newPosition
        
        // Seek to new position
        audioPlayerRepository.seekTo(newPosition)
        
        if (wasPlaying && actualRewindAmount > 0) {
            // Set playback speed for the rewound segment
            audioPlayerRepository.setPlaybackSpeed(rewindSpeed)
            
            // Ensure playback is started
            audioPlayerRepository.play()
            
            // Start a coroutine to monitor playback and restore original speed
            slowPlaybackJob = CoroutineScope(Dispatchers.Main).launch {
                try {
                    // Calculate real-time duration needed to play the rewound segment at slower speed
                    // Formula: (audio_duration_ms / playback_speed) = real_time_duration_ms
                    // Example: 10 seconds at 0.5x speed = 10000ms / 0.5 = 20000ms real time
                    val slowPlaybackDuration = (actualRewindAmount / rewindSpeed).toLong()
                    
                    // Wait for the rewound segment to finish playing at rewind speed
                    delay(slowPlaybackDuration)
                    
                    // Restore the user's original playback speed
                    audioPlayerRepository.setPlaybackSpeed(originalPlaybackSpeed)
                } catch (e: Exception) {
                    // If cancelled or error occurs, still try to restore original speed
                    try {
                        audioPlayerRepository.setPlaybackSpeed(originalPlaybackSpeed)
                    } catch (restoreException: Exception) {
                        // Log error in real implementation
                    }
                }
            }
        } else {
            // If not playing or no actual rewind, maintain the original speed
            // No need to change speed in this case
        }
    }
    
    fun cancelSlowPlayback() {
        slowPlaybackJob?.cancel()
        // Note: When cancelling, we don't restore speed here as it should be handled
        // by the calling code or the user can manually adjust if needed
    }
}