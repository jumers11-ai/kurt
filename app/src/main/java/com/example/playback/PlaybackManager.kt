package com.example.playback

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.data.TrackEntity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

object PlaybackManager {
    private const val TAG = "PlaybackManager"

    private var mediaPlayer: MediaPlayer? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var progressJob: Job? = null

    // Reactive State
    private val _currentTrack = MutableStateFlow<TrackEntity?>(null)
    val currentTrack: StateFlow<TrackEntity?> = _currentTrack

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _currentPositionMs = MutableStateFlow(0)
    val currentPositionMs: StateFlow<Int> = _currentPositionMs

    private val _durationMs = MutableStateFlow(0)
    val durationMs: StateFlow<Int> = _durationMs

    private val _playlist = MutableStateFlow<List<TrackEntity>>(emptyList())
    val playlist: StateFlow<List<TrackEntity>> = _playlist

    private var currentTrackIndex = -1

    var onStateChangedListener: (() -> Unit)? = null

    init {
        initializeMediaPlayer()
    }

    private fun initializeMediaPlayer() {
        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { mp ->
                _durationMs.value = mp.duration
                mp.start()
                _isPlaying.value = true
                startProgressTracker()
                notifyStateChanged()
            }
            setOnCompletionListener {
                skipNext(null) // Pass null as we don't necessarily have context, or we can resolve inside
            }
            setOnErrorListener { _, what, extra ->
                Log.e(TAG, "MediaPlayer error: what=$what, extra=$extra")
                _isPlaying.value = false
                stopProgressTracker()
                notifyStateChanged()
                true
            }
        }
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                mediaPlayer?.let { mp ->
                    if (mp.isPlaying) {
                        _currentPositionMs.value = mp.currentPosition
                    }
                }
                delay(500)
            }
        }
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
    }

    fun setPlaylist(tracks: List<TrackEntity>, startTrackId: String? = null) {
        _playlist.value = tracks
        if (startTrackId != null) {
            currentTrackIndex = tracks.indexOfFirst { it.id == startTrackId }
        }
    }

    fun play(context: Context, track: TrackEntity) {
        // Ensure playlist contains this track
        val currentList = _playlist.value
        val indexInPlaylist = currentList.indexOfFirst { it.id == track.id }
        if (indexInPlaylist == -1) {
            _playlist.value = listOf(track)
            currentTrackIndex = 0
        } else {
            currentTrackIndex = indexInPlaylist
        }

        _currentTrack.value = track
        _currentPositionMs.value = 0
        _durationMs.value = 0

        try {
            if (mediaPlayer == null) {
                initializeMediaPlayer()
            } else {
                mediaPlayer?.reset()
            }

            // Determine datasource (local or remote)
            val hasLocalFile = track.localFilePath != null && File(track.localFilePath).exists()
            if (hasLocalFile) {
                Log.d(TAG, "Playing downloaded offline track: ${track.localFilePath}")
                mediaPlayer?.setDataSource(track.localFilePath)
            } else {
                Log.d(TAG, "Playing online stream track: ${track.downloadUrl}")
                mediaPlayer?.setDataSource(track.downloadUrl)
            }

            mediaPlayer?.prepareAsync()
            _isPlaying.value = true // Pre-set playing state

            // Start foreground playback service
            val intent = Intent(context, PlaybackService::class.java).apply {
                action = PlaybackService.ACTION_START_FOREGROUND
            }
            context.startForegroundService(intent)

        } catch (e: Exception) {
            Log.e(TAG, "Error playing track: ${e.message}", e)
            _isPlaying.value = false
            notifyStateChanged()
        }
    }

    fun pause() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
                _isPlaying.value = false
                stopProgressTracker()
                notifyStateChanged()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error pausing: ${e.message}")
        }
    }

    fun resume(context: Context) {
        try {
            mediaPlayer?.let { mp ->
                mp.start()
                _isPlaying.value = true
                startProgressTracker()
                notifyStateChanged()

                // Refresh Service foreground if it went background
                val intent = Intent(context, PlaybackService::class.java).apply {
                    action = PlaybackService.ACTION_START_FOREGROUND
                }
                context.startForegroundService(intent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error resuming: ${e.message}")
        }
    }

    fun togglePlay(context: Context) {
        if (_isPlaying.value) {
            pause()
        } else {
            _currentTrack.value?.let {
                resume(context)
            }
        }
    }

    fun seekTo(positionMs: Int) {
        try {
            mediaPlayer?.seekTo(positionMs)
            _currentPositionMs.value = positionMs
        } catch (e: Exception) {
            Log.e(TAG, "Error seeking: ${e.message}")
        }
    }

    fun skipNext(context: Context?) {
        val tracks = _playlist.value
        if (tracks.isEmpty()) return
        
        currentTrackIndex = (currentTrackIndex + 1) % tracks.size
        val nextTrack = tracks[currentTrackIndex]
        
        if (context != null) {
            play(context, nextTrack)
        } else {
            // Service or background completion - we can use an alternative or play directly
            // but we usually want a context to trigger the foreground notification correctly.
            // Safe fallback triggers global playing with internal parameters inside service.
            _currentTrack.value = nextTrack
            _currentPositionMs.value = 0
            _durationMs.value = 0
            try {
                mediaPlayer?.reset()
                val hasLocalFile = nextTrack.localFilePath != null && File(nextTrack.localFilePath).exists()
                if (hasLocalFile) {
                    mediaPlayer?.setDataSource(nextTrack.localFilePath)
                } else {
                    mediaPlayer?.setDataSource(nextTrack.downloadUrl)
                }
                mediaPlayer?.prepareAsync()
                _isPlaying.value = true
            } catch (e: Exception) {
                Log.e(TAG, "Error playing next: ${e.message}")
            }
        }
    }

    fun skipPrevious(context: Context) {
        val tracks = _playlist.value
        if (tracks.isEmpty()) return

        currentTrackIndex = currentTrackIndex - 1
        if (currentTrackIndex < 0) {
            currentTrackIndex = tracks.size - 1
        }
        val prevTrack = tracks[currentTrackIndex]
        play(context, prevTrack)
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
            _isPlaying.value = false
            _currentTrack.value = null
            stopProgressTracker()
            notifyStateChanged()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping player: ${e.message}")
        }
    }

    private fun notifyStateChanged() {
        onStateChangedListener?.invoke()
    }
}
