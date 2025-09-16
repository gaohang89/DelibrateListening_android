package com.example.myapplication.domain.manager

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Global audio state manager to coordinate playback between different screens
 */
@Singleton
class GlobalAudioStateManager @Inject constructor() {
    
    private val _globalAudioState = MutableStateFlow(GlobalAudioState())
    val globalAudioState: Flow<GlobalAudioState> = _globalAudioState.asStateFlow()
    
    /**
     * Set main activity audio as playing
     */
    fun setMainActivityAudioPlaying(isPlaying: Boolean) {
        _globalAudioState.value = _globalAudioState.value.copy(
            isMainActivityAudioPlaying = isPlaying,
            // Stop AI Learning Notes audio when main activity starts playing
            isAILearningNotesAudioPlaying = if (isPlaying) false else _globalAudioState.value.isAILearningNotesAudioPlaying,
            isAILearningNotesReplayPlaying = if (isPlaying) false else _globalAudioState.value.isAILearningNotesReplayPlaying,
            // Stop TTS when main activity starts playing
            isTTSPlaying = if (isPlaying) false else _globalAudioState.value.isTTSPlaying,
            playingNoteId = if (isPlaying) null else _globalAudioState.value.playingNoteId,
            replayingNoteId = if (isPlaying) null else _globalAudioState.value.replayingNoteId,
            ttsSource = if (isPlaying) null else _globalAudioState.value.ttsSource
        )
    }
    
    /**
     * Set AI Learning Notes audio as playing
     */
    fun setAILearningNotesAudioPlaying(isPlaying: Boolean, noteId: String? = null) {
        _globalAudioState.value = _globalAudioState.value.copy(
            isAILearningNotesAudioPlaying = isPlaying,
            playingNoteId = if (isPlaying) noteId else null,
            // Stop main activity audio when AI Learning Notes starts playing
            isMainActivityAudioPlaying = if (isPlaying) false else _globalAudioState.value.isMainActivityAudioPlaying,
            // Stop replay if regular audio starts playing
            isAILearningNotesReplayPlaying = if (isPlaying) false else _globalAudioState.value.isAILearningNotesReplayPlaying,
            // Stop TTS when AI Learning Notes audio starts playing
            isTTSPlaying = if (isPlaying) false else _globalAudioState.value.isTTSPlaying,
            replayingNoteId = if (isPlaying) null else _globalAudioState.value.replayingNoteId,
            ttsSource = if (isPlaying) null else _globalAudioState.value.ttsSource
        )
    }
    
    /**
     * Set AI Learning Notes replay as playing
     */
    fun setAILearningNotesReplayPlaying(isPlaying: Boolean, noteId: String? = null) {
        _globalAudioState.value = _globalAudioState.value.copy(
            isAILearningNotesReplayPlaying = isPlaying,
            replayingNoteId = if (isPlaying) noteId else null,
            // Stop main activity audio when AI Learning Notes replay starts playing
            isMainActivityAudioPlaying = if (isPlaying) false else _globalAudioState.value.isMainActivityAudioPlaying,
            // Stop regular audio if replay starts playing
            isAILearningNotesAudioPlaying = if (isPlaying) false else _globalAudioState.value.isAILearningNotesAudioPlaying,
            // Stop TTS when AI Learning Notes replay starts playing
            isTTSPlaying = if (isPlaying) false else _globalAudioState.value.isTTSPlaying,
            playingNoteId = if (isPlaying) null else _globalAudioState.value.playingNoteId,
            ttsSource = if (isPlaying) null else _globalAudioState.value.ttsSource
        )
    }
    
    /**
     * Stop all audio playback
     */
    fun stopAllAudio() {
        _globalAudioState.value = GlobalAudioState()
    }
    
    /**
     * Updates TTS playing state and coordinates with other audio sources.
     * When TTS starts, it stops main activity and AI Learning Notes audio.
     * When TTS stops, it only updates the TTS state.
     */
    fun setTTSPlaying(isPlaying: Boolean, source: String? = null) {
        _globalAudioState.value = _globalAudioState.value.copy(
            isMainActivityAudioPlaying = if (isPlaying) false else _globalAudioState.value.isMainActivityAudioPlaying,
            isAILearningNotesAudioPlaying = if (isPlaying) false else _globalAudioState.value.isAILearningNotesAudioPlaying,
            isAILearningNotesReplayPlaying = if (isPlaying) false else _globalAudioState.value.isAILearningNotesReplayPlaying,
            isTTSPlaying = isPlaying,
            ttsSource = if (isPlaying) source else null
        )
    }
    
    /**
     * Get current state
     */
    fun getCurrentState(): GlobalAudioState = _globalAudioState.value
}

/**
 * Data class representing the global audio state
 */
data class GlobalAudioState(
    val isMainActivityAudioPlaying: Boolean = false,
    val isAILearningNotesAudioPlaying: Boolean = false,
    val isAILearningNotesReplayPlaying: Boolean = false,
    val isTTSPlaying: Boolean = false,
    val playingNoteId: String? = null,
    val replayingNoteId: String? = null,
    val ttsSource: String? = null
)