package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalNoteEntity::class,
        LocalReminderEntity::class,
        LocalHistoryEntity::class,
        OfflineTaskEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SushmaDatabase : RoomDatabase() {
    abstract fun sushmaDao(): SushmaDao

    companion object {
        @Volatile
        private var INSTANCE: SushmaDatabase? = null

        fun getInstance(context: Context): SushmaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SushmaDatabase::class.java,
                    "sushma_ai_local.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
