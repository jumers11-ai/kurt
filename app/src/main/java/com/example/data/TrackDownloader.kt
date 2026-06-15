package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class TrackDownloader(
    private val context: Context,
    private val repository: TrackRepository
) {
    private val client = OkHttpClient()

    private val _downloadingIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadingIds: StateFlow<Set<String>> = _downloadingIds

    suspend fun downloadTrack(track: TrackEntity, onProgress: (Float) -> Unit = {}): Boolean {
        synchronized(this) {
            _downloadingIds.value = _downloadingIds.value + track.id
        }
        val success = withContext(Dispatchers.IO) {
            try {
                val downloadsDir = File(context.filesDir, "downloads").apply {
                    if (!exists()) mkdirs()
                }
                val localFile = File(downloadsDir, "${track.id}.mp3")

                Log.d("TrackDownloader", "Connecting to ${track.downloadUrl}")
                val request = Request.Builder().url(track.downloadUrl).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.e("TrackDownloader", "Download failed: HTTP ${response.code}")
                        return@withContext false
                    }

                    val body = response.body
                    if (body == null) {
                        Log.e("TrackDownloader", "Missing response body")
                        return@withContext false
                    }

                    val totalBytes = body.contentLength()
                    var bytesCopied: Long = 0
                    val buffer = ByteArray(8192)

                    body.byteStream().use { input ->
                        FileOutputStream(localFile).use { output ->
                            var bytes = input.read(buffer)
                            while (bytes >= 0) {
                                output.write(buffer, 0, bytes)
                                bytesCopied += bytes
                                if (totalBytes > 0) {
                                    val progress = bytesCopied.toFloat() / totalBytes
                                    onProgress(progress)
                                }
                                bytes = input.read(buffer)
                            }
                        }
                    }
                }

                // Update in Room Database
                val updatedTrack = track.copy(
                    localFilePath = localFile.absolutePath,
                    isDownloaded = true,
                    downloadDate = System.currentTimeMillis()
                )
                repository.insertTrack(updatedTrack)
                Log.d("TrackDownloader", "Track downloaded successfully to ${localFile.absolutePath}")
                true
            } catch (e: Exception) {
                Log.e("TrackDownloader", "Error downloading track: ${e.message}", e)
                false
            }
        }
        synchronized(this) {
            _downloadingIds.value = _downloadingIds.value - track.id
        }
        return success
    }

    suspend fun deleteDownloadedTrack(trackId: String) {
        withContext(Dispatchers.IO) {
            try {
                val track = repository.getTrackById(trackId)
                if (track?.localFilePath != null) {
                    val file = File(track.localFilePath)
                    if (file.exists()) {
                        file.delete()
                    }
                }
                repository.deleteTrackById(trackId)
                Log.d("TrackDownloader", "Deleted downloaded track: $trackId")
            } catch (e: Exception) {
                Log.e("TrackDownloader", "Error deleting track: ${e.message}", e)
            }
        }
    }
}
