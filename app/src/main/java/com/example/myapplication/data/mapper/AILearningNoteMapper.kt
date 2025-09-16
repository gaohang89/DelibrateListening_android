package com.example.myapplication.data.mapper

import com.example.myapplication.data.local.entity.AILearningNoteEntity
import com.example.myapplication.domain.model.AILearningNote
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Mapper for converting between domain models and data entities.
 */
object AILearningNoteMapper {
    
    /**
     * Converts domain model to entity for database storage.
     */
    fun toEntity(domainModel: AILearningNote): AILearningNoteEntity {
        return AILearningNoteEntity(
            id = domainModel.id,
            audioFileName = domainModel.audioFileName,
            audioTimestamp = domainModel.audioTimestamp,
            originalText = domainModel.originalText,
            translationPrompt = domainModel.translationPrompt,
            translationResponse = domainModel.translationResponse,
            explanationPrompt = domainModel.explanationPrompt,
            explanationResponse = domainModel.explanationResponse,
            audioResponse = domainModel.audioResponse,
            createdAt = domainModel.createdAt.toInstant(ZoneOffset.UTC).epochSecond,
            tags = Gson().toJson(domainModel.tags),
            isFavorite = domainModel.isFavorite
        )
    }
    
    /**
     * Converts entity to domain model.
     */
    fun toDomainModel(entity: AILearningNoteEntity): AILearningNote {
        return AILearningNote(
            id = entity.id,
            audioFileName = entity.audioFileName,
            audioTimestamp = entity.audioTimestamp,
            originalText = entity.originalText,
            translationPrompt = entity.translationPrompt,
            translationResponse = entity.translationResponse,
            explanationPrompt = entity.explanationPrompt,
            explanationResponse = entity.explanationResponse,
            audioResponse = entity.audioResponse,
            createdAt = LocalDateTime.ofInstant(Instant.ofEpochSecond(entity.createdAt), ZoneOffset.UTC),
            tags = Gson().fromJson(entity.tags, object : TypeToken<List<String>>() {}.type) ?: emptyList(),
            isFavorite = entity.isFavorite
        )
    }
    
    /**
     * Converts list of entities to list of domain models.
     */
    fun toDomainModelList(entities: List<AILearningNoteEntity>): List<AILearningNote> {
        return entities.map { toDomainModel(it) }
    }
    
    /**
     * Converts list of domain models to list of entities.
     */
    fun toEntityList(domainModels: List<AILearningNote>): List<AILearningNoteEntity> {
        return domainModels.map { toEntity(it) }
    }
}