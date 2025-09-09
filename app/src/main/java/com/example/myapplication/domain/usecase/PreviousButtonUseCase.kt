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
        
        // Get current position
        val currentState = audioPlayerRepository.playbackState.first()
        val currentPosition = currentState.currentPosition
        val wasPlaying = currentState.isPlaying
        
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
            
            // Start a coroutine to monitor playback and restore normal speed
            slowPlaybackJob = CoroutineScope(Dispatchers.Main).launch {
                try {
                    // Calculate how long to play at the configured speed
                    // At slower speed, the rewound segment takes longer to play
                    val slowPlaybackDuration = (actualRewindAmount / rewindSpeed).toLong()
                    
                    // Wait for the rewound segment to finish playing at 0.5x speed
                    delay(slowPlaybackDuration)
                    
                    // Resume normal speed
                    audioPlayerRepository.setPlaybackSpeed(1.0f)
                } catch (e: Exception) {
                    // If cancelled or error occurs, still try to restore normal speed
                    try {
                        audioPlayerRepository.setPlaybackSpeed(1.0f)
                    } catch (restoreException: Exception) {
                        // Log error in real implementation
                    }
                }
            }
        } else {
            // If not playing or no actual rewind, just ensure normal speed
            audioPlayerRepository.setPlaybackSpeed(1.0f)
        }
    }
    
    fun cancelSlowPlayback() {
        slowPlaybackJob?.cancel()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                audioPlayerRepository.setPlaybackSpeed(1.0f)
            } catch (e: Exception) {
                // Log error in real implementation
            }
        }
    }
}