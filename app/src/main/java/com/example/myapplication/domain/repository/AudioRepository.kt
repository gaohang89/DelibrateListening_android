package com.example.myapplication.domain.repository

import android.net.Uri
import com.example.myapplication.domain.model.AudioFile
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for audio file operations
 */
interface AudioRepository {
    
    /**
     * Get audio file information from URI
     */
    suspend fun getAudioFileFromUri(uri: Uri): Result<AudioFile>
    
    /**
     * Get all available audio files from device storage
     */
    suspend fun getAvailableAudioFiles(): Result<List<AudioFile>>
    
    /**
     * Check if the given URI is a valid audio file
     */
    suspend fun isValidAudioFile(uri: Uri): Boolean
    
    /**
     * Get recently played audio files
     */
    suspend fun getRecentlyPlayedFiles(): Result<List<AudioFile>>
    
    /**
     * Save audio file to recently played list
     */
    suspend fun saveToRecentlyPlayed(audioFile: AudioFile): Result<Unit>
}