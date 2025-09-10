package com.example.myapplication.data.repository

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.myapplication.domain.model.AudioFile
import com.example.myapplication.domain.model.PlaybackState
import com.example.myapplication.domain.repository.AudioPlayerRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioPlayerRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : AudioPlayerRepository {
    
    private var exoPlayer: ExoPlayer? = null
    private val _playbackState = MutableStateFlow(PlaybackState())
    override val playbackState: Flow<PlaybackState> = _playbackState.asStateFlow()
    
    private var currentAudioFile: AudioFile? = null
    private var isPlayerInitialized = false
    
    init {
        initializePlayer()
    }
    
    private fun initializePlayer() {
        exoPlayer = ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    updatePlaybackState()
                }
                
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    updatePlaybackState()
                }
                
                override fun onPlayerError(error: PlaybackException) {
                    _playbackState.value = _playbackState.value.copy(
                        error = error.message ?: "Playback error occurred",
                        isLoading = false
                    )
                }
            })
        }
        isPlayerInitialized = true
        startPositionUpdates()
    }
    
    override suspend fun prepareAudio(audioFile: AudioFile): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            if (!isPlayerInitialized) {
                initializePlayer()
            }
            
            currentAudioFile = audioFile
            _playbackState.value = _playbackState.value.copy(
                isLoading = true,
                error = null,
                currentAudioFile = audioFile
            )
            
            val mediaItem = MediaItem.fromUri(audioFile.uri)
            exoPlayer?.apply {
                setMediaItem(mediaItem)
                prepare()
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            _playbackState.value = _playbackState.value.copy(
                error = e.message ?: "Failed to prepare audio",
                isLoading = false
            )
            Result.failure(e)
        }
    }
    
    override suspend fun play(): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            exoPlayer?.play()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun pause(): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            exoPlayer?.pause()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun stop(): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            exoPlayer?.stop()
            _playbackState.value = PlaybackState()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun seekTo(positionMs: Long): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            exoPlayer?.seekTo(positionMs)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun setPlaybackSpeed(speed: Float): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            exoPlayer?.setPlaybackSpeed(speed)
            _playbackState.value = _playbackState.value.copy(playbackSpeed = speed)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun skipBackward(milliseconds: Long): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            val currentPosition = exoPlayer?.currentPosition ?: 0L
            val newPosition = maxOf(0L, currentPosition - milliseconds)
            exoPlayer?.seekTo(newPosition)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun skipForward(milliseconds: Long): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            val currentPosition = exoPlayer?.currentPosition ?: 0L
            val duration = exoPlayer?.duration ?: 0L
            val newPosition = minOf(duration, currentPosition + milliseconds)
            exoPlayer?.seekTo(newPosition)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun release() = withContext(Dispatchers.Main) {
        exoPlayer?.release()
        exoPlayer = null
        isPlayerInitialized = false
        _playbackState.value = PlaybackState()
    }
    
    override fun getExoPlayer(): ExoPlayer? = exoPlayer
    
    private fun updatePlaybackState() {
        val player = exoPlayer ?: return
        
        _playbackState.value = _playbackState.value.copy(
            isPlaying = player.isPlaying,
            currentPosition = player.currentPosition,
            duration = if (player.duration > 0) player.duration else _playbackState.value.duration,
            isLoading = player.playbackState == Player.STATE_BUFFERING,
            error = null
        )
    }
    
    private fun startPositionUpdates() {
        // Start a coroutine to periodically update position
        kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
            while (isPlayerInitialized) {
                try {
                    updatePlaybackState()
                    delay(100) // Update every 100ms
                } catch (e: Exception) {
                    // Handle error or break if player is released
                    break
                }
            }
        }
    }
}