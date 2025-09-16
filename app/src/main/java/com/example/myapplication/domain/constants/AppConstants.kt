package com.example.myapplication.domain.constants

/**
 * Centralized constants for the application to avoid scattered hardcoded values.
 * This improves maintainability and follows software engineering best practices.
 */
object AppConstants {
    
    // Audio Processing Constants
    object Audio {
        const val SAMPLE_RATE_16KHZ = 16000
        const val SAMPLE_RATE_22KHZ = 22050
        const val CHANNELS_MONO = 1
        const val CHANNELS_STEREO = 2
        const val AUDIO_FORMAT_16BIT = 2 // bytes per sample
        
        // Audio extraction durations
        const val EXTRACTION_DURATION_MS = 20000L // 20 seconds
        
        // Audio processing thresholds
        const val SILENCE_THRESHOLD = 100 // Amplitude threshold for silence detection
        const val MIN_NON_SILENCE_RATIO = 0.01f // At least 1% non-silence
        const val QUIET_AUDIO_THRESHOLD = 100 // RMS threshold for quiet audio warning
        const val LOUD_AUDIO_THRESHOLD = 10000 // RMS threshold for loud audio warning
        const val MAX_AMPLITUDE_BOOST = 4.0 // Maximum audio boost factor
        const val BOOST_REFERENCE_AMPLITUDE = 8000.0 // Reference amplitude for boost calculation
        
        // Test audio generation
        const val TEST_AUDIO_FREQUENCY = 440.0 // Hz
        const val TEST_AUDIO_AMPLITUDE = 0.1 // Amplitude multiplier
        const val TEST_AUDIO_SIZE_BYTES = 1000
        const val FREQUENCY_VARIATION = 100 // Hz variation for test audio
        const val AMPLITUDE_VARIATION = 1000 // Amplitude variation for test audio
    }
    
    // Timeout Constants
    object Timeouts {
        const val DEFAULT_TIMEOUT_MS = 5000L // 5 seconds
        const val TTS_INITIALIZATION_TIMEOUT_MS = 10000L // 10 seconds
        const val TTS_SYNTHESIS_TIMEOUT_MS = 30000L // 30 seconds
        const val TTS_COMPLETION_TIMEOUT_MS = 10000L // 10 seconds for TTS completion check
        const val TTS_DEBUG_TIMEOUT_MS = 10000L // 10 seconds for TTS debug operations
    }
    
    // AI Processing Constants
    object AI {
        const val DEFAULT_TEMPERATURE = 0.7f
        const val CONFIDENCE_THRESHOLD = 0.5f
        
        // AI Prompt Templates
        const val PROMPT_TRANSLATE = "你是一个有经验的英语老师，我正在练习英语听力，我听到下面这段没听太清楚也不太理解，请你帮我翻译成中文，" +
            "需要注意的是这是一段音频的截取，然后通过语音识别生成的文字，所以并不保证开头和结尾是完整、连贯的，也可能会有错" +
            "误的识别结果,你应该保持警觉并修正可能的错误识别,给出尽量合理连贯的中文翻译，不要添加多余信息，也不要解释，直接给出翻译结果。"
        
        const val PROMPT_EXPLANATION = "你是一个有经验的英语老师，我正在练习英语听力，我听到下面这段没听太清楚也不太理解，请你帮助我理解" +
            "，需要注意的是这是一段音频的截取，然后通过语音识别生成的文字，所以并不保证开头和结尾是完整、连贯的，也可能会有错" +
            "误的识别结果,你应该保持警觉并修正可能的错误识别。 输出格式如下：给出解释，解释包括但不限于(段落里有" +
            "的就解释，没有就跳过不要硬凑)：上下文理解、语法构成、惯用语或固定搭配、俚语、典故、轶事、长难句拆解、高阶单词及" +
            "用法、常见单词的不常见用法等。整体力求精简有力，一些常见的点就不用赘述了，只解释难点，痛点，易错点，特殊用法，" +
            "高级用法，精彩有表现力的用法等，精准点穴。记住，重点是在学英语，你在解释时要往如何帮我学好英语这方面去靠，" +
            "不要硬凑内容"
        
        // Progress indicators for different AI processing stages
        const val PROGRESS_AUDIO_CAPTURE_START = 0.1f
        const val PROGRESS_SPEECH_PROCESSING_START = 0.2f
        const val PROGRESS_SPEECH_PROCESSING_MID = 0.4f
        const val PROGRESS_AI_QUERY_START = 0.5f
        const val PROGRESS_AI_QUERY_MID = 0.7f
        const val PROGRESS_AUDIO_GENERATION_START = 0.8f
        const val PROGRESS_AUDIO_GENERATION_MID = 0.9f
        const val PROGRESS_TTS_START = 0.8f
        const val PROGRESS_TTS_MID = 0.9f
        const val PROGRESS_COMPLETED = 0.95f
        
        // Additional progress indicators
        const val PROGRESS_CAPTURE_START = 0.1f
        
        // Content analysis confidence scores
        const val HIGH_CONFIDENCE_SCORE = 0.8f // For amplitude/decibel content
        const val MEDIUM_CONFIDENCE_SCORE = 0.6f // For longer text content
        const val LOW_CONFIDENCE_SCORE = 0.4f // Default confidence
        const val FINAL_CONFIDENCE_SCORE = 0.85f // Final result confidence
        const val CONTENT_LENGTH_THRESHOLD = 20 // Characters threshold for medium confidence
    }
    
    // Playback Constants
    object Playback {
        const val DEFAULT_REWIND_DURATION_MS = 10000L // 10 seconds
        const val DEFAULT_REWIND_SPEED = 0.5f
        
        // Speed options
        val REWIND_SPEED_OPTIONS = listOf(0.25f, 0.5f, 0.75f, 1.0f)
        val PLAYBACK_SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        
        // TTS parameters
        const val TTS_RATE_MIN = 0.1f
        const val TTS_RATE_MAX = 3.0f
        const val TTS_RATE_NORMAL = 1.0f
        const val TTS_PITCH_MIN = 0.1f
        const val TTS_PITCH_MAX = 2.0f
        const val TTS_PITCH_NORMAL = 1.0f
        const val TTS_DEFAULT_RATE_FALLBACK = 0.5f
    }
    
    // UI Constants
    object UI {
        const val PROGRESS_UPDATE_INTERVAL_MS = 100L // Update progress every 100ms
        const val SUCCESS_MESSAGE_DELAY_MS = 1000L // Wait before clearing success message
        const val DIALOG_WIDTH_FRACTION = 0.9f
        const val DIALOG_HEIGHT_FRACTION = 0.8f
        const val BUTTON_WIDTH_FRACTION = 0.8f
        
        // Alpha values for UI elements
        const val ALPHA_DISABLED = 0.3f
        const val ALPHA_SECONDARY = 0.7f
        const val ALPHA_TERTIARY = 0.8f
        const val ALPHA_BACKGROUND_TINT = 0.2f
        const val ALPHA_PROGRESS_BACKGROUND = 0.6f
    }
    
    // File Size Constants
    object FileSize {
        const val BYTES_PER_KB = 1024.0
        const val BYTES_PER_MB = 1024.0 * 1024.0
    }
    
    // Time Conversion Constants
    object Time {
        const val MS_PER_SECOND = 1000L
        const val SECONDS_PER_MINUTE = 60L
        const val MINUTES_PER_HOUR = 60L
        const val MS_TO_US_MULTIPLIER = 1000L // Microseconds conversion
    }
    
    // Audio Capture Constants
    object Capture {
        const val BEFORE_CURRENT_POSITION_MS = 20000L // 20 seconds before current
        const val AFTER_CURRENT_POSITION_MS = 1000L // 1 second after current (legacy)
        const val EXTENDED_AFTER_CURRENT_MS = 7000L // 7 seconds after current (extended)
        
        // Audio capture durations
        const val DEFAULT_CAPTURE_DURATION_MS = 50000L // 50 seconds
        const val EXTENDED_DURATION_MS = 50000L // 50 seconds for extended audio extraction
        const val AUDIO_SNIPPET_DURATION_MS = 10000L // 10 seconds
        const val EXTRACTION_DURATION_MS = 20000L // 20 seconds for audio extraction
        
        // Test values
        const val TEST_CURRENT_POSITION_MS = 30000L // 30 seconds for test current position
        const val TEST_START_POSITION_MS = 25000L // 25 seconds for test start position
        const val TEST_POSITION_10S_MS = 10000L // 10 seconds for test position
        const val TEST_DURATION_5S_MS = 5000L // 5 seconds for test duration
        const val TEST_DURATION_3S_MS = 3000L // 3 seconds for test duration
        const val TEST_NEGATIVE_DURATION_1S_MS = -1000L // -1 second for negative test
        const val TEST_NEGATIVE_DURATION_2S_MS = -2000L // -2 seconds for negative test
        
        // Processing progress indicators
        const val CAPTURE_PROGRESS_START = 0.1f
        const val CAPTURE_PROGRESS_PROCESSING = 0.2f
        const val CAPTURE_PROGRESS_EXTRACTION = 0.4f
        const val CAPTURE_PROGRESS_FINALIZATION = 0.8f
        
        // Audio validation
        const val MIN_AUDIO_DATA_SIZE = 100 // Minimum bytes for valid audio
        const val AUDIO_CHECK_SAMPLE_SIZE = 1000 // Samples to check for audio content
    }
    
    // Debug and Logging Constants
    object Debug {
        const val DELAY_BETWEEN_CHECKS_MS = 100L
        const val AUDIO_ANALYSIS_SAMPLE_COUNT = 1000 // Samples to analyze for debugging
        const val PERCENTAGE_MULTIPLIER = 100.0 // For percentage calculations
    }
}