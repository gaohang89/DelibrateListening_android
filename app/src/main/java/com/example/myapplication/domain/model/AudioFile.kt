package com.example.myapplication.domain.model

import android.net.Uri

/**
 * Domain model representing an audio file for English learning
 */
data class AudioFile(
    val id: String,
    val uri: Uri,
    val title: String,
    val duration: Long = 0L, // Duration in milliseconds
    val size: Long = 0L, // File size in bytes
    val mimeType: String = ""
)