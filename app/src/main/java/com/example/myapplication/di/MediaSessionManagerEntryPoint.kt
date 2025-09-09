package com.example.myapplication.di

import com.example.myapplication.service.MediaSessionManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MediaSessionManagerEntryPoint {
    fun mediaSessionManager(): MediaSessionManager
}