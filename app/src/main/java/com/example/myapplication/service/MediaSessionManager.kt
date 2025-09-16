package com.example.myapplication.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.myapplication.presentation.viewmodel.AudioPlayerViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaSessionManager @Inject constructor(
    @ApplicationContext private val context: Context
) : DefaultLifecycleObserver {
    
    private var audioPlayerService: AudioPlayerService? = null
    private var isBound = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    
    // Queue callbacks until service is connected
    private var pendingCallbacks: (() -> Unit)? = null
    
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            android.util.Log.d("MediaSessionManager", "Service connected")
            val binder = service as AudioPlayerService.AudioPlayerBinder
            audioPlayerService = binder.getService()
            isBound = true
            
            // Execute any pending callbacks
            pendingCallbacks?.invoke()
            pendingCallbacks = null
        }
        
        override fun onServiceDisconnected(name: ComponentName?) {
            android.util.Log.d("MediaSessionManager", "Service disconnected")
            audioPlayerService = null
            isBound = false
        }
    }
    
    fun bindToService() {
        android.util.Log.d("MediaSessionManager", "bindToService called")
        val intent = Intent(context, AudioPlayerService::class.java).apply {
            action = "BIND_AUDIO_SERVICE"
        }
        val result = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        android.util.Log.d("MediaSessionManager", "bindService result: $result")
    }
    
    fun unbindFromService() {
        if (isBound) {
            context.unbindService(serviceConnection)
            isBound = false
        }
    }
    
    fun connectViewModel(viewModel: AudioPlayerViewModel) {
        // Observe UI state changes and update MediaSession
        viewModel.uiState
            .onEach { uiState ->
                audioPlayerService?.updatePlaybackState(
                    isPlaying = uiState.playbackState.isPlaying,
                    position = uiState.playbackState.currentPosition,
                    duration = uiState.playbackState.duration,
                    currentFile = uiState.playbackState.currentAudioFile
                )
            }
            .launchIn(scope)
    }
    
    fun setPlaybackCallbacks(
        onPlay: () -> Unit,
        onPause: () -> Unit,
        onPrevious: () -> Unit,
        onNext: () -> Unit,
        onSeekTo: (Long) -> Unit,
        onAIButton: (() -> Unit)? = null
    ) {
        android.util.Log.d("MediaSessionManager", "setPlaybackCallbacks called, service available: ${audioPlayerService != null}, isBound: $isBound")
        
        val setCallbacks = {
            audioPlayerService?.setPlaybackCallbacks(
                onPlay = onPlay,
                onPause = onPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onSeekTo = onSeekTo,
                onAIButton = onAIButton
            )
            Unit
        }
        
        if (audioPlayerService != null) {
            // Service is available, set callbacks immediately
            setCallbacks()
        } else {
            // Service not available yet, queue the callback setting
            android.util.Log.d("MediaSessionManager", "Queueing callbacks until service connects")
            pendingCallbacks = setCallbacks
        }
    }
    
    override fun onDestroy(owner: LifecycleOwner) {
        super.onDestroy(owner)
        unbindFromService()
        scope.cancel()
    }
}