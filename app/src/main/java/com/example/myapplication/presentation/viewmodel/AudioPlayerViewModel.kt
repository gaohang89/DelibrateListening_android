package com.example.myapplication.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.domain.model.AudioFile
import com.example.myapplication.domain.model.PlaybackState
import com.example.myapplication.domain.usecase.AIButtonUseCase
import com.example.myapplication.domain.usecase.AILearningWorkflowResult
import com.example.myapplication.domain.usecase.LoadAudioFileUseCase
import com.example.myapplication.domain.usecase.TextToSpeechUseCase
import com.example.myapplication.domain.service.TextToSpeechResult
import android.util.Log
import com.example.myapplication.domain.constants.AppConstants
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
    val aiResult: String? = null,
    val aiProcessingStatus: String? = null,
    val showSuccessMessage: Boolean = false,
    val successMessage: String? = null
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
    private val permissionHandler: PermissionHandler,
    private val textToSpeechUseCase: TextToSpeechUseCase,
    private val globalAudioStateManager: com.example.myapplication.domain.manager.GlobalAudioStateManager
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(AudioPlayerUiState())
    val uiState: StateFlow<AudioPlayerUiState> = _uiState.asStateFlow()
    
    init {
        observePlaybackState()
        loadAvailableAudioFiles()
        initializeDefaultPlaybackSpeed()
        observeGlobalAudioState()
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
                if (isCurrentlyPlaying) {
                    pause()
                } else {
                    play()
                }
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
                // Stop any ongoing TTS playback before starting main audio
                textToSpeechUseCase.stop()
                
                // Notify global state manager that main activity audio is playing
                globalAudioStateManager.setMainActivityAudioPlaying(true)
                audioPlayerRepository.play()
            } catch (e: Exception) {
                globalAudioStateManager.setMainActivityAudioPlaying(false)
                _uiState.value = _uiState.value.copy(
                    error = "Play error: ${e.message}"
                )
            }
        }
    }

    fun pause() {
        viewModelScope.launch {
            try {
                // Notify global state manager that main activity audio is paused
                globalAudioStateManager.setMainActivityAudioPlaying(false)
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
                val rewindTimeMs = configuration.rewindTimeSeconds * AppConstants.Time.MS_PER_SECOND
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
        android.util.Log.d("AI_DEBUG", "AI Button clicked - Starting workflow")
        
        // Check RECORD_AUDIO permission first
        if (!permissionHandler.hasRecordAudioPermission()) {
            android.util.Log.d("AI_DEBUG", "RECORD_AUDIO permission not granted, requesting...")
            requestRecordAudioPermission()
            return
        }
        
        viewModelScope.launch {
            try {
                val currentState = _uiState.value
                val playbackState = currentState.playbackState
                
                android.util.Log.d("AI_DEBUG", "Current audio playing: ${playbackState.isPlaying}")
                android.util.Log.d("AI_DEBUG", "Current file: ${playbackState.currentAudioFile?.title}")
                android.util.Log.d("AI_DEBUG", "Is AI processing: ${currentState.isAIProcessing}")
                
                // Only proceed if audio is playing and we have a current file
                if (!playbackState.isPlaying || playbackState.currentAudioFile == null) {
                    android.util.Log.d("AI_DEBUG", "Validation failed - audio not playing or no file")
                    _uiState.value = currentState.copy(
                        error = "❌ Please start playing audio before using AI explanation",
                        aiProcessingStatus = null
                    )
                    return@launch
                }
                
                // Get ExoPlayer instance
                val exoPlayer = audioPlayerRepository.getExoPlayer()
                if (exoPlayer == null) {
                    _uiState.value = currentState.copy(
                        error = "❌ Audio player not available",
                        aiProcessingStatus = null
                    )
                    return@launch
                }
                
                // Rewind exactly 20 seconds of track playback time (not wall-clock time)
                // This ensures the user hears exactly 20 seconds of content that will be analyzed
                val trackContentDurationMs = AppConstants.Capture.BEFORE_CURRENT_POSITION_MS // 20 seconds of track content
                android.util.Log.d("AI_DEBUG", "Rewinding exactly ${trackContentDurationMs}ms of track content before AI processing")
                
                try {
                    val configuration = configurationRepository.getConfiguration().first()
                    val rewindSpeed = configuration.rewindSpeed
                    
                    // Calculate the position difference needed to achieve exactly 20 seconds of track content
                    // Since rewind plays at rewindSpeed, we need to rewind by exactly trackContentDurationMs position
                    // The rewind speed affects playback time, but position difference determines track content
                    val rewindPositionDifference = trackContentDurationMs // Always rewind 20 seconds of position for 20 seconds of content
                    
                    android.util.Log.d("AI_DEBUG", "Rewind speed: ${rewindSpeed}x, position difference: ${rewindPositionDifference}ms")
                    previousButtonUseCase(rewindPositionDifference, rewindSpeed)
                    android.util.Log.d("AI_DEBUG", "Rewind completed successfully")
                } catch (e: Exception) {
                    android.util.Log.e("AI_DEBUG", "Rewind failed: ${e.message}")
                    _uiState.value = currentState.copy(
                        error = "❌ Failed to rewind audio: ${e.message}",
                        aiProcessingStatus = null
                    )
                    return@launch
                }
                
                // Get current position after rewind for extraction
                val currentPositionAfterRewind = exoPlayer.currentPosition
                android.util.Log.d("AI_DEBUG", "Current position after rewind: ${currentPositionAfterRewind}ms")
                
                // Set AI processing state
                _uiState.value = currentState.copy(
                    isAIProcessing = true,
                    error = null,
                    aiProcessingStatus = "🚀 Starting AI analysis...",
                    showSuccessMessage = false
                )
                
                // Execute AI workflow with the post-rewind position
                aiButtonUseCase.executeAILearningWorkflow(
                    exoPlayer = exoPlayer,
                    useLocalFirst = false, // Use OpenAI since we fixed the config
                    durationMs = AppConstants.Capture.DEFAULT_CAPTURE_DURATION_MS, // 50 seconds for longer audio extraction
                    startPosition = currentPositionAfterRewind // Pass the position after rewind
                ).collect { result ->
                    android.util.Log.d("AI_DEBUG", "Received workflow result: $result")
                    when (result) {
                        is AILearningWorkflowResult.Success -> {
                            // Note saved successfully - reset processing state without showing message
                            android.util.Log.d("AI_DEBUG", "Note saved successfully, resetting processing state")
                            _uiState.value = _uiState.value.copy(
                                isAIProcessing = false,
                                aiResult = null,
                                aiProcessingStatus = null
                            )
                        }
                        is AILearningWorkflowResult.WorkflowCompleted -> {
                            // Workflow fully completed including TTS - reset UI state without showing message
                            android.util.Log.d("AI_DEBUG", "Workflow completed, resetting UI state")
                            _uiState.value = _uiState.value.copy(
                                isAIProcessing = false,
                                aiProcessingStatus = null
                            )
                        }
                        is AILearningWorkflowResult.Error -> {
                            android.util.Log.e("AI_DEBUG", "Workflow error: ${result.message}", result.exception)
                            _uiState.value = _uiState.value.copy(
                                isAIProcessing = false,
                                error = "❌ AI processing failed: ${result.message}\n\n💡 Debug tip: Check your API key and internet connection",
                                aiProcessingStatus = null
                            )
                        }
                        is AILearningWorkflowResult.Started -> {
                            _uiState.value = _uiState.value.copy(
                                aiProcessingStatus = "🎯 AI workflow started..."
                            )
                        }
                        is AILearningWorkflowResult.CapturingAudio -> {
                            _uiState.value = _uiState.value.copy(
                                aiProcessingStatus = "🎤 Capturing audio..."
                            )
                        }
                        is AILearningWorkflowResult.ProcessingSpeech -> {
                            _uiState.value = _uiState.value.copy(
                                aiProcessingStatus = "🗣️ Converting speech to text..."
                            )
                        }
                        is AILearningWorkflowResult.SpeechProcessed -> {
                            _uiState.value = _uiState.value.copy(
                                aiProcessingStatus = "📝 Speech processed successfully"
                            )
                        }
                        is AILearningWorkflowResult.SpeechRecognitionError -> {
                            android.util.Log.e("AI_DEBUG", "Speech recognition error: ${result.message}")
                            val errorMessage = if (result.isServiceUnavailable) {
                                "🎤 Speech recognition service is not available on this device.\n\n💡 Try using a different device or check if Google Speech Services are installed."
                            } else {
                                "🎤 Speech recognition failed: ${result.message}\n\n💡 Please try again or check your microphone permissions."
                            }
                            _uiState.value = _uiState.value.copy(
                                isAIProcessing = false,
                                error = errorMessage,
                                aiProcessingStatus = null
                            )
                        }
                        is AILearningWorkflowResult.ProcessingAI -> {
                            _uiState.value = _uiState.value.copy(
                                aiProcessingStatus = "🤖 AI analyzing content..."
                            )
                        }
                        is AILearningWorkflowResult.AIProcessed -> {
                            _uiState.value = _uiState.value.copy(
                                aiProcessingStatus = "✨ AI analysis complete"
                            )
                        }
                        is AILearningWorkflowResult.GeneratingSpeech -> {
                            _uiState.value = _uiState.value.copy(
                                aiProcessingStatus = "🔊 Generating speech..."
                            )
                        }
                        is AILearningWorkflowResult.PlayingExplanation -> {
                            _uiState.value = _uiState.value.copy(
                                aiProcessingStatus = "🗣️ Reading explanation aloud..."
                            )
                        }
                        is AILearningWorkflowResult.SavingNote -> {
                            _uiState.value = _uiState.value.copy(
                                aiProcessingStatus = "💾 Saving learning note..."
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isAIProcessing = false,
                    error = "❌ AI button error: ${e.message}\n\n🔧 Debug: Check logs for detailed error information",
                    aiProcessingStatus = null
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
    
    private fun requestRecordAudioPermission() {
        permissionHandler.requestRecordAudioPermission { granted ->
            if (granted) {
                android.util.Log.d("AI_DEBUG", "RECORD_AUDIO permission granted, retrying AI workflow")
                onAIButtonClicked() // Retry the AI workflow
            } else {
                android.util.Log.d("AI_DEBUG", "RECORD_AUDIO permission denied")
                _uiState.value = _uiState.value.copy(
                    error = "Microphone permission is required for speech recognition"
                )
            }
        }
    }
    
    fun onErrorDismissed() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    fun onSuccessMessageDismissed() {
        _uiState.value = _uiState.value.copy(
            showSuccessMessage = false,
            successMessage = null,
            aiResult = null // Clear aiResult as well
        )
    }
    
    fun clearAIState() {
        _uiState.value = _uiState.value.copy(
            isAIProcessing = false,
            aiResult = null,
            aiProcessingStatus = null,
            showSuccessMessage = false,
            successMessage = null
        )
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
    
    private fun observeGlobalAudioState() {
        viewModelScope.launch {
            globalAudioStateManager.globalAudioState.collect { globalState ->
                // If AI Learning Notes audio starts playing, pause main activity audio
                if ((globalState.isAILearningNotesAudioPlaying || globalState.isAILearningNotesReplayPlaying) 
                    && _uiState.value.playbackState.isPlaying) {
                    try {
                        audioPlayerRepository.pause()
                    } catch (e: Exception) {
                        _uiState.value = _uiState.value.copy(
                            error = "Failed to pause main activity audio: ${e.message}"
                        )
                    }
                }
                
                // If TTS starts playing, pause main activity audio
                if (globalState.isTTSPlaying && _uiState.value.playbackState.isPlaying) {
                    try {
                        audioPlayerRepository.pause()
                        Log.d("AudioPlayerViewModel", "Paused main audio due to TTS playback from source: ${globalState.ttsSource}")
                    } catch (e: Exception) {
                        _uiState.value = _uiState.value.copy(
                            error = "Failed to pause main activity audio for TTS: ${e.message}"
                        )
                    }
                }
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch {
            audioPlayerRepository.release()
        }
    }
}