package com.example.myapplication.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.domain.model.AudioFile
import com.example.myapplication.domain.model.PlaybackState
import com.example.myapplication.domain.usecase.AIButtonUseCase
import com.example.myapplication.domain.usecase.AILearningWorkflowResult
import com.example.myapplication.domain.usecase.LoadAudioFileUseCase
import com.example.myapplication.domain.usecase.NextButtonUseCase
import com.example.myapplication.domain.usecase.PlayPauseAudioUseCase
import com.example.myapplication.domain.usecase.PreviousButtonUseCase
import com.example.myapplication.domain.repository.AudioPlayerRepository
import com.example.myapplication.domain.repository.AudioRepository
import com.example.myapplication.domain.repository.ConfigurationRepository
import com.example.myapplication.utils.PermissionHandler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AudioPlayerUiState(
    val playbackState: PlaybackState = PlaybackState(),
    val availableAudioFiles: List<AudioFile> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val showFilePicker: Boolean = false,
    val isAIProcessing: Boolean = false,
    val aiResult: String? = null
)

@HiltViewModel
class AudioPlayerViewModel @Inject constructor(
    private val playPauseAudioUseCase: PlayPauseAudioUseCase,
    private val previousButtonUseCase: PreviousButtonUseCase,
    private val nextButtonUseCase: NextButtonUseCase,
    private val loadAudioFileUseCase: LoadAudioFileUseCase,
    private val aiButtonUseCase: AIButtonUseCase,
    private val audioPlayerRepository: AudioPlayerRepository,
    private val audioRepository: AudioRepository,
    private val configurationRepository: ConfigurationRepository,
    private val permissionHandler: PermissionHandler
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(AudioPlayerUiState())
    val uiState: StateFlow<AudioPlayerUiState> = _uiState.asStateFlow()
    
    init {
        observePlaybackState()
        loadAvailableAudioFiles()
        initializeDefaultPlaybackSpeed()
    }
    
    private fun initializeDefaultPlaybackSpeed() {
        viewModelScope.launch {
            try {
                val configuration = configurationRepository.getConfiguration().first()
                audioPlayerRepository.setPlaybackSpeed(configuration.defaultPlaybackSpeed)
            } catch (e: Exception) {

                // Handle error silently, use default speed
            }
        }
    }
    
    private fun observePlaybackState() {
        viewModelScope.launch {
            combine(
                audioPlayerRepository.playbackState,
                _uiState
            ) { playbackState, currentUiState ->
                currentUiState.copy(
                    playbackState = playbackState,
                    error = playbackState.error
                )
            }.collect { newState ->
                _uiState.value = newState
            }
        }
    }
    
    private fun loadAvailableAudioFiles() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            audioRepository.getAvailableAudioFiles()
                .onSuccess { audioFiles ->
                    _uiState.value = _uiState.value.copy(
                        availableAudioFiles = audioFiles,
                        isLoading = false
                    )
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = "Failed to load audio files: ${exception.message}",
                        isLoading = false
                    )
                }
        }
    }
    
    fun onPlayPauseClicked() {
        viewModelScope.launch {
            try {
                val isCurrentlyPlaying = _uiState.value.playbackState.isPlaying
                playPauseAudioUseCase(isCurrentlyPlaying)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Playback error: ${e.message}"
                )
            }
        }
    }
    
    fun play() {
        viewModelScope.launch {
            try {
                audioPlayerRepository.play()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Play error: ${e.message}"
                )
            }
        }
    }
    
    fun pause() {
        viewModelScope.launch {
            try {
                audioPlayerRepository.pause()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Pause error: ${e.message}"
                )
            }
        }
    }
    
    fun onPreviousClicked() {
        viewModelScope.launch {
            try {
                val configuration = configurationRepository.getConfiguration().first()
                val rewindTimeMs = configuration.rewindTimeSeconds * 1000L
                val rewindSpeed = configuration.rewindSpeed
                previousButtonUseCase(rewindTimeMs, rewindSpeed)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Previous button error: ${e.message}"
                )
            }
        }
    }
    
    fun onNextClicked() {
        viewModelScope.launch {
            try {
                nextButtonUseCase()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Next button error: ${e.message}"
                )
            }
        }
    }
    
    fun onAIButtonClicked() {
        viewModelScope.launch {
            try {
                val currentState = _uiState.value
                val playbackState = currentState.playbackState
                
                // Only proceed if audio is playing and we have a current file
                if (!playbackState.isPlaying || playbackState.currentAudioFile == null) {
                    _uiState.value = currentState.copy(
                        error = "Please start playing audio before using AI explanation"
                    )
                    return@launch
                }
                
                // Get ExoPlayer instance
                val exoPlayer = audioPlayerRepository.getExoPlayer()
                if (exoPlayer == null) {
                    _uiState.value = currentState.copy(
                        error = "Audio player not available"
                    )
                    return@launch
                }
                
                // Set AI processing state
                _uiState.value = currentState.copy(
                    isAIProcessing = true,
                    error = null
                )
                
                // Execute AI workflow
                aiButtonUseCase.executeAILearningWorkflow(
                    exoPlayer = exoPlayer,
                    useLocalFirst = true,
                    durationMs = 10000L
                ).collect { result ->
                    when (result) {
                        is AILearningWorkflowResult.Success -> {
                            _uiState.value = _uiState.value.copy(
                                isAIProcessing = false,
                                aiResult = "AI Learning Note saved successfully!"
                            )
                        }
                        is AILearningWorkflowResult.Error -> {
                            _uiState.value = _uiState.value.copy(
                                isAIProcessing = false,
                                error = "AI processing failed: ${result.message}"
                            )
                        }
                        is AILearningWorkflowResult.Started,
                        is AILearningWorkflowResult.CapturingAudio,
                        is AILearningWorkflowResult.ProcessingSpeech,
                        is AILearningWorkflowResult.SpeechProcessed,
                        is AILearningWorkflowResult.ProcessingAI,
                        is AILearningWorkflowResult.AIProcessed,
                        is AILearningWorkflowResult.GeneratingSpeech,
                        is AILearningWorkflowResult.SavingNote -> {
                            // Keep processing state, optionally update with progress
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isAIProcessing = false,
                    error = "AI button error: ${e.message}"
                )
            }
        }
    }
    
    fun onAudioFileSelected(audioFile: AudioFile) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            try {
                loadAudioFileUseCase(audioFile)
                
                // Apply default playback speed from configuration
                val configuration = configurationRepository.getConfiguration().first()
                audioPlayerRepository.setPlaybackSpeed(configuration.defaultPlaybackSpeed)
                
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    showFilePicker = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Failed to load audio file: ${e.message}",
                    isLoading = false
                )
            }
        }
    }
    
    fun onSeekTo(positionMs: Long) {
        viewModelScope.launch {
            try {
                audioPlayerRepository.seekTo(positionMs)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Seek error: ${e.message}"
                )
            }
        }
    }
    
    fun onShowFilePicker() {
        if (permissionHandler.hasAudioPermissions()) {
            _uiState.value = _uiState.value.copy(showFilePicker = true)
            loadAvailableAudioFiles()
        } else {
            requestAudioPermission()
        }
    }
    
    fun onHideFilePicker() {
        _uiState.value = _uiState.value.copy(showFilePicker = false)
    }
    
    private fun requestAudioPermission() {
        permissionHandler.requestAudioPermissions { granted ->
            if (granted) {
                _uiState.value = _uiState.value.copy(showFilePicker = true)
                loadAvailableAudioFiles()
            } else {
                // Handle permission denied - could show a message to user
            }
        }
    }
    
    fun onErrorDismissed() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    fun onPlaybackSpeedChanged(speed: Float) {
        viewModelScope.launch {
            try {
                audioPlayerRepository.setPlaybackSpeed(speed)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Failed to change playback speed: ${e.message}"
                )
            }
        }
    }
    
    fun refreshAudioFiles() {
        loadAvailableAudioFiles()
    }
    
    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch {
            audioPlayerRepository.release()
        }
    }
}