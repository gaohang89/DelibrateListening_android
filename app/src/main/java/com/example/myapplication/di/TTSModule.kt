package com.example.myapplication.di

import com.example.myapplication.data.service.AndroidTTSEngine
import com.example.myapplication.domain.service.TTSEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for Text-to-Speech dependencies.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class TTSModule {
    
    /**
     * Provides TTSEngine implementation.
     * Binds AndroidTTSEngine as the implementation of TTSEngine interface.
     */
    @Binds
    @Singleton
    abstract fun bindTTSEngine(androidTTSEngine: AndroidTTSEngine): TTSEngine
}