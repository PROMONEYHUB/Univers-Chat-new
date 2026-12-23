package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedConversationEntity::class,
        CachedMessageEntity::class,
        CachedLinkPreviewEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class UniversDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun linkPreviewDao(): LinkPreviewDao

    companion object {
        @Volatile
        private var INSTANCE: UniversDatabase? = null

        fun getInstance(context: Context): UniversDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UniversDatabase::class.java,
                    "univers_messenger.db"
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { INSTANCE = it }
            }
        }
    }
}
