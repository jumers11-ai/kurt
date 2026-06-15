package com.example.data

import kotlinx.coroutines.flow.Flow

class TrackRepository(private val trackDao: TrackDao) {
    val allDownloadedTracks: Flow<List<TrackEntity>> = trackDao.getAllDownloadedTracks()

    suspend fun insertTrack(track: TrackEntity) {
        trackDao.insertTrack(track)
    }

    suspend fun getTrackById(id: String): TrackEntity? {
        return trackDao.getTrackById(id)
    }

    suspend fun deleteTrackById(id: String) {
        trackDao.deleteTrackById(id)
    }
}
