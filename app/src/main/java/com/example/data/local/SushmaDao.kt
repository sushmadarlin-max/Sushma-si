package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SushmaDao {
    // Notes
    @Query("SELECT * FROM local_notes WHERE userId = :userId ORDER BY pinned DESC, updatedAtMillis DESC")
    fun observeNotes(userId: String): Flow<List<LocalNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<LocalNoteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: LocalNoteEntity)

    @Query("DELETE FROM local_notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)

    @Query("DELETE FROM local_notes WHERE userId = :userId")
    suspend fun clearNotes(userId: String)

    // Reminders
    @Query("SELECT * FROM local_reminders WHERE userId = :userId ORDER BY completed ASC, dueAtMillis ASC")
    fun observeReminders(userId: String): Flow<List<LocalReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminders(reminders: List<LocalReminderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: LocalReminderEntity)

    @Query("DELETE FROM local_reminders WHERE id = :id")
    suspend fun deleteReminderById(id: String)

    @Query("DELETE FROM local_reminders WHERE userId = :userId")
    suspend fun clearReminders(userId: String)

    // History
    @Query("SELECT * FROM local_history WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeHistory(userId: String): Flow<List<LocalHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(items: List<LocalHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryItem(item: LocalHistoryEntity)

    @Query("DELETE FROM local_history WHERE id = :id")
    suspend fun deleteHistoryById(id: String)

    @Query("DELETE FROM local_history WHERE userId = :userId")
    suspend fun clearHistory(userId: String)

    // Offline Queue
    @Query("SELECT * FROM offline_tasks ORDER BY createdAtMillis ASC")
    fun observeOfflineTasks(): Flow<List<OfflineTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOfflineTask(task: OfflineTaskEntity)

    @Query("DELETE FROM offline_tasks WHERE id = :id")
    suspend fun removeOfflineTask(id: String)

    @Query("DELETE FROM offline_tasks")
    suspend fun clearOfflineTasks()
}
