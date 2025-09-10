package com.example.myapplication.data.local.database

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import android.content.Context
import com.example.myapplication.data.local.dao.AILearningNoteDao
import com.example.myapplication.data.local.entity.AILearningNoteConverters
import com.example.myapplication.data.local.entity.AILearningNoteEntity

/**
 * Room database for the application.
 */
@Database(
    entities = [AILearningNoteEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(AILearningNoteConverters::class)
abstract class AppDatabase : RoomDatabase() {
    
    abstract fun aiLearningNoteDao(): AILearningNoteDao
    
    companion object {
        private const val DATABASE_NAME = "app_database"
        
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}