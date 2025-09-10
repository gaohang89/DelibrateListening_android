package com.example.myapplication.domain.repository

import com.example.myapplication.domain.model.AudioFile
import com.example.myapplication.domain.model.PlaybackState
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for audio player operations
 */
interface AudioPlayerRepository {
    
    /**
     * Flow of current playback state
     */
    val playbackState: Flow<PlaybackState>
    
    /**
     * Prepare audio file for playback
     */
    suspend fun prepareAudio(audioFile: AudioFile): Result<Unit>
    
    /**
     * Start or resume playback
     */
    suspend fun play(): Result<Unit>
    
    /**
     * Pause playback
     */
    suspend fun pause(): Result<Unit>
    
    /**
     * Stop playback and release resources
     */
    suspend fun stop(): Result<Unit>
    
    /**
     * Seek to specific position in milliseconds
     */
    suspend fun seekTo(positionMs: Long): Result<Unit>
    
    /**
     * Set playback speed (0.5x, 1.0x, 1.5x, 2.0x, etc.)
     */
    suspend fun setPlaybackSpeed(speed: Float): Result<Unit>
    
    /**
     * Skip backward by specified milliseconds
     */
    suspend fun skipBackward(milliseconds: Long): Result<Unit>
    
    /**
     * Skip forward by specified milliseconds
     */
    suspend fun skipForward(milliseconds: Long): Result<Unit>
    
    /**
     * Release all resources
     */
    suspend fun release()
    
    /**
     * Get the ExoPlayer instance for audio capture operations
     */
    fun getExoPlayer(): androidx.media3.exoplayer.ExoPlayer?
}