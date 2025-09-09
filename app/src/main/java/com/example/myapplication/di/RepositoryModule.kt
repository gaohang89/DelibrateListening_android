package com.example.myapplication.di

import android.content.Context
import android.content.SharedPreferences
import com.example.myapplication.data.repository.AudioPlayerRepositoryImpl
import com.example.myapplication.data.repository.AudioRepositoryImpl
import com.example.myapplication.data.repository.ConfigurationRepositoryImpl
import com.example.myapplication.domain.repository.AudioPlayerRepository
import com.example.myapplication.domain.repository.AudioRepository
import com.example.myapplication.domain.repository.ConfigurationRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    
    @Binds
    @Singleton
    abstract fun bindAudioRepository(
        audioRepositoryImpl: AudioRepositoryImpl
    ): AudioRepository
    
    @Binds
    @Singleton
    abstract fun bindAudioPlayerRepository(
        audioPlayerRepositoryImpl: AudioPlayerRepositoryImpl
    ): AudioPlayerRepository
    
    @Binds
    @Singleton
    abstract fun bindConfigurationRepository(
        configurationRepositoryImpl: ConfigurationRepositoryImpl
    ): ConfigurationRepository
}

@Module
@InstallIn(SingletonComponent::class)
object SharedPreferencesModule {
    
    @Provides
    @Singleton
    fun provideSharedPreferences(
        @ApplicationContext context: Context
    ): SharedPreferences {
        return context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
    }
}