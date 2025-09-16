package com.example.myapplication.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity for AI learning notes.
 */
@Entity(tableName = "ai_learning_notes")
data class AILearningNoteEntity(
    @PrimaryKey
    val id: String,
    val audioFileName: String,
    val audioTimestamp: Long,
    val originalText: String,
    val translationPrompt: String,
    val translationResponse: String,
    val explanationPrompt: String?,
    val explanationResponse: String?,
    val audioResponse: String?,
    val createdAt: Long, // Using timestamp instead of LocalDateTime
    val tags: String, // JSON string instead of List<String>
    val isFavorite: Boolean
)