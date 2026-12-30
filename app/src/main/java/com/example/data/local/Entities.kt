package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_notes")
data class LocalNoteEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val content: String,
    val category: String,
    val pinned: Boolean,
    val updatedAtMillis: Long,
    val synced: Boolean = true
)

@Entity(tableName = "local_reminders")
data class LocalReminderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val description: String,
    val dueAtMillis: Long,
    val completed: Boolean,
    val priority: String,
    val updatedAtMillis: Long,
    val synced: Boolean = true
)

@Entity(tableName = "local_history")
data class LocalHistoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val sessionId: String,
    val role: String,
    val content: String,
    val module: String,
    val createdAtMillis: Long
)

@Entity(tableName = "offline_tasks")
data class OfflineTaskEntity(
    @PrimaryKey val id: String,
    val taskType: String, // "NOTE_CREATE", "REMINDER_CREATE", "AI_PROMPT"
    val payloadTitle: String,
    val payloadBody: String,
    val extra: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)
