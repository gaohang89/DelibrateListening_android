package com.example.myapplication.domain.usecase

import com.example.myapplication.domain.repository.AudioPlayerRepository
import javax.inject.Inject

/**
 * Use case for handling next button functionality
 * Default behavior: skip forward 10 seconds
 * Can be customized for different behaviors
 */
class NextButtonUseCase @Inject constructor(
    private val audioPlayerRepository: AudioPlayerRepository
) {
    
    companion object {
        private const val SKIP_FORWARD_DURATION_MS = 10_000L // 10 seconds
    }
    
    /**
     * Execute next button behavior
     * Default: Skip forward 10 seconds
     * @param customSkipDuration Optional custom skip duration in milliseconds
     */
    suspend operator fun invoke(customSkipDuration: Long? = null): Result<Unit> {
        val skipDuration = customSkipDuration ?: SKIP_FORWARD_DURATION_MS
        return audioPlayerRepository.skipForward(skipDuration)
    }
}