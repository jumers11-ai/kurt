package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.data.AppDatabase
import com.example.data.TrackDownloader
import com.example.data.TrackRepository
import com.example.ui.LitePlayerScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LitePlayerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize dependencies
        val db = AppDatabase.getInstance(applicationContext)
        val repository = TrackRepository(db.trackDao)
        val downloader = TrackDownloader(applicationContext, repository)
        val viewModel = LitePlayerViewModel(repository, downloader)

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = true, dynamicColor = false) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    LitePlayerScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
