package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val url: String,
    val domain: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val url: String,
    val domain: String,
    val visitedAt: Long = System.currentTimeMillis(),
    val hadGpuUsage: Boolean = false
)

@Entity(tableName = "gpu_events")
data class GpuEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String,
    val eventType: String,
    val message: String,
    val resolved: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
