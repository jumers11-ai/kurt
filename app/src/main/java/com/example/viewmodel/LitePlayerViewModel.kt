package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SampleTracks
import com.example.data.TrackDownloader
import com.example.data.TrackEntity
import com.example.data.TrackRepository
import com.example.playback.PlaybackManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class LitePlayerViewModel(
    private val repository: TrackRepository,
    private val downloader: TrackDownloader
) : ViewModel() {

    // Inputs
    val searchQuery = MutableStateFlow("")
    val activeTab = MutableStateFlow("spotify") // "spotify" or "youtube"
    val isOfflineMode = MutableStateFlow(false)
    val customUrl = MutableStateFlow("")
    val customTitle = MutableStateFlow("")
    val customArtist = MutableStateFlow("")

    // Downloader status
    val downloadingIds = downloader.downloadingIds
    private val _downloadProgressMap = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgressMap: StateFlow<Map<String, Float>> = _downloadProgressMap.asStateFlow()

    // Downloaded database tracks
    val downloadedTracks: StateFlow<List<TrackEntity>> = repository.allDownloadedTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Combined search/browse results
    val searchResults: StateFlow<List<TrackEntity>> = combine(
        searchQuery,
        activeTab,
        isOfflineMode,
        downloadedTracks
    ) { query, tab, offline, downloads ->
        if (offline) {
            // Filter strictly offline files
            downloads.filter { 
                it.source == tab && 
                it.title.contains(query, ignoreCase = true) || 
                it.artist.contains(query, ignoreCase = true) 
            }
        } else {
            // Merge sample static catalog track list with database to mark downloaded items
            val samples = SampleTracks.list.filter { it.source == tab }
            
            // Map sample track state from actual DB state if downloaded
            val mappedSamples = samples.map { sample ->
                val matchingDbRecord = downloads.find { it.id == sample.id }
                if (matchingDbRecord != null && matchingDbRecord.isDownloaded) {
                    sample.copy(
                        isDownloaded = true,
                        localFilePath = matchingDbRecord.localFilePath
                    )
                } else {
                    sample
                }
            }

            // Expose filtered list
            if (query.isBlank()) {
                mappedSamples
            } else {
                mappedSamples.filter {
                    it.title.contains(query, ignoreCase = true) ||
                    it.artist.contains(query, ignoreCase = true)
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Player States mirrored from PlaybackManager
    val currentTrack = PlaybackManager.currentTrack
    val isPlaying = PlaybackManager.isPlaying
    val currentPositionMs = PlaybackManager.currentPositionMs
    val durationMs = PlaybackManager.durationMs
    val currentPlaylist = PlaybackManager.playlist

    fun playTrack(context: android.content.Context, track: TrackEntity) {
        val tracksList = searchResults.value
        PlaybackManager.setPlaylist(tracksList, track.id)
        PlaybackManager.play(context, track)
    }

    fun togglePlay(context: android.content.Context) {
        PlaybackManager.togglePlay(context)
    }

    fun seekTo(positionMs: Int) {
        PlaybackManager.seekTo(positionMs)
    }

    fun skipNext(context: android.content.Context) {
        PlaybackManager.skipNext(context)
    }

    fun skipPrevious(context: android.content.Context) {
        PlaybackManager.skipPrevious(context)
    }

    fun addCustomTrack(context: android.content.Context): Boolean {
        val url = customUrl.value.trim()
        val title = customTitle.value.trim().ifBlank { "Custom Track" }
        val artist = customArtist.value.trim().ifBlank { "Unknown Artist" }
        
        if (url.isBlank() || !url.startsWith("http")) return false
        
        val newTrack = TrackEntity(
            id = "custom_" + System.currentTimeMillis().toString(),
            title = title,
            artist = artist,
            imageUrl = "https://images.unsplash.com/photo-1487058792275-0ad4aaf24ca7?w=300&auto=format&fit=crop&q=60",
            durationText = "Streaming",
            source = activeTab.value,
            localFilePath = null,
            downloadUrl = url
        )

        // Reset inputs
        customUrl.value = ""
        customTitle.value = ""
        customArtist.value = ""

        // Instantly play
        playTrack(context, newTrack)
        return true
    }

    fun downloadTrack(track: TrackEntity) {
        viewModelScope.launch {
            downloader.downloadTrack(track) { progress ->
                _downloadProgressMap.update { original ->
                    original + (track.id to progress)
                }
            }
            // Clear progress indicator on completion
            _downloadProgressMap.update { original ->
                original - track.id
            }
        }
    }

    fun deleteDownloadedTrack(trackId: String) {
        viewModelScope.launch {
            downloader.deleteDownloadedTrack(trackId)
        }
    }
}
