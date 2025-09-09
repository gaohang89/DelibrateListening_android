package com.example.myapplication.domain.usecase

import android.net.Uri
import com.example.myapplication.domain.model.AudioFile
import com.example.myapplication.domain.repository.AudioPlayerRepository
import com.example.myapplication.domain.repository.AudioRepository
import javax.inject.Inject

/**
 * Use case for loading and preparing audio files for playback
 */
class LoadAudioFileUseCase @Inject constructor(
    private val audioRepository: AudioRepository,
    private val audioPlayerRepository: AudioPlayerRepository
) {
    
    /**
     * Load audio file from URI and prepare for playback
     * @param uri URI of the audio file
     * @return Result containing the loaded AudioFile or error
     */
    suspend operator fun invoke(uri: Uri): Result<AudioFile> {
        return try {
            // First, get audio file information
            val audioFile = audioRepository.getAudioFileFromUri(uri).getOrThrow()
            
            // Prepare the audio for playback
            audioPlayerRepository.prepareAudio(audioFile).getOrThrow()
            
            // Save to recently played
            audioRepository.saveToRecentlyPlayed(audioFile)
            
            Result.success(audioFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Load audio file directly and prepare for playback
     * @param audioFile AudioFile to prepare
     * @return Result of the operation
     */
    suspend operator fun invoke(audioFile: AudioFile): Result<Unit> {
        return try {
            // Prepare the audio for playback
            audioPlayerRepository.prepareAudio(audioFile).getOrThrow()
            
            // Save to recently played
            audioRepository.saveToRecentlyPlayed(audioFile)
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}