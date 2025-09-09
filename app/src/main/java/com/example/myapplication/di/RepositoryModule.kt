package com.example.myapplication.di

import com.example.myapplication.data.repository.AudioPlayerRepositoryImpl
import com.example.myapplication.data.repository.AudioRepositoryImpl
import com.example.myapplication.domain.repository.AudioPlayerRepository
import com.example.myapplication.domain.repository.AudioRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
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
}