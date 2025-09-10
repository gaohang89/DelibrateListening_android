package com.example.myapplication.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Room entity for AI learning notes.
 */
@Entity(tableName = "ai_learning_notes")
@TypeConverters(AILearningNoteConverters::class)
data class AILearningNoteEntity(
    @PrimaryKey
    val id: String,
    val audioFileName: String,
    val audioTimestamp: Long,
    val originalText: String,
    val aiPrompt: String,
    val aiResponse: String,
    val audioResponse: String?,
    val createdAt: LocalDateTime,
    val tags: List<String>,
    val isFavorite: Boolean
)

/**
 * Type converters for Room database.
 */
class AILearningNoteConverters {
    
    private val gson = Gson()
    
    @TypeConverter
    fun fromStringList(value: List<String>): String {
        return gson.toJson(value)
    }
    
    @TypeConverter
    fun toStringList(value: String): List<String> {
        val listType = object : TypeToken<List<String>>() {}.type
        return gson.fromJson(value, listType) ?: emptyList()
    }
    
    @TypeConverter
    fun fromLocalDateTime(value: LocalDateTime): String {
        return value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    }
    
    @TypeConverter
    fun toLocalDateTime(value: String): LocalDateTime {
        return LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    }
}