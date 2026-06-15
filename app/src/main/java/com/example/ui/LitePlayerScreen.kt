package com.example.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.TrackEntity
import com.example.viewmodel.LitePlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun LitePlayerScreen(
    viewModel: LitePlayerViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    val query by viewModel.searchQuery.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()
    val isOffline by viewModel.isOfflineMode.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    
    // Player values
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentPositionMs by viewModel.currentPositionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()

    // Download status
    val downloadingIds by viewModel.downloadingIds.collectAsState()
    val progressMap by viewModel.downloadProgressMap.collectAsState()

    // Custom music loader inputs
    val customUrlVal by viewModel.customUrl.collectAsState()
    val customTitleVal by viewModel.customTitle.collectAsState()
    val customArtistVal by viewModel.customArtist.collectAsState()
    
    var showCustomLoader by remember { mutableStateOf(false) }
    var showNowPlayingOverlay by remember { mutableStateOf(false) }

    // Color definitions
    val spotifyColor = Color(0xFF1DB954)
    val youtubeColor = Color(0xFFFF0000)
    val activeAccent = if (activeTab == "spotify") spotifyColor else youtubeColor

    // Notification Permission Request (Android 13+)
    var hasPermissionGranted by remember { mutableStateOf(true) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermissionGranted = isGranted
        if (!isGranted) {
            Toast.makeText(context, "Notification permission denied. Background controls may not be fully visible.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F0F14),
                        Color(0xFF1B1B26),
                        Color(0xFF0C0C10)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (currentTrack != null) 90.dp else 0.dp)
        ) {
            // BRAND HEADER
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            color = activeAccent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (activeTab == "spotify") Icons.Default.Audiotrack else Icons.Default.PlayArrow,
                                    contentDescription = "App Icon Logo",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "SpotTube Lite",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            lineHeight = 24.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Background Play • Offline Downloads • Ad-Free Only",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Custom URL load button
                IconButton(
                    onClick = { showCustomLoader = !showCustomLoader },
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            if (showCustomLoader) activeAccent.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                            CircleShape
                        )
                        .testTag("custom_loader_btn")
                ) {
                    Icon(
                        imageVector = if (showCustomLoader) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "Expand Custom Link Adder",
                        tint = if (showCustomLoader) activeAccent else Color.White
                    )
                }
            }

            // TABS (Spotify Green, YouTube Red)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { viewModel.activeTab.value = "spotify" },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("tab_spotify"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (activeTab == "spotify") spotifyColor else Color.White.copy(alpha = 0.05f),
                        contentColor = if (activeTab == "spotify") Color.Black else Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Spotify Client", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = { viewModel.activeTab.value = "youtube" },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("tab_youtube"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (activeTab == "youtube") youtubeColor else Color.White.copy(alpha = 0.05f),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("YouTube Client", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // EXPANDABLE CUSTOM URL LITE LOADER
            AnimatedVisibility(
                visible = showCustomLoader,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White.copy(alpha = 0.05f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.linearGradient(listOf(activeAccent.copy(alpha = 0.4f), Color.Transparent))
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Add Custom Audio Direct URL to stream and download:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = activeAccent
                        )

                        OutlinedTextField(
                            value = customUrlVal,
                            onValueChange = { viewModel.customUrl.value = it },
                            placeholder = { Text("https://example.com/audio.mp3", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_url_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.LightGray,
                                focusedBorderColor = activeAccent,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = customTitleVal,
                                onValueChange = { viewModel.customTitle.value = it },
                                placeholder = { Text("Title", fontSize = 13.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_title_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    focusedBorderColor = activeAccent,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                                ),
                                shape = RoundedCornerShape(10.dp)
                            )

                            OutlinedTextField(
                                value = customArtistVal,
                                onValueChange = { viewModel.customArtist.value = it },
                                placeholder = { Text("Artist", fontSize = 13.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_artist_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    focusedBorderColor = activeAccent,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                                ),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }

                        Button(
                            onClick = {
                                val added = viewModel.addCustomTrack(context)
                                if (added) {
                                    showCustomLoader = false
                                } else {
                                    Toast.makeText(context, "Please enter a valid HTTP Streaming Link", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .testTag("custom_load_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = activeAccent,
                                contentColor = if (activeTab == "spotify") Color.Black else Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Queue and Play Custom Link", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // SEARCH BAR
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.searchQuery.value = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .testTag("search_text_input"),
                placeholder = {
                    Text(
                        text = if (activeTab == "spotify") "Search Spotify dynamic playlist..." else "Search ad-free YouTube videos...",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search magnifier icon",
                        tint = Color.Gray
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.searchQuery.value = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear query",
                                tint = Color.Gray
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { /* Done automatic */ }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.LightGray,
                    focusedContainerColor = Color.White.copy(alpha = 0.03f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
                    focusedBorderColor = activeAccent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f)
                ),
                shape = RoundedCornerShape(14.dp)
            )

            // OFFLINE FILTER ROW
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isOffline) Icons.Default.CloudDone else Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = if (isOffline) spotifyColor else Color.Gray,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Offline Mode Only",
                            fontSize = 14.sp,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Access files downloaded to local storage memory",
                            fontSize = 10.sp,
                            color = Color.Gray
                        )
                    }
                }

                Switch(
                    checked = isOffline,
                    onCheckedChange = { viewModel.isOfflineMode.value = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = activeAccent,
                        uncheckedThumbColor = Color.LightGray,
                        uncheckedTrackColor = Color.DarkGray
                    )
                )
            }

            // SEPARATOR ACCENT
            Divider(
                color = activeAccent.copy(alpha = 0.15f),
                thickness = 1.dp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )

            // RESULT QUEUE LIST
            if (results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isOffline) Icons.Default.FileDownloadOff else Icons.Default.MusicNote,
                            contentDescription = "Empty state icon list matches",
                            tint = Color.DarkGray,
                            modifier = Modifier.size(60.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (isOffline) "No Local Downloads Stored" else "No Tracks Found Matches Search",
                            color = Color.Gray,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isOffline) {
                                "Uncheck Offline Mode to stream and download top selections."
                            } else {
                                "Try searching for tag keywords, retro, lofi, ambient, custom or add your custom stream URL!"
                            },
                            color = Color.DarkGray,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(horizontal = 24.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(results, key = { it.id }) { track ->
                        val isTrackCurrent = currentTrack?.id == track.id
                        val isDownloading = downloadingIds.contains(track.id)
                        val dlProgress = progressMap[track.id] ?: 0f

                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.playTrack(context, track) }
                                .testTag("track_card_${track.id}"),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = if (isTrackCurrent) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.03f)
                            ),
                            elevation = CardDefaults.elevatedCardElevation(
                                defaultElevation = 1.dp
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // COVER ART WITH GRADIENT FALLBACK
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                Brush.radialGradient(
                                                    listOf(activeAccent.copy(alpha = 0.4f), Color.Black)
                                                )
                                            )
                                    ) {
                                        AsyncImage(
                                            model = track.imageUrl,
                                            contentDescription = "Track Artwork Cover",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                            error = null // Falls back to gradient/logo naturally
                                        )
                                        // Display icon if current track
                                        if (isTrackCurrent && isPlaying) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.5f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                AnimatedEqualizerWave(color = activeAccent)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    // INFO
                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = track.title,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isTrackCurrent) activeAccent else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = track.artist,
                                                fontSize = 12.sp,
                                                color = Color.Gray,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(3.dp)
                                                    .background(Color.DarkGray, CircleShape)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = track.durationText,
                                                fontSize = 11.sp,
                                                color = Color.DarkGray
                                            )
                                        }
                                    }

                                    // ACTIONS (Download/Delete/Status)
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isDownloading) {
                                            CircularProgressIndicator(
                                                progress = dlProgress,
                                                modifier = Modifier.size(24.dp),
                                                color = activeAccent,
                                                strokeWidth = 2.dp
                                            )
                                        } else if (track.isDownloaded) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(
                                                    imageVector = Icons.Default.CloudDone,
                                                    contentDescription = "Local file downloaded status",
                                                    tint = spotifyColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                IconButton(
                                                    onClick = { viewModel.deleteDownloadedTrack(track.id) },
                                                    modifier = Modifier.size(24.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Delete downloaded local track key",
                                                        tint = Color.Gray,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            IconButton(
                                                onClick = { viewModel.downloadTrack(track) },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CloudDownload,
                                                    contentDescription = "Download track local for offline memory playback",
                                                    tint = Color.White.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // INDIVIDUAL LINE ITEM PROGRESS IN PROGRESS BAR
                                if (isDownloading) {
                                    LinearProgressIndicator(
                                        progress = dlProgress,
                                        modifier = Modifier.fillMaxWidth().height(2.dp),
                                        color = activeAccent,
                                        trackColor = Color.Transparent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // FLOATING STYLISH MINI PLAY PLAYER
        AnimatedVisibility(
            visible = currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            currentTrack?.let { track ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp, start = 14.dp, end = 14.dp)
                        .clickable { showNowPlayingOverlay = true }
                        .testTag("mini_player_surface"),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF161622)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.linearGradient(
                            listOf(
                                activeAccent.copy(alpha = 0.3f),
                                Color.Transparent
                            )
                        )
                    )
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // ART WITH GLOW
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black)
                            ) {
                                AsyncImage(
                                    model = track.imageUrl,
                                    contentDescription = "Active Track Cover",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // INFO
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist + " • " + (if (track.isDownloaded) "Offline Play" else "Pure Ad-Free Stereo"),
                                    fontSize = 11.sp,
                                    color = Color.Gray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // MINI CONTROLS
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = { viewModel.skipPrevious(context) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SkipPrevious,
                                        contentDescription = "Previous Track button key",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                FloatingActionButton(
                                    onClick = { viewModel.togglePlay(context) },
                                    containerColor = activeAccent,
                                    contentColor = if (activeTab == "spotify") Color.Black else Color.White,
                                    shape = CircleShape,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play toggle status control",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.skipNext(context) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SkipNext,
                                        contentDescription = "Next Track play key",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // BOTTOM INTEGRATED TRACKER PROGRESS LINE
                        val progressNormalized = if (durationMs > 0) currentPositionMs.toFloat() / durationMs else 0f
                        LinearProgressIndicator(
                            progress = progressNormalized,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = activeAccent,
                            trackColor = Color.White.copy(alpha = 0.05f)
                        )
                    }
                }
            }
        }

        // FULL SCREEN IMMERSIVE PLAYER CARD OVERLAY
        AnimatedVisibility(
            visible = showNowPlayingOverlay,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            currentTrack?.let { track ->
                ImmersivePlayerScreen(
                    track = track,
                    viewModel = viewModel,
                    activeAccent = activeAccent,
                    onDismiss = { showNowPlayingOverlay = false }
                )
            }
        }
    }
}

@Composable
fun AnimatedEqualizerWave(
    color: Color,
    modifier: Modifier = Modifier
) {
    val wavesCount = 4
    val heights = remember { List(wavesCount) { Animatable(44f) } }

    LaunchedEffect(Unit) {
        heights.forEachIndexed { index, animatable ->
            launch {
                while (true) {
                    animatable.animateTo(
                        targetValue = (12f + sin(index * 2.0 + System.currentTimeMillis() / 150.0) * 12f).toFloat(),
                        animationSpec = tween(
                            durationMillis = 350 + (index * 80),
                            easing = LinearEasing
                        )
                    )
                    delay(50)
                }
            }
        }
    }

    Row(
        modifier = modifier.wrapContentSize(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { anim ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(anim.value.dp)
                    .background(color, RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
fun ImmersivePlayerScreen(
    track: TrackEntity,
    viewModel: LitePlayerViewModel,
    activeAccent: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentPositionMs by viewModel.currentPositionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()

    fun formatDuration(ms: Int): String {
        val totalSecs = ms / 1000
        val mins = totalSecs / 60
        val secs = totalSecs % 60
        return String.format("%02d:%02d", mins, secs)
    }

    val progressNormalized = if (durationMs > 0) currentPositionMs.toFloat() / durationMs else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0F))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // DISMISS HANDLE HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.05f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Collapse full player",
                    tint = Color.White
                )
            }

            Text(
                text = "NOW PLAYING",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Gray,
                letterSpacing = 1.5.sp
            )

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (track.source == "spotify") Color(0xFF1DB954).copy(alpha = 0.1f) else Color(0xFFFF0000).copy(alpha = 0.1f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (track.source == "spotify") Icons.Default.Audiotrack else Icons.Default.VideoLibrary,
                    contentDescription = "Platform source",
                    tint = activeAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.5f))

        // BIG ARTWORK CONTAINER WITH REAL-TIME DECORATIVE PULSE BEHIND
        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .aspectRatio(1f)
                .drawBehind {
                    if (isPlaying) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(activeAccent.copy(alpha = 0.15f), Color.Transparent)
                            ),
                            radius = size.width * 0.75f
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = track.imageUrl,
                        contentDescription = "Immersive Big Artwork Cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Offline badge overlaid on art
                    if (track.isDownloaded) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1DB954),
                            contentColor = Color.Black,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                        ) {
                            Text(
                                "OFFLINE READY",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.5f))

        // TITLE & ARTIST BRANDED LIST
        Text(
            text = track.title,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = track.artist,
            color = Color.Gray,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(30.dp))

        // INTERACTIVE TIMELINE SEEK BAR
        Slider(
            value = progressNormalized,
            onValueChange = { value ->
                if (durationMs > 0) {
                    val targetMs = (value * durationMs).toInt()
                    viewModel.seekTo(targetMs)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = activeAccent,
                activeTrackColor = activeAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.08f)
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(currentPositionMs),
                fontSize = 12.sp,
                color = Color.Gray
            )
            Text(
                text = formatDuration(durationMs),
                fontSize = 12.sp,
                color = Color.Gray
            )
        }

        Spacer(modifier = Modifier.weight(0.5f))

        // INTERACTIVE LARGE AUDIO CONTROL CONSOLE
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.skipPrevious(context) },
                modifier = Modifier
                    .size(56.dp)
                    .background(Color.White.copy(alpha = 0.03f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Seek previous track",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            IconButton(
                onClick = { viewModel.togglePlay(context) },
                modifier = Modifier
                    .size(76.dp)
                    .background(activeAccent, CircleShape)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play pause toggle active screen",
                    tint = if (activeAccent == Color(0xFF1DB954)) Color.Black else Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }

            IconButton(
                onClick = { viewModel.skipNext(context) },
                modifier = Modifier
                    .size(56.dp)
                    .background(Color.White.copy(alpha = 0.03f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Seek next track play queue",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.5f))

        // AD BADGE DISCLAIMER
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.03f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Done,
                    contentDescription = null,
                    tint = Color(0xFF1DB954),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Lite Platform Block: 100% Ads Suspended for Clean Listening",
                    color = Color.LightGray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
