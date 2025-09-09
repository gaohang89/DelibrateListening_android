package com.example.myapplication.data.repository

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.myapplication.domain.model.AudioFile
import com.example.myapplication.domain.repository.AudioRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : AudioRepository {
    
    private val contentResolver: ContentResolver = context.contentResolver
    private val recentlyPlayedFiles = mutableListOf<AudioFile>()
    
    override suspend fun getAudioFileFromUri(uri: Uri): Result<AudioFile> = withContext(Dispatchers.IO) {
        try {
            val audioFile = extractAudioFileInfo(uri)
            Result.success(audioFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun getAvailableAudioFiles(): Result<List<AudioFile>> = withContext(Dispatchers.IO) {
        try {
            val audioFiles = mutableListOf<AudioFile>()
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DATA
            )
            
            // Remove IS_MUSIC filter to include all audio files, including those in Downloads
            val selection = "${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%'"
            val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"
            
            contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeTypeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val title = cursor.getString(titleColumn) ?: "Unknown"
                    val duration = cursor.getLong(durationColumn)
                    val size = cursor.getLong(sizeColumn)
                    val mimeType = cursor.getString(mimeTypeColumn) ?: ""
                    
                    val uri = Uri.withAppendedPath(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id.toString()
                    )
                    
                    audioFiles.add(
                        AudioFile(
                            id = id.toString(),
                            uri = uri,
                            title = title,
                            duration = duration,
                            size = size,
                            mimeType = mimeType
                        )
                    )
                }
            }
            
            // Also scan Downloads directory directly for files not indexed by MediaStore
            audioFiles.addAll(scanDownloadsDirectory())
            
            // Remove duplicates based on file path
            val uniqueFiles = audioFiles.distinctBy { it.uri.toString() }
            
            Result.success(uniqueFiles)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun isValidAudioFile(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val mimeType = contentResolver.getType(uri)
            mimeType?.startsWith("audio/") == true
        } catch (e: Exception) {
            false
        }
    }
    
    override suspend fun getRecentlyPlayedFiles(): Result<List<AudioFile>> {
        return Result.success(recentlyPlayedFiles.toList())
    }
    
    override suspend fun saveToRecentlyPlayed(audioFile: AudioFile): Result<Unit> {
        return try {
            // Remove if already exists to avoid duplicates
            recentlyPlayedFiles.removeAll { it.id == audioFile.id }
            // Add to the beginning of the list
            recentlyPlayedFiles.add(0, audioFile)
            // Keep only the last 10 files
            if (recentlyPlayedFiles.size > 10) {
                recentlyPlayedFiles.removeAt(recentlyPlayedFiles.size - 1)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    private fun scanDownloadsDirectory(): List<AudioFile> {
        val audioFiles = mutableListOf<AudioFile>()
        
        try {
            // Scan multiple possible download locations
            val downloadDirs = listOf(
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath),
                File("/sdcard/Download"),
                File("/storage/emulated/0/Download"),
                File(Environment.getExternalStorageDirectory(), "Download")
            )
            
            val audioExtensions = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "wma")
            
            downloadDirs.forEach { dir ->
                if (dir.exists() && dir.isDirectory) {
                    dir.listFiles()?.forEach { file ->
                        if (file.isFile && audioExtensions.contains(file.extension.lowercase())) {
                            try {
                                val uri = Uri.fromFile(file)
                                val audioFile = AudioFile(
                                    id = UUID.randomUUID().toString(),
                                    uri = uri,
                                    title = file.nameWithoutExtension,
                                    duration = 0L, // Will be determined by player
                                    size = file.length(),
                                    mimeType = when (file.extension.lowercase()) {
                                        "mp3" -> "audio/mpeg"
                                        "wav" -> "audio/wav"
                                        "m4a" -> "audio/mp4"
                                        "aac" -> "audio/aac"
                                        "ogg" -> "audio/ogg"
                                        "flac" -> "audio/flac"
                                        "wma" -> "audio/x-ms-wma"
                                        else -> "audio/*"
                                    }
                                )
                                audioFiles.add(audioFile)
                            } catch (e: Exception) {
                                // Skip files that can't be processed
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Return empty list if scanning fails
        }
        
        return audioFiles
    }
    
    private fun extractAudioFileInfo(uri: Uri): AudioFile {
        var title = "Unknown"
        var size = 0L
        var mimeType = ""
        
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                
                if (nameIndex != -1) {
                    title = cursor.getString(nameIndex) ?: "Unknown"
                }
                if (sizeIndex != -1) {
                    size = cursor.getLong(sizeIndex)
                }
            }
        }
        
        mimeType = contentResolver.getType(uri) ?: ""
        
        return AudioFile(
            id = UUID.randomUUID().toString(),
            uri = uri,
            title = title,
            duration = 0L, // Will be determined by the player
            size = size,
            mimeType = mimeType
        )
    }
}