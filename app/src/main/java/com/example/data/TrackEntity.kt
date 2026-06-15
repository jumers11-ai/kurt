package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloaded_tracks")
data class TrackEntity(
    @PrimaryKey val id: String, // Spotify ID or YouTube Video ID
    val title: String,
    val artist: String,
    val imageUrl: String,
    val durationText: String,
    val source: String, // "spotify" or "youtube"
    val localFilePath: String?, // Path inside context.filesDir
    val downloadUrl: String,
    val isDownloaded: Boolean = false,
    val downloadDate: Long = System.currentTimeMillis()
)
