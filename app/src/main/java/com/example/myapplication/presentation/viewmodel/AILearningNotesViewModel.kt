package com.example.myapplication.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.domain.model.AILearningNote
import com.example.myapplication.domain.repository.AILearningNotesRepository
import com.example.myapplication.domain.repository.AudioPlayerRepository
import com.example.myapplication.domain.service.TextToSpeechResult
import com.example.myapplication.domain.usecase.TextToSpeechUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AILearningNotesUiState(
    val notes: List<AILearningNote> = emptyList(),
    val filteredNotes: List<AILearningNote> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val availableTags: List<String> = emptyList(),
    val showFavoritesOnly: Boolean = false,
    val selectedNote: AILearningNote? = null,
    val isPlayingAudio: Boolean = false,
    val playingNoteId: String? = null
)

@HiltViewModel
class AILearningNotesViewModel @Inject constructor(
    private val notesRepository: AILearningNotesRepository,
    private val textToSpeechUseCase: TextToSpeechUseCase,
    private val audioPlayerRepository: AudioPlayerRepository
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(AILearningNotesUiState())
    val uiState: StateFlow<AILearningNotesUiState> = _uiState.asStateFlow()
    
    init {
        loadNotes()
    }
    
    fun loadNotes() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            
            try {
                notesRepository.getAllNotes()
                    .catch { exception ->
                        _uiState.update { 
                            it.copy(
                                isLoading = false, 
                                error = "Failed to load notes: ${exception.message}"
                            ) 
                        }
                    }
                    .collect { notes ->
                        val availableTags = notes.flatMap { it.tags }.distinct().sorted()
                        
                        _uiState.update { currentState ->
                            val filteredNotes = filterNotes(
                                notes = notes,
                                searchQuery = currentState.searchQuery,
                                selectedTag = currentState.selectedTag,
                                showFavoritesOnly = currentState.showFavoritesOnly
                            )
                            
                            currentState.copy(
                                notes = notes,
                                filteredNotes = filteredNotes,
                                availableTags = availableTags,
                                isLoading = false,
                                error = null
                            )
                        }
                    }
            } catch (exception: Exception) {
                _uiState.update { 
                    it.copy(
                        isLoading = false, 
                        error = "Failed to load notes: ${exception.message}"
                    ) 
                }
            }
        }
    }
    
    fun refreshNotes() {
        loadNotes()
    }
    
    fun updateSearchQuery(query: String) {
        _uiState.update { currentState ->
            val filteredNotes = filterNotes(
                notes = currentState.notes,
                searchQuery = query,
                selectedTag = currentState.selectedTag,
                showFavoritesOnly = currentState.showFavoritesOnly
            )
            
            currentState.copy(
                searchQuery = query,
                filteredNotes = filteredNotes
            )
        }
    }
    
    fun selectTag(tag: String?) {
        _uiState.update { currentState ->
            val filteredNotes = filterNotes(
                notes = currentState.notes,
                searchQuery = currentState.searchQuery,
                selectedTag = tag,
                showFavoritesOnly = currentState.showFavoritesOnly
            )
            
            currentState.copy(
                selectedTag = tag,
                filteredNotes = filteredNotes
            )
        }
    }
    
    fun toggleShowFavoritesOnly() {
        _uiState.update { currentState ->
            val newShowFavoritesOnly = !currentState.showFavoritesOnly
            val filteredNotes = filterNotes(
                notes = currentState.notes,
                searchQuery = currentState.searchQuery,
                selectedTag = currentState.selectedTag,
                showFavoritesOnly = newShowFavoritesOnly
            )
            
            currentState.copy(
                showFavoritesOnly = newShowFavoritesOnly,
                filteredNotes = filteredNotes
            )
        }
    }
    
    fun clearFilters() {
        _uiState.update { currentState ->
            val filteredNotes = filterNotes(
                notes = currentState.notes,
                searchQuery = "",
                selectedTag = null,
                showFavoritesOnly = currentState.showFavoritesOnly
            )
            
            currentState.copy(
                searchQuery = "",
                selectedTag = null,
                filteredNotes = filteredNotes
            )
        }
    }
    
    fun selectNote(note: AILearningNote) {
        _uiState.update { it.copy(selectedNote = note) }
    }
    
    fun clearSelectedNote() {
        _uiState.update { it.copy(selectedNote = null) }
    }
    
    fun toggleNoteFavorite(noteId: String) {
        viewModelScope.launch {
            try {
                val currentNote = _uiState.value.notes.find { it.id == noteId }
                if (currentNote != null) {
                    val updatedNote = currentNote.copy(isFavorite = !currentNote.isFavorite)
                    notesRepository.updateNote(updatedNote)
                    
                    // Update selected note if it's the same one
                    if (_uiState.value.selectedNote?.id == noteId) {
                        _uiState.update { it.copy(selectedNote = updatedNote) }
                    }
                }
            } catch (exception: Exception) {
                _uiState.update { 
                    it.copy(error = "Failed to update note: ${exception.message}") 
                }
            }
        }
    }
    
    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            try {
                notesRepository.deleteNote(noteId)
                
                // Clear selected note if it's the one being deleted
                if (_uiState.value.selectedNote?.id == noteId) {
                    _uiState.update { it.copy(selectedNote = null) }
                }
            } catch (exception: Exception) {
                _uiState.update { 
                    it.copy(error = "Failed to delete note: ${exception.message}") 
                }
            }
        }
    }
    
    fun playNoteAudio(noteId: String) {
        viewModelScope.launch {
            try {
                val note = _uiState.value.notes.find { it.id == noteId }
                if (note != null) {
                    _uiState.update { 
                        it.copy(
                            isPlayingAudio = true, 
                            playingNoteId = noteId
                        ) 
                    }
                    
                    // Play the translation and explanation using text-to-speech
                    val ttsContent = if (note.explanationResponse != null) {
                        "${note.translationResponse}. ${note.explanationResponse}"
                    } else {
                        note.translationResponse
                    }
                    textToSpeechUseCase.speak(ttsContent)
                        .catch { exception ->
                            _uiState.update { 
                                it.copy(
                                    isPlayingAudio = false,
                                    playingNoteId = null,
                                    error = "Failed to play audio: ${exception.message}"
                                ) 
                            }
                        }
                        .collect { result ->
                            _uiState.update { 
                                it.copy(
                                    isPlayingAudio = result is TextToSpeechResult.Speaking,
                                    playingNoteId = if (result is TextToSpeechResult.Speaking) noteId else null
                                ) 
                            }
                        }
                }
            } catch (exception: Exception) {
                _uiState.update { 
                    it.copy(
                        isPlayingAudio = false,
                        playingNoteId = null,
                        error = "Failed to play audio: ${exception.message}"
                    ) 
                }
            }
        }
    }
    
    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
    
    fun replayFromTimestamp(noteId: String) {
        viewModelScope.launch {
            try {
                val note = _uiState.value.notes.find { it.id == noteId }
                if (note != null) {
                    // Seek to the timestamp in the audio player
                    val seekResult = audioPlayerRepository.seekTo(note.audioTimestamp)
                    if (seekResult.isSuccess) {
                        // Start playback from the timestamp
                        audioPlayerRepository.play()
                    } else {
                        _uiState.update { 
                            it.copy(error = "Failed to seek to timestamp: ${seekResult.exceptionOrNull()?.message}")
                        }
                    }
                } else {
                    _uiState.update { 
                        it.copy(error = "Note not found")
                    }
                }
            } catch (exception: Exception) {
                _uiState.update { 
                    it.copy(error = "Failed to replay from timestamp: ${exception.message}")
                }
            }
        }
    }
    
    private fun filterNotes(
        notes: List<AILearningNote>,
        searchQuery: String,
        selectedTag: String?,
        showFavoritesOnly: Boolean
    ): List<AILearningNote> {
        return notes
            .filter { note ->
                // Filter by favorites
                if (showFavoritesOnly && !note.isFavorite) return@filter false
                
                // Filter by search query
                if (searchQuery.isNotBlank()) {
                    val query = searchQuery.lowercase()
                    val matchesFileName = note.audioFileName.lowercase().contains(query)
                    val matchesOriginalText = note.originalText.lowercase().contains(query)
                    val matchesTranslation = note.translationResponse.lowercase().contains(query)
                    val matchesExplanation = note.explanationResponse?.lowercase()?.contains(query) ?: false
                    val matchesTags = note.tags.any { it.lowercase().contains(query) }
                    
                    if (!matchesFileName && !matchesOriginalText && !matchesTranslation && !matchesExplanation && !matchesTags) {
                        return@filter false
                    }
                }
                
                // Filter by selected tag
                if (selectedTag != null && !note.tags.contains(selectedTag)) {
                    return@filter false
                }
                
                true
            }
            .sortedByDescending { it.createdAt } // Sort by newest first
    }
    
    override fun onCleared() {
        super.onCleared()
        // Stop any ongoing text-to-speech
        viewModelScope.launch {
            try {
                textToSpeechUseCase.stop()
            } catch (exception: Exception) {
                // Ignore cleanup errors
            }
        }
    }
}