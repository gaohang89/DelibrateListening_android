package com.example.myapplication.domain.usecase

import com.example.myapplication.domain.repository.AudioPlayerRepository
import javax.inject.Inject

/**
 * Use case for handling play/pause audio functionality
 */
class PlayPauseAudioUseCase @Inject constructor(
    private val audioPlayerRepository: AudioPlayerRepository
) {
    
    /**
     * Toggle play/pause state
     * @param isCurrentlyPlaying Current playing state
     * @return Result of the operation
     */
    suspend operator fun invoke(isCurrentlyPlaying: Boolean): Result<Unit> {
        return if (isCurrentlyPlaying) {
            audioPlayerRepository.pause()
        } else {
            audioPlayerRepository.play()
        }
    }
}