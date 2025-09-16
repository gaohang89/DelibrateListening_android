package com.example.myapplication.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.domain.model.Configuration
import com.example.myapplication.domain.repository.ConfigurationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConfigurationUiState(
    val configuration: Configuration = Configuration.DEFAULT,
    val isLoading: Boolean = false,
    val error: String? = null,
    val showResetDialog: Boolean = false
)

@HiltViewModel
class ConfigurationViewModel @Inject constructor(
    private val configurationRepository: ConfigurationRepository
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(ConfigurationUiState())
    val uiState: StateFlow<ConfigurationUiState> = _uiState.asStateFlow()
    
    init {
        observeConfiguration()
    }
    
    private fun observeConfiguration() {
        viewModelScope.launch {
            configurationRepository.getConfiguration().collect { configuration ->
                _uiState.value = _uiState.value.copy(
                    configuration = configuration,
                    isLoading = false
                )
            }
        }
    }
    
    fun updateRewindTime(seconds: Int) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            configurationRepository.updateRewindTime(seconds)
                .onSuccess {
                    // Configuration will be updated via the flow
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = "Failed to update rewind time: ${exception.message}",
                        isLoading = false
                    )
                }
        }
    }
    
    fun updateRewindSpeed(speed: Float) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            configurationRepository.updateRewindSpeed(speed)
                .onSuccess {
                    // Configuration will be updated via the flow
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = "Failed to update rewind speed: ${exception.message}",
                        isLoading = false
                    )
                }
        }
    }
    
    fun updateDefaultPlaybackSpeed(speed: Float) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            configurationRepository.updateDefaultPlaybackSpeed(speed)
                .onSuccess {
                    // Configuration will be updated via the flow
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = "Failed to update playback speed: ${exception.message}",
                        isLoading = false
                    )
                }
        }
    }
    
    fun updateEnableAIExplanation(enabled: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            configurationRepository.updateEnableAIExplanation(enabled)
                .onSuccess {
                    // Configuration will be updated via the flow
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = "Failed to update AI explanation setting: ${exception.message}",
                        isLoading = false
                    )
                }
        }
    }
    

    
    fun showResetDialog() {
        _uiState.value = _uiState.value.copy(showResetDialog = true)
    }
    
    fun hideResetDialog() {
        _uiState.value = _uiState.value.copy(showResetDialog = false)
    }
    
    fun resetToDefaults() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                showResetDialog = false
            )
            
            configurationRepository.resetToDefaults()
                .onSuccess {
                    // Configuration will be updated via the flow
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = "Failed to reset settings: ${exception.message}",
                        isLoading = false
                    )
                }
        }
    }
    
    fun onErrorDismissed() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}