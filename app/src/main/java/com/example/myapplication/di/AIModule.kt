package com.example.myapplication.di

import android.content.Context
import androidx.room.Room
import com.example.myapplication.data.config.AIConfigLoader
import com.example.myapplication.data.local.database.AppDatabase
import com.example.myapplication.data.repository.AILearningNotesRepositoryImpl
import com.example.myapplication.data.service.AIServiceImpl
import com.example.myapplication.data.service.AudioCaptureService
import com.example.myapplication.data.service.SpeechToTextServiceImpl
import com.example.myapplication.data.service.TextToSpeechServiceImpl
import com.example.myapplication.domain.repository.AILearningNotesRepository
import com.example.myapplication.domain.repository.AudioPlayerRepository
import com.example.myapplication.domain.service.AIService
import com.example.myapplication.domain.service.SpeechToTextService
import com.example.myapplication.domain.service.TextToSpeechService
import com.example.myapplication.domain.usecase.AIButtonUseCase
import com.example.myapplication.domain.usecase.TextToSpeechUseCase
import com.example.myapplication.domain.manager.GlobalAudioStateManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Dependency injection module for AI-related services and repositories.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class AIModule {
    
    /**
     * Bind AI service implementation.
     */
    @Binds
    @Singleton
    abstract fun bindAIService(
        aiServiceImpl: AIServiceImpl
    ): AIService
    
    /**
     * Bind speech-to-text service implementation.
     */
    @Binds
    @Singleton
    abstract fun bindSpeechToTextService(
        speechToTextServiceImpl: SpeechToTextServiceImpl
    ): SpeechToTextService
    
    /**
     * Bind text-to-speech service implementation.
     */
    @Binds
    @Singleton
    abstract fun bindTextToSpeechService(
        textToSpeechServiceImpl: TextToSpeechServiceImpl
    ): TextToSpeechService
    
    /**
     * Bind AI learning notes repository implementation.
     */
    @Binds
    @Singleton
    abstract fun bindAILearningNotesRepository(
        aiLearningNotesRepositoryImpl: AILearningNotesRepositoryImpl
    ): AILearningNotesRepository
    
    companion object {
        
        /**
         * Provide Room database instance.
         */
        @Provides
        @Singleton
        fun provideAppDatabase(
            @ApplicationContext context: Context
        ): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "app_database" // Match the name in AppDatabase.kt
            )
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration() // TODO: Replace with proper migrations in production
            .build()
        }
        
        /**
         * Provide AI learning note DAO.
         */
        @Provides
        @Singleton
        fun provideAILearningNoteDao(
            database: AppDatabase
        ) = database.aiLearningNoteDao()
        
        /**
         * Provide audio capture service.
         */
        @Provides
        @Singleton
        fun provideAudioCaptureService(
            @ApplicationContext context: Context
        ): AudioCaptureService {
            return AudioCaptureService(context)
        }
        
        /**
         * Provide AI button use case with all dependencies.
         */
        @Provides
        @Singleton
        fun provideAIButtonUseCase(
            speechToTextService: SpeechToTextService,
            aiService: AIService,
            textToSpeechUseCase: TextToSpeechUseCase,
            notesRepository: AILearningNotesRepository,
            audioCaptureService: AudioCaptureService,
            audioPlayerRepository: AudioPlayerRepository
        ): AIButtonUseCase {
            return AIButtonUseCase(
                speechToTextService = speechToTextService,
                aiService = aiService,
                textToSpeechUseCase = textToSpeechUseCase,
                notesRepository = notesRepository,
                audioCaptureService = audioCaptureService,
                audioPlayerRepository = audioPlayerRepository
            )
        }
        
        /**
         * Provide GlobalAudioStateManager singleton.
         */
        @Provides
        @Singleton
        fun provideGlobalAudioStateManager(): GlobalAudioStateManager {
            return GlobalAudioStateManager()
        }
    }
}