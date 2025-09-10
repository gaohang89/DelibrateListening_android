package com.example.myapplication.data.mapper

import com.example.myapplication.data.local.entity.AILearningNoteEntity
import com.example.myapplication.domain.model.AILearningNote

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
            aiPrompt = domainModel.aiPrompt,
            aiResponse = domainModel.aiResponse,
            audioResponse = domainModel.audioResponse,
            createdAt = domainModel.createdAt,
            tags = domainModel.tags,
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
            aiPrompt = entity.aiPrompt,
            aiResponse = entity.aiResponse,
            audioResponse = entity.audioResponse,
            createdAt = entity.createdAt,
            tags = entity.tags,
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