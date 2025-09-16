package com.example.myapplication.domain.model

import java.time.LocalDateTime
import com.example.myapplication.domain.constants.AppConstants

/**
 * Domain model representing an AI learning note that contains translations
 * and explanations from AI interactions during audio playbook.
 *
 * @property id Unique identifier for the note
 * @property audioFileName Name of the audio file being played when note was created
 * @property audioTimestamp Timestamp in the audio where the interaction occurred (in milliseconds)
 * @property originalText The original text extracted from speech recognition
 * @property translationPrompt The prompt sent to the AI model for translation
 * @property translationResponse The AI model's translation response
 * @property explanationPrompt The prompt sent to the AI model for explanation (optional)
 * @property explanationResponse The AI model's explanation response (optional)
 * @property audioResponse The generated audio response (file path or data)
 * @property createdAt When the note was created
 * @property tags Optional tags for categorization
 * @property isFavorite Whether the user marked this note as favorite
 */
data class AILearningNote(
    val id: String,
    val audioFileName: String,
    val audioTimestamp: Long,
    val originalText: String,
    val translationPrompt: String,
    val translationResponse: String,
    val explanationPrompt: String? = null,
    val explanationResponse: String? = null,
    val audioResponse: String? = null,
    val createdAt: LocalDateTime,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false
)

/**
 * Represents the processing status of an AI learning interaction
 */
enum class AIProcessingStatus {
    IDLE,
    CAPTURING_AUDIO,
    PROCESSING_SPEECH,
    QUERYING_AI,
    GENERATING_AUDIO,
    COMPLETED,
    ERROR
}

/**
 * Represents the result of an AI learning interaction
 */
sealed class AILearningResult {
    data class Success(val note: AILearningNote) : AILearningResult()
    data class Error(val message: String, val throwable: Throwable? = null) : AILearningResult()
    data class Processing(val status: AIProcessingStatus, val progress: Float = 0f) : AILearningResult()
}

/**
 * Configuration for AI learning interactions
 */
data class AILearningConfig(
    val useLocalSpeechRecognition: Boolean = true,
    val useCloudFallback: Boolean = true,
    val audioSnippetDurationMs: Long = AppConstants.Capture.AUDIO_SNIPPET_DURATION_MS,
    val aiPromptTemplate: String = "Please explain this in simple terms: {text}",
    val maxRetries: Int = 3,
    val timeoutMs: Long = AppConstants.Timeouts.TTS_SYNTHESIS_TIMEOUT_MS
)